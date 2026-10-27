package com.taremon.shores.entity;

import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.genetics.GeneticState;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.anchorlib.biology.reproduction.AnimalReproduction;
import com.taremon.anchorlib.time.*;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.genetics.*;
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

/** Physical aerial predator/parent. Local cached decisions; never an aquatic oxygen consumer. */
public final class FlightBody extends PathfinderMob
    implements software.bernie.geckolib.animatable.GeoEntity,
        com.taremon.anchorlib.biology.organism.BiologicalOrganism,
        PhysicalPredator,
        com.taremon.shores.biology.SceneActor {
  @Override
  public com.taremon.anchorlib.biology.organism.CreatureCapabilities capabilities() {
    return com.taremon.shores.biology.CreatureProfiles.of(morph());
  }

  private static final EntityDataAccessor<CompoundTag> SCENE_DATA =
      SynchedEntityData.defineId(FlightBody.class, EntityDataSerializers.COMPOUND_TAG);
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
    goal = null;
    aerial.clear();
    stopGroundMotion();
  }

  public void scenePose(String clip, String reason) {
    state(clip.toUpperCase(java.util.Locale.ROOT), reason);
  }

  public void sceneFinished() {
    nextDecision = clock.now() + 20;
    state("IDLE", "Coordinated interaction ended");
  }

  public final FamilyColonyState familyColony = new FamilyColonyState();
  private double observedFamilyFood;
  private final com.taremon.shores.biology.HabitatMemory habitatMemory =
      new com.taremon.shores.biology.HabitatMemory();
  private final com.taremon.anchorlib.biology.organism.WellbeingProgress wellbeing =
      new com.taremon.anchorlib.biology.organism.WellbeingProgress();

  @Override
  public boolean orderedLifeGoals() {
    return true;
  }

  public void wellbeingEvent(double points) {
    if (isAlive()) happiness = wellbeing.event(happiness, points);
  }

  private void wellbeingContact(double points) {
    happiness = wellbeing.contact(happiness, age, points);
  }

  private final software.bernie.geckolib.animatable.instance.AnimatableInstanceCache
      animationCache = software.bernie.geckolib.util.GeckoLibUtil.createInstanceCache(this);

  @Override
  public software.bernie.geckolib.animatable.instance.AnimatableInstanceCache
      getAnimatableInstanceCache() {
    return animationCache;
  }

  @Override
  public void registerControllers(
      software.bernie.geckolib.animation.AnimatableManager.ControllerRegistrar controllers) {}

  private static final EntityDataAccessor<String> ACTION =
      SynchedEntityData.defineId(FlightBody.class, EntityDataSerializers.STRING);
  private static final EntityDataAccessor<Float> SPEED =
      SynchedEntityData.defineId(FlightBody.class, EntityDataSerializers.FLOAT);
  private static final EntityDataAccessor<Boolean> BABY =
      SynchedEntityData.defineId(FlightBody.class, EntityDataSerializers.BOOLEAN);
  public final GeneticState genetics;
  public final AnimalLifeHistory life;
  public final AnimalMetabolism metabolism = new AnimalMetabolism();
  public final AnimalReproduction reproduction;
  private final com.taremon.anchorlib.biology.organism.BiologicalState biology;
  public UUID ecosystemId, mother, father, nestId, partnerId, preyId;
  public int hunger = 300, energy = 900, happiness = 700;
  public long age, courtshipStarted, cooldown;
  private long readableNumber;
  private boolean readableRegistered;
  public double threat, carriedFood, bodyMass = 1;
  private String actionReason = "Awaiting local decision";
  private long nextWaterRoute;
  private Vec3 goal;
  private BlockPos dropSite, nestSite;
  private long nextDecision, lastAttack, actionStarted, dropSiteUntil;
  private double visualTime, visualActionStarted;
  private byte courtRole;
  private long nextVisualStartle, nextDeliveryCue;
  public int startleEvents;
  private int vocalStarted = -1000, vocalLength;

  public float vocalBeak(float partial) {
    return com.taremon.shores.audio.FaunaSoundPolicy.beak(
        tickCount + partial - vocalStarted, vocalLength);
  }

  private final com.taremon.shores.ecology.AnimationCue visualCue =
      new com.taremon.shores.ecology.AnimationCue();

  public double visualActionTime(float partial) {
    return Math.max(0, visualTime(partial) - visualActionStarted);
  }

  public double visualCueTime(float partial) {
    return visualCue.elapsed(visualTime(partial));
  }

  public String visualAction() {
    if (isDeadOrDying()) return "DEATH";
    if (visualCue.active(visualTime)
        && visualCue.event() == com.taremon.shores.ecology.AnimationCue.STARTLE) return "STARTLE";
    if (com.taremon.shores.ecology.AnimationCue.quiet(action())
        && visualCue.active(visualTime)
        && visualCue.event() == com.taremon.shores.ecology.AnimationCue.SENSORY)
      return "SENSORY_ORIENT";
    if (action().equals("COURT")) {
      if (courtRole == com.taremon.shores.ecology.AnimationCue.ACCEPT)
        return visualCue.elapsed(visualTime) < 18 ? "COURT_ACCEPT" : "COURT_OBSERVE";
      if (courtRole == com.taremon.shores.ecology.AnimationCue.OBSERVE) return "COURT_OBSERVE";
    }
    if (com.taremon.shores.ecology.AnimationCue.quiet(action())
        && visualCue.active(visualTime)
        && visualCue.event() == com.taremon.shores.ecology.AnimationCue.REJECT)
      return "COURT_REJECT";
    return action();
  }

  public void presentation(byte cue) {
    if (level().isClientSide) handleEntityEvent(cue);
    else level().broadcastEntityEvent(this, cue);
  }

  @Override
  public void handleEntityEvent(byte cue) {
    if (cue >= 80 && cue <= 85) {
      vocalStarted = tickCount;
      vocalLength =
          switch (cue) {
            case 81 -> 34;
            case 82 -> 30;
            case 83 -> 26;
            case 84 -> 37;
            case 85 -> 35;
            default -> 19;
          };
      return;
    }
    if (visualCue.receive(cue, visualTime)) {
      if (cue == com.taremon.shores.ecology.AnimationCue.ACCEPT
          || cue == com.taremon.shores.ecology.AnimationCue.OBSERVE) courtRole = cue;
      if (cue == com.taremon.shores.ecology.AnimationCue.DELIVERY) visualActionStarted = visualTime;
    } else super.handleEntityEvent(cue);
  }

  @Override
  public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
    super.onSyncedDataUpdated(key);
    if (ACTION.equals(key)) {
      visualActionStarted = visualTime;
      if (!action().equals("COURT")) courtRole = 0;
    }
    if (BABY.equals(key)) refreshDimensions();
  }

  private int delta, starvation;
  private double hungerPhysiologyCredit, foodNutritionCredit, airHypoxiaStress;
  private boolean deathCredited;
  private final com.taremon.anchorlib.biology.organism.HydrationState hydration =
      new com.taremon.anchorlib.biology.organism.HydrationState();
  private double dehydrationDamageCredit, hydrationHeat = .5, hydrationLight;
  private BlockPos drinkingWater;
  private Vec3 drinkingPerch;
  private long waterSeenAt;
  private int waterScanCursor;

  public boolean biologicalActionComplete() {
    if (intent.equals("FLOAT_REST"))
      return action().equals("FLOAT_REST") && age - actionStarted >= 240;
    String current = pipelineState.commitment.action();
    if (Set.of("SOCIAL", "FAMILY_RETURN", "FAMILY").contains(current))
      return action().equals("SOCIAL") && age - actionStarted >= 80;
    if (current.equals("PREEN")) return action().equals("PREEN") && age - actionStarted >= 100;
    return com.taremon.anchorlib.biology.organism.BiologicalOrganism.super
        .biologicalActionComplete();
  }

  public com.taremon.anchorlib.biology.organism.WaterRequirement waterRequirement() {
    return com.taremon.anchorlib.biology.organism.WaterRequirement.TERRESTRIAL_AERIAL;
  }

  public com.taremon.anchorlib.biology.organism.HydrationState hydrationState() {
    return hydration;
  }

  private final SimulationTime clock = new SimulationTime();
  private final SimulationWorkGate decisions = new SimulationWorkGate();
  private HabitatProfiles.Result habitat =
      new HabitatProfiles.Result(0, "unavailable", "awaiting periodic habitat sensor", Map.of());
  private NormalizedUtility.Decision utility = new NormalizedUtility.Decision(null, List.of());
  private final com.taremon.anchorlib.biology.locomotion.LocomotionPlanner movementPlanner =
      new com.taremon.anchorlib.biology.locomotion.LocomotionPlanner();
  private final com.taremon.anchorlib.biology.locomotion.AerialController aerial =
      new com.taremon.anchorlib.biology.locomotion.AerialController();
  private final com.taremon.anchorlib.ai.FailedDestinations failedDestinations =
      new com.taremon.anchorlib.ai.FailedDestinations();
  private final com.taremon.anchorlib.biology.ai.IntentRegistry<List<NormalizedUtility.Candidate>>
      intentRegistry =
          new com.taremon.anchorlib.biology.ai.IntentRegistry<List<NormalizedUtility.Candidate>>()
              .withBrainContext(com.taremon.shores.biology.ShoreBrainContext::scope)
              .register("shores:gull", (organism, context) -> context);

  @Override
  public com.taremon.anchorlib.biology.ai.InstinctSignals decisionPhysiology(
      com.taremon.anchorlib.biology.ai.DecisionContext.BiologicalInputs inputs) {
    return com.taremon.shores.biology.ShoreBrainContext.physiology(inputs,
        Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);
  }
  private final ArrayDeque<Vec3> flightRoute = new ArrayDeque<>();
  private String routeIntent = "", routePattern = "";
  private int routeVisited;
  private long routeUntil;
  private Vec3 lastSeenPrey;
  private long preySeenAt;
  private String intent = "";
  private long ambientAfter, immersedTicks;
  private double supportHeight = Double.NaN;
  private long supportCacheUntil;
  private BlockPos supportCacheOrigin, supportCache;
  private int supportCacheRadius;
  private boolean supportCacheAlternative;

  public GeneticState geneticState() {
    return genetics;
  }

  public AnimalLifeHistory lifeHistoryState() {
    return life;
  }

  public AnimalReproduction reproductionState() {
    return reproduction;
  }

  public Set<com.taremon.anchorlib.biology.locomotion.LocomotionMode> locomotionModes() {
    return ShoreSpeciesProfiles.GULL.modes();
  }

  public com.taremon.anchorlib.biology.locomotion.LocomotionMode currentLocomotionMode() {
    return flying()
        ? com.taremon.anchorlib.biology.locomotion.LocomotionMode.AERIAL
        : isInWater()
            ? com.taremon.anchorlib.biology.locomotion.LocomotionMode.WATER_SURFACE
            : com.taremon.anchorlib.biology.locomotion.LocomotionMode.GROUND;
  }

  public com.google.gson.JsonObject movementDiagnostics() {
    var d = new com.google.gson.JsonObject();
    d.addProperty("mode", currentLocomotionMode().name());
    d.addProperty("target", goal == null ? "" : goal.toString());
    d.addProperty(
        "routeActive",
        goal != null && position().distanceToSqr(goal) > .04 || !navigation.isDone());
    d.addProperty("animation", visualAction());
    d.addProperty("flightStage", aerial.stage().name());
    d.addProperty("routePattern", routePattern);
    d.addProperty("waypointsRemaining", flightRoute.size());
    d.addProperty("waypointsVisited", routeVisited);
    d.addProperty("blockedSamples", aerial.blockedSamples());
    d.addProperty("failedDestinations", failedDestinations.size());
    d.addProperty("abortReason", action().equals("INSPECT") ? actionReason : "");
    return d;
  }

  private final com.taremon.anchorlib.biology.ai.BiologicalDecisionState pipelineState =
      new com.taremon.anchorlib.biology.ai.BiologicalDecisionState();

  public com.taremon.anchorlib.biology.ai.BiologicalDecisionState decisionState() {
    return pipelineState;
  }

  public double healthScore() {
    return getHealth() / getMaxHealth();
  }

  public double threatScore() {
    return threat;
  }

  public String biologicalIntent() {
    return intent;
  }

  public String biologicalAction() {
    return action();
  }

  public String biologicalTarget() {
    return pipelineState.commitment.target().encoded();
  }

  public NormalizedUtility.Decision biologicalDecision() {
    return utility;
  }

  public com.google.gson.JsonObject biologicalSuitability() {
    return habitat.inspect();
  }

  private final ArrayDeque<String> history = new ArrayDeque<>();

  public FlightBody(EntityType<? extends FlightBody> t, Level l) {
    super(t, l);
    setPersistenceRequired();
    biology =
        new com.taremon.anchorlib.biology.organism.BiologicalState(
            getUUID().getMostSignificantBits() ^ getUUID().getLeastSignificantBits(),
            getUUID().getLeastSignificantBits(),
            false);
    genetics = biology.genetics;
    life = biology.lifecycle;
    reproduction = biology.reproduction;
    setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER, -1);
    setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER_BORDER, -1);
  }

  public static AttributeSupplier.Builder attributes() {
    return Mob.createMobAttributes()
        .add(Attributes.MAX_HEALTH, 8)
        .add(Attributes.MOVEMENT_SPEED, .2)
        .add(Attributes.FOLLOW_RANGE, 16)
        .add(Attributes.ATTACK_DAMAGE, .3);
  }

  @Override
  protected void registerGoals() {}

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder b) {
    super.defineSynchedData(b);
    b.define(SCENE_DATA, new CompoundTag());
    b.define(ACTION, "IDLE");
    b.define(BABY, false);
    b.define(SPEED, 1f);
  }

  private void stopGroundMotion() {
    navigation.stop();
    moveControl.setWantedPosition(getX(), getY(), getZ(), 0);
    setSpeed(0);
    xxa = yya = zza = 0;
    setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
  }

  public boolean baby() {
    return entityData.get(BABY);
  }

  public String action() {
    return entityData.get(ACTION);
  }

  public boolean flying() {
    return Set.of(
                "TAKEOFF",
                "FLIGHT",
                "GRAB",
                "CARRY",
                "CLIMB_DROP",
                "DROP",
                "DESCEND",
                "RETURN_NEST",
                "LANDING",
                "ESCAPE_WATER")
            .contains(action())
        && !baby();
  }

  public double visualTime(float partial) {
    return visualTime + partial * entityData.get(SPEED);
  }

  public List<String> inspectionHistory() {
    return List.copyOf(history);
  }

  @Override
  public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
    return super.getBoundingBoxForCulling().inflate(.7, .4, .5);
  }

  public void state(String action, String reason) {
    if (action.equals("COURT")) {
      if (!intent.equals("COURT")) pipelineState.accept(null, age);
      intent = "COURT";
    } else if (intent.equals("COURT") && Set.of("IDLE", "GESTATING").contains(action)) {
      intent = "";
      pipelineState.accept(null, age);
      nextDecision = 0;
    }
    actionReason = reason;
    if (!action().equals(action)) {
      energy =
          Math.max(
              0, energy - com.taremon.shores.ecology.ShelteredRest.activationCost(intent, action));
      actionStarted = age;
      history.addLast(age + " | " + action + " | " + reason);
      while (history.size() > 80) history.removeFirst();
      entityData.set(ACTION, action);
    }
    setNoGravity(flying() || action().equals("FLOAT_REST"));
  }

  public void newborn(
      UUID anchor, UUID nest, UUID mother, UUID father, Genome17 genome, double paid) {
    ecosystemId = anchor;
    nestId = nest;
    this.mother = mother;
    this.father = father;
    genetics.set(genome);
    life.newborn();
    bodyMass = paid * .6;
    metabolism.reserve = paid * .4;
    hunger = 450;
    entityData.set(BABY, true);
    setHealth(4);
    state("CHICK_IDLE", "Hatched chick: ground-bound and dependent on parental food");
    refreshDimensions();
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
    return isAlive();
  }

  public com.taremon.anchorlib.identity.Morph morph() {
    return ShoreGuilds.GULL_MORPH;
  }

  public long ecologicalAge() {
    return age;
  }

  public double ecologicalTime() {
    return clock.now();
  }

  public double ecologicalRate() {
    var a = anchor();
    return a == null ? 1 : a.clock.speed();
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
    return hunger / 1000.;
  }

  public double energyScore() {
    return energy / 1000.;
  }

  public double happinessScore() {
    return happiness / 1000.;
  }

  public String readableLabel() {
    if (!readableRegistered && level() instanceof ServerLevel level) {
      readableNumber =
          com.taremon.anchorlib.identity.ReadableIds.get(level)
              .assign(getUUID(), morph().id(), "Gull", readableNumber);
      readableRegistered = true;
    }
    return "Gull #" + readableNumber;
  }

  public EcosystemData.Anchor anchor() {
    return level() instanceof ServerLevel level
        ? EcosystemData.get(level).anchors.get(ecosystemId)
        : null;
  }

  private Entity prey() {
    return preyId == null || !(level() instanceof ServerLevel level)
        ? null
        : level.getEntity(preyId);
  }

  private GullNestEntity nest() {
    return nestId != null
            && level() instanceof ServerLevel level
            && level.getEntity(nestId) instanceof GullNestEntity nest
        ? nest
        : null;
  }

  private boolean ready() {
    return !baby() && isAlive() && !reproduction.fertilized;
  }

  private boolean dryBox(Vec3 at) {
    var box = getBoundingBox().move(at.subtract(position()));
    return level().hasChunkAt(BlockPos.containing(box.minX, box.minY, box.minZ))
        && level().hasChunkAt(BlockPos.containing(box.maxX, box.maxY, box.maxZ))
        && !level().containsAnyLiquid(box)
        && level().noCollision(this, box)
        && !(level() instanceof ServerLevel server
            && anchor() != null
            && com.taremon.shores.biology.EcosystemWater.water(
                server, anchor(), at.add(0, .05, 0)));
  }

  private Vec3 airTarget(Vec3 at) {
    for (int y = 0; y <= 12; y++) {
      Vec3 candidate = at.add(0, y, 0);
      if (dryBox(candidate)) return candidate;
    }
    return null;
  }

  /** Bounded emergency egress: lateral motion is allowed only to escape accidental immersion. */
  private Vec3 waterEscapeTarget() {
    var a = anchor();
    Vec3 best = null;
    double distance = Double.POSITIVE_INFINITY;
    for (int radius = 0; radius <= 4; radius++)
      for (int i = 0; i < (radius == 0 ? 1 : 8); i++)
        for (int y = 0; y <= 8; y++) {
          double angle = i * Math.PI / 4;
          Vec3 candidate =
              position()
                  .add(
                      Math.round(Math.cos(angle) * radius),
                      y,
                      Math.round(Math.sin(angle) * radius));
          if (a != null && !a.contains(candidate.x, candidate.y, candidate.z) || !dryBox(candidate))
            continue;
          Vec3 offset = candidate.subtract(position());
          if (!level().noCollision(this, getBoundingBox().expandTowards(offset))) continue;
          double d = offset.lengthSqr();
          if (d < distance) {
            best = candidate;
            distance = d;
          }
        }
    return best;
  }

  public boolean manageablePrey(Entity food) {
    if (food instanceof CarcassEntity c) return c.edible();
    if (!(food instanceof com.taremon.shores.biology.TissueSource tissue)
        || !(food instanceof com.taremon.anchorlib.biology.organism.BiologicalOrganism animal)
        || !(food instanceof net.minecraft.world.entity.LivingEntity)
        || !food.isAlive()) return false;
    var tags = animal.capabilities();
    if (tags.has(com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.FLY)
        || !(tags.has(com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.SWIM)
            || tags.has(com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.WALK)
            || tags.has(com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.CRAWL))) return false;
    return com.taremon.shores.ecology.GullPreySize.allowed(
        com.taremon.shores.biology.PsychologyAwareness.visualSize(this),
        com.taremon.shores.biology.PsychologyAwareness.visualSize(food),
        bodyMass,
        tissue.bodyMass());
  }

  public boolean surfacePrey(Entity prey) {
    if (!manageablePrey(prey)) return false;
    if (prey instanceof CarcassEntity c && !c.edible()) return false;
    if (com.taremon.shores.biology.OrganismObstacles.buried(prey)) return false;
    if (prey instanceof ArticulatedBody hidden && hidden.seaSlugCamouflaged()) return false;
    if (prey instanceof ArticulatedBody c && ShoreActionPolicy.hiddenPrey(c.burial(), c.state()))
      return false;
    double depth = 0;
    var top = BlockPos.containing(prey.getX(), prey.getY(), prey.getZ());
    while (depth <= .75 && level().hasChunkAt(top) && !level().getFluidState(top).isEmpty()) {
      depth = top.getY() + 1 - prey.getY();
      top = top.above();
    }
    Vec3 air = airTarget(prey.position().add(0, .25, 0));
    return depth <= .75 && air != null && air.y - prey.getY() <= 1.3;
  }

  private void fly(Vec3 destination, String action) {
    Vec3 air = airTarget(destination);
    if (air == null) {
      goal = null;
      navigation.stop();
      state("INSPECT", "No loaded air route to target; retry bounded sensors");
      return;
    }
    goal = air;
    aerial.target(air);
    navigation.stop();
    state(action, "Travel through air to cached local target");
  }

  private void walk(Vec3 destination, String action) {
    goal = null;
    setNoGravity(false);
    var route =
        movementPlanner.select(
            locomotionModes(),
            com.taremon.anchorlib.biology.locomotion.LocomotionPlanner.Intent.MOVE_TO,
            List.of(
                new com.taremon.anchorlib.biology.locomotion.LocomotionPlanner.Option(
                    com.taremon.anchorlib.biology.locomotion.LocomotionMode.GROUND,
                    destination,
                    dryBox(destination),
                    0,
                    "ground requires dry body clearance"),
                new com.taremon.anchorlib.biology.locomotion.LocomotionPlanner.Option(
                    com.taremon.anchorlib.biology.locomotion.LocomotionMode.AERIAL,
                    destination,
                    !baby(),
                    1,
                    "chick cannot fly")));
    if (route.chosen() == null
        || route.chosen().mode()
            != com.taremon.anchorlib.biology.locomotion.LocomotionMode.GROUND) {
      navigation.stop();
      if (!baby()) fly(destination, "LANDING");
      else state("CHICK_IDLE", "Ground chick cannot route into water");
      return;
    }
    if (!gullBudget.path()) {
      state("INSPECT", "One expensive path already used this decision; bounded retry");
      return;
    }
    com.taremon.anchorlib.biology.ai.IntentRegistry.TELEMETRY.path();
    boolean routed = navigation.moveTo(destination.x, destination.y, destination.z, .8);
    state(
        routed ? action : (!baby() ? "LANDING" : "CHICK_IDLE"),
        routed
            ? "Dry ground route to physical target"
            : "Ground route unavailable; try air approach");
    if (!routed && !baby()) fly(destination, "LANDING");
  }

  @Override
  public void travel(Vec3 input) {
    var currentAnchor = anchor();
    if (currentAnchor != null
        && (currentAnchor.paused() || currentAnchor.clock.deltaUnits() == 0)) {
      setDeltaMovement(Vec3.ZERO);
      return;
    }
    if (!level().isClientSide && action().equals("FLOAT_REST")) {
      if (!baby() && threat < .3 && floatTravel()) return;
      setNoGravity(false);
      state("INSPECT", "Surface support lost; resume gravity and select a new action");
    }
    if (!level().isClientSide
        && (isInWater() || com.taremon.shores.biology.EcosystemWater.wet(this))
        && (headSubmerged()
            || waterDepth() > .8
            || intent.equals("ESCAPE")
            || action().equals("ESCAPE_WATER"))) {
      navigation.stop();
      if (baby()) {
        setDeltaMovement(getDeltaMovement().multiply(.2, 0, .2).add(0, .08, 0));
        move(MoverType.SELF, getDeltaMovement());
        return;
      }
      if (level().getGameTime() >= nextWaterRoute) {
        nextWaterRoute = level().getGameTime() + 20;
        flightRoute.clear();
        goal = waterEscapeTarget();
        state(
            "ESCAPE_WATER",
            goal == null
                ? "No collision-free loaded escape route; retry in 20 ticks"
                : "Accidental immersion: follow collision-free route to air");
      }
      if (goal == null) {
        setDeltaMovement(Vec3.ZERO);
        return;
      }
    }
    if (flying() && goal != null) {
      var a = anchor();
      if (a != null && (a.paused() || a.clock.deltaUnits() == 0)) {
        setDeltaMovement(Vec3.ZERO);
        return;
      }
      Vec3 before = position();
      aerial.target(goal);
      boolean pursuing = intent.equals("HUNT") && prey() != null && prey().getVehicle() != this;
      var profile =
          new com.taremon.anchorlib.biology.locomotion.AerialController.Profile(
              pursuing ? .28 : .20,
              .55,
              .045,
              .16,
              pursuing ? 0 : 3,
              .15,
              true,
              pursuing ? 0 : 5,
              .22);
      var flight =
          aerial.step(
              position(),
              delta,
              profile,
              new com.taremon.anchorlib.biology.locomotion.AerialController.Environment() {
                public boolean clear(Vec3 next) {
                  return isInWater() && action().equals("ESCAPE_WATER")
                      ? level()
                          .noCollision(
                              FlightBody.this, getBoundingBox().move(next.subtract(position())))
                      : dryBox(next);
                }

                public boolean inside(Vec3 next) {
                  return a == null
                      || a.contains(next.x, next.y, next.z)
                      || !a.contains(before.x, before.y, before.z)
                          && next.distanceToSqr(Vec3.atCenterOf(a.pos))
                              < before.distanceToSqr(Vec3.atCenterOf(a.pos));
                }

                public double supportHeight(Vec3 next) {
                  return supportHeight;
                }
              },
              Set.of("LANDING", "RETURN_NEST").contains(action()));
      boolean moved = !flight.blocked();
      if (moved) {
        Vec3 driven =
            com.taremon.anchorlib.biology.environment.FlowLocomotion.motion(
                this,
                this,
                a == null || !(level() instanceof ServerLevel l) ? null : a.environment(l),
                flight.motion(),
                delta);
        if (dryBox(position().add(driven))) move(MoverType.SELF, driven);
        else move(MoverType.SELF, flight.motion());
      }
      if (flight.arrived() && !flightRoute.isEmpty()) {
        failedDestinations.success(BlockPos.containing(goal).asLong());
        flightRoute.removeFirst();
        routeVisited++;
        if (!flightRoute.isEmpty()) {
          goal = flightRoute.peekFirst();
          aerial.target(goal);
          state(
              "FLIGHT",
              "Survey "
                  + routePattern
                  + " waypoint "
                  + routeVisited
                  + "; remaining "
                  + flightRoute.size());
        } else {
          goal = null;
          aerial.clear();
          if (!pipelineState.commitment.action().isEmpty()) {
            var c = pipelineState.commitment;
            pipelineState.outcome(
                new com.taremon.anchorlib.ai.ActionOutcome(
                    c.action(),
                    c.target(),
                    com.taremon.anchorlib.ai.ActionOutcome.Kind.SUCCESS,
                    age - c.started(),
                    0,
                    0,
                    0,
                    "arrived at committed route destination"),
                age,
                getUUID());
          }
          if (routeIntent.equals("EXPLORE")) wellbeingEvent(2);
          completeAmbient(routeIntent);
          pipelineState.commitment = com.taremon.anchorlib.ai.UtilityEngine.Commitment.empty();
          ambientAfter = age + 100;
          intent = "";
          nextDecision = 0;
          state("LANDING", "Completed " + routePattern + " survey; inspect local habitat");
          if (a != null && level() instanceof ServerLevel server)
            perchOrCruise(server, a, "INSPECT");
        }
      } else if (flight.arrived()
          && Set.of(
                  "SEEK_MATE",
                  "EXPLORE",
                  "SHORT_FLIGHT",
                  "CHANGE_PERCH",
                  "PATROL",
                  "IMPROVE_HABITAT",
                  "ESCAPE")
              .contains(intent)) {
        failedDestinations.success(BlockPos.containing(goal).asLong());
        if (intent.equals("EXPLORE")) wellbeingEvent(2);
        goal = null;
        aerial.clear();
        intent = "";
        pipelineState.commitment = com.taremon.anchorlib.ai.UtilityEngine.Commitment.empty();
        nextDecision = 0;
        state(
            "INSPECT",
            "Reached selected habitat waypoint; evaluate locally then select the next goal");
        setNoGravity(false);
      }
      Vec3 actual = position().subtract(before);
      setDeltaMovement(goal == null ? new Vec3(0, Math.min(0, actual.y), 0) : actual);
      if (actual.horizontalDistanceSqr() > 1e-8) {
        setYRot((float) Math.toDegrees(Math.atan2(-actual.x, actual.z)));
        yBodyRot = getYRot();
      }
      if (!moved) {
        setDeltaMovement(Vec3.ZERO);
        if (aerial.blockedSamples() >= 8)
          releaseBehavior("Flight approach stalled against loaded geometry");
      }
    } else {
      Vec3 proposed = getDeltaMovement().multiply(1, 0, 1);
      if (!isInWater() && level().containsAnyLiquid(getBoundingBox().expandTowards(proposed))) {
        navigation.stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (!baby()) fly(position().add(0, 1, 0), "TAKEOFF");
        return;
      }
      super.travel(input);
    }
  }

  /** Native physical bounds, rather than the registry placeholder, determine wall damage. */
  @Override
  public boolean isInWall() {
    return com.taremon.shores.biology.BodyClearance.suffocating(this, p -> false);
  }

  @Override
  public void tick() {
    super.tick();
    if (!(level() instanceof ServerLevel level)) {
      visualTime += entityData.get(SPEED);
      return;
    }
    var data = EcosystemData.get(level);
    var a = anchor();
    if (a == null && SimulationWorkGate.maintenance(level.getGameTime(), getUUID(), 20))
      for (var candidate : data.anchors.values())
        if (candidate.contains(getX(), getY(), getZ())) {
          a = candidate;
          ecosystemId = a.id;
          break;
        }
    if (a == null) {
      entityData.set(SPEED, 0f);
      return;
    }
    entityData.set(SPEED, a.paused() ? 0f : (float) a.clock.speed());
    a.participants.register(this);
    if (SimulationWorkGate.maintenance(level.getGameTime(), getUUID(), 20)) {
      sampleHabitat(level, a);
      if (!a.paused()) updateFamilyColony(level, a);
    }
    delta = clock.advance(a.clock.deltaUnits());
    if (a.paused() || delta <= 0) {
      navigation.stop();
      setDeltaMovement(Vec3.ZERO);
      return;
    }
    age += delta;
    tickHydration(level, a);
    if (!isAlive()) return;
    immersedTicks = action().equals("FLOAT_REST") ? 0 : isInWater() ? immersedTicks + delta : 0;
    if (reproduction.fertilized) {
      reproduction.gestation += delta;
      if (Set.of("COURT", "INSEMINATED").contains(action()))
        state("GESTATING", "Paid internal brood persists independently of activity");
    }
    threat = Math.max(0, threat - delta * .0005);
    if (age >= ShoreSpeciesProfiles.GULL.lifespan(genetics.profile()) && clock.crossed(1000) > 0)
      hurt(damageSources().generic(), 1);
    if (clock.crossed(100) > 0) {
      boolean moving = flying() || !navigation.isDone();
      double effort =
          GullLocomotionCost.multiplier(flying(), moving)
              * com.taremon.anchorlib.biology.environment.FlowLocomotion.effect(
                      this, this, a.environment((ServerLevel) level()), getDeltaMovement())
                  .energy();
      hungerPhysiologyCredit +=
          1000
              * com.taremon.shores.biology.AnimalPhysiology.hunger(
                  com.taremon.shores.biology.AnimalPhysiology.GULL,
                  clock.crossed(100) * 100,
                  com.taremon.shores.biology.AnimalPhysiology.day(a),
                  genetics.profile().metabolism())
              * effort;
      int foodCost = (int) hungerPhysiologyCredit;
      hungerPhysiologyCredit -= foodCost;
      hunger = EcologyMath.clamp(hunger + foodCost);
      if (moving) energy = Math.max(0, energy - (int) Math.ceil(clock.crossed(100) * 2 * effort));
      else
        energy =
            EcologyMath.clamp(
                energy
                    + (int)
                        (clock.crossed(100)
                            * (action().equals("FLOAT_REST")
                                ? 4
                                : com.taremon.shores.ecology.ShelteredRest.recovers(
                                        intent, action())
                                    ? 4
                                    : -1)));
      if (a.contains(getX(), getY(), getZ())) {
        var air = com.taremon.shores.biology.AtmosphericOxygen.sample(level, a, getEyePosition());
        double oxygen = headSubmerged() ? 0 : air.oxygen();
        double deficit =
            Double.isNaN(oxygen)
                ? 0
                : com.taremon.shores.biology.AnimalPhysiology.deficit(
                    com.taremon.shores.biology.AnimalPhysiology.GULL,
                    oxygen,
                    genetics.profile().oxygenTolerance());
        airHypoxiaStress =
            com.taremon.shores.biology.AnimalPhysiology.exposure(
                airHypoxiaStress, clock.crossed(100) * 100, deficit);
        com.taremon.shores.biology.AtmosphericOxygen.oxidize(
            air,
            a.biology.cell(
                a.grid(level.dimension().location().toString()).cellAt(getX(), getY(), getZ())),
            metabolism,
            1,
            clock.crossed(100)
                * 100
                * effort
                / genetics.profile().metabolism()
                * com.taremon.shores.biology.AnimalPhysiology.maintenance(
                    com.taremon.shores.biology.AnimalPhysiology.GULL,
                    hunger / 1000.,
                    com.taremon.shores.biology.AnimalPhysiology.resting(action()),
                    deficit));
        if (airHypoxiaStress
            > com.taremon.shores.biology.AnimalPhysiology.day(a)
                * com.taremon.shores.biology.AnimalPhysiology.GULL.anoxiaGraceDays()
                * genetics.profile().resilience()) hurt(damageSources().drown(), 1);
      }
    }
    if (com.taremon.shores.biology.AnimalPhysiology.depleted(metabolism.reserve)) {
      starvation += delta;
      if (starvation
          >= com.taremon.shores.biology.AnimalPhysiology.day(a)
              * com.taremon.shores.biology.AnimalPhysiology.GULL.depletedDays()
              * genetics.profile().resilience()) {
        starvation = 0;
        hurt(damageSources().starve(), 1);
      }
    } else starvation = 0;
    if (!isAlive()) return;
    if (life.advance(
        delta,
        age,
        hunger / 1000.,
        energy / 1000.,
        getHealth() / getMaxHealth(),
        threat,
        genetics.profile(),
        ShoreSpeciesProfiles.GULL.maturationTicks())) {
      entityData.set(BABY, false);
      var completedNest = nest();
      if (completedNest != null && completedNest.brood != null)
        completedNest.brood.independentChildren.add(getUUID());
      state("IDLE", "Chick matured using actual nutrition/condition/energy");
      refreshDimensions();
    }
    if (coordinatedScene.tick(this, delta)) return;
    Entity food = prey();
    if (food != null && getPassengers().contains(food) && flying()) {
      if (energy < 100 || !food.isAlive()) {
        food.stopRiding();
        preyId = null;
        goal = null;
        state("LANDING", "Carry aborted safely after resource or prey loss");
      }
    }
    var executionAnchor = a;
    com.taremon.shores.biology.AnimalBehavior.pulse(
        this, this, goal, .5,
        () -> {
          if (pendingOpportunity != null) {
            var pending = pendingOpportunity;
            var selected = pendingOpportunityCommitment;
            pendingOpportunity = null;
            pendingOpportunityCommitment = null;
            if (selected == pipelineState.commitment) {
              if (pending.entity() != null && pending.entity().isRemoved()
                  || pending.destination() != null
                      && !level.hasChunkAt(BlockPos.containing(pending.destination()))) {
                releaseBehavior("Accepted physical opportunity became unavailable before execution");
                return;
              }
              if (baby()) executeChick(level, pending);
              else executeGull(level, executionAnchor, pending);
              return;
            }
          }
          if (!baby() && !action().equals("FLOAT_REST")
              && (isInWater() || com.taremon.shores.biology.EcosystemWater.wet(this))
              && (headSubmerged() || waterDepth() > .8 || action().equals("ESCAPE_WATER"))) return;
          if (intent.equals("HUNT") && pipelineState.commitment.action().equals("HUNT"))
            hunt(level, executionAnchor, nest() != null && nest().needsFeeding(level));
        }, this::releaseBehavior);
    if (!flightRoute.isEmpty() && age >= routeUntil) {
      flightRoute.clear();
      goal = null;
      aerial.clear();
      state("LANDING", "Survey time budget reached; return to dry support");
    }
    if (!baby()
        && !action().equals("FLOAT_REST")
        && (isInWater() || com.taremon.shores.biology.EcosystemWater.wet(this))
        && (headSubmerged() || waterDepth() > .8 || action().equals("ESCAPE_WATER"))) return;
    if (familyColony.comfortable(position(), a.clock.now())
        && !flying()
        && com.taremon.shores.ecology.ShelteredRest.recovers(intent, action()))
      energy = EcologyMath.clamp(energy + familyColony.restBonus(delta, .04));
    if (action().equals("FLOAT_REST") && clock.crossed(100) > 0) wellbeingEvent(1);
    happiness =
        wellbeing.sample(
            hunger,
            energy,
            happiness,
            threat,
            habitat.limiting().equals("unavailable") ? -1 : habitat.score());
    if (clock.now() >= nextDecision && decisions.allow(level.getGameTime(), 10)) {
      nextDecision = clock.now() + (pipelineState.commitment.action().isEmpty() ? 40 : 20);
      decide(level, a);
    }
  }

  private void releaseBehavior(String why) {
    pendingOpportunity = null;
    pendingOpportunityCommitment = null;
    if (goal != null) failedDestinations.fail(BlockPos.containing(goal).asLong(), age, 1200);
    flightRoute.clear();
    aerial.clear();
    goal = null;
    navigation.stop();
    supportCacheUntil = 0;
    for (var passenger : List.copyOf(getPassengers())) {
      passenger.stopRiding();
      passenger.setNoGravity(false);
    }
    preyId = null;
    dropSite = null;
    pipelineState.accept(null, (long) ecologicalTime());
    intent = "";
    nextDecision = 0;
    state("INSPECT", "Shared behavior recovery: " + why);
  }

  public HabitatProfiles.Result habitatSuitability() {
    return habitat;
  }

  private void sampleHabitat(ServerLevel level, EcosystemData.Anchor a) {
    if (!a.contains(getX(), getY(), getZ())) return;
    long key = a.grid(level.dimension().location().toString()).cellAt(getX(), getY(), getZ());
    var temperature = a.environment(level).cell(key).temperature();
    double food = 0;
    int seen = 0;
    for (var target : localEntities) {
      if (seen++ >= 16) break;
      if ((target instanceof ArticulatedBody || target instanceof CarcassEntity)
          && surfacePrey(target)
          && com.taremon.shores.biology.AnimalPerception.sees(this, target, 24)) food += .25;
    }
    boolean support =
        level.hasChunkAt(blockPosition().below())
            && level.getBlockState(blockPosition().below()).isSolid()
            && level.getFluidState(blockPosition().below()).isEmpty();
    habitat =
        HabitatProfiles.gull(
            baby() ? HabitatProfiles.Context.BABY : HabitatProfiles.Context.ADULT,
            new HabitatProfiles.GullInputs(
                temperature.available(),
                temperature.available() ? temperature.value() : .5,
                !level.containsAnyLiquid(getBoundingBox()),
                support,
                level.noCollision(this, getBoundingBox()),
                Math.min(1, food),
                threat,
                isInWater() ? waterDepth() : 0,
                immersedTicks,
                !isInWater() && !level.getFluidState(blockPosition().below()).isEmpty()),
            genetics.profile());
    observedFamilyFood = Math.min(1, food);
    if (temperature.available()) {
      habitatMemory.observe(key, habitat.score(), observedFamilyFood, age, position());
      com.taremon.shores.biology.PsychologyAwareness.place(
          this, key, habitat.score(), observedFamilyFood, position());
    }
    hydrationHeat = temperature.available() ? temperature.value() : .5;
    var direct =
        a.solar() != null
            ? a.environment(level).cachedLight(key)
            : com.taremon.anchorlib.environment.ScalarValue.UNAVAILABLE;
    hydrationLight = direct.available() ? direct.value() : 0;
    senseDrinkingWater(level, a);
    if (temperature.available())
      happiness = wellbeing.comfort(happiness, hunger, energy,
          com.taremon.shores.biology.HabitatSeeking.navigation(habitat), 20,
          com.taremon.shores.biology.AnimalPhysiology.day(a));
  }

  public boolean relatedFamily(FlightBody other) {
    return FamilyColonyState.related(
        getUUID(),
        mother,
        father,
        reproduction.mate,
        other.getUUID(),
        other.mother,
        other.father,
        other.reproduction.mate);
  }

  private void updateFamilyColony(ServerLevel level, EcosystemData.Anchor a) {
    long now = a.clock.now();
    boolean grounded =
        !flying()
            && dryBox(position())
            && level.hasChunkAt(blockPosition().below())
            && level.getBlockState(blockPosition().below()).isSolid();
    var ownNest = nest();
    boolean movable = ownNest == null || !ownNest.dependent();
    if (grounded && familyColony.site != null)
      familyColony.observe(position(), habitat.score(), observedFamilyFood, threat, now);
    if (movable && familyColony.site != null)
      for (var memory :
          habitatMemory.better(
              familyColony.relocationNeeded(now) ? .3 : familyColony.quality, age)) {
        var p = memory.position();
        if (a.contains(p.x, p.y, p.z)
            && level.hasChunkAt(BlockPos.containing(p))
            && dryBox(p)
            && !failedDestinations.blocked(BlockPos.containing(p).asLong(), age))
          familyColony.propose(getUUID(), p, memory.score(), memory.food(), now);
      }
    int checked = 0;
    for (var entity : localEntities) {
      if (checked++ >= 16) break;
      if (!(entity instanceof FlightBody other)
          || !other.isAlive()
          || !Objects.equals(ecosystemId, other.ecosystemId)
          || distanceToSqr(other) > 64
          || !com.taremon.shores.biology.AnimalPerception.sees(this, other, 8)
          || !(relatedFamily(other)
              || familyColony.group != null && familyColony.group.equals(other.familyColony.group)))
        continue;
      if (grounded && habitat.score() >= .3)
        familyColony.found(getUUID(), position(), habitat.score(), observedFamilyFood, now);
      if (other.familyColony.site == null && familyColony.site != null)
        other.familyColony.found(
            other.getUUID(), familyColony.site, familyColony.quality, familyColony.food, now);
      familyColony.contact(other.getUUID(), now);
      if (action().equals("SOCIAL"))
        com.taremon.shores.biology.PsychologyAwareness.social(this, other);
      other.familyColony.contact(getUUID(), now);
      var n = other.nest();
      familyColony.share(
          getUUID(), other.familyColony, now, movable && (n == null || !n.dependent()));
      other.familyColony.share(
          other.getUUID(), familyColony, now, movable && (n == null || !n.dependent()));
    }
    if (grounded && familyColony.comfortable(position(), now) && familyColony.reward(now))
      wellbeingContact(1);
  }

  private Vec3 familyDestination(EcosystemData.Anchor a) {
    var p = familyColony.formation(getUUID());
    if (p == null || !a.contains(p.x, p.y, p.z) || !dryBox(p))
      return familyColony.site != null
              && a.contains(familyColony.site.x, familyColony.site.y, familyColony.site.z)
              && dryBox(familyColony.site)
          ? familyColony.site
          : null;
    return p;
  }

  private double loadedSurfaceHeight(ServerLevel level) {
    for (int depth = 0; depth <= 32; depth++) {
      var p = blockPosition().below(depth);
      if (!level.hasChunkAt(p) || !level.hasChunkAt(p.above())) return Double.NaN;
      var fluid = level.getFluidState(p);
      if (!fluid.isEmpty() && level.getFluidState(p.above()).isEmpty())
        return p.getY() + fluid.getHeight(level, p);
    }
    return Double.NaN;
  }

  private Vec3 floatSite() {
    if (!(level() instanceof ServerLevel l) || anchor() == null) return null;
    var water = com.taremon.shores.biology.EcosystemWater.near(l, anchor(), position());
    if (water == null) return null;
    var at = new Vec3(getX(), water.top() - .12, getZ());
    return l.noCollision(this, getBoundingBox().move(at.subtract(position()))) ? at : null;
  }

  private boolean floatTravel() {
    if (anchor() == null) return false;
    var at = floatSite();
    if (at == null) return false;
    navigation.stop();
    goal = null;
    aerial.clear();
    setNoGravity(true);
    var a = anchor();
    var flow =
        com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
            this,
            a.environment((ServerLevel) level()),
            com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC);
    var v =
        new Vec3(
            flow.x() * delta,
            Math.max(-.08, Math.min(.08, (at.y - getY()) * .3)) * delta,
            flow.z() * delta);
    if (a.contains(getX() + v.x, getY() + v.y, getZ() + v.z)
        && level().noCollision(this, getBoundingBox().move(v))) move(MoverType.SELF, v);
    setDeltaMovement(Vec3.ZERO);
    return true;
  }

  private boolean headSubmerged() {
    return level() instanceof ServerLevel server
        && anchor() != null
        && com.taremon.shores.biology.EcosystemWater.water(server, anchor(), getEyePosition());
  }

  private double waterDepth() {
    if (level() instanceof ServerLevel server && anchor() != null) {
      var water = com.taremon.shores.biology.EcosystemWater.near(server, anchor(), position());
      if (water != null) return Math.max(0, water.top() - getY());
    }
    if (!isInWater()) return 0;
    double surface =
        Math.floor(getY())
            + level().getFluidState(blockPosition()).getHeight(level(), blockPosition());
    if (!level().getFluidState(blockPosition().above()).isEmpty()) surface = Math.floor(getY()) + 2;
    return Math.max(0, surface - getY());
  }

  private void tickHydration(ServerLevel l, EcosystemData.Anchor a) {
    double day = a.solar() == null ? 5600 : a.solar().dayLength();
    dehydrationDamageCredit +=
        hydration.advance(waterRequirement(), delta, day, hydrationHeat, hydrationLight, true);
    if (dehydrationDamageCredit >= 1) {
      dehydrationDamageCredit -= 1;
      hurt(damageSources().dryOut(), 1);
    }
    if (intent.equals("DRINK") && action().equals("DRINK")) {
      if (drinkingWater == null
          || !freshWater(l, a, drinkingWater)
          || position().distanceToSqr(Vec3.atCenterOf(drinkingWater)) > 3.25
          || !dryBox(position())) {
        finishDrinking("Freshwater contact lost; observe and choose again", false);
        return;
      }
      hydration.drink(delta);
      energy = Math.max(0, energy - (clock.crossed(100) > 0 ? 1 : 0));
      if (hydration.water >= .98)
        finishDrinking("Water reserve restored at a real freshwater shore", true);
    }
  }

  private void finishDrinking(String reason, boolean success) {
    var c = pipelineState.commitment;
    if (!c.action().isEmpty())
      pipelineState.outcome(
          new com.taremon.anchorlib.ai.ActionOutcome(
              c.action(),
              c.target(),
              success
                  ? com.taremon.anchorlib.ai.ActionOutcome.Kind.SUCCESS
                  : com.taremon.anchorlib.ai.ActionOutcome.Kind.FAIL_TARGET,
              Math.max(0, age - c.started()),
              0,
              0,
              0,
              reason),
          age,
          getUUID());
    pipelineState.accept(null, age);
    intent = "";
    goal = null;
    aerial.clear();
    stopGroundMotion();
    state("INSPECT", reason);
    nextDecision = 0;
  }

  private boolean freshWater(ServerLevel l, EcosystemData.Anchor a, BlockPos water) {
    if (a == null
        || !a.contains(water.getX() + .5, water.getY() + .5, water.getZ() + .5)
        || !l.hasChunkAt(water)
        || !l.hasChunkAt(water.above())
        || !l.getFluidState(water).is(net.minecraft.tags.FluidTags.WATER)
        || !l.getFluidState(water.above()).isEmpty()) return false;
    long key =
        a.grid(l.dimension().location().toString())
            .cellAt(water.getX() + .5, water.getY() + .5, water.getZ() + .5);
    var c = a.biology.cached(key);
    return c != null && c.known && c.aquatic && c.salinity <= .15;
  }

  private Vec3 drinkingPerch(ServerLevel l, BlockPos water) {
    for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
      var stand = water.relative(side);
      for (int rise = 0; rise <= 1; rise++) {
        var body = stand.above(rise);
        if (!l.hasChunkAt(body) || !l.hasChunkAt(body.below())) continue;
        var shape = l.getBlockState(body.below()).getCollisionShape(l, body.below());
        if (shape.isEmpty()) continue;
        var at =
            new Vec3(
                body.getX() + .5,
                body.getY() - 1 + shape.max(net.minecraft.core.Direction.Axis.Y),
                body.getZ() + .5);
        if (dryBox(at) && at.distanceToSqr(Vec3.atCenterOf(water)) <= 3.25) return at;
      }
    }
    return null;
  }

  private void senseDrinkingWater(ServerLevel l, EcosystemData.Anchor a) {
    if (drinkingWater != null && freshWater(l, a, drinkingWater) && age - waterSeenAt <= 1400) {
      drinkingPerch = drinkingPerch(l, drinkingWater);
      if (drinkingPerch != null) return;
    }
    drinkingWater = null;
    drinkingPerch = null;
    if (hydration.water > .8) return;
    // 64 loaded block probes per maintenance pass; local vision only, no chunk forcing.
    for (int i = 0; i < 64; i++) {
      int n = waterScanCursor++ % 2601, dx = n % 17 - 8, dz = n / 17 % 17 - 8, dy = n / 289 - 4;
      var water = blockPosition().offset(dx, dy, dz);
      if (!freshWater(l, a, water)
          || !com.taremon.shores.biology.AnimalPerception.seesPoint(
              this, Vec3.atCenterOf(water).add(0, .45, 0), 10)) continue;
      var perch = drinkingPerch(l, water);
      if (perch != null && a.contains(perch.x, perch.y, perch.z)) {
        drinkingWater = water;
        drinkingPerch = perch;
        waterSeenAt = age;
        break;
      }
    }
  }

  private void addDrinkingCandidates(ServerLevel l, EcosystemData.Anchor a) {
    double thirst = hydration.thirst();
    if (thirst < .08) return;
    boolean found =
        drinkingWater != null && drinkingPerch != null && freshWater(l, a, drinkingWater);
    double urgency = com.taremon.anchorlib.ai.UtilityEngine.smoothstep(.15, .95, thirst);
    if (found) {
      double distance = position().distanceTo(drinkingPerch);
      gullOpportunity(
          "DRINK",
          "block:" + drinkingWater.asLong(),
          Genome17.Primary.RESOURCE,
          1,
          urgency,
          .006 + distance * .006,
          threat,
          distance / 16,
          .02,
          true,
          "personally seen freshwater; dry bank contact",
          false,
          hydration.water == 0 && hydration.exposedEmptyTicks >= 1400,
          drinkingPerch,
          null);
    } else {
      var at = gullDestination(a, baby() ? "WALK" : "SEARCH_WATER", 0);
      gullOpportunity(
          "SEARCH_WATER",
          at == null ? "" : "block:" + BlockPos.containing(at).asLong(),
          Genome17.Primary.RESOURCE,
          .8,
          urgency,
          .025,
          threat,
          0,
          .02,
          at != null,
          "Explore until freshwater enters local field of view",
          false,
          false,
          at,
          null);
    }
  }

  private void executeDrinking(ServerLevel l, EcosystemData.Anchor a, GullOpportunity op) {
    if (drinkingWater == null || !freshWater(l, a, drinkingWater) || op.destination() == null) {
      finishDrinking("Observed drinking site no longer usable", false);
      return;
    }
    if (position().distanceToSqr(op.destination()) > .16) {
      if (!baby() && (!onGround() || position().distanceToSqr(op.destination()) > 9))
        fly(op.destination(), "LANDING");
      else walk(op.destination(), baby() ? "CHICK_FOLLOW" : "WALK");
      return;
    }
    if (!dryBox(position()) || position().distanceToSqr(Vec3.atCenterOf(drinkingWater)) > 3.25) {
      finishDrinking("Bank cannot be reached without immersing the body", false);
      return;
    }
    goal = null;
    aerial.clear();
    stopGroundMotion();
    getLookControl()
        .setLookAt(
            Vec3.atCenterOf(drinkingWater).x,
            drinkingWater.getY() + .8,
            Vec3.atCenterOf(drinkingWater).z);
    state("DRINK", "Beak dips at fresh water; drinking restores the independent water reserve");
  }

  private record GullOpportunity(
      NormalizedUtility.Candidate candidate, Vec3 destination, Entity entity) {}

  private List<Entity> localEntities = List.of();
  private long entitySenseAt;
  private final LinkedHashMap<String, GullOpportunity> gullOpportunities = new LinkedHashMap<>();
  private GullOpportunity pendingOpportunity;
  private com.taremon.anchorlib.ai.UtilityEngine.Commitment pendingOpportunityCommitment;

  private final ArrayDeque<Long> recentPerches = new ArrayDeque<>();
  private final Map<String, Long> actionCooldowns = new HashMap<>();
  private com.taremon.anchorlib.ai.DecisionBudget gullBudget =
      new com.taremon.anchorlib.ai.DecisionBudget();

  private void gullOpportunity(
      String action,
      String target,
      Genome17.Primary need,
      double benefit,
      double urgency,
      double cost,
      double risk,
      double distance,
      double handling,
      boolean allowed,
      String gate,
      boolean ambient,
      boolean interrupt,
      Vec3 at,
      Entity entity) {
    if (java.util.Set.of("COURT", "SEEK_MATE").contains(action))
      benefit *=
          com.taremon.anchorlib.biology.ai.NeedCurves.reproductiveDampening(
                  hunger / 1000., energy / 1000., threat, healthScore())
              * (.15 + .85 * habitat.score())
              * (.10
                  + .90
                      * Math.min(
                          1,
                          metabolism.reserve
                              / (life.sex() == AnimalLifeHistory.Sex.FEMALE ? .8 : .2)));
    var candidate =
        new NormalizedUtility.Candidate(
                action, target, need, benefit, urgency, cost, risk, distance, handling, 0, allowed,
                gate)
            .ambient(ambient)
            .interrupt(interrupt);
    var a = anchor();
    if (a != null && a.solar() != null) {
      var phase = a.solar().state().phase();
      candidate =
          candidate.circadian(
              phase.name(),
              "DIURNAL",
              com.taremon.shores.biology.CircadianProfiles.aerialMultiplier(phase, candidate));
    }
    if (at != null
        && need == Genome17.Primary.ENVIRONMENT
        && a != null
        && level() instanceof ServerLevel sl
        && a.grid(sl.dimension().location().toString()).containsWorld(at.x, at.y, at.z)
        && com.taremon.shores.biology.PsychologyAwareness.seesPoint(this, at)) {
      long key = a.grid(sl.dimension().location().toString()).cellAt(at.x, at.y, at.z);
      var t = a.environment(sl).cached(key).temperature();
      if (t.available()) {
        double quality =
            com.taremon.anchorlib.biology.suitability.SuitabilityEngine.band(
                t.value(), .5, .65 * genetics.profile().plasticity());
        candidate =
            new NormalizedUtility.Candidate(
                    action,
                    target,
                    need,
                    benefit * (.5 + .5 * quality),
                    urgency,
                    cost,
                    risk,
                    distance,
                    handling,
                    0,
                    allowed,
                    gate)
                .ambient(ambient)
                .interrupt(interrupt);
        if (a.solar() != null) {
          var phase = a.solar().state().phase();
          candidate =
              candidate.circadian(
                  phase.name(),
                  "DIURNAL",
                  com.taremon.shores.biology.CircadianProfiles.aerialMultiplier(phase, candidate));
        }
      }
    }
    gullOpportunities.put(action + "/" + target, new GullOpportunity(candidate, at, entity));
  }

  private Vec3 gullDestination(EcosystemData.Anchor a, String action, int variant) {
    boolean walk = action.equals("WALK");
    double min = walk ? 2 : action.equals("PATROL") ? 14 : action.equals("ESCAPE") ? 8 : 6,
        max = walk ? 7 : action.equals("PATROL") ? 32 : action.equals("ESCAPE") ? 20 : 14;
    long epoch = age / 200;
    var rng =
        new Random(
            getUUID().getLeastSignificantBits() ^ epoch ^ action.hashCode() ^ variant * 397L);
    double angle = rng.nextDouble() * Math.PI * 2;
    var attacker = getLastHurtByMob();
    if (action.equals("ESCAPE") && attacker != null) {
      Vec3 away = position().subtract(attacker.position()).multiply(1, 0, 1);
      angle = Math.atan2(away.z, away.x) + (rng.nextDouble() - .5) * .8;
    }
    double distance = min + rng.nextDouble() * (max - min);
    Vec3 at =
        position()
            .add(
                Math.cos(angle) * distance,
                walk
                    ? 0
                    : ((Double.isFinite(supportHeight) ? supportHeight : getY() - 3) + 3 - getY()),
                Math.sin(angle) * distance);
    if (!a.contains(at.x, at.y, at.z) || !dryBox(at)) return null;
    if (walk && !level().getBlockState(BlockPos.containing(at).below()).isSolid()) return null;
    return at;
  }

  private List<NormalizedUtility.Candidate> senseGull(ServerLevel level, EcosystemData.Anchor a) {
    var sensedSupport = findDrySupport(level, a, 0);
    supportHeight = sensedSupport == null ? loadedSurfaceHeight(level) : sensedSupport.getY() + 1;
    var previous =
        gullOpportunities.get(
            pipelineState.commitment.action() + "/" + pipelineState.commitment.target().encoded());
    gullOpportunities.clear();
    var n = com.taremon.anchorlib.biology.ai.NeedCurves.class;
    double h = hunger / 1000., e = energy / 1000., p = happiness / 1000.;
    var g = genetics.profile();
    var nest = nest();
    boolean eggs = nest != null && nest.brood != null && nest.brood.hatched < nest.brood.eggs,
        young = nest != null && nest.brood != null && nest.dependent() && !eggs;
    boolean dry =
        dryBox(position())
            && (onGround()
                || sensedSupport != null
                    && getY() - supportHeight >= -.05
                    && getY() - supportHeight < .25);
    if (age >= entitySenseAt) {
      if (age >= entitySenseAt) {
        long queryStart = System.nanoTime();
        var found =
            level.getEntitiesOfClass(
                Entity.class,
                getBoundingBox().inflate(12),
                v ->
                    v != this
                        && (v instanceof com.taremon.anchorlib.biology.organism.BiologicalOrganism
                            || v instanceof CarcassEntity));
        localEntities =
            com.taremon.anchorlib.biology.ai.LocalAttention.select(
                found,
                getUUID(),
                age,
                this::sensoryPriority,
                this::distanceToSqr,
                v -> com.taremon.shores.biology.AnimalPerception.sees(this, v, 12));
        entitySenseAt = age + 40;
        com.taremon.anchorlib.biology.ai.IntentRegistry.TELEMETRY.sensor(
            System.nanoTime() - queryStart, localEntities.size());
      }
      var alarm = com.taremon.shores.biology.PsychologyAwareness.observe(this, this, localEntities);
      threat = Math.max(threat, alarm.fear());
    }
    gullOpportunity(
        "REST",
        "",
        Genome17.Primary.ENERGY,
        1,
        com.taremon.anchorlib.biology.ai.NeedCurves.rest(e),
        0,
        threat,
        0,
        0,
        true,
        "",
        false,
        false,
        null,
        null);
    gullOpportunity(
        "RECOVER",
        "",
        Genome17.Primary.CONDITION,
        1,
        com.taremon.anchorlib.biology.ai.NeedCurves.health(healthScore()),
        0,
        threat,
        0,
        0,
        h < .5 && e > .6 && metabolism.reserve > .01,
        "health recovery requires paid reserve",
        false,
        false,
        null,
        null);
    addDrinkingCandidates(level, a);
    if (!baby()) {
      var afloat = floatSite();
      gullOpportunity(
          "FLOAT_REST",
          afloat == null ? "" : "block:" + BlockPos.containing(afloat).asLong(),
          Genome17.Primary.ENERGY,
          1,
          Math.min(1, .18 + .65 * (1 - e) + .2 * (1 - p)),
          .005,
          threat,
          0,
          0,
          afloat != null && threat < .2 && !eggs && !young,
          "visible safe water surface; relaxed drift and curiosity",
          false,
          false,
          afloat,
          null);
    }
    if (baby()) {
      FlightBody parent =
          mother != null && level.getEntity(mother) instanceof FlightBody m && m.isAlive()
              ? m
              : father != null && level.getEntity(father) instanceof FlightBody m && m.isAlive()
                  ? m
                  : null;
      if (parent != null) {
        double d = Math.sqrt(distanceToSqr(parent));
        gullOpportunity(
            "FOLLOW_PARENT",
            parent.getUUID().toString(),
            Genome17.Primary.SAFETY,
            1,
            com.taremon.anchorlib.ai.UtilityEngine.smoothstep(3, 7, d),
            .02 + d * .006,
            threat,
            d / 7,
            0,
            e > .12 && d <= 8 && com.taremon.shores.biology.AnimalPerception.sees(this, parent, 8),
            "visible parent in ground safe radius",
            false,
            false,
            parent.position(),
            parent);
        gullOpportunity(
            "BEG",
            parent.getUUID().toString(),
            Genome17.Primary.RESOURCE,
            1,
            com.taremon.anchorlib.ai.UtilityEngine.smoothstep(.25, .85, h),
            0,
            threat,
            0,
            0,
            true,
            "physical parental food needed",
            false,
            false,
            null,
            parent);
        var at = gullDestination(a, "WALK", 0);
        gullOpportunity(
            "CHICK_PLAY",
            at == null ? "" : "block:" + BlockPos.containing(at).asLong(),
            Genome17.Primary.CONDITION,
            .65,
            .45,
            .04,
            threat,
            0,
            .05,
            at != null && e > .45 && h < .65 && threat < .25 && d < 7,
            "safe energized chick near parent",
            true,
            false,
            at,
            parent);
      }
      var at = gullDestination(a, "ESCAPE", 0);
      gullOpportunity(
          "AVOID_THREAT",
          at == null ? "" : "block:" + BlockPos.containing(at).asLong(),
          Genome17.Primary.SAFETY,
          1,
          com.taremon.anchorlib.biology.ai.NeedCurves.safety(threat, g.riskTolerance()),
          .03,
          0,
          0,
          0,
          threat > .08,
          "ground-bound chick alarm",
          false,
          threat > .5,
          null,
          null);
      Vec3 habitatStep = null;
      for (int i = 0; i < 3 && habitatStep == null; i++) {
        var point = gullDestination(a, "WALK", i);
        if (point != null && (parent == null || point.distanceToSqr(parent.position()) <= 49))
          habitatStep = point;
      }
      gullOpportunity(
          "EXPLORE",
          habitatStep == null ? "" : "block:" + BlockPos.containing(habitatStep).asLong(),
          Genome17.Primary.ENVIRONMENT,
          .85,
          1,
          .02,
          threat,
          0,
          .05,
          com.taremon.shores.biology.HabitatSeeking.affordable(e),
          "Ground-bound chick surveys local habitat within its parental range",
          false,
          false,
          habitatStep,
          null);
      return gullOpportunities.values().stream().map(GullOpportunity::candidate).toList();
    }
    if (dry) {
      gullOpportunity(
          "PREEN",
          "block:" + blockPosition().asLong(),
          Genome17.Primary.CONDITION,
          .8,
          .5 + .3 * (1 - p),
          .02,
          .03,
          0,
          0,
          (age >= actionCooldowns.getOrDefault("PREEN", 0L)
              || intent.equals("PREEN") && action().equals("PREEN") && age - actionStarted < 100),
          "dry feather maintenance",
          true,
          false,
          null,
          null);
    }
    if (nest != null) {
      double d = Math.sqrt(distanceToSqr(nest));
      String id = nest.getUUID().toString();
      gullOpportunity(
          "INCUBATE",
          id,
          Genome17.Primary.REPRODUCTION,
          1,
          .99,
          .03 + d * .008,
          threat,
          d / 24,
          .05,
          eggs && e > .15 && h < .65,
          "real persistent eggs",
          false,
          false,
          nest.position(),
          nest);
      gullOpportunity(
          "GUARD_NEST",
          id,
          Genome17.Primary.SAFETY,
          .9,
          .75,
          .03 + d * .008,
          threat,
          d / 24,
          .05,
          young && carriedFood <= 0 && h < .55,
          "dependent chicks",
          false,
          false,
          nest.position(),
          nest);
      gullOpportunity(
          "FEED_CHICK",
          id,
          Genome17.Primary.RESOURCE,
          1,
          1,
          .03 + d * .008,
          threat,
          d / 24,
          .05,
          young && carriedFood > 0 && e > .15,
          "finite carried food",
          false,
          false,
          nest.position(),
          nest);
      if (nest.brood != null)
        for (var childId : nest.brood.children)
          if (level.getEntity(childId) instanceof FlightBody child
              && child.getLastHurtByMob() != null
              && child.tickCount - child.getLastHurtByMobTimestamp() < 200) {
            var attacker = child.getLastHurtByMob();
            gullOpportunity(
                "DEFEND",
                attacker.getUUID().toString(),
                Genome17.Primary.SAFETY,
                1,
                1,
                .2,
                .1,
                Math.sqrt(distanceToSqr(attacker)) / 12,
                .1,
                attacker.isAlive(),
                "direct brood attacker",
                false,
                true,
                attacker.position(),
                attacker);
            break;
          }
    }
    int seen = 0, preys = 0, mates = 0;
    var local = localEntities;
    for (var entity : local) {
      if (seen++ >= 16) break;
      if (!a.contains(entity.getX(), entity.getY(), entity.getZ())
          || !com.taremon.shores.biology.AnimalPerception.sees(this, entity, 24)) continue;
      double d = Math.sqrt(distanceToSqr(entity));
      if ((entity instanceof com.taremon.shores.biology.TissueSource || entity instanceof CarcassEntity)
          && manageablePrey(entity)
          && preys++ < 3) {
        double
            remaining =
                entity instanceof ArticulatedBody c && c.shell() != null
                    ? c.shell().mineralFragments() / (double) Math.max(1, c.shell().total())
                    : 0,
            mass =
                entity instanceof CarcassEntity c
                    ? (c.edible() ? c.mass() : 0)
                    : ((com.taremon.shores.biology.TissueSource) entity).bodyMass();
        double risk =
            entity instanceof ArticulatedBody c
                ? switch (c.morph()) {
                  case URCHIN -> .65;
                  case MUREX -> .22;
                  case HERMIT_CRAB -> .15;
                  case RAZOR_LIMPET -> .12;
                  default -> .05;
                }
                : 0;
        var val = ShorePreyValue.gull(mass, entity instanceof CarcassEntity, remaining, risk);
        boolean carried = entity.getVehicle() == this;
        gullOpportunity(
            "HUNT",
            entity.getUUID().toString(),
            Genome17.Primary.RESOURCE,
            val.benefit(),
            young
                ? Math.max(.8, metabolism.feedingNeed(h))
                : metabolism.feedingNeed(h),
            .04 + d * .008,
            val.risk(),
            d / 24,
            val.handling(),
            (carried || surfacePrey(entity)) && e > .2,
            "real edible mass, .75 block access and loaded visibility",
            false,
            h >= .95 && healthScore() <= .4,
            entity.position(),
            entity);
      }
      if (entity instanceof FlightBody other) {
        if (mates++ < 3) {
          boolean mate =
              ready()
                  && other.ready()
                  && other.life.sex() != life.sex()
                  && (!committedToOther(other))
                  && (life.sex() != AnimalLifeHistory.Sex.FEMALE
                      || getUUID().equals(other.partnerId));
          gullOpportunity(
              "COURT",
              other.getUUID().toString(),
              Genome17.Primary.REPRODUCTION,
              .95,
              com.taremon.anchorlib.biology.ai.NeedCurves.reproduction(h, e, p, habitat.score()),
              .15 + d * .006,
              threat,
              d / 12,
              .1,
              mate,
              "eligible concrete adult opposite-sex mate",
              false,
              false,
              other.position(),
              other);
        }
        gullOpportunity(
            "SOCIAL",
            other.getUUID().toString(),
            Genome17.Primary.CONDITION,
            .75,
            com.taremon.anchorlib.biology.ai.NeedCurves.wellbeing(p),
            .05,
            .05,
            d / 12,
            .05,
            !reproduction.fertilized
                && flightRoute.isEmpty()
                && (age >= actionCooldowns.getOrDefault("SOCIAL", 0L)
                    || intent.equals("SOCIAL")
                        && action().equals("SOCIAL")
                        && age - actionStarted < 80)
                && threat < .25,
            "visible conspecific",
            true,
            false,
            other.position(),
            other);
      }
    }
    var familyAt = familyDestination(a);
    long familyNow = a.clock.now();
    boolean reunion = familyColony.due(familyNow) || familyColony.meeting(familyNow);
    if (familyAt != null
        && reunion
        && !familyColony.relocationNeeded(familyNow)
        && !eggs
        && !young
        && !reproduction.fertilized) {
      double fd = position().distanceTo(familyAt);
      gullOpportunity(
          "FAMILY_RETURN",
          "block:" + BlockPos.containing(familyAt).asLong(),
          Genome17.Primary.CONDITION,
          .9 * (1 - h) * (.2 + .8 * e),
          .85,
          .015 + fd * .004,
          threat,
          fd / 24,
          .03,
          threat < .25 && e > .2,
          "Periodic reunion at locally communicated family site",
          true,
          false,
          familyAt,
          null);
    }
    if (reproduction.fertilized && reproduction.gestation >= 600) {
      var support = findDrySupport(level, a, 4);
      gullOpportunity(
          "NEST",
          support == null ? "" : "block:" + support.asLong(),
          Genome17.Primary.REPRODUCTION,
          1,
          1,
          .1,
          threat,
          support == null ? 0 : position().distanceTo(Vec3.atCenterOf(support)) / 24,
          .1,
          support != null,
          "paid mature brood and concrete loaded dry support",
          false,
          false,
          support == null ? null : Vec3.atCenterOf(support),
          null);
    }
    boolean knownFood =
        utility.evaluations().stream()
            .anyMatch(
                row ->
                    row.eligible()
                        && row.candidate().action().equals("HUNT")
                        && gullOpportunities.containsKey("HUNT/" + row.candidate().target())
                        && gullOpportunities
                            .get("HUNT/" + row.candidate().target())
                            .candidate()
                            .allowed());
    if (!flightRoute.isEmpty()) {
      var target = pipelineState.commitment.target().encoded();
      var at = flightRoute.peekLast();
      double d = position().distanceTo(at);
      gullOpportunity(
          routeIntent,
          target,
          routeIntent.equals("FORAGE_SCAN")
              ? Genome17.Primary.RESOURCE
              : Genome17.Primary.ENVIRONMENT,
          1,
          routeIntent.equals("FORAGE_SCAN")
              ? com.taremon.anchorlib.biology.ai.NeedCurves.forage(h)
              : routeIntent.equals("IMPROVE_HABITAT") ? 1 : .8,
          .04 + d * .007,
          .05,
          d / 24,
          .05,
          age < routeUntil
              && (e > .15 || routeIntent.equals("SEEK_MATE"))
              && (!knownFood || routeIntent.equals("SEEK_MATE"))
              && (!routeIntent.equals("SEEK_MATE") || ready())
              && (!routeIntent.equals("EXPLORE")
                  || com.taremon.shores.biology.HabitatSeeking.affordable(e)),
          "continue purposeful search only while no accessible prey is known",
          !routeIntent.equals("FORAGE_SCAN"),
          false,
          at,
          null);
    }
    if (partnerId != null
        && level.getEntity(partnerId) instanceof FlightBody accepted
        && getUUID().equals(accepted.partnerId)
        && ready()
        && accepted.ready()
        && distanceToSqr(accepted) <= 144)
      gullOpportunity(
          "COURT",
          accepted.getUUID().toString(),
          Genome17.Primary.REPRODUCTION,
          .95,
          com.taremon.anchorlib.biology.ai.NeedCurves.reproduction(h, e, p, habitat.score()),
          .15,
          threat,
          Math.sqrt(distanceToSqr(accepted)) / 12,
          .1,
          true,
          "retained mutual contact pair",
          false,
          false,
          accepted.position(),
          accepted);
    for (String action : List.of("ESCAPE", "FORAGE_SCAN", "SEEK_MATE")) {
      int limit = action.equals("ESCAPE") ? 1 : 2;
      for (int i = 0; i < limit; i++) {
        var at = gullDestination(a, action, i);
        double d = at == null ? 0 : position().distanceTo(at);
        boolean safety = action.equals("ESCAPE"),
            resource = action.equals("FORAGE_SCAN"),
            walk = action.equals("WALK");
        double u =
            safety
                ? Math.max(
                    com.taremon.anchorlib.biology.ai.NeedCurves.safety(threat, g.riskTolerance()),
                    Math.max(
                        com.taremon.anchorlib.ai.UtilityEngine.smoothstep(.10, .80, waterDepth()),
                        waterDepth() > .45 && immersedTicks >= 100 ? .8 : 0))
                : resource ? com.taremon.anchorlib.biology.ai.NeedCurves.forage(h) : .9;
        boolean mateSearch = action.equals("SEEK_MATE");
        boolean allowed =
            at != null
                && (mateSearch
                    ? ready()
                        && gullOpportunities.values().stream()
                            .noneMatch(
                                v ->
                                    v.candidate().action().equals("COURT")
                                        && v.candidate().allowed())
                    : safety
                        ? threat > .08 || waterDepth() > .10
                        : !reproduction.fertilized
                            && e > .3
                            && flightRoute.isEmpty()
                            && (!resource || !knownFood)
                            && (resource
                                || h < .25
                                    && e > .8
                                    && threat < .1
                                    && healthScore() > .9
                                    && (nest == null || !nest.dependent())
                                    && gullOpportunities.values().stream()
                                        .noneMatch(
                                            v ->
                                                java.util.Set.of("COURT", "NEST", "SOCIAL")
                                                        .contains(v.candidate().action())
                                                    && v.candidate().allowed()))
                            && age >= actionCooldowns.getOrDefault(action, 0L));
        double cost =
            walk
                ? .02 + .006 * d
                : action.equals("PATROL")
                    ? .05 + .007 * d + .018 * Math.max(0, at == null ? 0 : at.y - getY())
                    : .04 + .008 * d + .020 * Math.max(0, at == null ? 0 : at.y - getY());
        gullOpportunity(
            action,
            at == null ? "" : "block:" + BlockPos.containing(at).asLong(),
            mateSearch
                ? Genome17.Primary.REPRODUCTION
                : safety
                    ? Genome17.Primary.SAFETY
                    : resource ? Genome17.Primary.RESOURCE : Genome17.Primary.ENVIRONMENT,
            resource ? .55 : mateSearch ? .7 : 1,
            u,
            cost,
            .05,
            d / (walk ? 7 : 24),
            0,
            allowed,
            "bounded concrete route within exact action range",
            !safety && !resource,
            safety && (threat > .5 || waterDepth() > .8),
            at,
            null);
      }
    }
    for (var memory : habitatMemory.better(habitat.score(), age)) {
      var at = memory.position();
      if (!a.contains(at.x, at.y, at.z)
          || !level.hasChunkAt(BlockPos.containing(at))
          || !dryBox(at)
          || distanceToSqr(at) < .81) continue;
      double d = position().distanceTo(at);
      gullOpportunity(
          "IMPROVE_HABITAT",
          "block:" + BlockPos.containing(at).asLong(),
          Genome17.Primary.ENVIRONMENT,
          1,
          1,
          .04 + d * .008,
          threat,
          d / 24,
          .05,
          com.taremon.shores.biology.HabitatSeeking.affordable(e),
          "Return to personally occupied habitat >= current + 0.01",
          false,
          false,
          at,
          null);
    }
    for (var hint : com.taremon.shores.biology.PsychologyAwareness.hints(this)) {
      var at = new Vec3(hint.x(), hint.y(), hint.z());
      if (!a.contains(at.x, at.y, at.z)
          || !level.hasChunkAt(BlockPos.containing(at))
          || !dryBox(at)
          || distanceToSqr(at) < .81) continue;
      double d = position().distanceTo(at);
      gullOpportunity(
          "IMPROVE_HABITAT",
          "block:" + BlockPos.containing(at).asLong(),
          Genome17.Primary.ENVIRONMENT,
          hint.confidence(),
          1,
          .04 + d * .008,
          threat,
          d / 24,
          .05,
          e > .08,
          "Learned location; verify habitat on arrival",
          false,
          false,
          at,
          null);
    }
    if (flightRoute.isEmpty())
      for (int i = 0; i < 3; i++) {
        var at = gullDestination(a, "IMPROVE_HABITAT", i);
        if (at == null) continue;
        long ck = a.grid(level.dimension().location().toString()).cellAt(at.x, at.y, at.z);
        var memory = habitatMemory.recall(ck, age);
        double d = position().distanceTo(at);
        gullOpportunity(
            memory == null ? "EXPLORE" : "IMPROVE_HABITAT",
            "block:" + BlockPos.containing(at).asLong(),
            Genome17.Primary.ENVIRONMENT,
            memory == null ? .85 : 1,
            1,
            .04 + d * .008,
            threat,
            d / 24,
            .05,
            com.taremon.shores.biology.HabitatSeeking.affordable(e)
                && (memory == null
                    || com.taremon.shores.biology.HabitatSeeking.better(
                        habitat.score(), memory.score())),
            "Survey unknown habitat for suitability >= "
                + com.taremon.shores.biology.HabitatSeeking.target(habitat.score()),
            false,
            false,
            at,
            null);
      }
    if (gullOpportunities.values().stream()
        .noneMatch(
            v ->
                Set.of("IMPROVE_HABITAT", "EXPLORE").contains(v.candidate().action())
                    && NormalizedUtility.evaluate(
                            v.candidate(),
                            g,
                            pipelineState.commitment.action().equals(v.candidate().action()))
                        .eligible())) {
      Vec3 groundProbe = null;
      for (int i = 3; i < 11 && groundProbe == null; i++)
        groundProbe = gullDestination(a, "WALK", i);
      gullOpportunity(
          "EXPLORE",
          groundProbe == null ? "" : "block:" + BlockPos.containing(groundProbe).asLong(),
          Genome17.Primary.ENVIRONMENT,
          .85,
          1,
          .02,
          threat,
          0,
          .05,
          com.taremon.shores.biology.HabitatSeeking.affordable(e),
          "Inspect local habitat and try a short supported ground route when air proposals are"
              + " blocked",
          false,
          false,
          groundProbe,
          null);
    }

    if (previous != null
        && previous.destination() != null
        && Set.of("WALK", "CHANGE_PERCH", "ESCAPE", "EXPLORE", "SEARCH_WATER")
            .contains(previous.candidate().action())
        && (!previous.candidate().action().equals("EXPLORE") || !navigation.isDone())) {
      var at = previous.destination();
      double distance = position().distanceTo(at);
      if (distance < .6) {
        var c = pipelineState.commitment;
        pipelineState.outcome(
            new com.taremon.anchorlib.ai.ActionOutcome(
                c.action(),
                c.target(),
                com.taremon.anchorlib.ai.ActionOutcome.Kind.SUCCESS,
                age - c.started(),
                0,
                0,
                0,
                "arrived at selected destination"),
            age,
            getUUID());
        completeAmbient(c.action());
        if (c.action().equals("CHANGE_PERCH")) {
          recentPerches.addLast(BlockPos.containing(at).below().asLong());
          while (recentPerches.size() > 3) recentPerches.removeFirst();
        }
        pipelineState.commitment =
            new com.taremon.anchorlib.ai.UtilityEngine.Commitment(
                "", new com.taremon.anchorlib.ai.TargetKey.NoTarget(), age, c.id());
      } else if (e > .15 && a.contains(at.x, at.y, at.z) && dryBox(at)) {
        var c = previous.candidate();
        gullOpportunities.put(
            c.action() + "/" + c.target(),
            new GullOpportunity(
                c.target(c.target(), distance / 24, .02 + distance * .008), at, null));
      }
    }
    return gullOpportunities.values().stream().map(GullOpportunity::candidate).toList();
  }

  private void decide(ServerLevel level, EcosystemData.Anchor a) {
    if (baby() && action().equals("CHICK_RECEIVE") && age - actionStarted < 40) return;
    long thinkStart = System.nanoTime();
    var proposals = senseGull(level, a);
    gullBudget = new com.taremon.anchorlib.ai.DecisionBudget();
    utility = intentRegistry.decide(this, proposals);
    var selected =
        intentRegistry.execute(
            this,
            utility,
            c -> {
              var op = gullOpportunities.get(c.action() + "/" + c.target());
              if (op == null) return "STALE";
              if (op.entity() != null && op.entity().isRemoved()) return "INVALID_TARGET";
              if (op.destination() != null
                  && !level.hasChunkAt(BlockPos.containing(op.destination()))) return "BLOCKED";
              if (c.action().equals("HUNT")
                  && op.entity() != null
                  && op.entity().getVehicle() != this
                  && !surfacePrey(op.entity())) return "INVALID_TARGET";
              return "READY";
            },
            c -> {
              var op = gullOpportunities.get(c.action() + "/" + c.target());
              if (op.entity() != null && !c.action().equals(intent)) {
                getLookControl().setLookAt(op.entity(), 20, 20);
                presentation(com.taremon.shores.ecology.AnimationCue.SENSORY);
              }
              intent = c.action();
              if (!flightRoute.isEmpty() && !intent.equals(routeIntent)) {
                flightRoute.clear();
                goal = null;
                aerial.clear();
              }
              if (intent.equals("HUNT") && op.entity() != null) preyId = op.entity().getUUID();
              if (intent.equals("COURT") && op.entity() instanceof FlightBody partner) {
                if (!partner.getUUID().equals(partnerId)) courtshipStarted = 0;
                boolean choice = !partner.getUUID().equals(partnerId);
                partnerId = partner.getUUID();
                if (choice && life.sex() == AnimalLifeHistory.Sex.FEMALE)
                  presentation(com.taremon.shores.ecology.AnimationCue.ACCEPT);
              }
              if (intent.equals("NEST") && op.destination() != null)
                nestSite = BlockPos.containing(op.destination());
              pendingOpportunity = op;
              pendingOpportunityCommitment = pipelineState.commitment;
              return true;
            });
    if (selected == null) {
      intent = energy <= 200 ? "REST" : "";
      flightRoute.clear();
      goal = null;
      aerial.clear();
      if (energy <= 200) {
        stopGroundMotion();
        state(
            baby() ? "CHICK_REST" : "REST",
            "No affordable selected action while exhausted; recover and retry");
      } else {
        intent = "IMPROVE_HABITAT";
        perchOrCruise(level, a, "INSPECT");
        actionReason = "Inspect local habitat after failed physical proposals; retry goal search";
      }
    } else if (selected != utility.chosen())
      utility = new NormalizedUtility.Decision(selected, utility.evaluations());
    com.taremon.anchorlib.biology.ai.IntentRegistry.TELEMETRY.fullDecision(
        System.nanoTime() - thinkStart);
  }

  private void executeChick(ServerLevel level, GullOpportunity op) {
    goal = null;
    setNoGravity(false);
    switch (intent) {
      case "DRINK" -> executeDrinking(level, anchor(), op);
      case "SEARCH_WATER" -> {
        if (op.destination() != null) walk(op.destination(), "CHICK_FOLLOW");
      }
      case "FOLLOW_PARENT", "CHICK_PLAY" -> {
        if (op.destination() != null)
          walk(op.destination(), intent.equals("FOLLOW_PARENT") ? "CHICK_FOLLOW" : "CHICK_PLAY");
      }
      case "BEG" -> {
        navigation.stop();
        state("CHICK_BEG", "Selected hunger need; parental food is finite");
      }
      case "AVOID_THREAT" -> {
        navigation.stop();
        state("CHICK_ALARM", "Selected ground-bound threat response");
      }
      case "IMPROVE_HABITAT", "EXPLORE" -> {
        if (op.destination() != null) walk(op.destination(), "CHICK_FOLLOW");
        else {
          stopGroundMotion();
          state("INSPECT", "Ground-bound chick surveys local habitat without flying");
        }
      }
      default -> {
        navigation.stop();
        state("CHICK_REST", "Selected shared energy/condition recovery");
      }
    }
  }

  private void executeGull(ServerLevel level, EcosystemData.Anchor a, GullOpportunity op) {
    var nest = nest();
    var attacker = intent.equals("DEFEND") ? op.entity() : null;
    var perch = op.destination() == null ? null : BlockPos.containing(op.destination());
    switch (intent) {
      case "DEFEND" -> {
        if (attacker != null) {
          if (distanceToSqr(attacker) > 2) walk(attacker.position(), "DEFEND_NEST");
          else {
            goal = null;
            aerial.clear();
            stopGroundMotion();
            state("DEFEND_NEST", "Intercept a real attacker of the brood");
            attacker.hurt(damageSources().mobAttack(this), .5f);
            energy = Math.max(0, energy - 8);
          }
        }
      }
      case "FEED_CHICK" -> {
        if (nest == null) return;
        if (distanceToSqr(nest) > 1) {
          fly(nest.position().add(0, .2, 0), "RETURN_NEST");
          return;
        }
        goal = null;
        stopGroundMotion();
        state("FEED_CHICK", "Physical parental food transfer");
        for (var id : nest.brood.children)
          if (level.getEntity(id) instanceof FlightBody chick
              && chick.baby()
              && chick.distanceToSqr(this) < 2.25
              && chick.hunger > 200) {
            deliverToChick(chick);
            break;
          }
      }
      case "DRINK" -> executeDrinking(level, a, op);
      case "SEARCH_WATER" -> {
        if (op.destination() != null && flightRoute.isEmpty())
          startSelectedSurvey(a, intent, op.destination());
      }
      case "INCUBATE" -> {
        if (nest == null) return;
        if (distanceToSqr(nest) > 1) fly(nest.position().add(0, .1, 0), "RETURN_NEST");
        else {
          goal = null;
          aerial.clear();
          stopGroundMotion();
          state("INCUBATE", "Either parent incubates persistent eggs");
          wellbeingContact(1);
        }
      }
      case "GUARD_NEST" -> {
        if (nest != null && distanceToSqr(nest) > 4)
          fly(nest.position().add(0, .1, 0), "RETURN_NEST");
        else {
          goal = null;
          aerial.clear();
          stopGroundMotion();
          state("GUARD_NEST", "Guard dependent offspring");
        }
      }
      case "NEST" -> {
        if (!layPending(level, a)) perchOrCruise(level, a, "REST");
      }
      case "HUNT" -> {
        var decision = utility;
        hunt(level, a, nest != null && nest.needsFeeding(level));
        utility = decision;
      }
      case "COURT" -> court(level, a);
      case "FLOAT_REST" -> {
        var at = op.destination();
        if (at == null) {
          perchOrCruise(level, a, "REST");
          break;
        }
        if (position().subtract(at).horizontalDistanceSqr() < .64 && Math.abs(getY() - at.y) < 1) {
          goal = null;
          aerial.clear();
          stopGroundMotion();
          state(
              "FLOAT_REST",
              "Buoyant rest with folded feet; curious water inspection and passive current drift");
        } else fly(at.add(0, .5, 0), "LANDING");
      }
      case "REST" -> perchOrCruise(level, a, "REST");
      case "RECOVER" -> {
        perchOrCruise(level, a, "RECOVER");
        if (goal == null && getHealth() < getMaxHealth() && metabolism.reserve > .01) {
          double paid = Math.min(metabolism.reserve, .002 * genetics.profile().recovery());
          metabolism.reserve -= paid;
          heal((float) (paid * 10));
        }
      }
      case "ESCAPE" -> {
        if (goal != null && flying()) return;
        if (op.destination() != null) fly(op.destination(), "TAKEOFF");
      }

      case "IMPROVE_HABITAT" -> {
        if (op.destination() != null) {
          if (flightRoute.isEmpty()) startSelectedSurvey(a, intent, op.destination());
        } else {
          goal = null;
          aerial.clear();
          stopGroundMotion();
          state("INSPECT", op.candidate().gate());
        }
      }
      case "CHANGE_PERCH" -> {
        if (goal != null && position().distanceToSqr(goal) > .25) return;
        if (op.destination() != null) fly(op.destination(), "TAKEOFF");
      }
      case "WALK" -> {
        if (op.destination() != null) walk(op.destination(), "WALK");
      }

      case "FAMILY_RETURN" -> {
        if (op.destination() == null) return;
        if (position().distanceToSqr(op.destination()) > 1) {
          fly(op.destination(), "RETURN_NEST");
          return;
        }
        goal = null;
        aerial.clear();
        stopGroundMotion();
        familyColony.arrived(a.clock.now());
        state("SOCIAL", "Reunited at family meeting site; relatives retain individual Utility AI");
        if (familyColony.nearby(a.clock.now()) > 0) wellbeingContact(3);
      }
      case "SOCIAL" -> {
        if (op.entity() == null || !op.entity().isAlive()) return;
        if (distanceToSqr(op.entity()) > 4) {
          walk(op.entity().position(), "WALK");
          return;
        }
        goal = null;
        aerial.clear();
        stopGroundMotion();
        completeAmbient(intent);
        state("SOCIAL", "Nearby perceived conspecific social display");
        wellbeingContact(
            op.entity() instanceof FlightBody relative && relatedFamily(relative) ? 3 : 2);
        if (op.entity() instanceof com.taremon.anchorlib.biology.organism.BiologicalOrganism peer)
          com.taremon.shores.biology.PsychologyAwareness.social(this, peer);
      }
      case "PREEN" -> {
        completeAmbient(intent);
        goal = null;
        stopGroundMotion();
        state("PREEN", "Genome Utility selected feather maintenance");
        happiness = EcologyMath.clamp(happiness + 2);
      }
      case "EXPLORE" -> {
        if (op.destination() != null) {
          if (onGround()
              && Math.abs(op.destination().y - getY()) < .25
              && position().distanceToSqr(op.destination()) <= 49) walk(op.destination(), "WALK");
          else if (flightRoute.isEmpty()) startSelectedSurvey(a, intent, op.destination());
        } else {
          goal = null;
          aerial.clear();
          stopGroundMotion();
          state("INSPECT", op.candidate().gate());
        }
      }
      case "SEEK_MATE", "FORAGE_SCAN" -> {
        if (flightRoute.isEmpty()) startSelectedSurvey(a, intent, op.destination());
      }
      default -> throw new IllegalStateException("Unregistered gull intent " + intent);
    }
  }

  private void startSelectedSurvey(EcosystemData.Anchor a, String action, Vec3 destination) {
    if (destination == null) return;
    flightRoute.clear();
    routeIntent = action;
    routePattern = "SEARCH_DESTINATION";
    routeVisited = 0;
    routeUntil = age + 600;
    flightRoute.add(destination);
    goal = destination;
    aerial.target(goal);
    navigation.stop();
    state(
        "TAKEOFF",
        action.equals("SEEK_MATE")
            ? "Explore locally for a visually perceived mate"
            : (action.equals("EXPLORE") || action.equals("IMPROVE_HABITAT"))
                ? "Search for better habitat using local observation; flight is locomotion"
                : "Search locally for food; flight is locomotion");
  }

  private void perchOrCruise(ServerLevel level, EcosystemData.Anchor a, String resting) {
    navigation.stop();
    if (dryBox(position())
        && (onGround()
            || Double.isFinite(supportHeight)
                && getY() - supportHeight >= -.05
                && getY() - supportHeight < .25)) {
      goal = null;
      aerial.clear();
      setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
      moveControl.setWantedPosition(getX(), getY(), getZ(), 0);
      setSpeed(0);
      xxa = yya = zza = 0;
      state(resting, "Dry supported perch; no eligible action");
      return;
    }
    BlockPos support = findDrySupport(level, a, 6);
    if (support == null) support = findDrySupport(level, a, 0);
    if (support != null) {
      Vec3 at = new Vec3(support.getX() + .5, support.getY() + 1, support.getZ() + .5);
      if (position().distanceToSqr(at) < .09) {
        goal = null;
        state(resting, "Reached dry perch; normal gravity settles the bird");
      } else fly(at, "LANDING");
      return;
    }
    if (Double.isFinite(supportHeight) && getY() > supportHeight + 5) {
      fly(new Vec3(getX(), supportHeight + 3, getZ()), "LANDING");
      return;
    }
    if (goal != null && position().distanceToSqr(goal) > .25) return;
    for (int i = 0; i < 8; i++) {
      Vec3 next = position().add(getRandom().nextInt(9) - 4, 0, getRandom().nextInt(9) - 4);
      if (a.contains(next.x, next.y, next.z)
          && dryBox(next)
          && next.distanceToSqr(position()) > 1) {
        fly(next, "FLIGHT");
        return;
      }
    }
    Vec3 air = airTarget(position());
    if (air != null) {
      goal = air;
      state("FLIGHT", "No loaded dry perch; remain in air instead of falling into water");
    }
  }

  private void completeAmbient(String action) {
    int
        min =
            switch (action) {
              case "WALK" -> 80;
              case "EXPLORE", "FORAGE_SCAN" -> 60;
              case "SHORT_FLIGHT", "SOCIAL" -> 120;
              case "CHANGE_PERCH" -> 160;
              default -> 240;
            },
        max =
            switch (action) {
              case "WALK" -> 180;
              case "EXPLORE", "FORAGE_SCAN" -> 140;
              case "SHORT_FLIGHT" -> 280;
              case "SOCIAL" -> 320;
              case "CHANGE_PERCH" -> 360;
              default -> 600;
            };
    long until =
        age
            + min
            + new Random(getUUID().getMostSignificantBits() ^ age ^ action.hashCode())
                .nextInt(max - min + 1);
    actionCooldowns.put(action, until);
  }

  public void debugStartSurvey(EcosystemData.Anchor a) {
    startSurvey(a, "FORAGE_SCAN");
  }

  private void startSurvey(EcosystemData.Anchor a, String action) {
    flightRoute.clear();
    routeIntent = action;
    intent = action;
    routeVisited = 0;
    var pattern =
        GullFlightRoute.Pattern.values()[random.nextInt(GullFlightRoute.Pattern.values().length)];
    routePattern = pattern.name();
    boolean shortFlight = action.equals("SHORT_FLIGHT");
    double radius = shortFlight ? 6 + random.nextDouble() * 8 : 14 + random.nextDouble() * 8;
    Vec3 origin = position();
    if (Double.isFinite(supportHeight)) origin = new Vec3(origin.x, supportHeight + 1, origin.z);
    for (var point :
        GullFlightRoute.propose(origin, radius, random.nextLong(), pattern, shortFlight))
      if (a.contains(point.x, point.y, point.z)
          && dryBox(point)
          && !failedDestinations.blocked(BlockPos.containing(point).asLong(), age))
        flightRoute.add(point);
    if (flightRoute.isEmpty()) {
      ambientAfter = age + 80;
      state("INSPECT", "No loaded clear survey waypoints; bounded retry");
      return;
    }
    routeUntil = age + (shortFlight ? 500 : 1800);
    ambientAfter = age + 80;
    goal = flightRoute.peekFirst();
    aerial.target(goal);
    navigation.stop();
    state(
        "TAKEOFF",
        "Survey "
            + routePattern
            + " with "
            + flightRoute.size()
            + " loaded waypoints; scan for accessible coastal prey");
  }

  private boolean hunt(ServerLevel level, EcosystemData.Anchor a, boolean broodHungry) {
    var food = prey();
    if (food == null || food.isRemoved()) {
      return false;
    }
    if (!manageablePrey(food)) {
      if (food.getVehicle() == this) food.stopRiding();
      preyId = null;
      goal = null;
      aerial.clear();
      pipelineState.accept(null, age);
      intent = "";
      nextDecision = 0;
      state("INSPECT", "Prey grew beyond safe beak handling size; choose smaller food");
      return false;
    }
    if (food.getVehicle() != this) {
      if (!com.taremon.shores.biology.AnimalPerception.sees(this, food, 24)) {
        if (lastSeenPrey != null
            && age - preySeenAt <= 100
            && position().distanceToSqr(lastSeenPrey) > 1) fly(lastSeenPrey, "DESCEND");
        else {
          preyId = null;
          goal = null;
          aerial.clear();
          pipelineState.commitment = com.taremon.anchorlib.ai.UtilityEngine.Commitment.empty();
          intent = "";
          nextDecision = 0;
          state("INSPECT", "Lost visual prey; search locally without tracking hidden position");
        }
        return true;
      }
      lastSeenPrey = food.position();
      preySeenAt = age;
    }
    if (food != null && food.getVehicle() != this && !surfacePrey(food)) {
      preyId = null;
      goal = null;
      navigation.stop();
      state("INSPECT", "Submerged or blocked prey is not physically accessible from air");
      return false;
    }
    if (food instanceof CarcassEntity corpse) {
      if (distanceToSqr(corpse) > 2.25) {
        fly(corpse.position().add(0, .2, 0), "DESCEND");
        return true;
      }
      goal = null;
      state("EAT", "Peck actual finite carcass food");
      ingestPreyTissue(corpse.consume(.04));
      if (corpse.isRemoved()) preyId = null;
      return true;
    }
    if (food instanceof net.minecraft.world.entity.LivingEntity soft
        && !(food instanceof ArticulatedBody)) {
      if (distanceToSqr(soft) > 2.25) {
        fly(soft.position().add(0, .25, 0), "DESCEND");
        return true;
      }
      goal = null;
      aerial.clear();
      stopGroundMotion();
      state("EAT", "Accessible finite tissue; ordinary predator damage pays the meal");
      if (age - lastAttack >= 20) {
        lastAttack = age;
        soft.hurt(damageSources().mobAttack(this), .3f);
      }
      return true;
    }
    if (!(food instanceof ArticulatedBody prey) || !prey.isAlive()) {
      preyId = null;
      return false;
    }
    if (prey.getVehicle() == this) {
      if (dropSite != null && age >= dropSiteUntil) dropSite = null;
      if (dropSite == null) {
        dropSite = findDrySupport(level, a, 6);
        dropSiteUntil = age + 12000;
      }
      if (dropSite == null) {
        prey.stopRiding();
        preyId = null;
        goal = null;
        state("INSPECT", "No eligible loaded hard drop site; abandon carry");
        return true;
      }
      Vec3 above = Vec3.atCenterOf(dropSite).add(0, 8, 0);
      if (position().distanceToSqr(above) > .4) {
        fly(above, "CLIMB_DROP");
        return true;
      }
      if (!level.getBlockState(dropSite).isSolid()
          || !level.getFluidState(dropSite.above()).isEmpty()) {
        dropSite = null;
        return true;
      }
      prey.stopRiding();
      prey.setNoGravity(false);
      prey.setDeltaMovement(0, 0, 0);
      prey.fallDistance = 0;
      goal = position();
      state("DROP", "Release into ordinary Minecraft gravity; no synthetic impact attack");
      return true;
    }
    if (action().equals("DROP")) {
      if (age - actionStarted < 20) return true;
      if (dropSite == null) {
        preyId = null;
        perchOrCruise(level, a, "INSPECT");
        return true;
      }
      fly(Vec3.atCenterOf(dropSite).add(0, 1, 0), "DESCEND");
      return true;
    }
    if (action().equals("DESCEND") && prey.fallDistance > 0) {
      return true;
    }
    if (distanceToSqr(prey) > 2.25) {
      Vec3 lead = prey.getDeltaMovement().multiply(1, 0, 1).scale(3);
      if (lead.length() > .6) lead = lead.normalize().scale(.6);
      fly(prey.position().add(lead).add(0, .25, 0), "DESCEND");
      return true;
    }
    goal = null;
    aerial.clear();
    stopGroundMotion();
    if (!action().equals("GRAB")) state("INSPECT", "Inspect physical prey/shell after reaching it");
    if (prey.shell() != null && prey.shell().mineralFragments() > prey.shell().total() * .5) {
      if (!action().equals("GRAB")) {
        state("GRAB", "Physical beak grasp before taking off");
        return true;
      }
      if (age - actionStarted < 6) {
        Vec3 contact = airTarget(prey.position().add(0, .25, 0));
        if (contact != null) {
          goal = contact;
          aerial.target(contact);
        }
        return true;
      }
      if (prey.startRiding(this, true)) {
        state("CARRY", "Prey held visibly at the beak");
        if (dropSite == null || age >= dropSiteUntil) {
          dropSite = findDrySupport(level, a, 6);
          dropSiteUntil = age + 12000;
        }
        if (dropSite != null) fly(Vec3.atCenterOf(dropSite).add(0, 8, 0), "CLIMB_DROP");
      }
      return true;
    }
    state("EAT", "Slow physical tissue feeding after breach or accessible body");
    if (age - lastAttack >= 20) {
      lastAttack = age;
      prey.hurt(damageSources().mobAttack(this), .3f);
    }
    return true;
  }

  public BlockPos debugFindDrySupport(ServerLevel level, EcosystemData.Anchor a, int radius) {
    return findDrySupport(level, a, radius);
  }

  private BlockPos findDrySupport(ServerLevel level, EcosystemData.Anchor a, int radius) {
    return findDrySupport(level, a, radius, false);
  }

  private BlockPos findDrySupport(
      ServerLevel level, EcosystemData.Anchor a, int radius, boolean alternative) {
    var origin = blockPosition();
    long world = level.getGameTime();
    int r = Math.max(0, Math.min(12, radius));
    if (world < supportCacheUntil
        && origin.equals(supportCacheOrigin)
        && r == supportCacheRadius
        && alternative == supportCacheAlternative
        && (supportCache == null
            || !failedDestinations.blocked(supportCache.above().asLong(), age)))
      return supportCache;
    supportCacheOrigin = origin;
    supportCacheRadius = r;
    supportCacheAlternative = alternative;
    supportCacheUntil = world + 40;
    supportCache = null;
    var columns = new ArrayList<int[]>();
    if (!alternative) columns.add(new int[] {0, 0});
    for (int ring = r; ring >= 1; ring--) {
      columns.add(new int[] {ring, 0});
      columns.add(new int[] {-ring, 0});
      columns.add(new int[] {0, ring});
      columns.add(new int[] {0, -ring});
      columns.add(new int[] {ring, ring});
      columns.add(new int[] {ring, -ring});
      columns.add(new int[] {-ring, ring});
      columns.add(new int[] {-ring, -ring});
    }
    double distance = Double.POSITIVE_INFINITY;
    int reads = 0;
    for (int depth = 0; depth <= 32 && reads < 256; depth++)
      for (var column : columns) {
        if (reads++ >= 256) break;
        var support = origin.offset(column[0], -depth, column[1]);
        Vec3 at = new Vec3(support.getX() + .5, support.getY() + 1, support.getZ() + .5);
        if (alternative && position().distanceToSqr(at) < 2.25
            || failedDestinations.blocked(support.above().asLong(), age)
            || !a.contains(at.x, at.y, at.z)
            || !level.hasChunkAt(support)
            || !level.hasChunkAt(support.above())) continue;
        var block = level.getBlockState(support);
        if (!block.isSolid()
            || !block.getFluidState().isEmpty()
            || !level.getBlockState(support.above()).isAir()
            || !level.getFluidState(support.above()).isEmpty()
            || !dryBox(at)) continue;
        if (radius > 0
            && !com.taremon.shores.biology.AnimalPerception.seesPoint(this, at.add(0, .1, 0), 24))
          continue;
        double d = position().distanceToSqr(at);
        if (d < distance) {
          supportCache = support;
          distance = d;
        }
      }
    return supportCache;
  }

  public boolean courtPartnerAvailable(FlightBody other) {
    return !committedToOther(other) && !other.committedToOther(this);
  }

  private boolean committedToOther(FlightBody offered) {
    return partnerId != null
        && !partnerId.equals(offered.getUUID())
        && level() instanceof ServerLevel sl
        && sl.getEntity(partnerId) instanceof FlightBody chosen
        && getUUID().equals(chosen.partnerId)
        && ready()
        && chosen.ready()
        && distanceToSqr(chosen) <= 144;
  }

  public boolean deliverToChick(FlightBody chick) {
    if (chick == null
        || !chick.isAlive()
        || !chick.baby()
        || chick.hunger <= 200
        || carriedFood <= 0) return false;
    return com.taremon.shores.biology.CoordinatedScene.begin(
        com.taremon.shores.biology.CoordinatedScene.Kind.GULL_FEED, this, chick, null);
  }

  public Vec3 sceneBeak() {
    return com.taremon.shores.biology.ColonialHost.toWorld(
        new Vec3(
            0,
            scene().active() ? 8 / 16. : baby() ? 5 / 16. : 14 / 16.,
            baby() ? -6 / 16. : -12 / 16.),
        position(),
        getYRot());
  }

  public boolean sceneDeliver(FlightBody chick) {
    if (chick == null) return false;
    if (sceneBeak().distanceToSqr(chick.sceneBeak()) > .12 * .12) return false;
    if (chick == null
        || !chick.isAlive()
        || !chick.baby()
        || distanceToSqr(chick) >= 2.25
        || chick.hunger <= 200
        || carriedFood <= 0) return false;
    var feedingAnchor = chick.anchor();
    if (feedingAnchor == null
        || !feedingAnchor.contains(chick.getX(), chick.getY(), chick.getZ())
        || !java.util.Objects.equals(ecosystemId, chick.ecosystemId)) return false;
    double paid = Math.min(carriedFood, .02);
    carriedFood -= paid;
    chick.ingestOwn(paid);
    com.taremon.shores.biology.PsychologyAwareness.social(this, chick);
    wellbeingContact(3);
    chick.state("CHICK_RECEIVE", "Received finite real food from parent");
    if (age >= nextDeliveryCue) {
      nextDeliveryCue = age + 60;
      presentation(com.taremon.shores.ecology.AnimationCue.DELIVERY);
      chick.presentation(com.taremon.shores.ecology.AnimationCue.DELIVERY);
    }
    return true;
  }

  private boolean court(ServerLevel level, EcosystemData.Anchor a) {
    if (!ready()) return false;
    FlightBody partner =
        partnerId != null && level.getEntity(partnerId) instanceof FlightBody g ? g : null;
    if (partner == null || !partner.ready() || !a.id.equals(partner.ecosystemId)) {
      endCourt(partner);
      return false;
    }
    if (!getUUID().equals(partner.partnerId)) {
      if (!action().equals("COURT") && partner.partnerId == null)
        partner.presentation(com.taremon.shores.ecology.AnimationCue.OBSERVE);
      if (distanceToSqr(partner) > 2.25) walk(partner.position(), "COURT");
      else {
        stopGroundMotion();
        state("COURT", "Display awaiting female choice; accepted pair owns its timer");
      }
      courtshipStarted = 0;
      return true;
    }
    if (!getBoundingBox().inflate(.1).intersects(partner.getBoundingBox())) {
      walk(partner.position(), "COURT");
      courtshipStarted = 0;
      return true;
    }
    stopGroundMotion();
    partner.stopGroundMotion();
    state("COURT", "Physical paired courtship");
    partner.state("COURT", "Physical paired courtship; ambient flights wait");
    if (partner.courtshipStarted == 0) partner.courtshipStarted = partner.age;
    if (courtshipStarted == 0) {
      courtshipStarted = age;
      return true;
    }
    if (age - courtshipStarted < 200) return true;
    FlightBody mother = life.sex() == AnimalLifeHistory.Sex.FEMALE ? this : partner,
        father = mother == this ? partner : this;
    if (mother.reproduction.fertilized) return true;
    if (mother.metabolism.reserve < .8 || father.metabolism.reserve < .2) {
      endCourt(partner);
      return false;
    }
    mother.metabolism.reserve -= .8;
    father.metabolism.reserve -= .2;
    mother.reproduction.reservedMass = 1;
    mother.reproduction.fertilize(father.genetics.genome(), father.getUUID(), false);
    com.taremon.shores.biology.PsychologyAwareness.reproduction(mother, "COURT");
    com.taremon.shores.biology.PsychologyAwareness.reproduction(father, "COURT");
    mother.wellbeingEvent(30);
    father.wellbeingEvent(30);
    father.cooldown = 0;
    father.courtshipStarted = mother.courtshipStarted = 0;
    father.partnerId = null;
    mother.partnerId = null;
    father.state("IDLE", "Contact courtship completed");
    mother.state("GESTATING", "Persistent paid biparental internal brood; female selects dry nest");
    EcosystemData.get(level).setDirty();
    return true;
  }

  private void endCourt(FlightBody partner) {
    for (var bird :
        partner != null && getUUID().equals(partner.partnerId)
            ? List.of(this, partner)
            : List.of(this))
      if (!bird.reproduction.fertilized) {
        bird.courtshipStarted = 0;
        bird.partnerId = null;
        if (bird.action().equals("COURT")) {
          bird.presentation(com.taremon.shores.ecology.AnimationCue.REJECT);
          bird.stopGroundMotion();
          bird.state("IDLE", "Unpaid contact courtship ended");
        }
      }
  }

  private boolean layPending(ServerLevel level, EcosystemData.Anchor a) {
    if (nestSite == null) nestSite = findDrySupport(level, a, 4);
    if (nestSite == null) return false;
    Vec3 at = Vec3.atCenterOf(nestSite).add(0, .6, 0);
    if (position().distanceToSqr(at) > 2.25) {
      fly(at, "LANDING");
      return true;
    }
    if (!level.getBlockState(nestSite).isSolid()
        || !level.getFluidState(nestSite.above()).isEmpty()
        || !level.getBlockState(nestSite.above()).isAir()) {
      nestSite = null;
      return false;
    }
    int count = getRandom().nextDouble() < .5 * genetics.profile().fertility() ? 2 : 1;
    var brood =
        new GullBrood(
            UUID.randomUUID(),
            getUUID(),
            reproduction.mate,
            genetics.genome(),
            reproduction.donor,
            count,
            reproduction.reservedMass);
    var nest = ShoreContent.GULL_NEST.get().create(level);
    if (nest == null) return false;
    nest.initialize(a, brood);
    nest.setPos(nestSite.getX() + .5, nestSite.getY() + 1, nestSite.getZ() + .5);
    if (!level.addFreshEntity(nest)) {
      a.participants.remove(nest.getUUID());
      return false;
    }
    nestId = nest.getUUID();
    if (level.getEntity(brood.father) instanceof FlightBody father) {
      father.nestId = nestId;
      father.cooldown = 0;
      father.state("GUARD_NEST", "Paternal commitment persists independently of mate survival");
    }
    reproduction.completed(age, brood.id);
    wellbeingEvent(10);
    cooldown = 0;
    state("INCUBATE", "Female laid exactly " + count + " paid persistent eggs");
    EcosystemData.get(level).setDirty();
    return true;
  }

  public boolean consuming(Entity prey) {
    return prey.getUUID().equals(preyId) && action().equals("EAT") && distanceToSqr(prey) < 2.25;
  }

  private int sensoryPriority(Entity other) {
    if (other.getUUID().toString().equals(biologicalTarget()) || other == getLastHurtByMob())
      return 0;
    // Food competes for focal attention, not for the rotating background slots.
    // Visibility and access are still checked by the bounded perception/Utility pass.
    if (manageablePrey(other)) return 1;
    return other instanceof FlightBody ? 2 : 3;
  }

  public void ingestPreyTissue(double paid) {
    if (!(paid > 0)) return;
    var nest = nest();
    if (nest != null && nest.dependent() && hunger < 600) {
      double parcel = Math.min(paid, Math.max(0, .5 - carriedFood));
      carriedFood += parcel;
      paid -= parcel;
    }
    ingestOwn(paid);
  }

  private void ingestOwn(double paid) {
    if (!(paid > 0)) return;
    com.taremon.anchorlib.biology.extension.BiologyExtensions.event(
        getUUID(),
        new com.taremon.anchorlib.biology.extension.BiologyExtensions.Event(
            "HUNT", "", Math.min(1, paid * 10), (long) ecologicalTime()));
    var a = anchor();
    if (a == null || !a.contains(getX(), getY(), getZ())) return;
    metabolism.ingest(
        a.biology.cell(
            a.grid(level().dimension().location().toString()).cellAt(getX(), getY(), getZ())),
        paid);
    life.ingest(paid);
    hydration.food(paid);
    foodNutritionCredit += paid * 800;
    int satiation = (int) Math.floor(foodNutritionCredit);
    foodNutritionCredit -= satiation;
    hunger = EcologyMath.clamp(hunger - satiation);
    energy = EcologyMath.clamp(energy + Math.min(30, (int) (paid * 100)));
  }

  @Override
  protected void positionRider(Entity prey, Entity.MoveFunction move) {
    double angle = Math.toRadians(getYRot());
    move.accept(prey, getX() - Math.sin(angle) * .55, getY() + .25, getZ() + Math.cos(angle) * .55);
  }

  @Override
  public boolean isPushable() {
    return false;
  }

  @Override
  public void push(Entity other) {
    // Passive overlap must not inject impulses. Explicit forces retain their vector overload.
  }

  @Override
  protected void doPush(Entity other) {}

  @Override
  public boolean hurt(DamageSource source, float amount) {
    boolean hit = super.hurt(source, amount);
    if (hit) {
      threat = Math.min(1, threat + .65);
      if (prey() != null && prey().getVehicle() == this) prey().stopRiding();
      if (!level().isClientSide) {
        if (isAlive() && age >= nextVisualStartle) {
          startleEvents++;
          nextVisualStartle = age + 100;
          presentation(com.taremon.shores.ecology.AnimationCue.STARTLE);
        }
        com.taremon.shores.inspection.ShoreObservations.attacked(this, source);
        flightRoute.clear();
        goal = null;
        aerial.clear();
        navigation.stop();
        preyId = null;
        courtshipStarted = 0;
        nextDecision = 0;
        supportCacheUntil = 0;
      }
    }
    return hit;
  }

  @Override
  public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
    return baby() ? super.causeFallDamage(distance, multiplier, source) : false;
  }

  @Override
  protected EntityDimensions getDefaultDimensions(Pose pose) {
    return baby() ? EntityDimensions.scalable(.375f, .5f) : EntityDimensions.scalable(.5f, 1.25f);
  }

  @Override
  public void die(DamageSource source) {
    var completedNest = nest();
    if (completedNest != null && completedNest.brood != null)
      completedNest.brood.independentChildren.add(getUUID());
    if (!level().isClientSide && !deathCredited) {
      var a = anchor();
      if (a != null) {
        double paid = bodyMass + metabolism.reserve + carriedFood + reproduction.reservedMass;
        if (paid > 0) {
          var carcass = ShoreContent.CARCASS.get().create(level());
          if (carcass != null) {
            carcass.initializeGull(a.id, getUUID(), paid);
            carcass.setBaby(baby());
            carcass.setPos(position());
            if (((ServerLevel) level()).getEntity(carcass.getUUID()) == null)
              level().addFreshEntity(carcass);
          }
        }
        deathCredited = true;
      }
    }
    com.taremon.shores.inspection.ShoreObservations.death(this, source);
    super.die(source);
  }

  public com.google.gson.JsonObject inspectionBase() {
    var d = com.taremon.anchorlib.biology.inspection.BiologicalInspectorProvider.overview(this);
    d.add("familyColony", familyColony.inspect(anchor() == null ? 0 : anchor().clock.now()));
    d.addProperty("morph", "GULL");
    d.addProperty("state", action());
    d.addProperty(
        "reason",
        com.taremon.anchorlib.inspection.protocol.InspectorProtocol.clean(actionReason, 1024));
    d.addProperty("stateAge", Math.max(0, age - actionStarted));
    d.addProperty("animation", action());
    d.addProperty("visualAnimation", action());
    d.addProperty("speed", getDeltaMovement().length());
    d.addProperty("navigationDone", navigation.isDone());
    d.addProperty("flightStage", aerial.stage().name());
    d.addProperty("routePattern", routePattern);
    d.addProperty("waypointsRemaining", flightRoute.size());
    d.addProperty("failedDestinations", failedDestinations.size());
    d.addProperty("paused", anchor() != null && anchor().paused());
    d.addProperty("health", getHealth());
    d.addProperty("maxHealth", getMaxHealth());
    d.addProperty("nest", Objects.toString(nestId, "none"));
    d.addProperty("carriedFood", carriedFood);
    return d;
  }

  public com.google.gson.JsonArray inspectionRoutePoints() {
    var rows = new com.google.gson.JsonArray();
    for (var p : flightRoute) {
      var r = new com.google.gson.JsonArray();
      r.add((float) (p.x - getX()));
      r.add((float) (p.y - getY()));
      r.add((float) (p.z - getZ()));
      rows.add(r);
      if (rows.size() >= 32) break;
    }
    return rows;
  }

  public com.google.gson.JsonObject inspection() {
    var d = com.taremon.anchorlib.biology.inspection.InspectorSnapshot.individual(this);
    d.addProperty("uuid", getUUID().toString());
    d.addProperty("name", readableLabel());
    d.add("familyColony", familyColony.inspect(anchor() == null ? 0 : anchor().clock.now()));
    d.addProperty("morph", "GULL");
    d.addProperty("biological", true);
    d.addProperty("state", action());
    d.addProperty("reason", actionReason);
    d.addProperty("stateAge", Math.max(0, age - actionStarted));
    d.addProperty("age", age);
    d.addProperty("animation", action());
    d.addProperty("visualAnimation", action());
    d.addProperty("speed", getDeltaMovement().length());
    d.addProperty("movementMode", flying() ? "AIR" : baby() ? "GROUND_CHICK" : "GROUND");
    d.addProperty("navigationDone", navigation.isDone());
    var path = navigation.getPath();
    d.addProperty("pathNode", path == null ? 0 : path.getNextNodeIndex());
    d.addProperty("pathNodes", path == null ? 0 : path.getNodeCount());
    d.addProperty("moveGoal", goal == null ? "none" : goal.toString());
    d.addProperty("flightStage", aerial.stage().name());
    d.addProperty("routePattern", routePattern);
    d.addProperty("waypointsRemaining", flightRoute.size());
    d.addProperty("waypointsVisited", routeVisited);
    d.addProperty("failedDestinations", failedDestinations.size());
    d.addProperty("intent", intent);
    d.addProperty("actionBudget", Math.max(0, nextDecision - clock.now()));
    d.addProperty("paused", anchor() != null && anchor().paused());
    d.addProperty("position", position().toString());
    d.addProperty("organicReserve", metabolism.reserve);
    d.addProperty("hunger", hunger);
    d.addProperty("energy", energy);
    d.addProperty("happiness", happiness);
    d.addProperty("ageStage", life.stage().name());
    d.addProperty("sex", life.sex().name());
    d.addProperty("development", life.development());
    d.addProperty("threat", threat);
    d.addProperty("nest", Objects.toString(nestId, "none"));
    d.addProperty("carriedFood", carriedFood);
    d.addProperty(
        "reproduction", reproduction.fertilized ? "FERTILIZED" : "ADULT / CYCLE AVAILABILITY");
    d.addProperty("gestation", reproduction.gestation);
    d.add(
        "genome",
        genetics
            .genome()
            .inspect(
                EnumSet.of(
                    Genome17.Locus.METABOLIC_EFFICIENCY,
                    Genome17.Locus.DEPRIVATION_RESILIENCE,
                    Genome17.Locus.MATURATION_RATE,
                    Genome17.Locus.FERTILITY,
                    Genome17.Locus.LONGEVITY,
                    Genome17.Locus.PRIMARY_VALUE,
                    Genome17.Locus.DEPRIVATION_TOLERANCE,
                    Genome17.Locus.CRISIS_PRIORITY,
                    Genome17.Locus.DRIVE_INTENSITY,
                    Genome17.Locus.ACTION_COST_SENSITIVITY,
                    Genome17.Locus.ACTION_THRESHOLD,
                    Genome17.Locus.PERSISTENCE,
                    Genome17.Locus.RISK_TOLERANCE)));
    d.add("utilityCandidates", utility.debug());
    d.add("habitatSuitability", habitat.inspect());
    d.addProperty("mother", Objects.toString(mother, "none"));
    d.addProperty("father", Objects.toString(father, "none"));
    return d;
  }

  @Override
  public void addAdditionalSaveData(CompoundTag t) {
    super.addAdditionalSaveData(t);
    coordinatedScene.save(t);
    hydration.save(t);
    t.putDouble("DehydrationDamageCredit", dehydrationDamageCredit);
    if (drinkingWater != null) {
      t.putLong("DrinkingWater", drinkingWater.asLong());
      t.putLong("WaterSeenAt", waterSeenAt);
    }
    familyColony.save(t);
    wellbeing.save(t);
    habitatMemory.save(t);
    t.putLong("PreySeenAt", preySeenAt);
    if (lastSeenPrey != null) {
      t.putDouble("SeenPreyX", lastSeenPrey.x);
      t.putDouble("SeenPreyY", lastSeenPrey.y);
      t.putDouble("SeenPreyZ", lastSeenPrey.z);
    }
    pipelineState.save(t);
    var cds = new CompoundTag();
    actionCooldowns.forEach(cds::putLong);
    t.put("ActionCooldowns", cds);
    var perches = new net.minecraft.nbt.ListTag();
    for (var point : recentPerches) perches.add(net.minecraft.nbt.LongTag.valueOf(point));
    t.put("RecentPerches", perches);
    t.putInt("BiologyVersion", 1);
    t.putInt("GullVersion", 3);
    t.putString("RouteIntent", routeIntent);
    t.putString("RoutePattern", routePattern);
    t.putInt("RouteVisited", routeVisited);
    t.putLong("RouteUntil", routeUntil);
    var routeTags = new net.minecraft.nbt.ListTag();
    for (var point : flightRoute) {
      var row = new CompoundTag();
      row.putDouble("X", point.x);
      row.putDouble("Y", point.y);
      row.putDouble("Z", point.z);
      routeTags.add(row);
    }
    t.put("FlightRoute", routeTags);
    t.putString("BiologicalIntent", intent);
    t.putLong("AmbientAfter", ambientAfter);
    t.putLong("ImmersedTicks", immersedTicks);
    t.put("AerialController", aerial.save());
    t.put("FailedDestinations", failedDestinations.save());
    com.taremon.anchorlib.biology.extension.BiologyExtensions.save(getUUID(), t);
    genetics.save(t);
    life.save(t);
    metabolism.save(t);
    t.putDouble("HungerPhysiologyCredit", hungerPhysiologyCredit);
    t.putDouble("FoodNutritionCredit", foodNutritionCredit);
    t.putDouble("AirHypoxiaStress", airHypoxiaStress);
    reproduction.save(t);
    uuid(t, "Ecosystem", ecosystemId);
    uuid(t, "Mother", mother);
    uuid(t, "Father", father);
    uuid(t, "Nest", nestId);
    uuid(t, "Partner", partnerId);
    uuid(t, "Prey", preyId);
    t.putString("Action", action());
    t.putString("ActionReason", actionReason);
    t.putLong("Age", age);
    t.putLong("ReadableNumber", readableNumber);
    t.putLong("SimulationUnits", clock.units());
    t.putLong("CourtshipStarted", courtshipStarted);
    t.putLong("Cooldown", cooldown);
    t.putLong("LastAttack", lastAttack);
    t.putLong("ActionStarted", actionStarted);
    t.putLong("DropSiteUntil", dropSiteUntil);
    var savedHistory = new net.minecraft.nbt.ListTag();
    history.forEach(v -> savedHistory.add(net.minecraft.nbt.StringTag.valueOf(v)));
    t.put("InspectionHistory", savedHistory);
    t.putInt("Hunger", hunger);
    t.putInt("Energy", energy);
    t.putInt("Happiness", happiness);
    t.putInt("Starvation", starvation);
    t.putDouble("Threat", threat);
    t.putDouble("CarriedFood", carriedFood);
    t.putDouble("BodyMass", bodyMass);
    t.putBoolean("DeathCredited", deathCredited);
    if (goal != null) {
      t.putDouble("GoalX", goal.x);
      t.putDouble("GoalY", goal.y);
      t.putDouble("GoalZ", goal.z);
    }
    if (dropSite != null) t.putLong("DropSite", dropSite.asLong());
    if (nestSite != null) t.putLong("NestSite", nestSite.asLong());
  }

  @Override
  public void readAdditionalSaveData(CompoundTag t) {
    super.readAdditionalSaveData(t);
    coordinatedScene.load(t);
    hydration.load(t);
    dehydrationDamageCredit = CellResources.safe(t.getDouble("DehydrationDamageCredit"));
    drinkingWater = t.contains("DrinkingWater") ? BlockPos.of(t.getLong("DrinkingWater")) : null;
    waterSeenAt = t.getLong("WaterSeenAt");
    drinkingPerch = null;
    familyColony.load(t);
    wellbeing.load(t);
    habitatMemory.load(t);
    preySeenAt = t.getLong("PreySeenAt");
    lastSeenPrey =
        t.contains("SeenPreyX")
            ? new Vec3(t.getDouble("SeenPreyX"), t.getDouble("SeenPreyY"), t.getDouble("SeenPreyZ"))
            : null;
    actionCooldowns.clear();
    var cds = t.getCompound("ActionCooldowns");
    for (String action : cds.getAllKeys()) actionCooldowns.put(action, cds.getLong(action));
    recentPerches.clear();
    var perches = t.getList("RecentPerches", 4);
    for (int i = 0; i < Math.min(3, perches.size()); i++)
      recentPerches.add(((net.minecraft.nbt.LongTag) perches.get(i)).getAsLong());
    pipelineState.load(
        t,
        t.getString("UtilityIntent"),
        t.hasUUID("Target") ? t.getUUID("Target").toString() : t.getString("BiologicalTarget"),
        t.getLong("Age"));
    flightRoute.clear();
    routeIntent = t.getString("RouteIntent");
    routePattern = t.getString("RoutePattern");
    routeVisited = Math.max(0, t.getInt("RouteVisited"));
    routeUntil = t.getLong("RouteUntil");
    var routeTags = t.getList("FlightRoute", 10);
    for (int i = 0; i < Math.min(8, routeTags.size()); i++) {
      var row = routeTags.getCompound(i);
      var point = new Vec3(row.getDouble("X"), row.getDouble("Y"), row.getDouble("Z"));
      if (Double.isFinite(point.x + point.y + point.z)) flightRoute.add(point);
    }
    intent = t.getString("BiologicalIntent");
    ambientAfter = t.getLong("AmbientAfter");
    immersedTicks = Math.max(0, t.getLong("ImmersedTicks"));
    aerial.load(t.getCompound("AerialController"));
    failedDestinations.load(t.getCompound("FailedDestinations"));
    com.taremon.anchorlib.biology.extension.BiologyExtensions.load(getUUID(), t);
    genetics.load(t, getUUID().getLeastSignificantBits());
    life.load(t);
    metabolism.load(t);
    hungerPhysiologyCredit = CellResources.clamp(t.getDouble("HungerPhysiologyCredit"));
    foodNutritionCredit = CellResources.clamp(t.getDouble("FoodNutritionCredit"));
    airHypoxiaStress = CellResources.safe(t.getDouble("AirHypoxiaStress"));
    reproduction.load(t);
    ecosystemId = id(t, "Ecosystem");
    mother = id(t, "Mother");
    father = id(t, "Father");
    nestId = id(t, "Nest");
    partnerId = id(t, "Partner");
    preyId = id(t, "Prey");
    age = t.getLong("Age");
    readableNumber = t.getLong("ReadableNumber");
    readableRegistered = false;
    clock.restore(t.getLong("SimulationUnits"));
    courtshipStarted = t.getLong("CourtshipStarted");
    cooldown = 0;
    lastAttack = t.getLong("LastAttack");
    hunger = t.contains("Hunger") ? EcologyMath.clamp(t.getInt("Hunger")) : 300;
    energy = t.contains("Energy") ? EcologyMath.clamp(t.getInt("Energy")) : 900;
    happiness = t.contains("Happiness") ? EcologyMath.clamp(t.getInt("Happiness")) : 700;
    starvation = t.getInt("Starvation");
    threat = CellResources.clamp(t.getDouble("Threat"));
    carriedFood = CellResources.safe(t.getDouble("CarriedFood"));
    bodyMass = t.contains("BodyMass") ? CellResources.safe(t.getDouble("BodyMass")) : 1;
    deathCredited = t.getBoolean("DeathCredited");
    goal =
        t.contains("GoalX")
            ? new Vec3(t.getDouble("GoalX"), t.getDouble("GoalY"), t.getDouble("GoalZ"))
            : null;
    dropSite = t.contains("DropSite") ? BlockPos.of(t.getLong("DropSite")) : null;
    nestSite = t.contains("NestSite") ? BlockPos.of(t.getLong("NestSite")) : null;
    entityData.set(BABY, life.stage() == AnimalLifeHistory.AgeStage.BABY);
    state(
        t.contains("Action") ? t.getString("Action") : "IDLE",
        t.contains("ActionReason") ? t.getString("ActionReason") : "Restored physical commitment");
    actionStarted = t.getLong("ActionStarted");
    dropSiteUntil = t.getLong("DropSiteUntil");
    history.clear();
    var savedHistory = t.getList("InspectionHistory", 8);
    for (int i = Math.max(0, savedHistory.size() - 80); i < savedHistory.size(); i++)
      history.addLast(savedHistory.getString(i));
    if (Set.of("SHORT_FLIGHT", "PATROL", "WALK").contains(intent)) {
      flightRoute.clear();
      goal = null;
      aerial.clear();
      intent = "";
      pipelineState.commitment = com.taremon.anchorlib.ai.UtilityEngine.Commitment.empty();
      state("IDLE", "Legacy locomotion-only intent released; choose a biological objective");
      nextDecision = 0;
    }
  }

  private static void uuid(CompoundTag t, String key, UUID id) {
    if (id != null) t.putUUID(key, id);
  }

  private static UUID id(CompoundTag t, String key) {
    return t.hasUUID(key) ? t.getUUID(key) : null;
  }

  @Override
  public void remove(RemovalReason reason) {
    super.remove(reason);
    com.taremon.anchorlib.biology.extension.BiologyExtensions.remove(getUUID());
  }
}
