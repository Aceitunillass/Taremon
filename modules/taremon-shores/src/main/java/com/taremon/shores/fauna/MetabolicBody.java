package com.taremon.shores.fauna;

import com.google.gson.*;
import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.attachment.*;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.anchorlib.biology.locomotion.LocomotionMode;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.anchorlib.biology.reproduction.AnimalReproduction;
import com.taremon.anchorlib.environmentmodule.field.SubstrateLookup;
import com.taremon.anchorlib.time.*;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Shared paid physiology and guild reproduction. Body-specific providers/executors are separate.
 */
public abstract class MetabolicBody extends PathfinderMob
    implements com.taremon.shores.biology.BroodCarrier,
        com.taremon.shores.biology.TissueSource,
        BiologicalOrganism,
        AnchoredEntity,
        PhysicalPredator,
        GeoEntity,
        com.taremon.shores.biology.SceneActor {
  public com.taremon.shores.biology.AnimalMetabolism broodMetabolism() {
    return metabolism;
  }

  public void broodMove(Vec3 destination) {
    guildCourtMove(destination);
  }

  public void broodStop() {
    guildCourtMove(null);
  }

  public void broodPose(String pose) {
    guildCourtPose(pose);
  }

  public void broodReward() {
    guildCourtReward();
  }

  public void broodEmission() {
    reproductiveEmission();
  }

  @Override
  public com.taremon.anchorlib.biology.organism.CreatureCapabilities capabilities() {
    return com.taremon.shores.biology.CreatureProfiles.of(morph());
  }

  private static final EntityDataAccessor<CompoundTag> SCENE_DATA =
      SynchedEntityData.defineId(MetabolicBody.class, EntityDataSerializers.COMPOUND_TAG);
  private final com.taremon.shores.biology.CoordinatedScene coordinatedScene =
      new com.taremon.shores.biology.CoordinatedScene();

  public com.taremon.shores.biology.CoordinatedScene scene() {
    return coordinatedScene;
  }

  public CompoundTag sceneVisual() {
    return entityData.get(SCENE_DATA);
  }

  public void sceneVisual(CompoundTag value) {
    entityData.set(SCENE_DATA, value);
  }

  public void sceneStop() {
    destination = null;
    heading = null;
    obstacleWaypoint = null;
    obstacleGoal = null;
    obstacleExit = null;
    navigation.stop();
    setDeltaMovement(Vec3.ZERO);
  }

  public void scenePose(String clip, String reason) {
    entityData.set(VISUAL_ACTION, "SCENE_" + clip.toUpperCase(java.util.Locale.ROOT));
    visual(clip);
  }

  public void sceneFinished() {
    pipeline.accept(null, age);
    setAction("INSPECT", "", "Coordinated interaction ended");
  }

  private static final EntityDataAccessor<Boolean> DEFENSIVE_GLOW =
      SynchedEntityData.defineId(MetabolicBody.class, EntityDataSerializers.BOOLEAN);
  private final AbyssalDefense abyssalDefense = new AbyssalDefense();

  public boolean defensiveGlow() {
    return entityData.get(DEFENSIVE_GLOW);
  }

  private void triggerAbyssalDefense() {
    var a = anchor();
    if (abyssalDefense.trigger(
        morph == FaunaMorph.DEEP_SEA_CUCUMBER
            && isAlive()
            && a != null
            && a.contains(getX(), getY(), getZ())
            && !a.paused(),
        aquaticContact(),
        metabolism.reserve)) {
      metabolism.reserve -= AbyssalDefense.COST;
      var local =
          a.biology.cell(
              a.grid(level().dimension().location().toString()).cellAt(getX(), getY(), getZ()));
      local.add(CellResources.Resource.ABIOTIC, AbyssalDefense.COST);
      entityData.set(DEFENSIVE_GLOW, true);
    }
  }

  private static final EntityDataAccessor<Boolean>
      BABY = SynchedEntityData.defineId(MetabolicBody.class, EntityDataSerializers.BOOLEAN),
      PREGNANT = SynchedEntityData.defineId(MetabolicBody.class, EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<String> VISUAL_ACTION =
      SynchedEntityData.defineId(MetabolicBody.class, EntityDataSerializers.STRING);
  private double presentationTicks;

  public double presentationTime(float partial) {
    return presentationTicks + partial * speed();
  }

  public String visualAction() {
    return entityData.get(VISUAL_ACTION);
  }

  private static final EntityDataAccessor<String> CLIP =
      SynchedEntityData.defineId(MetabolicBody.class, EntityDataSerializers.STRING);
  private static final EntityDataAccessor<Integer> PHENOTYPE =
      SynchedEntityData.defineId(MetabolicBody.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Float> STRANDING =
      SynchedEntityData.defineId(MetabolicBody.class, EntityDataSerializers.FLOAT);
  private static final EntityDataAccessor<Float> SPEED =
      SynchedEntityData.defineId(MetabolicBody.class, EntityDataSerializers.FLOAT);
  protected final FaunaMorph morph;
  public UUID ecosystemId, motherId, fatherId;
  public final GeneticState genetics;
  public final AnimalLifeHistory lifeHistory;
  public final AnimalReproduction reproduction = new AnimalReproduction();
  public final AnimalMetabolism metabolism = new AnimalMetabolism();
  protected final BiologicalDecisionState pipeline = new BiologicalDecisionState();
  protected final AttachmentState attachment = new AttachmentState();
  protected final SimulationTime simulation = new SimulationTime();
  protected NormalizedUtility.Decision decision = new NormalizedUtility.Decision(null, List.of());
  protected HabitatProfiles.Result habitat =
      new HabitatProfiles.Result(0, "unavailable", "awaiting cached environment", Map.of());
  protected CellResources cell;
  protected long cellKey, age, lastBiology, cooldownUntil, actionSince, lastHitUntil, readable;
  protected double starvationTicks;
  protected double hunger = .5,
      energy = .9,
      condition = .6,
      bodyMass = .5,
      hypoxia,
      dryStress,
      handling,
      foodPaid,
      reserveGain,
      recycled,
      respiratoryO2,
      moisture = 1,
      sediment = .12,
      structure = .2;
  protected String action = "REST", target = "", failure = "", deathCause = "";
  protected boolean deathCredited;
  private final com.taremon.anchorlib.biology.organism.WellbeingProgress wellbeing =
      new com.taremon.anchorlib.biology.organism.WellbeingProgress();
  private double emissionTicks = -1;

  public double emissionTime() {
    return emissionTicks;
  }

  public void reproductiveEmission() {
    if (level() instanceof ServerLevel l) l.broadcastEntityEvent(this, (byte) 79);
  }

  @Override
  public void handleEntityEvent(byte event) {
    if (event == 77) {
      strikePoseUntil = tickCount + 10;
      return;
    }
    if (event == 78) {
      hurtPoseUntil = tickCount + 8;
      return;
    }
    if (event == 79) {
      emissionTicks = 0;
      return;
    }
    super.handleEntityEvent(event);
  }

  protected Entity planktonBite;
  protected double planktonBitePaid;
  protected final FaunaRouteMemory routes = new FaunaRouteMemory();
  protected Vec3 heading;
  private UUID courtPartner;
  private long courtSelectedUntil;
  protected double routeTravel;
  protected BiologicalOrganism social;
  protected long hurtPoseUntil, strikePoseUntil;
  protected List<Vec3> swimPoints = List.of();
  private Vec3 obstacleWaypoint, obstacleGoal, obstacleExit;
  protected Vec3 destination;
  protected List<Entity> sensed = List.of();
  protected List<Vec3> supports = List.of();
  protected BiologicalOrganism mate;
  protected BroodRecord internalBrood;
  public long sensorPasses, movementPasses;
  private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
  private final IntentRegistry<EcosystemData.Anchor> intents =
      new IntentRegistry<EcosystemData.Anchor>().withBrainContext(ShoreBrainContext::scope);

  protected MetabolicBody(EntityType<? extends MetabolicBody> t, Level l, FaunaMorph m) {
    super(t, l);
    morph = m;
    genetics = new GeneticState(getUUID().getLeastSignificantBits());
    lifeHistory = new AnimalLifeHistory(false, getUUID().getLeastSignificantBits());
    setNoGravity(false);
    intents.register("physiology", (o, a) -> commonCandidates(a));
    intents.register("body", (o, a) -> bodyCandidates(a));
  }

  public static AttributeSupplier.Builder attributes() {
    return Mob.createMobAttributes()
        .add(Attributes.MAX_HEALTH, 4)
        .add(Attributes.MOVEMENT_SPEED, .08)
        .add(Attributes.FOLLOW_RANGE, 8);
  }

  @Override
  protected void registerGoals() {}

  @Override
  public void travel(Vec3 v) {}

  @Override
  public boolean canDrownInFluidType(net.neoforged.neoforge.fluids.FluidType f) {
    return false;
  }

  @Override
  public boolean isPushedByFluid() {
    return false;
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder b) {
    super.defineSynchedData(b);
    b.define(SCENE_DATA, new CompoundTag());
    b.define(DEFENSIVE_GLOW, false);
    b.define(PHENOTYPE, 0);
    b.define(BABY, false);
    b.define(PREGNANT, false);
    b.define(CLIP, "idle");
    b.define(VISUAL_ACTION, "INSPECT");
    b.define(SPEED, 1f);
    b.define(STRANDING, 0f);
  }

  public int visualPhenotype() {
    return entityData.get(PHENOTYPE);
  }

  protected String nativeClip() {
    return entityData.get(CLIP);
  }

  public FaunaMorph morph() {
    return morph;
  }

  public boolean baby() {
    return entityData.get(BABY);
  }

  public boolean pregnant() {
    return entityData.get(PREGNANT);
  }

  public String clip() {
    String clip = entityData.get(CLIP);
    if (tickCount < hurtPoseUntil && !clip.equals("death")) return "hurt";
    if (tickCount < strikePoseUntil && !Set.of("flee", "hurt", "death").contains(clip))
      return "claw_strike";
    return emissionTicks >= 0
            && emissionTicks < 48
            && !java.util.Set.of("flee", "hurt", "death").contains(clip)
        ? morph == FaunaMorph.SEAHORSE ? "egg_transfer" : "court"
        : clip;
  }

  public double stranding() {
    return entityData.get(STRANDING);
  }

  public double speed() {
    return entityData.get(SPEED);
  }

  public double bodyMass() {
    return bodyMass;
  }

  public double hypoxiaStress() {
    return hypoxia;
  }

  @Override
  public EntityDimensions getDefaultDimensions(Pose pose) {
    if (entityData == null || morph == null || !baby() || morph.pelagicForaging())
      return super.getDefaultDimensions(pose);
    return switch (morph) {
      case SEAHORSE -> EntityDimensions.scalable(.5f, .5f);
      case SHORE_CRAB -> EntityDimensions.scalable(.375f, .25f);
      case SEA_STAR -> EntityDimensions.scalable(.5f, .1875f);
      case SEA_CUCUMBER, DEEP_SEA_CUCUMBER -> EntityDimensions.scalable(.375f, .25f);
      default -> super.getDefaultDimensions(pose);
    };
  }

  @Override
  public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
    super.onSyncedDataUpdated(key);
    if (key == BABY) refreshDimensions();
  }

  public void born(Genome17 g, UUID mother, UUID father, double paid) {
    genetics.set(g);
    motherId = mother;
    fatherId = father;
    lifeHistory.newborn();
    entityData.set(BABY, true);
    bodyMass = paid * .5;
    metabolism.reserve = paid * .5;
    age = 0;
    refreshDimensions();
  }

  protected EcosystemData.Anchor anchor() {
    return level() instanceof ServerLevel l ? EcosystemData.get(l).anchors.get(ecosystemId) : null;
  }

  /** Native physical bounds, rather than the registry placeholder, determine wall damage. */
  @Override
  public boolean isInWall() {
    return com.taremon.shores.biology.BodyClearance.suffocating(this, p -> false);
  }

  @Override
  public void tick() {
    super.tick();
    if (level().isClientSide) {
      presentationTicks += speed();
      if (emissionTicks >= 0) {
        emissionTicks += entityData.get(SPEED);
        if (emissionTicks >= 160) emissionTicks = -1;
      }
      return;
    }
    var l = (ServerLevel) level();
    var data = EcosystemData.get(l);
    var a = anchor();
    boolean maintenance = SimulationWorkGate.maintenance(l.getGameTime(), getUUID(), 20);
    if (maintenance || tickCount == 1) {
      if (a == null || !a.contains(getX(), getY(), getZ())) {
        if (a != null) a.participants.remove(getUUID());
        a = null;
        ecosystemId = null;
        for (var next : data.anchors.values())
          if (next.contains(getX(), getY(), getZ())) {
            a = next;
            ecosystemId = a.id;
            break;
          }
      }
      if (a != null) a.participants.register(this);
    }
    entityData.set(PHENOTYPE, genetics.genome().value(Genome17.Locus.PHENOTYPIC_VARIANT));
    entityData.set(SPEED, a == null ? 1f : a.paused() ? 0f : (float) a.clock.speed());
    int dt = simulation.advance(a == null ? 2 : a.paused() ? 0 : a.clock.deltaUnits());
    if (!isAlive()) {
      visual("death");
      return;
    }
    double physicalDt = a == null ? 1 : a.paused() ? 0 : a.clock.deltaUnits() / 2.0;
    if (dt == 0) {
      if (physicalDt > 0 && !coordinatedScene.active()) {
        steer(physicalDt);
        physicalSupport(physicalDt);
      }
      return;
    }
    abyssalDefense.advance(dt);
    entityData.set(DEFENSIVE_GLOW, abyssalDefense.active());
    age += dt;
    entityData.set(
        STRANDING,
        requiresImmersion() && !aquaticContact()
            ? (float) Math.min(1, .02 + dryStress / 1200)
            : 0f);
    if (maintenance && a != null) {
      double elapsed = simulation.now() - lastBiology;
      lastBiology = simulation.now();
      if (requiresImmersion() && aquaticContact()) {
        var physicalAnchor = a;
        BodyClearance.recover(
            this, box -> physicalAnchor.contains(box.getCenter().x, box.minY, box.getCenter().z));
      }
      sense(l, a);
      if (requiresImmersion() && !aquaticContact()) {
        advanceHunger(elapsed);
        dryStress += elapsed;
        if (dryStress > 600 * genetics.profile().resilience()) {
          deathCause = "DESICCATION";
          hurt(
              damageSources().dryOut(), (float) (elapsed * .004 / genetics.profile().resilience()));
        }
        destination = null;
        heading = null;
        pipeline.accept(null, simulation.now());
        setAction(
            "STRANDED", "", "Water-only swimmer stranded; gravity and desiccation, no walking");
        visual("idle");
      } else if (cell != null) {
        if (action.equals("STRANDED"))
          setAction("INSPECT", "", "Reimmersed; observe and select a new aquatic action");
        updatingBiology = true;
        try {
          advanceBiology(a, elapsed);
        } finally {
          updatingBiology = false;
        }
        if (isAlive() && !coordinatedScene.active()) {
          choose(a);
          runBehavior(a, elapsed);
        }
      } else {
        advanceHunger(elapsed);
        uncachedBody(a, elapsed);
        localBehavior(a, elapsed);
      }
      data.setDirty();
    } else if (a == null) {
      lastBiology = simulation.now();
      if (maintenance || tickCount == 1) {
        sensePhysicalRoutes(l, null);
        localBehavior(null, 40);
      }
    }
    if (!coordinatedScene.tick(this, dt)) {
      if (age < lastHitUntil
          && (destination == null || !action.equals("FLEE"))
          && (a == null || cell == null || action.equals("INSPECT"))) reactToAttack(a);
      steer(physicalDt);
      physicalSupport(physicalDt);
    }
  }

  private boolean updatingBiology;

  protected void uncachedBody(EcosystemData.Anchor a, double dt) {}

  protected void sensePhysicalRoutes(ServerLevel l, EcosystemData.Anchor a) {
    swimPoints = aquaticContact() ? waterRoutes(l, a) : List.of();
    var floor = new ArrayList<Vec3>();
    if (!morph.freeSwimming())
      for (int i = 0; i < 24; i++) {
        double angle = i * 2.399963229728653;
        double radius = 1 + (i % 4);
        var probe = position().add(Math.cos(angle) * radius, 1, Math.sin(angle) * radius);
        OrganismPhysics.floorPoint(this, probe, 4)
            .filter(p -> a == null || a.contains(p.x, p.y, p.z))
            .filter(p -> !aquaticContact() || EcosystemWater.water(l, p.add(0, .05, 0)))
            .ifPresent(floor::add);
      }
    supports = List.copyOf(floor);
  }

  protected void localBehavior(EcosystemData.Anchor a, double dt) {
    if (a != null) {
      choose(a);
      runBehavior(a, dt);
      return;
    }
    if (attachment.mode() != AttachmentState.Mode.DETACHED) return;
    if (age < lastHitUntil) {
      reactToAttack(a);
      return;
    }
    if (requiresImmersion() && !aquaticContact()) {
      setAction("STRANDED", "", "No swimming propulsion in air");
      visual("idle");
      return;
    }
    Vec3 route = destination;
    if (energy >= .2 && route == null) {
      var points = travelPoints();
      if (!points.isEmpty()) route = points.get(getRandom().nextInt(points.size()));
    }
    var nextRoute = route;
    String localAction = energy < .2 ? "REST" : route == null ? "INSPECT"
        : destination != null && Set.of("EXPLORE", "FLEE", "HABITAT").contains(action)
            ? action : "EXPLORE";
    selectLocalPhysical(localAction, nextRoute, () -> {
      if (localAction.equals("REST")) {
        energy = unit(energy + .02);
        visual("rest");
      } else visual(nextRoute == null ? "idle" : walkClip());
    });
  }

  /** No ecological resource is invented outside an Anchor. The shared arbiter still owns
   * feasible physical fallback actions and their one-per-cycle execution. */
  private void selectLocalPhysical(String offeredAction, Vec3 route, Runnable effect) {
    var inputs = decisionInputs();
    var scope = ShoreBrainContext.scope(this, inputs);
    var candidate = new NormalizedUtility.Candidate(offeredAction, "",
        offeredAction.equals("FLEE") ? Genome17.Primary.SAFETY : Genome17.Primary.ENERGY,
        1, 1, 0, 0, 0, 0, 0, !offeredAction.equals("FLEE") || route != null,
        "Measured local body and loaded physical geometry; locomotion needs a route");
    decision = IntentRegistry.select(inputs, scope, pipeline, List.of(candidate));
    var picked = intents.execute(this, decision, c -> "READY", c -> {
      setAction(c.action(), c.target(), "Physical fallback without cached ecological resources");
      destination = route;
      pipeline.brain.pulse(getUUID(), simulation.now(), 0, () -> isAlive() ? "READY" : "DEAD",
          effect, () -> false, why -> {
            destination = null;
            pipeline.accept(null, simulation.now());
            setAction("INSPECT", "", why);
          });
      return true;
    });
    if (picked == null) {
      pipeline.accept(null, simulation.now());
      destination = null;
      setAction("INSPECT", "", "No feasible local response to the measured state");
      visual("idle");
    }
  }

  protected boolean stationaryDefense() {
    return false;
  }

  protected void reactToAttack(EcosystemData.Anchor a) {
    if (!isAlive() || a != null && a.paused()) return;
    if (stationaryDefense()) return;
    if (requiresImmersion() && !aquaticContact()) return;
    Vec3 escape = destination;
    if (escape == null) escape = escapePoint(a);
    if (escape == null && level() instanceof ServerLevel l) {
      sensePhysicalRoutes(l, a);
      escape =
          travelPoints().stream()
              .filter(p -> heading == null || p.subtract(position()).dot(heading) > 0)
              .max(Comparator.comparingDouble(p -> p.distanceToSqr(position())))
              .orElse(null);
    }
    selectLocalPhysical("FLEE", escape, () -> visual("flee"));
  }

  protected void sense(ServerLevel l, EcosystemData.Anchor a) {
    sensorPasses++;
    localHabitatSamples.clear();
    senseEntities(l, a);
    cellKey = a.grid(l.dimension().location().toString()).cellAt(getX(), getY(), getZ());
    a.spatial(l).request(cellKey);
    cell = a.biology.cached(cellKey);
    var field = a.environment(l).cell(cellKey);
    var depth = a.environment(l).habitatDepth(cellKey, false);
    sensePhysicalRoutes(l, a);
    if (cell == null
        || !cell.known
        || (morph != FaunaMorph.BLUE_WHALE && !cell.oxygenKnown)
        || !field.temperature().available()
        || !field.moisture().available()
        || !depth.available()) {
      if (cell != null && (!cell.known || (morph != FaunaMorph.BLUE_WHALE && !cell.oxygenKnown)))
        cell = null;
      habitat =
          new HabitatProfiles.Result(0, "unavailable", "cached environment unavailable", Map.of());
      senseBody(a);
      return;
    }
    moisture = aquaticContact() ? 1 : field.moisture().value();
    long substrate =
        SubstrateLookup.mask(l.getBlockState(BlockPos.containing(getX(), getY() - .08, getZ())));
    double algae = a.biology.macroalgaeMass(cellKey),
        coral = a.biology.coralStructure(cellKey),
        living = a.livingHabitat.at(l, a, cellKey);
    sediment = FaunaHabitat.sediment(substrate);
    structure = FaunaHabitat.structure(substrate, algae, Math.max(coral, living));
    var observedLight = a.environment(l).light(cellKey, false);
    var input =
        new HabitatProfiles.Inputs(
                true,
                field.temperature().value(),
                moisture,
                depth.value(),
                cell.salinity,
                cell.oxygen,
                substrate,
                cell.phyto,
                algae,
                cell.detritus,
                cell.abiotic,
                cell.zoo,
                observedLight.available() ? observedLight.value() : Double.NaN,
                coral,
                living)
            .inEnvironment(a.environment(l), cellKey);
    habitat =
        FaunaHabitat.evaluate(
            morph,
            baby() ? HabitatProfiles.Context.BABY : HabitatProfiles.Context.ADULT,
            input,
            genetics.profile());
    var alarm = PsychologyAwareness.observe(this, this, sensed);
    perceivedFear = alarm.fear();
    if (perceivedFear > .2) triggerAbyssalDefense();
    if (alarm.animal() != null && perceivedFear > .08 && age >= lastHitUntil)
      heading = position().subtract(alarm.animal().position()).normalize();
    double edible =
        sensed.stream()
            .filter(
                e ->
                    morph == FaunaMorph.SEAHORSE
                        ? PlanktonPrey.matches(e)
                        : morph == FaunaMorph.SEA_STAR
                            && (e instanceof ArticulatedBody c
                                    && c.burial() < .8
                                    && (c.morph().bivalve()
                                        || c.morph().guild == ShoreGuilds.GASTROPOD)
                                || e instanceof PorousBody
                                || e instanceof ModularBody cn
                                    && cn.morph() == CnidarianMorph.ANEMONE
                                    && cn.lifeMode() == ModularFeeding.LifeMode.POLYP))
            .mapToDouble(
                e ->
                    e instanceof MetabolicBody n
                        ? n.bodyMass()
                        : e instanceof ArticulatedBody c
                            ? c.bodyMass()
                            : e instanceof ModularBody cn
                                ? cn.cycle.body
                                : e instanceof PorousBody sp ? sp.cycle.biomass : 0)
            .sum();
    habitat =
        FaunaHabitat.evaluate(
            morph,
            baby() ? HabitatProfiles.Context.BABY : HabitatProfiles.Context.ADULT,
            input,
            genetics.profile(),
            edible);
    PsychologyAwareness.place(
        this,
        cellKey,
        habitat.score(),
        LocalFeeding.foodValue(
            morph, cell.phyto, a.biology.macroalgaeMass(cellKey), cell.detritus, cell.zoo, edible),
        position());
    var points = new LinkedHashSet<Vec3>();
    var keys = new HashSet<Long>();
    int checked = 0;
    for (int distance : new int[] {0, 3, 6})
      for (int sector = 0; sector < (distance == 0 ? 1 : 8); sector++) {
        double angle =
            sector * Math.PI / 4
                + Math.floorMod(getUUID().hashCode(), 628) / 100.
                + Math.floor(age / 400.) * .37;
        var p =
            blockPosition()
                .offset(
                    (int) Math.round(Math.cos(angle) * distance),
                    0,
                    (int) Math.round(Math.sin(angle) * distance));
        if (!l.hasChunkAt(p) || !a.contains(p.getX(), p.getY(), p.getZ())) continue;
        long k = a.grid(l.dimension().location().toString()).cellAt(p.getX(), p.getY(), p.getZ());
        if (!keys.add(k)) continue;
        var in = a.spatial(l).request(k);
        if (in == null || !in.loaded || in.dirty) continue;
        int count = in.supports.size(),
            offset =
                count == 0 ? 0 : Math.floorMod(getUUID().hashCode() + (int) (age / 400), count);
        for (int i = 0; i < count && checked < 128; i++, checked++) {
          var support = in.supports.get((offset + i) % count);
          if (support.face() != 1) continue;
          var point =
              new Vec3(
                  a.pos.getX() + support.x(),
                  a.pos.getY() + support.y(),
                  a.pos.getZ() + support.z());
          if (point.distanceToSqr(position()) <= 64
              && point.distanceToSqr(position()) > .2
              && l.noCollision(this, getBoundingBox().move(point.subtract(position()))))
            points.add(point);
        }
      }
    if (!points.isEmpty()) supports = List.copyOf(points);
    reportedRoutes.clear();
    for (var hint : PsychologyAwareness.hints(this)) {
      var at = new Vec3(hint.x(), hint.y(), hint.z());
      if (!a.contains(at.x, at.y, at.z)
          || !l.hasChunkAt(BlockPos.containing(at))
          || !l.noCollision(this, getBoundingBox().move(at.subtract(position())))
          || at.distanceToSqr(position()) < .6) continue;
      if (!morph.freeSwimming()) {
        var floor = OrganismPhysics.floorPoint(this, at, 6);
        if (floor.isEmpty()) continue;
        at = floor.get();
      } else if (!validWater(l, a, at)) continue;
      reportedRoutes.put(at, hint.score());
    }
    social =
        sensed.stream()
            .filter(e -> e instanceof MetabolicBody n && n.morph.guild() == morph.guild())
            .map(e -> (BiologicalOrganism) e)
            .findFirst()
            .orElse(null);
    mate =
        sensed.stream()
            .filter(e -> e instanceof BiologicalOrganism)
            .map(e -> (BiologicalOrganism) e)
            .filter(this::compatible)
            .min(Comparator.comparingDouble(o -> distanceToSqr((Entity) o)))
            .orElse(null);
    senseBody(a);
  }

  protected AnimalPhysiology.Profile physiology() {
    return morph.zooid() ? AnimalPhysiology.JELLY : AnimalPhysiology.of(morph.name());
  }

  protected double oxygenDose() {
    return AnimalPhysiology.deficit(
        physiology(), cell.oxygen, genetics.profile().oxygenTolerance());
  }

  protected void advanceHunger(double dt) {
    var p = physiology();
    double day = AnimalPhysiology.day(anchor());
    hunger = unit(hunger + AnimalPhysiology.hunger(p, dt, day, genetics.profile().metabolism()));
    if (!AnimalPhysiology.depleted(metabolism.reserve)) {
      starvationTicks = 0;
      return;
    }
    starvationTicks += dt;
    double interval = day * p.depletedDays() * genetics.profile().resilience();
    if (starvationTicks >= interval && isAlive()) {
      int damage = (int) (starvationTicks / interval);
      starvationTicks -= damage * interval;
      deathCause = "STARVATION";
      hurt(damageSources().starve(), damage);
    }
  }

  protected void advanceBiology(EcosystemData.Anchor a, double dt) {
    var g = genetics.profile();
    double before = cell.oxygen;
    respire(dt);
    respiratoryO2 = before - cell.oxygen;
    advanceHunger(dt);
    hypoxia = AnimalPhysiology.exposure(hypoxia, dt, oxygenDose());
    dryStress = moisture < morph.moisture ? dryStress + dt : Math.max(0, dryStress - dt * 2);
    if (hypoxia > AnimalPhysiology.day(a) * physiology().anoxiaGraceDays() * g.resilience()) {
      deathCause = "HYPOXIA";
      hurt(damageSources().drown(), (float) (dt * .004 / g.resilience()));
    }
    if (dryStress > 600 * g.resilience()) {
      deathCause = "DESICCATION";
      hurt(damageSources().dryOut(), (float) (dt * .004 / g.resilience()));
    }
    if (age > morph.lifespan * g.longevity()) {
      deathCause = "AGE";
      hurt(damageSources().generic(), (float) (dt * .002));
    }
    condition = unit(condition - dt * (hypoxia > 0 || dryStress > 0 ? .00003 : 0));
    condition = wellbeing.sample(hunger, energy, condition, threatScore(), habitat.score());
    condition = wellbeing.comfort(condition, hunger, energy,
        HabitatSeeking.navigation(habitat), dt, AnimalPhysiology.day(a));
    if (reproduction.fertilized) {
      reproduction.gestation += dt;
      energy = unit(energy - dt * .00004);
    }
    lifeHistory.advance(
        dt,
        age,
        hunger,
        energy,
        healthScore(),
        threatScore(),
        g,
        morph.maturation,
        this::maturationClearance);
    entityData.set(BABY, lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY);
    entityData.set(PREGNANT, reproduction.fertilized || internalBrood != null || carryingBrood());
  }

  protected boolean maturationClearance() {
    return true;
  }

  protected void respire(double dt) {
    metabolism.respire(
        cell,
        (baby() ? .5 : 1) / genetics.profile().metabolism(),
        dt
            * AnimalPhysiology.maintenance(
                physiology(), hunger, AnimalPhysiology.resting(action), oxygenDose()));
  }

  protected boolean oxygenDeficit() {
    return oxygenDose() > 0;
  }

  protected static double unit(double n) {
    return NormalizedUtility.unit(n);
  }

  protected NormalizedUtility.Candidate candidate(
      String name,
      String t,
      Genome17.Primary need,
      double benefit,
      double urgency,
      double cost,
      double risk,
      double distance,
      double handling,
      boolean ok,
      String reason) {
    var c = new NormalizedUtility.Candidate(
        name, t, need, benefit, urgency, cost, risk, distance, handling, 0, ok, reason);
    return com.taremon.anchorlib.biology.ai.LifeGoalRisk.nutritionCandidate(c)
        ? c.urgency(Math.max(c.urgency(), metabolism.feedingNeed(hunger))) : c;
  }

  private double perceivedFear;
  private final java.util.Map<Vec3, Double> reportedRoutes = new java.util.LinkedHashMap<>();

  protected List<NormalizedUtility.Candidate> commonCandidates(EcosystemData.Anchor a) {
    var c = new ArrayList<NormalizedUtility.Candidate>();
    c.add(
        candidate(
                "REST",
                "",
                Genome17.Primary.ENERGY,
                1,
                NeedCurves.rest(energy),
                .001,
                0,
                0,
                0,
                true,
                "")
            .ambient(energy > .7));
    c.add(
        candidate(
            "RECOVER",
            "",
            Genome17.Primary.CONDITION,
            1,
            NeedCurves.health(healthScore()),
            .02,
            0,
            0,
            .05,
            hunger < .5 && energy > .6 && metabolism.reserve > .01 && healthScore() < .99,
            "injury and organic reserve required"));
    c.add(
        candidate(
                "FLEE",
                "",
                Genome17.Primary.SAFETY,
                1,
                threatScore(),
                .1,
                .05,
                0,
                0,
                threatScore() > 0,
                "recent attack; local escape route required")
            .interrupt(threatScore() > .8));
    c.add(
        candidate(
            "HABITAT",
            "",
            Genome17.Primary.ENVIRONMENT,
            1,
            Math.max(.65, NeedCurves.habitat(habitat.score())),
            .025,
            .02,
            .15,
            0,
            travelPoints().stream()
                .anyMatch(
                    p ->
                        (reportedRoutes.containsKey(p)
                                    ? reportedRoutes.get(p)
                                    : perceives(p) ? habitatAt(a, p) : -1)
                                >= HabitatSeeking.navigation(habitat) + .01
                            && !routes.recent(p, age)),
            "visible better habitat required"));
    c.add(
        candidate(
            "EXPLORE",
            "",
            Genome17.Primary.ENVIRONMENT,
            .95,
            .30,
            .02,
            .03,
            .15,
            0,
            !travelPoints().isEmpty(),
            "loaded local route required"));
    c.add(
        candidate(
                "SOCIAL",
                social == null ? "" : social.ecologicalId().toString(),
                Genome17.Primary.CONDITION,
                .45,
                NeedCurves.wellbeing(condition),
                .01,
                0,
                0,
                0,
                social != null,
                "visible guild companion required")
            .ambient(true));
    c.add(
        candidate(
            "COURT",
            mate == null ? "" : mate.ecologicalId().toString(),
            Genome17.Primary.REPRODUCTION,
            1,
            NeedCurves.reproduction(hunger, energy, condition, habitat.score())
                * NeedCurves.reproductiveDampening(hunger, energy, threatScore(), healthScore()),
            .04,
            .02,
            mate == null ? 1 : unit(Math.sqrt(distanceToSqr((Entity) mate)) / 8),
            .08,
            reproductiveReady() && mate != null,
            "adult paid reproductive reserves and opposite-sex guild mate required"));
    boolean ready =
        reproduction.fertilized && reproduction.gestation >= gestationTicks()
            || internalBrood != null;
    c.add(
        candidate(
            internalBrood != null
                ? "GIVE_BIRTH"
                : morph.guild() == ShoreGuilds.CRAB ? "LAY_BROOD" : "RELEASE_LARVAE",
            "",
            Genome17.Primary.REPRODUCTION,
            1,
            .95,
            .01,
            0,
            0,
            0,
            ready,
            "paid developed brood and habitat required"));
    c.add(
        candidate(
            morph == FaunaMorph.SEAHORSE ? "MALE_GESTATE" : "BROOD",
            "",
            Genome17.Primary.ENERGY,
            .7,
            .65,
            .01,
            0,
            0,
            0,
            reproduction.fertilized && !ready || carryingBrood(),
            "gestating or physically carried paid brood required"));
    if (destination != null
        && Set.of("HABITAT", "EXPLORE", "FLEE").contains(action)
        && a.contains(destination.x, destination.y, destination.z)
        && level().hasChunkAt(BlockPos.containing(destination)))
      for (int i = 0; i < c.size(); i++)
        if (c.get(i).action().equals(action))
          c.set(
              i,
              c.get(i).gate(true, "Continue the selected loaded physical waypoint until arrival"));
    return c;
  }

  protected List<NormalizedUtility.Candidate> continuationCandidates(EcosystemData.Anchor a) {
    return List.of();
  }

  protected void choose(EcosystemData.Anchor a) {
    var continuing = continuationCandidates(a);
    if (continuing.isEmpty()) decision = intents.decide(this, a);
    else {
      var inputs = decisionInputs();
      decision = IntentRegistry.select(inputs, ShoreBrainContext.scope(this, inputs), pipeline, continuing);
    }
    var picked =
        intents.execute(
            this,
            decision,
            c -> preflight(c, a),
            c -> {
              setAction(c.action(), c.target(), "");
              if (preparedDestination != null) destination = preparedDestination;
              return true;
            });
    if (picked == null) {
      pipeline.accept(null, simulation.now());
      setAction(
          energy <= .2 ? "REST" : "INSPECT",
          "",
          "no feasible utility candidate; bounded local reassessment");
      visual(energy <= .2 ? "rest" : "idle");
    } else if (picked != decision.chosen()) {
      decision = decision.withChosen(picked);
    }
  }

  private Vec3 preparedDestination;

  /** Candidate viability is checked before accepting the motor action, as for coastal fauna. */
  protected String preflight(NormalizedUtility.Candidate c, EcosystemData.Anchor a) {
    preparedDestination = null;
    if (!c.allowed()) return c.gate();
    if (TargetKey.parse(c.target()) instanceof TargetKey.EntityTarget key) {
      var entity = ((ServerLevel) level()).getEntity(key.id());
      if (entity == null || !entity.isAlive() || !level().hasChunkAt(entity.blockPosition()))
        return "TARGET_LOST";
    }
    if (Set.of("HABITAT", "EXPLORE", "FLEE").contains(c.action())) {
      if (c.action().equals(action)
          && destination != null
          && a.contains(destination.x, destination.y, destination.z)
          && level().hasChunkAt(BlockPos.containing(destination)))
        preparedDestination = destination;
      else preparedDestination = selectSupport(a, c.action().equals("FLEE"), c.action());
      if (preparedDestination == null && c.action().equals("FLEE"))
        preparedDestination = escapePoint(a);
      if (preparedDestination == null) return "NO_ROUTE";
    }
    return "READY";
  }

  protected void setAction(String name, String t, String why) {
    entityData.set(VISUAL_ACTION, name);
    if (Set.of("REST", "RECOVER", "INSPECT", "BROOD", "MALE_GESTATE").contains(name))
      destination = null;
    if (!action.equals(name) || !target.equals(t)) {
      actionSince = age;
      handling = 0;
      destination = null;
      visual(name.equals("REST") ? "rest" : name.equals("RECOVER") ? "recover" : "idle");
    }
    action = name;
    target = t;
    failure = why;
  }

  protected void runBehavior(EcosystemData.Anchor a, double dt) {
    AnimalBehavior.pulse(
        this,
        this,
        destination,
        .25,
        () -> execute(a, dt),
        why -> {
          destination = null;
          pipeline.accept(null, simulation.now());
          setAction("INSPECT", "", why);
          visual("idle");
        });
  }

  protected void execute(EcosystemData.Anchor a, double dt) {
    if (!Set.of("REST", "RECOVER").contains(action))
      energy = unit(energy - dt * .000025 * genetics.profile().costSensitivity());
    switch (action) {
      case "INSPECT" -> {
        destination = null;
        visual("idle");
      }
      case "REST", "BROOD", "MALE_GESTATE" -> {
        destination = null;
        energy = unit(energy + dt * .001 * genetics.profile().recovery());
        visual(
            action.equals("REST")
                ? "rest"
                : morph == FaunaMorph.SEAHORSE ? "male_gestate_idle" : "brood_idle");
      }
      case "RECOVER" -> {
        destination = null;
        double paid = Math.min(metabolism.reserve, dt * .0002 * genetics.profile().recovery());
        if (getHealth() < getMaxHealth()) {
          metabolism.reserve -= paid;
          bodyMass += paid;
          heal((float) (paid * 10));
        }
        energy = unit(energy + dt * .0007);
        visual("recover");
      }
      case "HABITAT", "EXPLORE", "FLEE" -> {
        if (destination == null) {
          destination = selectSupport(a, action.equals("FLEE"));
          if (destination == null && action.equals("FLEE")) destination = escapePoint(a);
          if (destination == null) {
            fail("no loaded reachable local support");
            return;
          }
        }
        visual(action.equals("FLEE") ? "flee" : walkClip());
      }
      case "SOCIAL" -> {
        if (!(social instanceof Entity e) || !e.isAlive()) {
          fail("companion lost");
          return;
        }
        if (distanceToSqr(e) > 1.5) {
          destination = e.position();
          visual(walkClip());
        } else {
          destination = null;
          visual("social");
          handling += dt;
          condition = wellbeing.contact((int) (condition * 1000), age, 2) / 1000.;
          PsychologyAwareness.social(this, social);
        }
      }
      case "COURT" -> court(a, dt);
      case "GIVE_BIRTH", "RELEASE_LARVAE", "LAY_BROOD" -> release(a);
      default -> {
        if (!executeBody(a, dt)) fail("body action no longer feasible");
      }
    }
  }

  private long entitySenseAt = Long.MIN_VALUE;

  protected void senseEntities(ServerLevel l, EcosystemData.Anchor a) {
    if (simulation.now() < entitySenseAt && entitySenseAt - simulation.now() <= 40) return;
    entitySenseAt = simulation.now() + 40;
    long began = System.nanoTime();
    var local = new ArrayList<Entity>();
    var candidates =
        l.getEntities(
            this,
            getBoundingBox().inflate(8),
            e ->
                e.isAlive()
                    && (e instanceof BiologicalOrganism || e instanceof CarcassEntity)
                    && distanceToSqr(e) <= 64
                    && a.contains(e.getX(), e.getY(), e.getZ())
                    && perceives(e.position()));
    sensed =
        com.taremon.anchorlib.biology.ai.LocalAttention.select(
            candidates,
            getUUID(),
            simulation.now(),
            this::sensoryPriority,
            this::distanceToSqr,
            this::perceivesEntity);
    com.taremon.anchorlib.biology.ai.IntentRegistry.TELEMETRY.sensor(
        System.nanoTime() - began, candidates.size());
  }

  protected int sensoryPriority(Entity e) {
    if (e.getUUID().toString().equals(target)) return 0;
    return e instanceof BiologicalOrganism b && b.morph().guild() == morph.guild() ? 2 : 3;
  }

  protected boolean perceivesEntity(Entity e) {
    return perceives(e.position()) && hasLineOfSight(e);
  }

  protected boolean perceives(Vec3 p) {
    Vec3 d = p.subtract(position());
    if (d.lengthSqr() < 4) return true;
    Vec3 facing =
        new Vec3(-Math.sin(Math.toRadians(getYRot())), 0, Math.cos(Math.toRadians(getYRot())));
    return facing.dot(d.normalize()) > -.15;
  }

  protected final Map<Vec3, Double> localHabitatSamples = new HashMap<>();

  protected double habitatAt(EcosystemData.Anchor a, Vec3 p) {
    Double known = localHabitatSamples.get(p);
    if (known != null) return known;
    double result = sampleHabitatAt(a, p);
    if (localHabitatSamples.size() < 128) localHabitatSamples.put(p, result);
    return result;
  }

  private double sampleHabitatAt(EcosystemData.Anchor a, Vec3 p) {
    if (!(level() instanceof ServerLevel l) || !PsychologyAwareness.seesPoint(this, p)) return -1;
    var grid = a.grid(l.dimension().location().toString());
    if (!a.contains(p.x, p.y, p.z)) return -1;
    long k = grid.cellAt(p.x, p.y, p.z);
    var c = a.biology.cached(k);
    var env = a.environment(l);
    var f = env.cached(k);
    var depth = env.cachedHabitatDepth(k);
    var light = env.cachedLight(k);
    if (c == null
        || !c.known
        || (morph != FaunaMorph.BLUE_WHALE && !c.oxygenKnown)
        || !f.temperature().available()
        || !f.moisture().available()
        || !depth.available()) return -1;
    long substrate =
        SubstrateLookup.mask(l.getBlockState(BlockPos.containing(p.x, p.y - .08, p.z)));
    return HabitatSeeking.navigation(
        FaunaHabitat.evaluate(
            morph,
            baby() ? HabitatProfiles.Context.BABY : HabitatProfiles.Context.ADULT,
            new HabitatProfiles.Inputs(
                    true,
                    f.temperature().value(),
                    EcosystemWater.water(l, a, p.add(0, .05, 0)) ? 1 : f.moisture().value(),
                    depth.value(),
                    c.salinity,
                    c.oxygen,
                    substrate,
                    c.phyto,
                    a.biology.macroalgaeMass(k),
                    c.detritus,
                    c.abiotic,
                    c.zoo,
                    light.available() ? light.value() : Double.NaN,
                    a.biology.coralStructure(k),
                    a.livingHabitat.at(l, a, k))
                .inEnvironment(a.environment(l), k),
            genetics.profile()));
  }

  protected Vec3 selectSupport(EcosystemData.Anchor a, boolean escape) {
    return selectSupport(a, escape, action);
  }

  private Vec3 selectSupport(EcosystemData.Anchor a, boolean escape, String intent) {
    routes.visit(position(), age);
    if (heading == null) {
      double angle = getRandom().nextDouble() * Math.PI * 2;
      heading = new Vec3(Math.cos(angle), 0, Math.sin(angle));
    }
    Vec3 chosen = null;
    double best = Double.NEGATIVE_INFINITY;
    // A sparse personal influence field: evaluate each locally sensed/remembered node once.
    for (var p : travelPoints()) {
      double variety = getRandom().nextDouble() * .8;
      if (routes.blocked(p, age) || p.distanceToSqr(position()) <= .6) continue;
      double quality =
          escape ? -1 : reportedRoutes.containsKey(p) ? reportedRoutes.get(p) : habitatAt(a, p);
      if (intent.equals("HABITAT") && quality < HabitatSeeking.navigation(habitat) + .01) continue;
      Vec3 delta = p.subtract(position());
      double distance = delta.length();
      double score =
          distance * .08 + delta.normalize().dot(heading) * .35 - routes.penalty(p, age) + variety;
      if (!escape)
        score += 2 * (quality >= 0 ? quality : .45) + 4 * PsychologyAwareness.routeBias(this, p);
      else score += distance * .25 + delta.normalize().dot(heading) * 2;
      if (score > best) {
        best = score;
        chosen = p;
      }
    }
    if (chosen != null) {
      heading = chosen.subtract(position()).normalize();
      routeTravel = 0;
      actionSince = age;
    }
    return chosen;
  }

  protected List<Vec3> travelPoints() {
    var points =
        new java.util.LinkedHashSet<Vec3>(
            morph.freeSwimming() ? swimPoints : supports.isEmpty() ? swimPoints : supports);
    points.addAll(reportedRoutes.keySet());
    return List.copyOf(points);
  }

  /** Bounded, loaded water probes rather than floor supports; no habitat knowledge is invented. */
  protected List<Vec3> waterRoutes(ServerLevel l, EcosystemData.Anchor a) {
    var points = new ArrayList<Vec3>();
    double phase = getRandom().nextDouble() * Math.PI * 2;
    for (int i = 0; i < 24; i++) {
      // Nearby level steps keep shallow/narrow water navigable. Retain the same 24-probe budget
      // and physical swept-box checks; the remaining probes explore longer 3D routes.
      double angle = phase + (i < 8 ? i * Math.PI / 4 : i * 2.399963229728653);
      double radius = i < 8 ? .5 : 1.5 + (i % 4) * 1.3;
      double y = i < 8 ? 0 : ((i % 5) - 2) * Math.max(1.1, getBbHeight() * .75);
      var p = position().add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
      if (validWater(l, a, p) && OrganismObstacles.clear(this, p.subtract(position())))
        points.add(p);
    }
    return List.copyOf(points);
  }

  protected boolean validWater(ServerLevel l, EcosystemData.Anchor a, Vec3 p) {
    var bottom = BlockPos.containing(p);
    var top = BlockPos.containing(p.add(0, getBbHeight(), 0));
    return (a == null || a.contains(p.x, p.y, p.z))
        && l.hasChunkAt(bottom)
        && l.hasChunkAt(top)
        && EcosystemWater.water(l, p.add(0, .05, 0))
        && EcosystemWater.water(l, p.add(0, Math.max(.05, getBbHeight() - .0625), 0));
  }

  protected Vec3 escapePoint(EcosystemData.Anchor a) {
    if (!(level() instanceof ServerLevel l)) return null;
    Vec3 away = heading == null || heading.lengthSqr() < .01 ? new Vec3(1, 0, 0) : heading;
    for (int i = 0; i < 8; i++) {
      double angle =
          Math.atan2(away.z, away.x) + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 4;
      Vec3 p = position().add(Math.cos(angle), morph.freeSwimming() ? away.y : 0, Math.sin(angle));
      if (a != null && !a.contains(p.x, p.y, p.z) || !l.hasChunkAt(BlockPos.containing(p)))
        continue;
      if (!morph.freeSwimming()) {
        var ground = OrganismPhysics.floorPoint(this, p.add(0, 1, 0), 4);
        if (ground.isPresent()) p = ground.get();
        else if (!aquaticContact()) continue;
      }
      if (morph.freeSwimming() && !validWater(l, a, p)) continue;
      if (l.noCollision(this, getBoundingBox().move(p.subtract(position())))) return p;
    }
    return null;
  }

  protected boolean currentDriftEnabled() {
    // Separating reproductive guilds must retain passive drift in free-water young.
    return baby()
        && (morph.guild() == ShoreGuilds.CRAB || morph.guild() == ShoreGuilds.SYNGNATHID)
        && currentLocomotionMode() == LocomotionMode.AQUATIC
        && !OrganismPhysics.attachmentValid(this, attachment);
  }

  @Override
  public com.taremon.anchorlib.biology.environment.FlowResponse.Traits flowTraits(
      LocomotionMode mode) {
    return currentDriftEnabled() && mode == LocomotionMode.AQUATIC
        ? CurrentDrift.traits(destination != null)
        : BiologicalOrganism.super.flowTraits(mode);
  }

  protected void physicalSupport(double dt) {
    if (attachment.mode() != AttachmentState.Mode.DETACHED
        && !OrganismPhysics.attachmentValid(this, attachment)) attachment.detach();
    if (currentDriftEnabled()
        && destination == null
        && anchor() != null
        && level() instanceof ServerLevel server) {
      var gravity =
          morph == FaunaMorph.SEAHORSE
              ? Vec3.ZERO
              : OrganismPhysics.gravityVelocity(this, new Vec3(0, getDeltaMovement().y, 0), dt);
      var drift =
          com.taremon.anchorlib.biology.environment.FlowLocomotion.motion(
              this, this, anchor().environment(server), Vec3.ZERO, 1);
      move(MoverType.SELF, gravity.add(drift).scale(dt));
      setDeltaMovement(gravity);
      return;
    }
    if (morph.freeSwimming() && aquaticContact()
        || OrganismPhysics.attachmentValid(this, attachment)) return;
    OrganismPhysics.fall(this, dt);
  }

  protected Vec3 facingMotion(Vec3 propulsion, Vec3 movement) {
    return movement;
  }

  protected double arrivalDistanceSqr() {
    return .04;
  }

  protected boolean aquaticContact() {
    return OrganismPhysics.inWater(this);
  }

  protected boolean requiresImmersion() {
    return morph.freeSwimming();
  }

  protected double locomotionMultiplier() {
    return 1;
  }

  protected double fleeingAnimationMultiplier() {
    return 2.5;
  }

  protected void steer(double dt) {
    if (requiresImmersion() && !aquaticContact()) {
      destination = null;
      heading = null;
      return;
    }
    if (RestingMotion.quiet(action)) {
      sceneStop();
      visual(action.equals("RECOVER") ? "recover" : "rest");
      return;
    }
    if (destination == null) return;
    attachment.detach();
    if (obstacleGoal == null || obstacleGoal.distanceToSqr(destination) > .01) {
      obstacleWaypoint = null;
      obstacleExit = null;
      obstacleGoal = destination;
    }
    Vec3 diff = destination.subtract(position());
    if (diff.lengthSqr() < arrivalDistanceSqr()) {
      routes.visit(destination, age);
      heading = null;
      destination = null;
      if (Set.of("HABITAT", "EXPLORE", "FLEE").contains(action)) {
        var completed = action;
        pipeline.outcome(
            new ActionOutcome(
                completed,
                TargetKey.parse(target),
                ActionOutcome.Kind.SUCCESS,
                Math.max(0, age - actionSince),
                0,
                0,
                0,
                "arrived at physical waypoint"),
            simulation.now(),
            getUUID());
        pipeline.accept(null, simulation.now());
        setAction("INSPECT", "", "arrived; observe and choose next biological goal");
      }
      visual("idle");
      return;
    }
    if (obstacleWaypoint != null && obstacleWaypoint.distanceToSqr(position()) < .0001) {
      obstacleWaypoint = obstacleExit;
      obstacleExit = null;
    }
    if (obstacleWaypoint != null
        && obstacleExit == null
        && Math.abs(obstacleWaypoint.y - getY()) < .02
        && OrganismObstacles.clear(this, diff)) obstacleWaypoint = null;
    if (obstacleWaypoint == null
        && !OrganismObstacles.clear(this, diff.normalize().scale(Math.min(1, diff.length())))) {
      obstacleWaypoint =
          OrganismObstacles.detour(
              this,
              destination,
              p ->
                  !requiresImmersion()
                      || level() instanceof ServerLevel l && validWater(l, anchor(), p));
      if (obstacleWaypoint == null
          && requiresImmersion()
          && level() instanceof ServerLevel waterLevel) {
        var lift =
            AquaticObstacleRoute.lift(this, destination, p -> validWater(waterLevel, anchor(), p));
        if (lift != null) {
          obstacleWaypoint = lift.ascent();
          obstacleExit = lift.exit();
        }
      }
    }
    if (obstacleWaypoint != null) {
      diff = obstacleWaypoint.subtract(position());
      if (diff.lengthSqr() < 1e-8) {
        obstacleWaypoint = null;
        return;
      }
    }
    Vec3 direction = diff.normalize();
    if (action.equals("EXPLORE") && diff.lengthSqr() > 1) {
      double bend =
          .3 * Math.sin(routeTravel * 1.8 + Math.floorMod(getUUID().hashCode(), 628) / 100.);
      direction = direction.add(-direction.z * bend, 0, direction.x * bend).normalize();
    }
    Vec3 propulsion =
        direction.scale(
            Math.min(
                diff.length(),
                morph.speed * dt * locomotionMultiplier() * (action.equals("FLEE") ? 2.5 : 1)));
    var current =
        anchor() == null || !(level() instanceof ServerLevel currentLevel)
            ? com.taremon.anchorlib.environment.FlowVector.ZERO
            : com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
                this, anchor().environment(currentLevel), currentLocomotionMode());
    Vec3 delta =
        com.taremon.anchorlib.biology.environment.FlowLocomotion.motion(
            this,
            this,
            anchor() == null || !(level() instanceof ServerLevel server)
                ? null
                : anchor().environment(server),
            propulsion,
            dt);
    var next = position().add(delta);
    if (!(level() instanceof ServerLevel l)
        || !l.hasChunkAt(BlockPos.containing(next))
        || anchor() != null && !anchor().contains(next.x, next.y, next.z)) {
      routes.reject(destination, age);
      fail("destination outside loaded anchor");
      return;
    }
    // The water/air interface is physically traversable. A swimmer loses propulsion after crossing
    // it.
    if (!OrganismObstacles.clear(this, delta)) {
      double side = (getUUID().hashCode() & 1) == 0 ? 1 : -1;
      Vec3 detour = new Vec3(-delta.z * side, delta.y, delta.x * side);
      if (OrganismObstacles.clear(this, detour)) delta = detour;
      else if (!morph.freeSwimming()
          && l.noCollision(this, getBoundingBox().move(0, 1, 0))
          && l.noCollision(this, getBoundingBox().move(delta.add(0, 1, 0))))
        delta = delta.add(0, 1, 0);
      else {
        routes.reject(destination, age);
        heading = null;
        fail("blocked waypoint remembered; selecting another route");
        return;
      }
    }
    if (!requiresImmersion() && !isInWater()) {
      var floor = BlockPos.containing(getX() + delta.x, getY() + delta.y - .05, getZ() + delta.z);
      var shape = l.getBlockState(floor).getCollisionShape(l, floor);
      if (shape.isEmpty()) {
        floor = floor.below();
        shape = l.getBlockState(floor).getCollisionShape(l, floor);
      }
      if (shape.isEmpty()) {
        routes.reject(destination, age);
        heading = null;
        fail("benthic route has no loaded floor support");
        return;
      }
      double ground = floor.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
      Vec3 supported = new Vec3(delta.x, ground - getY(), delta.z);
      if (Math.abs(supported.y) > 1.1 || !l.noCollision(this, getBoundingBox().move(supported))) {
        routes.reject(destination, age);
        fail("floor route exceeds body clearance");
        return;
      }
      delta = supported;
    }
    boolean wet = aquaticContact();
    Vec3 before = position();
    move(MoverType.SELF, delta);
    double actual = position().distanceTo(before);
    movementPasses++;
    routeTravel += actual;
    if (currentLocomotionMode() == LocomotionMode.AQUATIC
        && (morph.freeSwimming() || !OrganismPhysics.supported(this))) {
      double effort =
          CurrentDrift.effort(propulsion, current, dt) * AquaticEffort.multiplier(morph, baby());
      energy = unit(energy - effort * .003);
      hunger = unit(hunger + effort * .0006);
    } else {
      double emersionCost = EmersionLocomotion.cost(morph, wet);
      energy =
          unit(
              energy
                  - actual
                      * .003
                      * emersionCost
                      * (isInWater() && !OrganismPhysics.supported(this)
                          ? AquaticEffort.multiplier(morph, baby())
                          : 1)
                      * com.taremon.anchorlib.biology.environment.FlowLocomotion.effect(
                              this, this, anchor() == null ? null : anchor().environment(l), delta)
                          .energy());
      hunger = unit(hunger + actual * .0006 * emersionCost);
      if (emersionCost > 1 && cell != null)
        metabolism.expendInAir(
            cell, (baby() ? .5 : 1) / genetics.profile().metabolism(), dt * (emersionCost - 1));
    }
    if (actual < .00001) {
      routes.reject(destination, age);
      heading = null;
      fail("movement made no progress");
      return;
    }
    visual(action.equals("FLEE") ? "flee" : walkClip());
    var facing = facingMotion(propulsion, delta);
    if (facing.horizontalDistanceSqr() > .00001) {
      float yaw = (float) (Math.toDegrees(Math.atan2(facing.z, facing.x)) - 90);
      setYRot(yaw);
      yBodyRot = getYRot();
      yHeadRot = getYRot();
    }
  }

  protected boolean carryingBrood() {
    return reproduction.brood != null
        && level() instanceof ServerLevel sl
        && sl.getEntity(reproduction.brood) instanceof EggClutchEntity e
        && e.carried();
  }

  protected boolean reproductiveReady() {
    if (reproduction.brood != null
        && level() instanceof ServerLevel sl
        && sl.getEntity(reproduction.brood) instanceof EggClutchEntity clutch
        && clutch.carried()) return false;
    return lifeHistory.stage() == AnimalLifeHistory.AgeStage.ADULT
        && !reproduction.fertilized
        && internalBrood == null
        && metabolism.reserve >= (lifeHistory.sex() == AnimalLifeHistory.Sex.FEMALE ? .8 : .2);
  }

  protected boolean compatible(BiologicalOrganism other) {
    if (morph.guild() == ShoreGuilds.CRAB) return CarriedBroodCourtship.compatible(this, other);
    if ((morph.deep() || other.morph() instanceof FaunaMorph n && n.deep())
        && other.morph() != morph) return false;
    return other.morph().guild() == morph.guild()
        && other.lifeHistoryState().stage() == AnimalLifeHistory.AgeStage.ADULT
        && other.lifeHistoryState().sex() != lifeHistory.sex()
        && !other.reproductionState().fertilized
        && (other instanceof MetabolicBody n
            ? n.reproductiveReady()
                && (n.courtPartner == null
                    || n.age >= n.courtSelectedUntil
                    || n.courtPartner.equals(getUUID()))
            : other instanceof ArticulatedBody c && c.metabolism.reserve >= 1);
  }

  protected void court(EcosystemData.Anchor a, double dt) {
    if (!(level() instanceof ServerLevel l) || target.isEmpty()) {
      fail("mate unavailable");
      return;
    }
    Entity found = l.getEntity(UUID.fromString(target));
    if (!(found instanceof BiologicalOrganism partner) || !compatible(partner)) {
      fail("mate no longer receptive");
      return;
    }
    if (morph.guild() == ShoreGuilds.CRAB) {
      if (!CarriedBroodCourtship.step(this, partner)) fail("mixed guild partner unavailable");
      return;
    }
    if (morph.pelagicForaging()
        ? !getBoundingBox().inflate(.15).intersects(found.getBoundingBox())
        : distanceToSqr(found) > .6) {
      destination = found.position();
      visual(walkClip());
      handling = 0;
      return;
    }
    destination = null;
    if (partner instanceof MetabolicBody n) {
      if (n.courtPartner != null
          && n.age < n.courtSelectedUntil
          && !n.courtPartner.equals(getUUID())) {
        fail("recipient selected another partner");
        return;
      }
      n.courtPartner = getUUID();
      n.courtSelectedUntil = n.age + 400;
      courtPartner = n.getUUID();
      courtSelectedUntil = age + 400;
    }
    visual(morph == FaunaMorph.SEAHORSE ? "egg_transfer" : "court");
    handling += dt;
    if (handling < 200) return;
    BiologicalOrganism mother = lifeHistory.sex() == AnimalLifeHistory.Sex.FEMALE ? this : partner,
        father = mother == this ? partner : this;
    AnimalMetabolism
        mm =
            mother instanceof MetabolicBody n
                ? n.metabolism
                : ((ArticulatedBody) mother).metabolism,
        fm =
            father instanceof MetabolicBody n
                ? n.metabolism
                : ((ArticulatedBody) father).metabolism;
    if (mm.reserve < .8 || fm.reserve < .2) {
      fail("parents cannot pay finite brood");
      return;
    }
    mm.reserve -= .8;
    fm.reserve -= .2;
    var owner = morph == FaunaMorph.SEAHORSE ? father : mother;
    var donor = owner == mother ? father : mother;
    owner.reproductionState().reservedMass = 1;
    owner.reproductionState().fertilize(donor.geneticState().genome(), donor.ecologicalId(), false);
    PsychologyAwareness.reproduction(owner, "COURT");
    PsychologyAwareness.reproduction(donor, "COURT");
    reproductiveEmission();
    if (partner instanceof MetabolicBody n) n.reproductiveEmission();
    condition = wellbeing.event((int) (condition * 1000), 80) / 1000.;
    if (partner instanceof MetabolicBody n)
      n.condition = n.wellbeing.event((int) (n.condition * 1000), 80) / 1000.;
    setAction("REST", "", "paid egg transfer complete");
  }

  public void guildCourtMove(Vec3 p) {
    if (p != null && !action.equals("COURT"))
      setAction(
          "COURT",
          reproduction.mate == null ? target : reproduction.mate.toString(),
          "Consenting guild courtship approach");
    destination = p;
    setDeltaMovement(Vec3.ZERO);
    if (p != null) visual(walkClip());
  }

  public void guildCourtPose(String state) {
    if (state.equals("REST")) {
      pipeline.accept(null, simulation.now());
      setAction("REST", "", "Paid guild courtship completed");
      visual("rest");
      return;
    }
    if (state.equals("INSEMINATED")) {
      pipeline.accept(null, simulation.now());
      setAction(
          morph == FaunaMorph.SEAHORSE ? "MALE_GESTATE" : "BROOD",
          "",
          "Paid fertilization retained independently of activity");
      visual(morph == FaunaMorph.SEAHORSE ? "male_gestate_idle" : "brood_idle");
      return;
    }
    Vec3 approach = destination;
    setAction(
        "COURT",
        reproduction.mate == null ? target : reproduction.mate.toString(),
        "Consenting guild role: " + state);
    if (state.equals("COURTSHIP_APPROACH")) destination = approach;
    else destination = null;
    visual(
        destination != null ? walkClip() : morph == FaunaMorph.SEAHORSE ? "egg_transfer" : "court");
  }

  public void guildCourtReward() {
    condition = wellbeing.event((int) (condition * 1000), 30) / 1000.;
    energy = unit(energy - .02);
  }

  @Override
  public boolean canCollideWith(Entity other) {
    return !CoordinatedScene.contactAllowed(this, other)
        && !OrganismObstacles.feedingContact(this, other)
        && super.canCollideWith(other);
  }

  @Override
  public boolean canBeCollidedWith() {
    return isAlive() && attachment.mode() == AttachmentState.Mode.SUBSTRATE;
  }

  @Override
  public boolean isPushable() {
    return false;
  }

  @Override
  public void push(Entity other) {
    // Passive overlap must not inject impulses. Explicit forces retain their vector overload.
  }

  protected long gestationTicks() {
    return morph == FaunaMorph.SEAHORSE ? 6000 : morph == FaunaMorph.SHORE_CRAB ? 2400 : 600;
  }

  protected void release(EcosystemData.Anchor a) {
    if (!(level() instanceof ServerLevel l)) return;
    if (internalBrood == null) {
      if (!reproduction.fertilized
          || reproduction.gestation < gestationTicks()
          || reproduction.reservedMass <= 0) {
        fail("no paid developed cohort");
        return;
      }
      boolean maleCarrier =
          capabilities()
                  .has(
                      com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag
                          .PATERNAL_INCUBATION)
              && lifeHistory.sex() == AnimalLifeHistory.Sex.MALE;
      var kind = ReproductiveGuild.broodKind(morph);
      int eggs = Math.max(2, Math.min(6, (int) Math.floor(4 * genetics.profile().fertility())));
      var brood =
          new BroodRecord(
              UUID.randomUUID(),
              maleCarrier ? reproduction.mate : getUUID(),
              maleCarrier ? getUUID() : reproduction.mate,
              kind,
              maleCarrier ? reproduction.donor : genetics.genome(),
              maleCarrier ? genetics.genome() : reproduction.donor,
              eggs,
              reproduction.reservedMass,
              true);
      if (morph.deep()) brood.retainMorph(morph);
      if (kind == BroodRecord.Kind.SYNGNATHID) {
        internalBrood = brood;
        internalBrood.development = 1;
        reproduction.completed(age, brood.id);
      } else {
        var e =
            (kind == BroodRecord.Kind.HERMIT
                    ? ShoreContent.HERMIT_EGG_CLUTCH
                    : ShoreContent.FAUNA_LARVA)
                .get()
                .create(l);
        if (e == null) return;
        e.initialize(a, brood, blockPosition().below(), 1, getX(), getY() + .1, getZ());
        if (kind != BroodRecord.Kind.HERMIT) e.releasePelagic();
        if (!l.addFreshEntity(e)) {
          a.participants.remove(e.getUUID());
          return;
        }
        if (kind == BroodRecord.Kind.HERMIT) e.carryBy(this);
        reproduction.completed(age, brood.id);
        condition = wellbeing.event((int) (condition * 1000), 60) / 1000.;
      }
    }
    if (internalBrood != null) {
      var birth = internalBrood.next(Map.of(FaunaMorph.SEAHORSE, habitat.score()));
      if (birth.isPresent())
        AnimalBirth.spawn(l, a, internalBrood, birth.get(), getX(), getY(), getZ());
      if (internalBrood.consumed >= internalBrood.eggs) internalBrood = null;
    }
    visual(morph == FaunaMorph.SEAHORSE ? "give_birth" : "release_larvae");
  }

  public double feedLocal(EcosystemData.Anchor a, double demand) {
    if (cell == null) return 0;
    demand = metabolism.foodDemand(demand, hunger, .75, .4);
    var meal = LocalFeeding.consume(a.biology, cellKey, morph, demand);
    if (meal.mass() > 0) {
      double oldHunger = hunger;
      eat(meal.mass(), meal.assimilable() / meal.mass());
      hunger = unit(oldHunger - meal.nutrition() * 1.5);
    }
    double extra = 0;
    if (LocalFeeding.plan(morph, LocalFeeding.Food.ZOOPLANKTON) != null && demand > meal.mass())
      for (var e : sensed) {
        if (e == this
            || !PlanktonPrey.zooid(e)
            || e instanceof MetabolicBody n && n.morph() == morph
            || !getBoundingBox().inflate(.2).intersects(e.getBoundingBox())
            || !hasLineOfSight(e)) continue;
        extra = bitePlankton(e, Math.min(.25, demand - meal.mass()));
        break;
      }
    return meal.mass() + extra;
  }

  protected double bitePlankton(Entity prey, double requested) {
    if (cell == null || requested <= 0 || !prey.isAlive()) return 0;
    planktonBite = prey;
    planktonBitePaid = 0;
    try {
      double body =
          prey instanceof MetabolicBody n
              ? n.bodyMass()
              : prey instanceof ModularBody c ? c.cycle.body : 0;
      double health =
          prey instanceof LivingEntity l
              ? l.getHealth()
              : prey instanceof ModularBody c ? c.cycle.condition / .12 : 0;
      float damage = (float) Math.min(1.25, body > 0 ? requested / body * health : 0);
      if (damage > 0) prey.hurt(damageSources().mobAttack(this), damage);
      return planktonBitePaid;
    } finally {
      planktonBite = null;
    }
  }

  protected void eat(double paid, double efficiency) {
    if (cell == null || paid <= 0) return;
    double before = metabolism.reserve, old = cell.abiotic;
    metabolism.ingest(cell, paid, efficiency);
    reserveGain = metabolism.reserve - before;
    foodPaid = paid;
    recycled = cell.abiotic - old;
    lifeHistory.ingest(paid * efficiency);
    hunger = unit(hunger - paid * 1.5);
  }

  protected void fail(String reason) {
    obstacleWaypoint = null;
    boolean routeFailed = destination != null;
    failure = reason;
    destination = null;
    pipeline.outcome(
        new ActionOutcome(
            action,
            TargetKey.parse(target),
            routeFailed ? ActionOutcome.Kind.FAIL_ROUTE : ActionOutcome.Kind.FAIL_TARGET,
            0,
            0,
            0,
            0,
            reason),
        simulation.now(),
        getUUID());
    pipeline.accept(null, simulation.now());
    setAction("INSPECT", "", reason);
    visual("idle");
  }

  public void clawStrike() {
    strikePoseUntil = tickCount + 10;
    if (level() instanceof ServerLevel l) l.broadcastEntityEvent(this, (byte) 77);
  }

  protected void visual(String value) {
    entityData.set(CLIP, FaunaClips.resolve(morph, value));
  }

  protected String walkClip() {
    return morph == FaunaMorph.SHORE_CRAB
        ? "sideways_walk"
        : morph == FaunaMorph.SEAHORSE ? "swim" : "crawl";
  }

  protected abstract List<NormalizedUtility.Candidate> bodyCandidates(EcosystemData.Anchor a);

  protected abstract boolean executeBody(EcosystemData.Anchor a, double dt);

  protected void senseBody(EcosystemData.Anchor a) {}

  @Override
  protected void doPush(Entity other) {}

  @Override
  public boolean consuming(Entity prey) {
    return planktonBite == prey
        || action.equals("HUNT") && target.equals(prey.getUUID().toString());
  }

  @Override
  public void ingestPreyTissue(double paid) {
    if (planktonBite != null) planktonBitePaid += paid;
    eat(paid, .8);
  }

  @Override
  public boolean hurt(DamageSource source, float amount) {
    float before = getHealth();
    boolean ok = super.hurt(source, amount);
    if (ok && isAlive() && source.getEntity() instanceof PhysicalPredator p && p.consuming(this)) {
      double paid = OrganicTissue.removed(bodyMass, Math.max(0, before - getHealth()), before);
      bodyMass = Math.max(0, bodyMass - paid);
      p.ingestPreyTissue(paid);
    }
    if (ok) {
      if (!level().isClientSide) triggerAbyssalDefense();
      com.taremon.shores.inspection.ShoreObservations.attacked(this, source);
      if (source.getEntity() != null) {
        lastHitUntil = age + 200;
        heading = position().subtract(source.getEntity().position()).normalize();
      }
      destination = null;
      hurtPoseUntil = tickCount + 8;
      if (level() instanceof ServerLevel l) l.broadcastEntityEvent(this, (byte) 78);
      var a = anchor();
      if (isAlive() && !level().isClientSide && !updatingBiology && (a == null || !a.paused())) {
        if (source.getEntity() != null && stationaryDefense()) return ok;
        if (a != null) {
          sensePhysicalRoutes((ServerLevel) level(), a);
          choose(a);
          // A damage callback may request an immediate physical refuge if the regular
          // decision only offers passive recovery. Choose that authority *before* pulsing
          // the motor: otherwise the old task and the fallback can both execute here.
          if (source.getEntity() != null && Set.of("REST", "RECOVER", "INSPECT").contains(action))
            reactToAttack(a);
          else runBehavior(a, 0);
        } else if (source.getEntity() != null) reactToAttack(a);
      }
    }
    return ok;
  }

  @Override
  public void die(DamageSource source) {
    if (deathCause.isEmpty()) deathCause = source.getEntity() != null ? "PREDATION" : "DAMAGE";
    visual("death");
    com.taremon.shores.inspection.ShoreObservations.death(this, source);
    if (source.getEntity() instanceof PhysicalPredator p && p.consuming(this)) {
      double paid = bodyMass;
      bodyMass = 0;
      p.ingestPreyTissue(paid);
    }
    createCarcass();
    super.die(source);
  }

  protected double heldMass() {
    return bodyMass
        + metabolism.reserve
        + reproduction.reservedMass
        + (internalBrood == null ? 0 : internalBrood.mass);
  }

  protected void clearMass() {
    deathCredited = true;
    bodyMass = metabolism.reserve = reproduction.reservedMass = 0;
    internalBrood = null;
  }

  protected void createCarcass() {
    if (deathCredited || !(level() instanceof ServerLevel l)) return;
    var a = anchor();
    if (a == null) return;
    double mass = heldMass();
    var corpse = ShoreContent.CARCASS.get().create(l);
    if (corpse != null && mass > 0) {
      corpse.initializeFauna(a.id, getUUID(), morph.key(), mass);
      corpse.setBaby(baby());
      if (morph == FaunaMorph.SEAHORSE || morph == FaunaMorph.SHORE_CRAB || morph.pelagicForaging())
        corpse.visualPhenotype(genetics.genome().value(Genome17.Locus.PHENOTYPIC_VARIANT));
      corpse.setPos(position());
      corpse.setYRot(getYRot());
      if (l.addFreshEntity(corpse)) {
        a.participants.register(corpse);
        SkinColonies.transfer(this, corpse);
        clearMass();
        return;
      }
    }
    returnMass();
  }

  protected void returnMass() {
    if (deathCredited || !(level() instanceof ServerLevel l)) return;
    var a = anchor();
    if (a == null) return;
    double mass = heldMass();
    if (!a.contains(getX(), getY(), getZ())) {
      var corpse = ShoreContent.CARCASS.get().create(l);
      if (corpse != null && mass > 0) {
        corpse.initializeFauna(a.id, getUUID(), morph.key(), mass);
        corpse.setBaby(baby());
        if (morph == FaunaMorph.SEAHORSE
            || morph == FaunaMorph.SHORE_CRAB
            || morph.pelagicForaging())
          corpse.visualPhenotype(genetics.genome().value(Genome17.Locus.PHENOTYPIC_VARIANT));
        corpse.setPos(position());
        if (l.addFreshEntity(corpse)) clearMass();
      }
      return;
    }
    var c =
        a.biology.cell(a.grid(l.dimension().location().toString()).cellAt(getX(), getY(), getZ()));
    c.add(CellResources.Resource.DETRITUS, mass * .8);
    c.add(CellResources.Resource.ABIOTIC, mass * .2);
    clearMass();
    a.log(a.clock.now(), "DEATH " + readableLabel() + " " + deathCause);
  }

  @Override
  public void remove(RemovalReason reason) {
    if (reason.shouldDestroy()) returnMass();
    if (anchor() != null) anchor().participants.remove(getUUID());
    super.remove(reason);
    com.taremon.anchorlib.biology.extension.BiologyExtensions.remove(getUUID());
  }

  public JsonObject inspectFields() {
    var j = new JsonObject();
    j.add("Interaction", coordinatedScene.inspect());
    j.addProperty("Defensive bioluminescence", defensiveGlow());
    j.addProperty("Food consumed", foodPaid);
    j.addProperty("Reserve gain", reserveGain);
    j.addProperty("Mineral return", recycled);
    j.addProperty("Organic reserve", metabolism.reserve);
    j.addProperty("Respiratory oxygen", respiratoryO2);
    j.addProperty("Oxygen stress", hypoxia);
    j.addProperty("Death cause", deathCause);
    j.addProperty("Local detritus", cell == null ? 0 : cell.detritus);
    j.addProperty("Local zooplankton", cell == null ? 0 : cell.zoo);
    j.addProperty("Sediment", sediment);
    j.addProperty("Structure", structure);
    j.addProperty("Handling", handling);
    j.addProperty("Prey target", target);
    j.addProperty(
        "Bivalves nearby",
        sensed.stream().filter(e -> e instanceof ArticulatedBody c && c.morph().bivalve()).count());
    j.addProperty("Tail attached", attachment.mode() == AttachmentState.Mode.SUBSTRATE);
    j.addProperty("Sex", lifeHistory.sex().name());
    j.addProperty(
        "Pregnancy owner",
        carryingBrood() || reproduction.fertilized ? lifeHistory.sex().name() : "none");
    j.addProperty("Gestation", reproduction.gestation / gestationTicks());
    j.addProperty(
        "Offspring remaining",
        internalBrood == null ? 0 : internalBrood.eggs - internalBrood.consumed);
    j.addProperty("Failure", failure);
    j.addProperty("Sensor passes", sensorPasses);
    j.addProperty("Hunger", hunger);
    j.addProperty("Happiness", condition);
    j.addProperty("Destination", destination == null ? "" : destination.toString());
    j.addProperty("Route travel", routeTravel);
    j.addProperty("Visited waypoints", routes.size());
    return j;
  }

  @Override
  public boolean orderedLifeGoals() {
    return true;
  }

  public UUID ecologicalId() {
    return getUUID();
  }

  public UUID anchorId() {
    return ecosystemId;
  }

  public double ecologicalX() {
    return getX();
  }

  public double ecologicalY() {
    return getY();
  }

  public double ecologicalZ() {
    return getZ();
  }

  public boolean ecologicallyActive() {
    return isAlive() && !isRemoved();
  }

  public long ecologicalAge() {
    return age;
  }

  public double ecologicalTime() {
    return simulation.units() / 2.;
  }

  public double ecologicalRate() {
    return speed();
  }

  public boolean mobile() {
    return true;
  }

  public boolean passiveFlowAvailable() {
    return com.taremon.shores.biology.PsychologyAwareness.flowAvailable(this, this);
  }

  public String learningAction() {
    return com.taremon.shores.biology.PsychologyAwareness.action(this, this);
  }

  public double hungerScore() {
    return hunger;
  }

  public double energyScore() {
    return energy;
  }

  public double happinessScore() {
    return condition;
  }

  public double healthScore() {
    return getHealth() / getMaxHealth();
  }

  public double threatScore() {
    return Math.max(perceivedFear, age < lastHitUntil ? 1 : 0);
  }

  public String readableLabel() {
    if (readable == 0 && level() instanceof ServerLevel l)
      readable =
          com.taremon.anchorlib.identity.ReadableIds.get(l)
              .assign(getUUID(), morph.id(), morph.displayName(), readable);
    return morph.displayName() + " #" + readable;
  }

  public JsonObject movementDiagnostics() {
    var j = BiologicalOrganism.super.movementDiagnostics();
    j.addProperty(
        "routeActive", destination != null && destination.distanceToSqr(position()) >= .04);
    j.addProperty("behaviorPhase", pipeline.brain.phase().name());
    j.addProperty("target", destination == null ? "" : destination.toString());
    j.addProperty("animation", clip());
    j.addProperty(
        "phase",
        destination != null
            ? "TRAVEL"
            : action.equals("INSPECT")
                ? "REASSESS"
                : Set.of("REST", "RECOVER").contains(action) ? "REST_OR_RECOVERY" : "LOCAL_ACTION");
    j.addProperty("failure", failure);
    return j;
  }

  public boolean biologicalActionComplete() {
    if (action.equals("SOCIAL")) return destination == null && handling >= 80;
    if (Set.of(
                "MICRO_FEED",
                "FORAGE",
                "FILTER",
                "LUNGE_FEED",
                "SUCTION_FEED",
                "VENTRAL_FEED",
                "HUNT",
                "SCAVENGE",
                "FILTER_PLANKTON",
                "DEPOSIT_FEED",
                "GRAZE")
            .contains(action)
        && (handling == 0 || !action.equals("LUNGE_FEED") && handling >= 40)
        && hunger <= .15
        && metabolism.reserve >= AnimalMetabolism.FORAGING_RESERVE - 1e-9) return true;
    if (action.equals("NURSE") && hunger < .2) return true;
    if (action.equals("ANCHOR_TAIL") && energy >= .85) return true;
    return BiologicalOrganism.super.biologicalActionComplete();
  }

  public String physiologicalActionInterrupt() {
    return hypoxia
            > AnimalPhysiology.day(anchor())
                * physiology().anoxiaGraceDays()
                * genetics.profile().resilience()
        ? "HYPOXIA"
        : dryStress > 600 ? "DESICCATION" : "";
  }

  @Override
  public InstinctSignals decisionPhysiology(DecisionContext.BiologicalInputs inputs) {
    var signals = new ArrayList<>(ShoreBrainContext.physiology(inputs,
        ShoreBrainContext.exposureDeadline(AnimalPhysiology.day(anchor()) * physiology().anoxiaGraceDays()
            * genetics.profile().resilience() - hypoxia, cell == null ? 0 : oxygenDose()),
        600 - dryStress).signals());
    // Existing real-hit window, including player attacks; never infer it from learned fear.
    if (age < lastHitUntil)
      signals.add(new InstinctSignals.Signal(InstinctSignals.Hazard.DAMAGE,
          InstinctSignals.Urgency.CRITICAL, 1, 0,
          Set.of("FLEE", "BURROW_ENTER", "REFUGE", "REFUGE_HOLD", "TAIL_DEFEND", "THREAT_SLIME"),
          "Existing finite real-attack response window"));
    return new InstinctSignals(signals);
  }

  @Override
  public double respiratoryStressScore() {
    return Math.min(
        1,
        hypoxia
            / (AnimalPhysiology.day(anchor())
                * physiology().anoxiaGraceDays()
                * genetics.profile().resilience()));
  }

  public GeneticState geneticState() {
    return genetics;
  }

  public AnimalLifeHistory lifeHistoryState() {
    return lifeHistory;
  }

  public AnimalReproduction reproductionState() {
    return reproduction;
  }

  public BiologicalDecisionState decisionState() {
    return pipeline;
  }

  public Set<LocomotionMode> locomotionModes() {
    return Set.of(LocomotionMode.AQUATIC, LocomotionMode.BENTHIC_CRAWL);
  }

  public LocomotionMode currentLocomotionMode() {
    return isInWater() && (morph == FaunaMorph.SEAHORSE || !OrganismPhysics.supported(this))
        ? LocomotionMode.AQUATIC
        : LocomotionMode.BENTHIC_CRAWL;
  }

  public String biologicalIntent() {
    return action;
  }

  public String biologicalAction() {
    return action;
  }

  public String biologicalTarget() {
    return target;
  }

  public NormalizedUtility.Decision biologicalDecision() {
    return decision;
  }

  public JsonObject biologicalSuitability() {
    return habitat.inspect();
  }

  public AttachmentState attachment() {
    return attachment;
  }

  @Override
  public AnimatableInstanceCache getAnimatableInstanceCache() {
    return animationCache;
  }

  @Override
  public void registerControllers(AnimatableManager.ControllerRegistrar r) {
    r.add(
        new AnimationController<MetabolicBody>(
            this,
            "body",
            3,
            s ->
                s.setAndContinue(
                    clip().equals("death")
                        ? RawAnimation.begin().thenPlayAndHold("death")
                        : RawAnimation.begin().thenLoop(clip()))) {
          private final SimulationPlaybackClock playback = new SimulationPlaybackClock();

          @Override
          protected double adjustTick(double tick) {
            return super.adjustTick(
                playback.sample(
                    tick, speed() * (clip().equals("flee") ? fleeingAnimationMultiplier() : 1)));
          }
        });
  }

  @Override
  public void addAdditionalSaveData(CompoundTag t) {
    super.addAdditionalSaveData(t);
    coordinatedScene.save(t);
    abyssalDefense.save(t);
    com.taremon.anchorlib.biology.extension.BiologyExtensions.save(getUUID(), t);
    t.putDouble("StarvationTicks", starvationTicks);
    genetics.save(t);
    lifeHistory.save(t);
    reproduction.save(t);
    metabolism.save(t);
    wellbeing.save(t);
    routes.save(t);
    pipeline.save(t);
    attachment.save(t);
    if (ecosystemId != null) t.putUUID("Ecosystem", ecosystemId);
    if (motherId != null) t.putUUID("Mother", motherId);
    if (fatherId != null) t.putUUID("Father", fatherId);
    t.putString("GuildId", morph.guild().id());
    t.putString("MorphId", morph.id());
    t.putLong("Age", age);
    t.putLong("SimulationUnits", simulation.units());
    t.putLong("CooldownUntil", cooldownUntil);
    t.putLong("Readable", readable);
    t.putDouble("Energy", energy);
    t.putDouble("Hunger", hunger);
    t.putDouble("Happiness", condition);
    t.putDouble("BodyMass", bodyMass);
    t.putDouble("Hypoxia", hypoxia);
    t.putDouble("DryStress", dryStress);
    t.putBoolean("DeathCredited", deathCredited);
    t.putString("DeathCause", deathCause);
    t.putString("Action", action);
    t.putString("Target", target);
    if (internalBrood != null) t.put("InternalBrood", internalBrood.save());
  }

  @Override
  public void readAdditionalSaveData(CompoundTag t) {
    super.readAdditionalSaveData(t);
    coordinatedScene.load(t);
    abyssalDefense.load(t);
    entityData.set(DEFENSIVE_GLOW, abyssalDefense.active());
    com.taremon.anchorlib.biology.extension.BiologyExtensions.load(getUUID(), t);
    starvationTicks = Math.max(0, t.getDouble("StarvationTicks"));
    genetics.load(t, getUUID().getLeastSignificantBits());
    entityData.set(PHENOTYPE, genetics.genome().value(Genome17.Locus.PHENOTYPIC_VARIANT));
    lifeHistory.load(t);
    reproduction.load(t);
    metabolism.load(t);
    wellbeing.load(t);
    routes.load(t);
    attachment.load(t);
    ecosystemId = t.hasUUID("Ecosystem") ? t.getUUID("Ecosystem") : null;
    motherId = t.hasUUID("Mother") ? t.getUUID("Mother") : null;
    fatherId = t.hasUUID("Father") ? t.getUUID("Father") : null;
    age = t.getLong("Age");
    simulation.restore(t.getLong("SimulationUnits"));
    lastBiology = simulation.now();
    cooldownUntil = t.getLong("CooldownUntil");
    readable = t.getLong("Readable");
    energy = unit(t.getDouble("Energy"));
    hunger = t.contains("Hunger") ? unit(t.getDouble("Hunger")) : .5;
    condition = t.contains("Happiness") ? unit(t.getDouble("Happiness")) : .6;
    bodyMass = CellResources.safe(t.getDouble("BodyMass"));
    hypoxia = CellResources.safe(t.getDouble("Hypoxia"));
    dryStress = CellResources.safe(t.getDouble("DryStress"));
    deathCredited = t.getBoolean("DeathCredited");
    deathCause = t.getString("DeathCause");
    action = t.getString("Action");
    entityData.set(VISUAL_ACTION, action);
    target = t.getString("Target");
    destination = null;
    visual(action.equals("REST") ? "rest" : action.equals("RECOVER") ? "recover" : "idle");
    actionSince = age;
    pipeline.load(t, action, target, simulation.now());
    internalBrood =
        t.contains("InternalBrood") ? BroodRecord.load(t.getCompound("InternalBrood")) : null;
    entityData.set(BABY, lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY);
    if (morph.guild() == ShoreGuilds.SYNGNATHID
        && internalBrood != null
        && internalBrood.kind != BroodRecord.Kind.SYNGNATHID)
      internalBrood = internalBrood.withKind(BroodRecord.Kind.SYNGNATHID);
    entityData.set(PREGNANT, reproduction.fertilized || internalBrood != null || carryingBrood());
  }
}

