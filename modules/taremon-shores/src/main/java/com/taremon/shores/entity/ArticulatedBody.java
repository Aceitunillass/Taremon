package com.taremon.shores.entity;

import static com.taremon.shores.ecology.ShoreGuilds.*;

import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.anchorlib.biology.reproduction.AnimalReproduction;
import com.taremon.anchorlib.environment.ScalarValue;
import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.anchorlib.time.SimulationClock;
import com.taremon.anchorlib.time.SimulationTime;
import com.taremon.anchorlib.time.SimulationWorkGate;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.environment.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.navigation.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class ArticulatedBody extends PathfinderMob
    implements com.taremon.shores.biology.BroodCarrier,
        com.taremon.shores.biology.TissueSource,
        GeoEntity,
        com.taremon.anchorlib.biology.organism.BiologicalOrganism,
        com.taremon.shores.biology.PhysicalPredator,
        com.taremon.shores.biology.SceneActor {
  public com.taremon.shores.biology.AnimalMetabolism broodMetabolism() {
    return metabolism;
  }

  public void broodMove(Vec3 destination) {
    reproductiveMove(destination);
  }

  public void broodStop() {
    reproductiveStop();
  }

  public void broodPose(String pose) {
    if (pose.equals("REST")) restInShelter();
    else setState(pose, "courtship", "Consenting carried-brood courtship; real paid brood");
  }

  public void broodReward() {
    wellbeingEvent(30);
  }

  @Override
  public com.taremon.anchorlib.biology.organism.CreatureCapabilities capabilities() {
    return com.taremon.shores.biology.CreatureProfiles.of(morph());
  }

  private static final EntityDataAccessor<CompoundTag> SCENE_DATA =
      SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.COMPOUND_TAG);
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
    stop();
  }

  public void scenePose(String clip, String reason) {
    setState("SCENE_" + clip.toUpperCase(java.util.Locale.ROOT), clip, reason);
  }

  public void sceneFinished() {
    pendingShell = null;
    targetId = null;
    nextDecision = simulationNow() + 20;
    setState("IDLE", "idle", "Coordinated interaction ended");
  }

  private java.util.UUID observedShellId;
  private Vec3 observedShellPosition;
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

  private static final EntityDataAccessor<String>
      STATE = SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.STRING),
      ANIMATION = SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.STRING);
  private static final EntityDataAccessor<Boolean>
      PAUSED = SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.BOOLEAN),
      GAPE = SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<Boolean> COMPLETE_SHELL =
      SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<Integer>
      PEARL = SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.INT),
      CLIP = SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Float> BURIAL =
      SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.FLOAT);
  private static final EntityDataAccessor<Boolean> UPRIGHT =
      SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.BOOLEAN);
  private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
  public final com.taremon.anchorlib.biology.genetics.GeneticState genetics;
  public final AnimalLifeHistory lifeHistory;
  public final AnimalReproduction reproduction;
  public final ShellInspection shellInspection = new ShellInspection();

  public void inspectionMove(Vec3 p) {
    Vec3 delta = p.subtract(position());
    if (delta.lengthSqr() < 9 && com.taremon.shores.biology.OrganismObstacles.clear(this, delta)) {
      navigation.stop();
      directPursuit = p;
      moveGoal = BlockPos.containing(p);
      moveControl.setWantedPosition(p.x, p.y, p.z, .65);
    } else go(p, .65);
  }

  public void reproductiveMove(Vec3 p) {
    go(p, .65);
  }

  public void reproductiveStop() {
    stop();
  }

  public boolean reproductiveSafe() {
    return isAlive();
  }

  public final com.taremon.shores.biology.ShrimpBurrow shrimpBurrow =
      new com.taremon.shores.biology.ShrimpBurrow();

  public boolean attachedYoung() {
    return morph == ShoreMorph.CRAYFISH
        && babyVisual()
        && age < 600
        && motherId != null
        && level() instanceof ServerLevel l
        && l.getEntity(motherId) instanceof ArticulatedBody mom
        && mom.isAlive();
  }

  private boolean followAttachedYoung() {
    if (!attachedYoung()) return false;
    var mom = (ArticulatedBody) ((ServerLevel) level()).getEntity(motherId);
    var p =
        com.taremon.shores.biology.ColonialHost.toWorld(
            new Vec3(.1, .18, .2), mom.position(), mom.getYRot());
    if (level()
        .getBlockCollisions(this, getBoundingBox().move(p.subtract(position())))
        .iterator()
        .hasNext()) return false;
    stop();
    setPos(p);
    setYRot(mom.getYRot());
    yBodyRot = getYRot();
    setState(
        "MATERNAL_ATTACHMENT",
        "idle",
        "New crayfish hatchling held under mother before independent benthic life");
    return true;
  }

  private HabitatProfiles.Result habitat =
      new HabitatProfiles.Result(
          0, "unavailable", "cached environment unavailable", java.util.Map.of());

  public HabitatProfiles.Result habitatSuitability() {
    return habitat;
  }

  @Override
  public double respiratoryStressScore() {
    return Math.min(1, hypoxiaStress / hypoxiaGrace());
  }

  @Override
  public double shelterScore() {
    var s = shell();
    return s == null
        ? 0
        : Math.min(1, s.voxels.presentCount(s.step()) / (double) Math.max(1, s.total()));
  }

  public java.util.Set<com.taremon.anchorlib.biology.genetics.Genome17.Locus> expressedGenes() {
    var expressed =
        java.util.EnumSet.of(
            com.taremon.anchorlib.biology.genetics.Genome17.Locus.FERTILITY,
            com.taremon.anchorlib.biology.genetics.Genome17.Locus.RECOVERY_EFFICIENCY,
            com.taremon.anchorlib.biology.genetics.Genome17.Locus.METABOLIC_EFFICIENCY,
            com.taremon.anchorlib.biology.genetics.Genome17.Locus.DEPRIVATION_RESILIENCE,
            com.taremon.anchorlib.biology.genetics.Genome17.Locus.OXYGEN_TOLERANCE,
            com.taremon.anchorlib.biology.genetics.Genome17.Locus.HABITAT_PLASTICITY);
    expressed.add(com.taremon.anchorlib.biology.genetics.Genome17.Locus.LONGEVITY);
    for (var locus : com.taremon.anchorlib.biology.genetics.Genome17.Locus.values())
      if (locus.cell == com.taremon.anchorlib.biology.genetics.Genome17.GeneCell.CORE_DRIVES
          || locus.cell
              == com.taremon.anchorlib.biology.genetics.Genome17.GeneCell.DECISION_STRATEGY)
        expressed.add(locus);
    if (morph == ShoreMorph.MUREX || morph == ShoreMorph.SEA_SLUG)
      expressed.add(com.taremon.anchorlib.biology.genetics.Genome17.Locus.PHENOTYPIC_VARIANT);
    if (lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY)
      expressed.add(com.taremon.anchorlib.biology.genetics.Genome17.Locus.MATURATION_RATE);
    return expressed;
  }

  private void sampleHabitat(EcosystemData.Anchor a) {
    if (a == null || !a.contains(this) || !(level() instanceof ServerLevel sl)) return;
    long key = a.grid(level().dimension().location().toString()).cellAt(getX(), getY(), getZ());
    var c = a.biology.cached(key);
    var field = a.environment(sl).cell(key);
    var depth = a.environment(sl).habitatDepth(key, false);
    if (c == null
        || !c.known
        || !c.oxygenKnown
        || !field.temperature().available()
        || !field.moisture().available()
        || !depth.available()) return;
    double prey = 0;
    if (!larvalDiet()
        && (morph == ShoreMorph.MUREX || morph.shrimp() || morph == ShoreMorph.HERMIT_CRAB)) {
      int seen = 0;
      for (var entity : localEntities) {
        if (!(entity instanceof ArticulatedBody other)) continue;
        if (seen++ >= 16) break;
        if (other != this
            && other.isAlive()
            && targetAllowed(other)
            && com.taremon.shores.biology.AnimalPerception.sees(this, other, 8)
            && (morph == ShoreMorph.MUREX
                ? other.morph.bivalve()
                : other.morph.guild == ShoreGuilds.GASTROPOD || additionalPrey(other)))
          prey += other.bodyMass();
      }
    }
    if (morph == ShoreMorph.SEA_SLUG || morph == ShoreMorph.PRAWN) prey = c.zoo;
    var input =
        new HabitatProfiles.Inputs(
                true,
                field.temperature().value(),
                isInWater() ? 1 : field.moisture().value(),
                depth.value(),
                c.salinity,
                c.oxygen,
                SubstrateLookup.mask(level().getBlockState(blockPosition().below())),
                c.phyto,
                a.biology.macroalgaeMass(key),
                c.detritus,
                c.abiotic,
                prey,
                a.solar() != null ? a.environment(sl).light(key, false).value() : Double.NaN,
                a.biology.coralStructure(key),
                a.livingHabitat.at(sl, a, key))
            .inEnvironment(a.environment(sl), key);
    habitat =
        HabitatProfiles.evaluate(
            morph,
            larvalDiet()
                ? HabitatProfiles.Context.LARVAL
                : babyVisual() ? HabitatProfiles.Context.BABY : HabitatProfiles.Context.ADULT,
            input,
            genetics.profile());
    habitatMemory.observe(
        key,
        habitat.score(),
        com.taremon.shores.biology.LocalFeeding.foodValue(
            morph,
            c.phyto,
            a.biology.macroalgaeMass(key),
            c.detritus,
            morph == ShoreMorph.SEA_SLUG ? 0 : prey,
            c.zoo),
        age,
        position());
    // Habitat suitability guides navigation, not an immediate replacement for happiness.
    // Physiological comfort is integrated on simulation time in needs().
    com.taremon.shores.biology.PsychologyAwareness.place(
        this,
        key,
        habitat.score(),
        com.taremon.shores.biology.LocalFeeding.foodValue(
            morph, c.phyto, a.biology.macroalgaeMass(key), c.detritus, prey),
        position());
  }

  private static final EntityDataAccessor<Boolean> BABY =
      SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<Integer> VISUAL_PHENOTYPE =
      SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Float> BABY_DEVELOPMENT =
      SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.FLOAT);
  private final com.taremon.anchorlib.biology.lifecycle.MaturationTransaction
      maturationTransaction = new com.taremon.anchorlib.biology.lifecycle.MaturationTransaction();

  public boolean maturationCommitted() {
    return maturationTransaction.committed();
  }

  public UUID abandonedBabyShell() {
    return maturationTransaction.abandoned();
  }

  public boolean debugSetAdult() {
    if (lifeHistory.stage() != AnimalLifeHistory.AgeStage.BABY || !prepareMaturation())
      return false;
    var t = new CompoundTag();
    lifeHistory.save(t);
    t.putString("AgeStage", "ADULT");
    t.putDouble("Development", 1);
    t.putLong("AdultSince", age);
    lifeHistory.load(t);
    entityData.set(BABY, false);
    entityData.set(BABY_DEVELOPMENT, 1f);
    return true;
  }

  private boolean prepareMaturation() {
    if (morph.guild != ShoreGuilds.GASTROPOD) return true;
    if (shellId == null) return maturationTransaction.prepare(null, isAlive());
    final UUID original = shellId;
    final ShellEntity old = shell();
    if (old == null) return false;
    if (!old.kind().startsWith("baby_")) return false;
    boolean ready =
        maturationTransaction.prepare(
            new com.taremon.anchorlib.biology.lifecycle.MaturationTransaction.Attachment() {
              public UUID identity() {
                return original;
              }

              public boolean resolved() {
                return true;
              }

              public boolean owned() {
                return getUUID().equals(old.owner);
              }

              public void detach() {
                old.detach();
              }
            },
            isAlive());
    if (ready) {
      shellId = null;
      pendingShell = null;
      inspectedShell = null;
      drilledShell = null;
      borePoint = -1;
      drillProgress = 0;
      behaviorCommitUntil = 0;
      stop();
      shellGrowthTicks = 0;
      shelllessTicks = 0;
      old.persistPhenotype(genetics.genome().phenotype());
      EcosystemData.get((ServerLevel) level()).setDirty();
    }
    return ready;
  }

  public com.taremon.anchorlib.biology.genetics.GeneticState geneticState() {
    return genetics;
  }

  public AnimalLifeHistory lifeHistoryState() {
    return lifeHistory;
  }

  public com.taremon.anchorlib.biology.reproduction.AnimalReproduction reproductionState() {
    return reproduction;
  }

  public java.util.Set<com.taremon.anchorlib.biology.locomotion.LocomotionMode> locomotionModes() {
    return ShoreSpeciesProfiles.of(morph).modes();
  }

  public com.taremon.anchorlib.biology.locomotion.LocomotionMode currentLocomotionMode() {
    if (morph == ShoreMorph.SEA_SLUG && isInWater() && surfaceSupported())
      return com.taremon.anchorlib.biology.locomotion.LocomotionMode.BENTHIC_CRAWL;
    return burial() > 0
        ? com.taremon.anchorlib.biology.locomotion.LocomotionMode.BURROW
        : isInWater()
            ? (surfaceSupported() && !fullSwimmer() && !shortSwimmer()
                ? com.taremon.anchorlib.biology.locomotion.LocomotionMode.BENTHIC_CRAWL
                : com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC)
            : com.taremon.anchorlib.biology.locomotion.LocomotionMode.GROUND;
  }

  public com.google.gson.JsonObject movementDiagnostics() {
    var d = new com.google.gson.JsonObject();
    d.addProperty("mode", currentLocomotionMode().name());
    d.addProperty(
        "target",
        directPursuit != null
            ? directPursuit.toString()
            : moveGoal == null ? "" : moveGoal.toShortString());
    d.addProperty(
        "routeActive",
        !propulsionBlocked()
            && (!navigation.isDone()
                || directPursuit != null && directPursuit.distanceToSqr(position()) > .0025));
    d.addProperty("animation", animation());
    d.addProperty(
        "phase",
        propulsionBlocked()
            ? "SHELTER_OR_REST"
            : !navigation.isDone() || directPursuit != null ? "TRAVEL" : "LOCAL_ACTION");
    if (morph == ShoreMorph.SEA_SLUG) {
      d.addProperty("algalPhotosyntheticCredit", slugPhysiology.algalCredit);
      d.addProperty("camouflaged", seaSlugCamouflaged());
    }
    if (anchor() != null && level() instanceof ServerLevel l)
      d.add(
          "flow",
          com.taremon.anchorlib.biology.environment.FlowLocomotion.diagnostics(
              this, this, anchor().environment(l)));
    d.addProperty("commitRemaining", behaviorCommitRemaining());
    d.addProperty("abortReason", actionBudgetStatus());
    d.addProperty("recovery", explorationStatus());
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
    return threatLevel;
  }

  public String shellState() {
    var s = shell();
    return s == null
        ? "NONE"
        : s.complete() ? "COMPLETE" : "BUILDING:" + s.step() + "/" + s.total();
  }

  public String familyState() {
    return babyVisual()
        ? "BABY:mother=" + motherId
        : reproduction.fertilized
            ? "GESTATING"
            : reproduction.brood != null ? "BROOD:" + reproduction.brood : "";
  }

  public String biologicalIntent() {
    return utilityIntent;
  }

  public String biologicalAction() {
    return state();
  }

  public String biologicalTarget() {
    return utilityIntent.equals("COURT") && reproduction.mate != null
        ? reproduction.mate.toString()
        : pipelineState.commitment.target().encoded();
  }

  public com.taremon.anchorlib.biology.ai.NormalizedUtility.Decision biologicalDecision() {
    return intentDecision == null
        ? new com.taremon.anchorlib.biology.ai.NormalizedUtility.Decision(null, java.util.List.of())
        : intentDecision;
  }

  public com.google.gson.JsonObject biologicalSuitability() {
    return habitat.inspect();
  }

  public float babyDevelopment() {
    return entityData.get(BABY_DEVELOPMENT);
  }

  public int debugPhenotypeOverride = -1;

  public int visualPhenotype() {
    return entityData.get(VISUAL_PHENOTYPE);
  }

  public boolean babyVisual() {
    return entityData.get(BABY);
  }

  public final com.taremon.shores.biology.FamilyColonyState familyColony =
      new com.taremon.shores.biology.FamilyColonyState();
  public UUID motherId, fatherId, birthBroodId;
  public TerritoryDescriptor territory = new TerritoryDescriptor(getUUID());
  private double bodyMass = -1;

  public double bodyMass() {
    return bodyMass >= 0
        ? bodyMass
        : getMaxHealth() * com.taremon.shores.biology.BiologyRates.get("animal_death_mass_per_hp");
  }

  public void born(
      com.taremon.anchorlib.biology.genetics.Genome17 genome, UUID mother, double paidMass) {
    born(genome, mother);
    bodyMass = Math.max(0, paidMass * .5);
    metabolism.reserve = Math.max(0, paidMass * .5);
  }

  public void born(com.taremon.anchorlib.biology.genetics.Genome17 genome, UUID mother) {
    genetics.set(genome);
    entityData.set(
        VISUAL_PHENOTYPE,
        com.taremon.shores.genetics.PhenotypeCatalog.index(
            genome.phenotype(),
            (morph == ShoreMorph.SEA_SLUG || morph == ShoreMorph.HERMIT_CRAB) ? 26 : 4));
    lifeHistory.newborn();
    entityData.set(BABY_DEVELOPMENT, 0f);
    motherId = mother;
    age = 0;
    shelllessTicks = 0;
    hunger = 400;
    energy = 700;
    happiness = 650;
    setHealth(getMaxHealth() * .5f);
    entityData.set(BABY, true);
    setState("NEWBORN", "idle", "Hatched as BABY; no shell and no reproductive eligibility");
  }

  private final ShoreMorph morph;
  private final com.taremon.anchorlib.biology.organism.BiologicalState biology;
  private final SimulationTime simulationTime = new SimulationTime();
  private final SimulationWorkGate decisionGate = new SimulationWorkGate();
  private long lastSensorTime, previousSensorTime;
  private int simulationDelta;
  private double sensorPeriods = 1;
  public int pathfindingPasses;
  public long pathfindingWorld = Long.MIN_VALUE;
  private int pathfindingThisTick;

  private boolean pathBudget() {
    long world = simulationNow() / 20;
    if (pathfindingWorld != world) {
      pathfindingWorld = world;
      pathfindingThisTick = 0;
    }
    if (pathfindingThisTick >= 1) return false;
    pathfindingThisTick++;
    pathfindingPasses++;
    com.taremon.anchorlib.biology.ai.IntentRegistry.TELEMETRY.path();
    return true;
  }

  private net.minecraft.world.level.pathfinder.Path budgetPath(BlockPos pos) {
    return pathBudget() ? navigation.createPath(pos, 0) : null;
  }

  public int decisionPasses;
  public long decisionPassWorld = Long.MIN_VALUE;
  private static final EntityDataAccessor<Float> SIMULATION_SPEED =
      SynchedEntityData.defineId(ArticulatedBody.class, EntityDataSerializers.FLOAT);

  public long simulationNow() {
    return simulationTime.now();
  }

  public double simulationSpeed() {
    return entityData.get(SIMULATION_SPEED);
  }

  public int simulationDelta() {
    return simulationDelta;
  }

  public double visualTime;
  private long lastVisualWorld = Long.MIN_VALUE;

  public boolean debugPaused;
  private final ArrayDeque<String> inspectionHistory = new ArrayDeque<>();

  public java.util.List<String> inspectionHistory() {
    return java.util.List.copyOf(inspectionHistory);
  }

  public void clearInspectionHistory() {
    inspectionHistory.clear();
  }

  private long readableNumber;
  private boolean readableRegistered;

  private void ensureReadableId() {
    if (!readableRegistered && level() instanceof ServerLevel sl) {
      readableNumber =
          com.taremon.anchorlib.identity.ReadableIds.get(sl)
              .assign(getUUID(), morph.id(), morph.displayName(), readableNumber);
      readableRegistered = true;
    }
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
    return simulationTime.units() / 2.0;
  }

  public double ecologicalRate() {
    return simulationSpeed();
  }

  public boolean mobile() {
    return routineMobile();
  }

  public boolean passiveFlowAvailable() {
    return com.taremon.shores.biology.PsychologyAwareness.flowAvailable(this, this);
  }

  public String learningAction() {
    return com.taremon.shores.biology.PsychologyAwareness.action(this, this);
  }

  public double hungerScore() {
    return com.taremon.anchorlib.stats.Normalized.score(hunger, 1000);
  }

  public double energyScore() {
    return com.taremon.anchorlib.stats.Normalized.score(energy, 1000);
  }

  public double happinessScore() {
    return com.taremon.anchorlib.stats.Normalized.score(happiness, 1000);
  }

  public String readableLabel() {
    return label();
  }

  public void debugPause() {
    debugPaused = !debugPaused;
    entityData.set(PAUSED, debugPaused || anchor() != null && anchor().paused());
    if (paused()) {
      stop();
      setDeltaMovement(Vec3.ZERO);
    }
    log("DEBUG pause=" + debugPaused);
  }

  public boolean runSharedDecision(EcosystemData.Anchor a, long now) {
    return utilityAct(a, now);
  }

  public void debugReevaluate() {
    behaviorCommitUntil = 0;
    nextDecision = 0;
    log("DEBUG reevaluate");
  }

  private String visualClip = "idle", seenVisualClip = "";
  private int seenReaction = -1;
  private final com.taremon.shores.ecology.AnimationCue visualCue =
      new com.taremon.shores.ecology.AnimationCue();
  private final com.taremon.shores.ecology.AnimationCue threatCue =
      new com.taremon.shores.ecology.AnimationCue();
  private double visualStateStarted;
  private long groomAfter;
  public int startleEvents;

  public double visualStateAge() {
    return Math.max(0, visualTime - visualStateStarted);
  }

  public double visualCueAge(float partial) {
    return visualCue.elapsed(visualTime + partial * simulationSpeed());
  }

  public byte activeVisualCue() {
    return visualCue.active(visualTime) ? visualCue.event() : 0;
  }

  public void presentation(byte event) {
    if (level().isClientSide) visualCue.receive(event, visualTime);
    else level().broadcastEntityEvent(this, event);
  }

  @Override
  public void handleEntityEvent(byte event) {
    if (!visualCue.receive(event, visualTime)) super.handleEntityEvent(event);
  }

  public String visualAnimation() {
    if (paused()) return visualClip;
    if (isDeadOrDying()) return visualClip = "death_reaction";
    String clip = animation();
    if (morph == ShoreMorph.SEA_SLUG
        && !com.taremon.shores.biology.RestingMotion.quiet(state())
        && isInWater()
        && !surfaceSupported()
        && getDeltaMovement().lengthSqr() > .00001
        && !propulsionBlocked()) clip = "swim";
    if (com.taremon.shores.ecology.AnimationCue.quiet(state())
        && activeVisualCue() == com.taremon.shores.ecology.AnimationCue.REJECT)
      clip = "court_reject";
    else if (state().equals("RECEPTIVE"))
      clip =
          activeVisualCue() == com.taremon.shores.ecology.AnimationCue.ACCEPT
              ? "court_accept"
              : "court_observe";
    else if (com.taremon.shores.ecology.AnimationCue.quiet(state())
        && activeVisualCue() == com.taremon.shores.ecology.AnimationCue.OBSERVE)
      clip = "court_observe";
    else if (morph == ShoreMorph.MUSSEL && clip.equals("filter_cirri")) clip = "filter_mussel";
    if ((morph.shrimp() || morph == ShoreMorph.HERMIT_CRAB)
        && Set.of("walk", "run", "patrol", "bonded_follow", "flee").contains(clip)
        && getDeltaMovement().lengthSqr() < .000001) clip = "idle";
    return visualClip = clip;
  }

  public float previousUprightVisual, uprightVisual;

  public float uprightAngle(float partial) {
    return 90f * (previousUprightVisual + (uprightVisual - previousUprightVisual) * partial);
  }

  public UUID ecosystemId, shellId, targetId, resourceId, bondId, trustPlayer, excludedAnchorId;
  public BlockPos home, resourceCenter, moveGoal;
  @Deprecated public String personality = "NORMAL";
  public String reason = "Manually spawned; no completed shell";

  public boolean currentDriftEnabled() {
    return (morph.guild == ShoreGuilds.GASTROPOD
            || babyVisual() && (morph.bivalve() || morph.guild == ShoreGuilds.CRAB))
        && currentLocomotionMode()
            == com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC
        && burial() == 0
        && !supportedHoldfast();
  }

  private boolean currentSwimming() {
    return !com.taremon.shores.biology.RestingMotion.quiet(state())
        && !propulsionBlocked()
        && (directPursuit != null && directPursuit.distanceToSqr(position()) > .0025
            || !navigation.isDone()
            || getMoveControl().hasWanted());
  }

  @Override
  public com.taremon.anchorlib.biology.environment.FlowResponse.Traits flowTraits(
      com.taremon.anchorlib.biology.locomotion.LocomotionMode mode) {
    return currentDriftEnabled()
            && mode == com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC
        ? com.taremon.shores.biology.CurrentDrift.traits(currentSwimming())
        : BiologicalOrganism.super.flowTraits(mode);
  }

  private Vec3 lastCurrentDrift = Vec3.ZERO;
  private double currentResistanceCredit, currentHungerCredit;

  void resetCurrentDrift() {
    lastCurrentDrift = Vec3.ZERO;
  }

  private void travelWithCurrent(Vec3 input) {
    boolean swimming = currentSwimming();
    var a = anchor();
    var env = a == null || !(level() instanceof ServerLevel server) ? null : a.environment(server);
    double rate = simulationSpeed();
    var current =
        com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
            this, env, com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC);
    Vec3 old = getDeltaMovement();
    if (old.lengthSqr() < 1e-12) lastCurrentDrift = Vec3.ZERO;
    setDeltaMovement(swimming ? old.subtract(lastCurrentDrift) : Vec3.ZERO);
    if (swimming) moveRelative(fullSwimmer() ? .10f : .08f, input);
    Vec3 propulsion = getDeltaMovement();
    var driven =
        com.taremon.anchorlib.biology.environment.FlowLocomotion.motion(
            this, this, env, propulsion, rate);
    double sink =
        propulsionBlocked()
            ? RetractionPhysics.sinkingVelocity(old.y)
            : fullSwimmer() ? 0 : shortSwimmer() ? -.0015 : surfaceCrawler() ? -.010 : -.006;
    if (!swimming) driven = driven.add(0, sink, 0);
    setDeltaMovement(driven);
    move(MoverType.SELF, driven);
    double damping = fullSwimmer() ? .88 : .82;
    var response =
        com.taremon.anchorlib.biology.environment.FlowResponse.evaluate(
            com.taremon.shores.biology.CurrentDrift.traits(swimming),
            propulsion.x,
            propulsion.y,
            propulsion.z,
            current);
    lastCurrentDrift =
        new Vec3(response.driftX(), response.driftY(), response.driftZ()).scale(rate * damping);
    setDeltaMovement(driven.scale(damping).add(0, swimming ? sink : 0, 0));
    if (swimming && propulsion.lengthSqr() > 1e-12) {
      double resisted =
          current.strength()
              * .025
              * .65
              * rate
              * com.taremon.shores.biology.AquaticEffort.multiplier(morph, babyVisual());
      currentResistanceCredit += resisted * 3;
      currentHungerCredit += resisted * .6;
      int paid = (int) currentResistanceCredit, food = (int) currentHungerCredit;
      currentResistanceCredit -= paid;
      currentHungerCredit -= food;
      energy = Math.max(0, energy - paid);
      hunger = EcologyMath.clamp(hunger + food);
    }
  }

  public int locomotionEnergyCost() {
    int baseline =
        (int)
            Math.round(
                2
                    * com.taremon.shores.biology.EmersionLocomotion.cost(morph, isInWater())
                    * (isInWater() && !surfaceSupported() && !propulsionBlocked()
                        ? com.taremon.shores.biology.AquaticEffort.multiplier(morph, babyVisual())
                        : 1));
    var carried = shell();
    double load =
        carried == null
            ? 0
            : (double) carried.voxels.presentCount(carried.step()) / Math.max(1, carried.total());
    double cost = com.taremon.shores.biology.ShellLocomotion.movementCost(baseline, load);
    var a = anchor();
    if (a != null && level() instanceof ServerLevel l)
      cost *=
          com.taremon.anchorlib.biology.environment.FlowLocomotion.effect(
                  this, this, a.environment(l), getDeltaMovement())
              .energy();
    return com.taremon.shores.biology.ShellLocomotion.quantizedCost(cost, simulationNow() / 20);
  }

  public int hunger = 300,
      energy = 900,
      happiness = 600,
      pearlProgress,
      trust,
      filterTicks,
      productionTicks,
      foodlessTicks,
      nutritionTicks,
      starvationTicks;
  public double foodDemand;
  public double shellGrowthTicks;
  private long curiousOpenAfter;
  public long age,
      shelllessTicks,
      stateStart,
      animationStart,
      behaviorCommitUntil,
      declineAt,
      expelledUntil,
      conflictCooldown,
      playCooldown,
      recentlyRobbedUntil;
  private long nextDecision, venomUntil, lastTrustFeed, lastInspection, escapeUntil, lastAttack;
  private long territoryYieldUntil;
  public int failedEscapePaths, bivalveDangerTicks, substrateCandidates;
  public int pursuitRouteFailures;
  private UUID blockedPrey;
  private long blockedPreyUntil;
  private Vec3 directPursuit;
  private String actionFamily = "", actionKey = "", lastAbandonReason = "none";
  private long actionStarted, actionRecoveryUntil;
  private int actionEnergy, actionHunger;
  private float actionHealth;
  private final Map<UUID, Long> abandonedTargets = new LinkedHashMap<>();
  private final Map<BlockPos, Long> abandonedDestinations = new LinkedHashMap<>();

  public String actionBudgetStatus() {
    return "Action="
        + actionFamily
        + " | elapsed="
        + Math.max(0, age - actionStarted)
        + " | energy spent="
        + com.taremon.anchorlib.stats.Normalized.format(
            com.taremon.anchorlib.stats.Normalized.score(Math.max(0, actionEnergy - energy), 1000))
        + " | hunger gained="
        + com.taremon.anchorlib.stats.Normalized.format(
            com.taremon.anchorlib.stats.Normalized.score(Math.max(0, hunger - actionHunger), 1000))
        + " | last abandonment="
        + lastAbandonReason;
  }

  private boolean targetAllowed(ArticulatedBody c) {
    return c != null
        && c.isAlive()
        && com.taremon.shores.biology.AnimalPerception.sees(this, c, 8)
        && !ShoreActionPolicy.hiddenPrey(c.burial(), c.state())
        && !pipelineState.failures.blocked(
            com.taremon.anchorlib.ai.TargetKey.parse(c.getUUID().toString()), simulationNow());
  }

  private void abandonAction(long now, String why) {
    if (!pipelineState.commitment.action().isEmpty()) {
      var current = pipelineState.commitment;
      pipelineState.outcome(
          new com.taremon.anchorlib.ai.ActionOutcome(
              current.action(),
              current.target(),
              why.contains("route")
                  ? com.taremon.anchorlib.ai.ActionOutcome.Kind.FAIL_ROUTE
                  : com.taremon.anchorlib.ai.ActionOutcome.Kind.FAIL_COST,
              Math.max(0, now - current.started()),
              Math.max(0, actionEnergy - energy) / 1000.,
              0,
              0,
              why),
          now,
          getUUID());
      pipelineState.commitment = com.taremon.anchorlib.ai.UtilityEngine.Commitment.empty();
    }
    if (moveGoal != null) {
      abandonedDestinations.put(moveGoal.immutable(), age + 1200);
      while (abandonedDestinations.size() > 8)
        abandonedDestinations.remove(abandonedDestinations.keySet().iterator().next());
    }
    if (targetId != null) {
      abandonedTargets.put(targetId, age + 1200);
      while (abandonedTargets.size() > 8)
        abandonedTargets.remove(abandonedTargets.keySet().iterator().next());
    }
    if (pendingShell != null || inspectedShell != null) {
      inspectedShell = pendingShell != null ? pendingShell : inspectedShell;
      lastInspection = now;
    }
    targetId = null;
    pendingShell = null;
    drillProgress = 0;
    behaviorCommitUntil = 0;
    explorationUntil = now;
    stop();
    lastAbandonReason = why;
    log("ACTION_ABANDONED " + actionFamily + " | " + why);
    actionRecoveryUntil = age + 100;
    setState(
        "ACTION_RECOVERY",
        "idle",
        "Abandoned costly action: " + why + "; resting before selecting another target");
    nextDecision = now + 20;
  }

  public String explorationStatus() {
    return explorationPurpose
        + " | zone="
        + Objects.toString(explorationZone, "none")
        + " | visited="
        + visitedZones.size()
        + " | failed routes="
        + explorationFailures;
  }

  public boolean directPursuitActive() {
    return directPursuit != null;
  }

  boolean rerouteObstruction(Vec3 target, double speed) {
    if (!pathBudget()) return false;
    directPursuit = null;
    navigation.stop();
    pursuitRouteFailures++;
    boolean routed = navigation.moveTo(target.x, target.y, target.z, speed);
    if (!routed) {
      moveGoal = null;
      forceDecision();
    }
    return true;
  }

  private BlockPos explorationZone;
  private String explorationPurpose = "";
  private final ArrayDeque<BlockPos> visitedZones = new ArrayDeque<>();
  private long explorationUntil;
  private int explorationFailures;
  private String feedingPlan = "";
  private long feedingCell, feedingStarted;
  private double feedingDemand = 1;
  private com.taremon.anchorlib.biology.ai.NormalizedUtility.Decision feedingDecision;
  private final com.taremon.anchorlib.biology.ai.IntentRegistry<
          java.util.List<com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate>>
      intentRegistry =
          new com.taremon.anchorlib.biology.ai.IntentRegistry<
                  java.util.List<com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate>>()
              .withBrainContext(com.taremon.shores.biology.ShoreBrainContext::scope)
              .register("shores:coastal", (organism, context) -> context);
  private String utilityIntent = "";
  private com.taremon.anchorlib.biology.ai.NormalizedUtility.Decision intentDecision;

  public com.google.gson.JsonArray utilityCandidates() {
    var rows = intentDecision == null ? new com.google.gson.JsonArray() : intentDecision.debug();
    if (feedingDecision != null) for (var row : feedingDecision.debug()) rows.add(row);
    return rows;
  }

  private UUID drilledShell;
  private int borePoint = -1;
  private java.util.List<Integer> bore = java.util.List.of();
  private int missingShellTicks;
  private long substrateSearchAt, lastEscapeProgressTick;
  private Vec3 lastEscapePosition;
  private UUID inspectedShell, pendingShell, rememberedThreat;
  private java.util.List<com.taremon.shores.biology.PsychologyAwareness.PerceivedThreat>
      perceivedThreats = java.util.List.of();
  private Vec3 lastThreatPosition;
  public final com.taremon.shores.biology.SeaSlugPhysiology slugPhysiology =
      new com.taremon.shores.biology.SeaSlugPhysiology();
  public final com.taremon.shores.biology.AnimalMetabolism metabolism =
      new com.taremon.shores.biology.AnimalMetabolism();
  private double hypoxiaStress, hungerPhysiologyCredit, lastRespiratoryDeficit;
  private boolean detritusCredited;

  private double hypoxiaGrace() {
    return com.taremon.shores.biology.AnimalPhysiology.day(anchor())
        * com.taremon.shores.biology.AnimalPhysiology.of(morph.name()).anoxiaGraceDays()
        * genetics.profile().resilience();
  }

  public double hypoxiaStress() {
    return hypoxiaStress;
  }

  private boolean substrateValid;
  private int seenClip = -1;
  private double drillProgress;
  private double nutritionCredit,
      emersionStress,
      threatLevel,
      foodInterest,
      shellInterest,
      socialDrive,
      territorialDrive,
      playDrive;
  private String moistureState = "SUBMERGED";

  public ArticulatedBody(EntityType<? extends ArticulatedBody> t, Level l, ShoreMorph m) {
    super(t, l);
    morph = m;
    biology =
        new com.taremon.anchorlib.biology.organism.BiologicalState(
            getUUID().getMostSignificantBits() ^ getUUID().getLeastSignificantBits(),
            getUUID().getLeastSignificantBits(),
            m.bivalve());
    lifeHistory = biology.lifecycle;
    genetics = biology.genetics;
    reproduction = biology.reproduction;
    setPersistenceRequired();
    setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER, 0);
    if (m.shrimp()) setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WALKABLE, 3);
    moveControl = new CoastalMoveControl(this);
    simulationTime.restore(l.getGameTime() * 2);
    stateStart = animationStart = simulationNow();
  }

  public boolean completeShellVisual() {
    return entityData.get(COMPLETE_SHELL);
  }

  public ShoreMorph morph() {
    return morph;
  }

  public String label() {
    ensureReadableId();
    return morph.displayName() + " #" + readableNumber;
  }

  public String state() {
    return entityData.get(STATE);
  }

  public String animation() {
    return entityData.get(ANIMATION);
  }

  public boolean gaping() {
    return entityData.get(GAPE);
  }

  public int pearl() {
    return entityData.get(PEARL);
  }

  public boolean paused() {
    return entityData.get(PAUSED);
  }

  public int drillingTicks() {
    return (int) drillProgress;
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder b) {
    super.defineSynchedData(b);
    b.define(SCENE_DATA, new CompoundTag());
    b.define(BABY, false);
    b.define(VISUAL_PHENOTYPE, 0);
    b.define(BABY_DEVELOPMENT, 1f);
    b.define(STATE, "IDLE");
    b.define(ANIMATION, "idle");
    b.define(PAUSED, false);
    b.define(GAPE, false);
    b.define(PEARL, 0);
    b.define(CLIP, 0);
    b.define(COMPLETE_SHELL, false);
    b.define(BURIAL, 0f);
    b.define(UPRIGHT, false);
    b.define(SIMULATION_SPEED, 1f);
  }

  public float burial() {
    return entityData.get(BURIAL);
  }

  public double burialDepth() {
    if (burial() <= 0) return 0;
    return com.taremon.shores.ecology.BurrowPose.bodyDepth(
            morph.shell, babyVisual(), getBbHeight())
        * burial();
  }

  public boolean upright() {
    return entityData.get(UPRIGHT);
  }

  private static double healthFor(ShoreMorph m) {
    return switch (m) {
      case CLAM, MUSSEL -> 2;
      case CHONKY_SHRIMP, CRAYFISH -> 6;
      case MANTIS_SHRIMP -> 8;
      case PRAWN -> 2;
      default -> 4;
    };
  }

  public static AttributeSupplier.Builder attributes(ShoreMorph m) {
    double health = healthFor(m);
    double knock =
        switch (m) {
          case RAZOR_LIMPET -> .90;
          case CLAM, MUSSEL, OYSTER, URCHIN -> .72;
          case TURBAN_SNAIL, SEA_SLUG, MUREX -> .55;
          case HERMIT_CRAB -> .45;
          case CHONKY_SHRIMP, MANTIS_SHRIMP, PRAWN, CRAYFISH -> .40;
        };
    double attack =
        m == ShoreMorph.PRAWN
            ? 0
            : m == ShoreMorph.MANTIS_SHRIMP ? 4 : m.shrimp() ? 2 : m.muricid() ? 1.5 : 1;
    return Mob.createMobAttributes()
        .add(Attributes.MAX_HEALTH, health)
        .add(Attributes.MOVEMENT_SPEED, .12)
        .add(Attributes.FOLLOW_RANGE, 24)
        .add(Attributes.ATTACK_DAMAGE, attack)
        .add(Attributes.KNOCKBACK_RESISTANCE, knock);
  }

  @Override
  public boolean isInWall() {
    return com.taremon.shores.biology.BodyClearance.suffocating(this, p -> false);
  }

  @Override
  protected EntityDimensions getDefaultDimensions(Pose pose) {
    return babyVisual()
        ? EntityDimensions.scalable(
            com.taremon.shores.biology.BabyVisual.of(morph).width(),
            com.taremon.shores.biology.BabyVisual.of(morph).height())
        : super.getDefaultDimensions(pose);
  }

  @Override
  public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
    super.onSyncedDataUpdated(key);
    if (BABY.equals(key)) refreshDimensions();
    if (STATE.equals(key)) visualStateStarted = visualTime;
  }

  @Override
  protected PathNavigation createNavigation(Level l) {
    return new CoastalPathNavigation(this, l);
  }

  @Override
  protected void registerGoals() {}

  @Override
  public float maxUpStep() {
    return 1.0f;
  }

  public boolean larvalDiet() {
    return babyVisual()
        && (pelagicBaby()
            || morph.guild == ShoreGuilds.GASTROPOD && shellId == null && !surfaceSupported());
  }

  public boolean pelagicBaby() {
    return babyVisual()
        && (morph.bivalve() || morph == ShoreMorph.PRAWN)
        && babyDevelopment() < .15
        && shellId == null;
  }

  boolean fullSwimmer() {
    return capabilities()
            .has(com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.SUSTAINED_SWIM)
        || pelagicBaby();
  }

  boolean shortSwimmer() {
    return isInWater() && !surfaceSupported() && !propulsionBlocked()
        || morph == ShoreMorph.HERMIT_CRAB
        || morph.bivalve()
            && Set.of("PANIC_RUN", "SHELL_FLEE", "SEEK_SUBSTRATE", "EXPLORE_SUBSTRATE")
                .contains(state());
  }

  boolean surfaceCrawler() {
    return capabilities()
        .has(com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.CLIMB);
  }

  boolean propulsionBlocked() {
    return paused() || RetractionPhysics.blocksPropulsion(state());
  }

  boolean climbAssist() {
    return !propulsionBlocked() && surfaceCrawler() && horizontalCollision;
  }

  private boolean supportedHoldfast() {
    if (morph != ShoreMorph.RAZOR_LIMPET || !RetractionPhysics.holdsSurface(state())) return false;
    var box = getBoundingBox();
    return level().getBlockCollisions(this, box.move(0, -.03, 0)).iterator().hasNext()
        || level().getBlockCollisions(this, box.move(.03, 0, 0)).iterator().hasNext()
        || level().getBlockCollisions(this, box.move(-.03, 0, 0)).iterator().hasNext()
        || level().getBlockCollisions(this, box.move(0, 0, .03)).iterator().hasNext()
        || level().getBlockCollisions(this, box.move(0, 0, -.03)).iterator().hasNext();
  }

  double verticalSwimAcceleration() {
    return fullSwimmer() ? .040 : shortSwimmer() ? .025 : .006;
  }

  boolean canUseLand() {
    return locomotionModes()
        .contains(com.taremon.anchorlib.biology.locomotion.LocomotionMode.GROUND);
  }

  boolean shoreExitAssist() {
    if (propulsionBlocked() || !isInWater() || !canUseLand() || moveGoal == null) return false;
    BlockPos g = moveGoal;
    return level().getFluidState(g).isEmpty() && level().getBlockState(g.below()).isSolid();
  }

  public int emersionStress() {
    return (int) Math.round(emersionStress);
  }

  public String moistureState() {
    return moistureState;
  }

  public double threatLevel() {
    return threatLevel;
  }

  public long stateAge() {
    return Math.max(0, simulationNow() - stateStart);
  }

  public long animationAge() {
    return Math.max(0, simulationNow() - animationStart);
  }

  public long behaviorCommitRemaining() {
    return Math.max(0, behaviorCommitUntil - simulationNow());
  }

  public double foodInterest() {
    return foodInterest;
  }

  public double shellInterest() {
    return shellInterest;
  }

  public double socialDrive() {
    return socialDrive;
  }

  public double territorialDrive() {
    return territorialDrive;
  }

  public double playDrive() {
    return playDrive;
  }

  public boolean excludedFrom(UUID anchorId, long now) {
    return anchorId != null && anchorId.equals(excludedAnchorId) && now < expelledUntil;
  }

  @Override
  public boolean isInWater() {
    return super.isInWater() && com.taremon.shores.biology.OrganismPhysics.inWater(this);
  }

  @Override
  public boolean isPushedByFluid() {
    return false;
  }

  @Override
  public boolean canDrownInFluidType(net.neoforged.neoforge.fluids.FluidType type) {
    return false;
  }

  @Override
  public boolean removeWhenFarAway(double d) {
    return false;
  }

  private boolean activeLocomotion;

  private void passiveShellTravel() {
    if (isPassenger() || supportedHoldfast()) {
      setDeltaMovement(Vec3.ZERO);
      lastCurrentDrift = Vec3.ZERO;
      return;
    }
    double rate = simulationSpeed();
    var old = getDeltaMovement().subtract(lastCurrentDrift);
    old = new Vec3(old.x, Math.min(0, old.y), old.z);
    var falling = com.taremon.shores.biology.OrganismPhysics.gravityVelocity(this, old, rate);
    var a = anchor();
    var flow =
        a == null || !(level() instanceof ServerLevel l)
            ? com.taremon.anchorlib.environment.FlowVector.ZERO
            : com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
                this,
                a.environment(l),
                com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC);
    var response =
        com.taremon.anchorlib.biology.environment.FlowResponse.evaluate(
            com.taremon.shores.biology.CurrentDrift.traits(false), 0, 0, 0, flow);
    lastCurrentDrift = new Vec3(response.driftX(), response.driftY(), response.driftZ());
    var velocity = falling.add(lastCurrentDrift);
    setDeltaMovement(velocity);
    move(MoverType.SELF, velocity.scale(rate));
  }

  @Override
  public void travel(Vec3 input) {
    activeLocomotion = false;
    if (paused()) {
      setDeltaMovement(Vec3.ZERO);
      return;
    }
    if (com.taremon.shores.ecology.BurrowPose.buried(state()) && surfaceSupported()) {
      navigation.stop();
      setDeltaMovement(Vec3.ZERO);
      xxa = yya = zza = 0;
      return;
    }
    if (com.taremon.shores.biology.RestingMotion.quiet(state())) {
      navigation.stop();
      xxa = yya = zza = 0;
      setSpeed(0);
      input = Vec3.ZERO;
    }
    activeLocomotion =
        com.taremon.shores.biology.ShellLocomotion.effort(
            com.taremon.shores.biology.RestingMotion.quiet(state()),
            propulsionBlocked(),
            input,
            currentSwimming(),
            getSpeed());
    if (isInWater() && shellId != null && !activeLocomotion) {
      passiveShellTravel();
      return;
    }
    if (!isInWater() || !currentDriftEnabled()) lastCurrentDrift = Vec3.ZERO;
    if (isInWater() && currentDriftEnabled()) {
      travelWithCurrent(input);
      return;
    }
    if (isInWater() && propulsionBlocked()) {
      if (supportedHoldfast()) {
        setDeltaMovement(Vec3.ZERO);
        return;
      }
      Vec3 motion = getDeltaMovement();
      var a = anchor();
      var flow =
          a == null || !(level() instanceof ServerLevel l)
              ? com.taremon.anchorlib.environment.FlowVector.ZERO
              : com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
                  this,
                  a.environment(l),
                  com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC);
      double strength = flow.strength();
      if (passiveDriftSatisfied) {
        if (habitat.score() < passiveDriftHabitat - .05) passiveDriftSatisfied = false;
        else flow = com.taremon.anchorlib.environment.FlowVector.ZERO;
      }
      if (strength > 0 && !passiveDriftSatisfied) {
        if (!Double.isFinite(passiveDriftHabitat)) passiveDriftHabitat = habitat.score();
        if (com.taremon.shores.biology.AquaticEffort.driftStop(
            passiveDriftHabitat, habitat.score())) {
          flow = com.taremon.anchorlib.environment.FlowVector.ZERO;
          passiveDriftHabitat = habitat.score();
          passiveDriftSatisfied = true;
          if (!surfaceSupported()) {
            beginEmergence("Current reached habitat +0.05; resume controlled movement");
            forceDecision();
          }
        }
      } else if (!passiveDriftSatisfied) passiveDriftHabitat = Double.NaN;
      setDeltaMovement(
          motion.x * .8 + flow.x() * .55 * simulationSpeed(),
          RetractionPhysics.sinkingVelocity(motion.y) + flow.y() * .55 * simulationSpeed(),
          motion.z * .8 + flow.z() * .55 * simulationSpeed());
      move(MoverType.SELF, getDeltaMovement());
      return;
    }
    if (isInWater()) {
      passiveDriftSatisfied = false;
      passiveDriftHabitat = Double.NaN;
      moveRelative(fullSwimmer() ? .10f : .08f, input);
      move(MoverType.SELF, getDeltaMovement());
      Vec3 motion = getDeltaMovement().scale(fullSwimmer() ? .88 : .82);
      double sink = fullSwimmer() ? 0 : shortSwimmer() ? -.0015 : surfaceCrawler() ? -.010 : -.006;
      if (shoreExitAssist() && horizontalCollision) {
        motion = new Vec3(motion.x * 1.08, Math.max(motion.y, .14), motion.z * 1.08);
        sink = 0;
      } else if (climbAssist()) motion = new Vec3(motion.x, Math.max(motion.y, .075), motion.z);
      setDeltaMovement(motion.add(0, sink, 0));
    } else super.travel(input);
  }

  public EcosystemData.Anchor anchor() {
    return level() instanceof ServerLevel sl
        ? EcosystemData.get(sl).anchors.get(ecosystemId)
        : null;
  }

  public ShellEntity shell() {
    return level() instanceof ServerLevel sl
            && shellId != null
            && sl.getEntity(shellId) instanceof ShellEntity s
        ? s
        : null;
  }

  public ArticulatedBody targetCreature() {
    return level() instanceof ServerLevel sl
            && targetId != null
            && sl.getEntity(targetId) instanceof ArticulatedBody c
            && c.isAlive()
        ? c
        : null;
  }

  public boolean declining() {
    return declineAt > 0;
  }

  public double vulnerability() {
    return age / 24000.0
        + hunger
        + 1000
        - energy
        + 1000
        - happiness
        + (getMaxHealth() - getHealth()) * 100
        + (shell() == null || !shell().complete() ? 300 : 0);
  }

  public void log(String text) {
    if (level().isClientSide) return;
    inspectionHistory.addLast(simulationNow() + " | " + text);
    while (inspectionHistory.size() > 80) inspectionHistory.removeFirst();
    var a = anchor();
    if (a != null) {
      a.log(simulationNow(), label() + " " + text);
      EcosystemData.get((ServerLevel) level()).setDirty();
    }
  }

  public void beginDecline() {
    if (!declining()) {
      declineAt = simulationNow() + TestBalance.NATURAL_DECLINE_TICKS;
      setState("NATURAL_DECLINE", "idle", "Irreversible ecological deterioration");
      log("NATURAL_DECLINE");
    }
  }

  public void forceDecision() {
    nextDecision = 0;
  }

  public void setState(String state, String anim, String why) {
    if (java.util.Set.of("COURTSHIP", "RECEPTIVE", "COURTSHIP_APPROACH").contains(state)) {
      // Publishing the recipient's physical pose must preserve the arbiter's
      // already accepted RECEPTIVE commitment, just as it preserves COURT.
      if (!java.util.Set.of("COURT", "RECEPTIVE").contains(utilityIntent)) {
        pipelineState.accept(null, simulationNow());
        utilityIntent = "COURT";
      }
      if (!state.equals("COURTSHIP_APPROACH")) stop();
      else if (!navigation.isDone() || directPursuitActive()) anim = locomotion();
    } else if (java.util.Set.of("COURT", "RECEPTIVE").contains(utilityIntent)
        && java.util.Set.of("IDLE", "INSEMINATED", "GESTATING").contains(state)) {
      utilityIntent = "";
      pipelineState.accept(null, simulationNow());
      nextDecision = simulationNow() + 1;
    }
    if (RetractionPhysics.blocksPropulsion(state)) stop();
    long now = simulationNow();
    String family = ShoreActionPolicy.family(state),
        key = family + ":" + (targetId == null ? "" : targetId);
    if (!key.equals(actionKey)) {
      actionFamily = family;
      actionKey = key;
      actionStarted = age;
      actionEnergy = energy;
      actionHunger = hunger;
      actionHealth = getHealth();
    }
    if (!state().equals(state)) {
      energy =
          Math.max(
              0,
              energy
                  - com.taremon.shores.ecology.ShelteredRest.activationCost(utilityIntent, state));
      entityData.set(STATE, state);
      stateStart = now;
      log("STATE " + state + " / " + anim + " | " + why);
    }
    if (!animation().equals(anim)) {
      entityData.set(CLIP, entityData.get(CLIP) + 1);
      animationStart = now;
    }
    entityData.set(ANIMATION, anim);
    reason = why;
  }

  private void replay() {
    entityData.set(CLIP, entityData.get(CLIP) + 1);
    animationStart = simulationNow();
  }

  private void commitState(String state, String anim, String why, long ticks) {
    setState(state, anim, why);
    behaviorCommitUntil = Math.max(behaviorCommitUntil, simulationNow() + ticks);
  }

  private double approach(double current, double target, double rise, double fall) {
    double rate = target > current ? rise : fall;
    return Math.max(
        0, Math.min(1, target + (current - target) * Math.pow(1 - rate, sensorPeriods)));
  }

  private String locomotion() {
    if (morph == ShoreMorph.SEA_SLUG && isInWater() && !surfaceSupported()) return "swim";
    return morph.bivalve() ? "foot_walk" : morph.guild == ShoreGuilds.GASTROPOD ? "crawl" : "walk";
  }

  private String retract() {
    return morph == ShoreMorph.HERMIT_CRAB
        ? "retract_into_shell"
        : morph.shrimp() ? "shell_hide" : "retract";
  }

  private String emerge() {
    return morph == ShoreMorph.HERMIT_CRAB
        ? "emerge_from_shell"
        : morph.shrimp() ? "shell_emerge" : "emerge";
  }

  private boolean transitioning() {
    return Set.of(
            "BURROWING",
            "RETRACTING",
            "HOLDFAST_RETRACTING",
            "EMERGING",
            "SHELL_HIDING",
            "SHELL_EMERGING")
        .contains(state());
  }

  private double passiveDriftHabitat = Double.NaN;
  private boolean passiveDriftSatisfied;

  private boolean retracted() {
    return Set.of("RETRACTED", "HOLDFAST_RETRACTED").contains(state());
  }

  private void beginRetraction(String why, boolean holdfast) {
    stop();
    setState(holdfast ? "HOLDFAST_RETRACTING" : "RETRACTING", retract(), why);
  }

  public void exposeByExcavation() {
    beginEmergence("Local ray excavation exposes buried prey");
    forceDecision();
  }

  private void beginEmergence(String why) {
    stop();
    setState("EMERGING", emerge(), why);
  }

  private int behaviorHold() {
    return switch (state()) {
      case "CURIOUS_OPEN" -> TestBalance.CURIOUS_OPEN_BEHAVIOR_TICKS;
      case "SHELL_NESTLE" -> TestBalance.SHELL_NESTLE_BEHAVIOR_TICKS;
      case "TERRITORIAL_DISPLAY" -> TestBalance.TERRITORIAL_DISPLAY_BEHAVIOR_TICKS;
      case "SHELL_SNATCH", "PEARL_REVEAL" -> TestBalance.SHORT_EVENT_BEHAVIOR_TICKS;
      case "SHELL_SWITCH" -> TestBalance.SHELL_SWITCH_BEHAVIOR_TICKS;
      default -> 0;
    };
  }

  private boolean tagged(BlockPos p, String tag) {
    return level()
        .getBlockState(p)
        .is(
            TagKey.create(
                Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("taremon_shores", tag)));
  }

  private boolean substrate(BlockPos p) {
    if (!(level() instanceof ServerLevel sl)) return false;
    var a = anchor();
    double structure =
        a == null
                || !a.grid(sl.dimension().location().toString())
                    .containsWorld(p.getX() + .5, p.getY() + .5, p.getZ() + .5)
            ? 0
            : a.biology.coralStructure(
                a.grid(level().dimension().location().toString())
                    .cellAt(p.getX() + .5, p.getY() + .5, p.getZ() + .5));
    return PhysicalAffordances.allowsSettlement(
            sl, p.below(), PhysicalAffordances.settlement(morph), structure)
        || PhysicalAffordances.allowsSettlement(
            sl, p, PhysicalAffordances.settlement(morph), structure);
  }

  private boolean forage(BlockPos p) {
    var a = anchor();
    if (a == null
        || !a.contains(p.getX() + .5, p.getY() + .5, p.getZ() + .5)
        || !(level() instanceof ServerLevel sl)) return false;
    long key =
        a.grid(level().dimension().location().toString())
            .cellAt(p.getX() + .5, p.getY() + .5, p.getZ() + .5);
    var in = a.spatial(sl).request(key);
    return in != null
        && in.loaded
        && !in.dirty
        && in.aquatic
        && com.taremon.shores.biology.LocalFeeding.available(a.biology, key, morph) > 0;
  }

  /** A real contact meal needs a physical cell, not a completed habitat sensor scan. */
  private com.taremon.shores.biology.CellResources digestionCell() {
    var a=anchor();
    if(paused()||!isAlive()||a==null||a.paused()||!a.contains(this)||!(level() instanceof ServerLevel))return null;
    long key=a.grid(level().dimension().location().toString()).cellAt(getX(),getY(),getZ());
    return a.biology.cell(key);
  }
  private long localFeedingCell() {
    var a = anchor();
    if (paused()
        || !isAlive()
        || a == null
        || a.paused()
        || !a.contains(this)
        || !(level() instanceof ServerLevel sl)) return Long.MIN_VALUE;
    long key = a.grid(level().dimension().location().toString()).cellAt(getX(), getY(), getZ());
    var in = a.spatial(sl).request(key);
    return in == null || !in.loaded || in.dirty || !in.aquatic ? Long.MIN_VALUE : key;
  }

  private double territorialRisk(long key) {
    var a = anchor();
    return a == null ? 0 : a.territories.pressure(key, getX(), getY(), getZ(), getUUID());
  }

  private double payMeal(
      long key, com.taremon.shores.biology.LocalFeeding.Plan plan, double demand) {
    var a = anchor();
    if (a == null || plan == null || energy < plan.energyCost()) return 0;
    var meal =
        com.taremon.shores.biology.LocalFeeding.eat(
            a.biology,
            key,
            plan,
            metabolism.foodDemand(
                demand * com.taremon.shores.biology.BiologyRates.get("animal_ingestion_scale"),
                hungerScore(), .8 * plan.nutrition(), larvalDiet() ? .2 : plan.efficiency()));
    if (meal.mass() > 0) {
      if (!pipelineState.commitment.action().isEmpty()) pipelineSuccess(meal.mass());
      energy = Math.max(0, energy - meal.energyCost());
      double reserveBefore = metabolism.reserve;
      if (larvalDiet()) metabolism.ingest(a.biology.cell(key), meal.mass());
      else metabolism.ingest(a.biology.cell(key), meal.mass(), plan.efficiency());
      if (morph == ShoreMorph.SEA_SLUG
          && plan.food() == com.taremon.shores.biology.LocalFeeding.Food.MACROALGAE)
        slugPhysiology.retainedAlgae(reserveBefore, metabolism.reserve);
      lifeHistory.ingest(meal.mass() * (larvalDiet() ? 1 : plan.efficiency()));
      nutritionCredit += meal.satiation() * 8 * TestBalance.HUNGER_UNITS_PER_FILTER_FOOD;
      int satiation = (int) Math.floor(nutritionCredit);
      nutritionCredit -= satiation;
      hunger = EcologyMath.clamp(hunger - satiation);
      if (hunger < 1000) starvationTicks = 0;
      EcosystemData.get((ServerLevel) level()).setDirty();
      log(
          "LOCAL_MEAL "
              + plan.food()
              + " mass="
              + meal.mass()
              + " nutrition="
              + meal.satiation()
              + " physical energy="
              + meal.energyCost());
    }
    return meal.mass();
  }

  /** Direct debug/material hook: production individual selection is exclusively IntentRegistry. */
  public double consumeLocalBiomass(double demand) {
    long key = localFeedingCell();
    if (key == Long.MIN_VALUE) return 0;
    com.taremon.shores.biology.LocalFeeding.Plan best = null;
    double throughput = -1;
    for (var food : com.taremon.shores.biology.LocalFeeding.Food.values()) {
      var plan = com.taremon.shores.biology.LocalFeeding.plan(morph, larvalDiet(), food);
      if (plan == null
          || com.taremon.shores.biology.LocalFeeding.amount(anchor().biology, key, food) <= 0
          || energy < plan.energyCost()) continue;
      double rate = plan.nutrition() / plan.handlingTicks();
      if (rate > throughput) {
        throughput = rate;
        best = plan;
      }
    }
    return best == null ? 0 : payMeal(key, best, demand);
  }

  private boolean grazeLocal(double demand) {
    long key = localFeedingCell();
    if (key == Long.MIN_VALUE || selectedFood == null) return false;
    var plan = com.taremon.shores.biology.LocalFeeding.plan(morph, larvalDiet(), selectedFood);
    if (plan == null
        || com.taremon.shores.biology.LocalFeeding.amount(anchor().biology, key, selectedFood) <= 0)
      return false;
    String selected = selectedFood.name();
    if (!selected.equals(feedingPlan) || feedingCell != key) {
      feedingPlan = selected;
      feedingCell = key;
      feedingStarted = simulationNow();
    }
    stop();
    setState(
        morph == ShoreMorph.TURBAN_SNAIL || morph == ShoreMorph.SEA_SLUG || babyVisual()
            ? "GRAZE"
            : "FEED",
        morph == ShoreMorph.TURBAN_SNAIL || morph == ShoreMorph.SEA_SLUG || babyVisual()
            ? "graze"
            : "feed",
        "Selected real local " + selected + "; handling " + plan.handlingTicks() + " ticks");
    feedingDemand = demand;
    return true;
  }

  private final com.taremon.anchorlib.biology.locomotion.LocomotionPlanner movementPlanner =
      new com.taremon.anchorlib.biology.locomotion.LocomotionPlanner();

  private boolean go(Vec3 p, double speed) {
    if (p.distanceToSqr(position()) <= .0025) {
      stop();
      return true;
    }
    var targetBlock = BlockPos.containing(p);
    if (!level().hasChunkAt(targetBlock)) {
      stop();
      return false;
    }
    boolean wet = com.taremon.shores.biology.EcosystemWater.water(level(), p.add(0, .05, 0));
    var route =
        movementPlanner.select(
            locomotionModes(),
            com.taremon.anchorlib.biology.locomotion.LocomotionPlanner.Intent.MOVE_TO,
            java.util.List.of(
                new com.taremon.anchorlib.biology.locomotion.LocomotionPlanner.Option(
                    com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC,
                    p,
                    wet,
                    0,
                    "water target"),
                new com.taremon.anchorlib.biology.locomotion.LocomotionPlanner.Option(
                    com.taremon.anchorlib.biology.locomotion.LocomotionMode.GROUND,
                    p,
                    !wet,
                    0,
                    "ground target")));
    if (route.chosen() == null) {
      stop();
      return false;
    }
    directPursuit = null;
    if (!fullSwimmer()
        && p.distanceToSqr(position()) <= 9
        && com.taremon.shores.biology.OrganismPhysics.floorPoint(this, p, 0).isPresent()
        && com.taremon.shores.biology.OrganismObstacles.clear(this, p.subtract(position()))) {
      navigation.stop();
      directPursuit = p;
      moveGoal = BlockPos.containing(p);
      moveControl.setWantedPosition(p.x, p.y, p.z, speed);
      return true;
    }
    if (moveGoal == null || moveGoal.distSqr(BlockPos.containing(p)) > 1 || navigation.isDone()) {
      if (!pathBudget()) return !navigation.isDone();
      boolean routed = navigation.moveTo(p.x, p.y, p.z, speed);
      moveGoal = BlockPos.containing(p);
      Vec3 delta = p.subtract(position());
      if (!routed
          && delta.lengthSqr() <= 9
          && com.taremon.shores.biology.OrganismObstacles.clear(this, delta)) {
        directPursuit = p;
        moveControl.setWantedPosition(p.x, p.y, p.z, speed);
        return true;
      }
      if (!routed) {
        stop();
        return false;
      }
    }
    return true;
  }

  private void stop() {
    navigation.stop();
    moveGoal = null;
    directPursuit = null;
    if (moveControl instanceof CoastalMoveControl control) control.cancel();
  }

  private void migrateLegacyTurbanShell() {
    if (morph != ShoreMorph.TURBAN_SNAIL) return;
    var legacy = shell();
    if (legacy == null
        || !getUUID().equals(legacy.owner)
        || !Set.of("mollusk_shell", "baby_mollusk_shell").contains(legacy.kind())) return;
    legacy.detach();
    shellGrowthTicks = 0;
    shelllessTicks = 24000;
    stop();
    log(
        "LEGACY_TURBAN old shell retained empty with same UUID, mask and quality; new turban shell"
            + " uses normal paid construction");
    EcosystemData.get((ServerLevel) level()).setDirty();
  }

  public void debugCreateShell() {
    if (shellId != null || morph.shell.isEmpty() || pelagicBaby()) return;
    ShellEntity s = ShoreContent.SHELL.get().create(level());
    if (s != null) {
      s.kind(
          lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY && morph.bivalve()
              ? "baby_" + morph.shell
              : lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY
                      && morph.guild == ShoreGuilds.GASTROPOD
                  ? morph == ShoreMorph.MUREX
                      ? com.taremon.shores.genetics.ShellPhenotypes.MUREX.resolve(
                          genetics.genome(), true)
                      : com.taremon.shores.genetics.ShellPhenotypes.TURBAN_SNAIL.resolve(
                          genetics.genome(), true)
                  : morph == ShoreMorph.MUREX
                      ? com.taremon.shores.genetics.ShellPhenotypes.MUREX.resolve(
                          genetics.genome(), false)
                      : morph.shell);
      s.persistPhenotype(genetics.genome().phenotype());
      s.setPos(position());
      if (!level().addFreshEntity(s)) {
        log("SHELL_CREATION_FAILED");
        return;
      }
      s.attach(this);
      log("SHELL_CREATED " + s.getUUID());
    }
  }

  public void dropShell() {
    ShellEntity s = shell();
    if (s != null) {
      s.detach();
      log("SHELL_DROPPED " + s.getUUID());
    }
    shelllessTicks = 0;
  }

  public void setPearl(int p) {
    pearlProgress = Math.max(0, Math.min(8400, p));
    entityData.set(PEARL, pearlProgress);
  }

  public String growthStatus() {
    if (morph.shell.isEmpty()) return "This species acquires shells or has no shell";
    if (paused()) return "Paused";
    if (declining()) return "Age-related senescence; construction stopped";
    if (shell() != null && shell().complete()) return "Shell complete";
    if (anchor() == null) return "No Ecosystem Anchor";
    if (morph.bivalve()) {
      if (!environmentMoisture().available()) return "Environmental sample unavailable";
      if (environmentMoisture().value() < PhysicalModel.FILTER_THRESHOLD)
        return "Waiting for moisture >= 0.90";
      if (!substrateValid) return "Waiting for compatible substrate";
      if (pelagicBaby())
        return "Larva feeding to reach settlement development 0.15; juvenile shell follows";
      if (!actualFiltering()) return "Filtering interrupted by current behavior";
      var a = anchor();
      if (a != null && level() instanceof ServerLevel sl) {
        var cell =
            a.biology.cached(
                a.grid(sl.dimension().location().toString()).cellAt(getX(), getY(), getZ()));
        if (cell == null || !cell.known || !cell.aquatic)
          return "Waiting for loaded aquatic resource sample";
        if (shell() != null && cell.abiotic + 1e-12 < shell().nextGrowthFragments(1) * .002)
          return "Waiting for local AbioticMass minerals";
      }
      if (hunger >= TestBalance.GROWTH_HUNGER) return "Too hungry to construct";
      if (energy < TestBalance.GROWTH_ENERGY) return "Recovering energy before construction";
      return "Accumulating paid filtering time: " + Math.round(shellGrowthTicks) + " / 80";
    }
    if (hunger >= TestBalance.GROWTH_HUNGER)
      return "Needs food before construction";
    if (energy < TestBalance.GROWTH_ENERGY)
      return "Needs energy before construction";
    return "Construction progresses during safe needs cycles";
  }

  public ScalarValue environmentMoisture() {
    var a = anchor();
    return a != null && a.contains(this) && level() instanceof ServerLevel sl
        ? a.environment(sl).moisture(getX(), getY(), getZ())
        : ScalarValue.UNAVAILABLE;
  }

  public ScalarValue marofygna() {
    var a = anchor();
    if (a == null || !a.contains(this)) return ScalarValue.UNAVAILABLE;
    var m = environmentMoisture();
    if (!m.available()) return ScalarValue.UNAVAILABLE;
    long key = a.grid(level().dimension().location().toString()).cellAt(getX(), getY(), getZ());
    return ScalarValue.available(
        m.value() >= PhysicalModel.FILTER_THRESHOLD
            ? com.taremon.shores.biology.CellResources.normalize(
                com.taremon.shores.biology.LocalFeeding.available(a.biology, key, morph))
            : 0);
  }

  private static final Set<String> UPRIGHT_MUSSEL_STATES =
      Set.of(
          "FILTERING", "BUILD_SHELL", "REST_FILTERING", "RETRACTING", "RETRACTED",
          "EMERGING", "FOODLESS_GAPE", "CURIOUS_OPEN");

  private static final Set<String> FILTERING_STATES =
      Set.of(
          "FILTERING",
          "BUILD_SHELL",
          "BURIED",
          "BURIED_FILTERING",
          "CURIOUS_OPEN",
          "FOODLESS_GAPE",
          "PEARL_REVEAL");

  public boolean actualFiltering() {
    if (!morph.bivalve()
        || paused()
        || declining()
        || !substrateValid && !canBurrow()
        || !FILTERING_STATES.contains(state())) return false;
    var moisture = environmentMoisture();
    return moisture.available() && moisture.value() >= PhysicalModel.FILTER_THRESHOLD;
  }

  private void tickEmersion(long now) {
    var moisture = environmentMoisture();
    boolean physicallyWet = com.taremon.shores.biology.OrganismPhysics.inWater(this);
    if (!moisture.available() && !morph.shrimp()) {
      moistureState = "ENVIRONMENT_UNAVAILABLE";
      return;
    }
    var tolerance = MoistureTolerance.of(morph);
    double measured = moisture.available() ? moisture.value() : 0;
    double deficit = tolerance.exposure(morph, physicallyWet, measured);
    moistureState = deficit == 0 ? "SATURATED" : measured > .5 ? "MOIST" : "DRY";
    if (deficit == 0)
      emersionStress =
          Math.max(0, emersionStress - TestBalance.EMERSION_RECOVERY_PER_SECOND * sensorPeriods);
    else
      emersionStress =
          Math.min(
              TestBalance.EMERSION_MAX,
              emersionStress
                  + sensorPeriods
                      * tolerance.dryRate()
                      * deficit
                      * (shell() != null ? tolerance.shelteredMultiplier() : 1));
    if (emersionStress >= TestBalance.EMERSION_MAX
        && SimulationClock.intervals(previousSensorTime, now, TestBalance.EMERSION_DAMAGE_INTERVAL)
            > 0) hurt(damageSources().dryOut(), 1);
  }

  private long slugLastBite;
  private ModularBody cachedAnemone;
  private long anemoneScanAt = Long.MIN_VALUE;

  private Vec3 nearestAnemonePoint(ModularBody cn) {
    Vec3 best = cn.position();
    double distance = position().distanceToSqr(best);
    for (var node : cn.cycle.colony.nodes) {
      Vec3 point =
          cn.localPoint(node.dx16() / 16., node.dy16() / 16. + .2, node.dz16() / 16.)
              .add(cn.position());
      double d = position().distanceToSqr(point);
      if (d < distance) {
        distance = d;
        best = point;
      }
    }
    return best;
  }

  public ModularBody nearbyAnemone() {
    if (morph != ShoreMorph.SEA_SLUG || level().isClientSide) return null;
    long world = level().getGameTime();
    if (world >= anemoneScanAt) {
      anemoneScanAt = world + 20;
      cachedAnemone = null;
      for (var cn :
          level()
              .getEntitiesOfClass(
                  ModularBody.class,
                  getBoundingBox().inflate(1),
                  c ->
                      !c.isRemoved()
                          && c.morph() == CnidarianMorph.ANEMONE
                          && !c.mobile()
                          && java.util.Objects.equals(c.anchorId(), ecosystemId))) {
        if (position().distanceToSqr(nearestAnemonePoint(cn)) <= 1 && hasLineOfSight(cn)) {
          cachedAnemone = cn;
          break;
        }
      }
    }
    return cachedAnemone != null
            && !cachedAnemone.isRemoved()
            && position().distanceToSqr(nearestAnemonePoint(cachedAnemone)) <= 1
        ? cachedAnemone
        : null;
  }

  public boolean seaSlugCamouflaged() {
    return morph == ShoreMorph.SEA_SLUG
        && state().equals("CAMOUFLAGE")
        && getDeltaMovement().lengthSqr() < .0001
        && nearbyAnemone() != null;
  }

  private void tickSlugPhotosynthesis(EcosystemData.Anchor a) {
    if (morph != ShoreMorph.SEA_SLUG
        || a == null
        || !a.contains(this)
        || !(level() instanceof ServerLevel sl)) return;
    long key = localFeedingCell();
    if (key == Long.MIN_VALUE) return;
    var cell = a.biology.cached(key);
    var light = a.environment(sl).light(key, false);
    if (cell == null || !cell.known || !light.available()) return;
    double made =
        slugPhysiology.photosynthesize(
            cell,
            metabolism,
            light.value(),
            sensorPeriods * 20,
            Set.of("REST", "RECOVER", "BABY_REST", "LARVAL_REST").contains(state()));
    nutritionCredit += made * TestBalance.HUNGER_UNITS_PER_FILTER_FOOD;
    int satiation = (int) Math.floor(nutritionCredit);
    nutritionCredit -= satiation;
    hunger = Math.max(0, hunger - satiation);
  }

  private void tickRespiration(EcosystemData.Anchor a, long now) {
    if (a == null || !a.contains(this) || !(level() instanceof ServerLevel sl) || !isInWater())
      return;
    var grid = a.grid(level().dimension().location().toString());
    long key = grid.cellAt(getX(), getY(), getZ());
    var c = a.biology.cached(key);
    var in = a.spatial(sl).cached(key);
    if (c == null || in == null || !in.loaded || in.dirty || !c.oxygenKnown) return;
    double ticks = sensorPeriods * 20;
    var p = com.taremon.shores.biology.AnimalPhysiology.of(morph.name());
    double day = com.taremon.shores.biology.AnimalPhysiology.day(a),
        deficit =
            com.taremon.shores.biology.AnimalPhysiology.deficit(
                p, c.oxygen, genetics.profile().oxygenTolerance());
    metabolism.respire(
        c,
        getMaxHealth() * (babyVisual() ? .25 : 1),
        ticks
            / genetics.profile().metabolism()
            * com.taremon.shores.biology.AnimalPhysiology.maintenance(
                p,
                hunger / 1000.,
                com.taremon.shores.biology.AnimalPhysiology.resting(state()),
                deficit));
    hypoxiaStress =
        com.taremon.shores.biology.AnimalPhysiology.exposure(hypoxiaStress, ticks, deficit);
    lastRespiratoryDeficit = deficit;
    if (deficit > 0) {
      energy = EcologyMath.clamp(energy - (int) Math.ceil(ticks * deficit * .15));
      happiness = EcologyMath.clamp(happiness - (int) Math.ceil(ticks * deficit * .06));
    }
    if (hypoxiaStress >= day * p.anoxiaGraceDays() * genetics.profile().resilience()
        && SimulationClock.intervals(previousSensorTime, now, 200) > 0)
      hurt(damageSources().drown(), 1);
  }

  private double threatDecay() {
    return .96 - .11 * genetics.profile().riskTolerance();
  }

  private void rememberThreat(LivingEntity attacker, double strength) {
    if (threatCue.threat(attacker.getUUID(), simulationNow())) {
      startleEvents++;
      presentation(com.taremon.shores.ecology.AnimationCue.STARTLE);
    }
    if (pendingShell != null && morph == ShoreMorph.HERMIT_CRAB) {
      inspectedShell = pendingShell;
      pendingShell = null;
      lastInspection = simulationNow();
      setState(
          "IDLE", "idle", "Shell exchange cancelled by actual threat; original shell retained");
    }
    rememberedThreat = attacker.getUUID();
    lastThreatPosition = attacker.position();
    threatLevel = Math.max(threatLevel, strength);
    forceDecision();
  }

  private LivingEntity rememberedThreatEntity() {
    if (!(level() instanceof ServerLevel sl) || rememberedThreat == null) return null;
    Entity e = sl.getEntity(rememberedThreat);
    return e instanceof LivingEntity l && l.isAlive() ? l : null;
  }

  private Vec3 rememberedThreatPosition() {
    LivingEntity e = rememberedThreatEntity();
    if (e != null && com.taremon.shores.biology.AnimalPerception.sees(this, e, 8)) {
      lastThreatPosition = e.position();
      return lastThreatPosition;
    }
    return lastThreatPosition;
  }

  private boolean threatActive() {
    return threatLevel >= TestBalance.THREAT_EXIT && rememberedThreatPosition() != null;
  }

  private void tickThreatMemory() {
    threatLevel *= Math.pow(threatDecay(), sensorPeriods);
    // Decay remembered danger, not a still-valid observation of the same visible
    // animal. Otherwise a fear sample just above THREAT_EXIT flickers below it
    // between captures, invalidating refuge despite uninterrupted perception.
    if (simulationNow() < entitySenseAt)
      for (var perceived : perceivedThreats)
        if (perceived.animal().isAlive() && perceived.animal().level() == level()
            && com.taremon.shores.biology.AnimalPerception.sees(this, perceived.animal(), 8))
          threatLevel = Math.max(threatLevel, perceived.fear());
    if (threatLevel < .01) {
      threatLevel = 0;
      rememberedThreat = null;
      lastThreatPosition = null;
      threatCue.calm();
    }
  }

  private void tickBehaviorDrives(EcosystemData.Anchor a) {
    double foodTarget = hunger / 1000.0;
    double shellTarget = 0;
    if (morph == ShoreMorph.HERMIT_CRAB) {
      ShellEntity s = shell();
      shellTarget = s == null ? 1.0 : Math.max(0, (700 - s.quality()) / 700.0);
    } else if (morph.guild == ShoreGuilds.GASTROPOD && !morph.shell.isEmpty() && shell() == null)
      shellTarget = .65;
    boolean nearbyPeers =
        a != null
            && level()
                .getEntitiesOfClass(
                    ArticulatedBody.class,
                    getBoundingBox().inflate(6),
                    c ->
                        c != this
                            && c.isAlive()
                            && a.id.equals(c.anchorId())
                            && c.morph.guild == morph.guild
                            && distanceToSqr(c) <= 36)
                .stream()
                .anyMatch(c -> com.taremon.shores.biology.AnimalPerception.sees(this, c, 6));
    double socialTarget = !nearbyPeers ? .45 : .08;
    double territorialTarget =
        morph.territorialShrimp() && a != null && territorialIntrusion() ? .90 : .05;
    territorialTarget *= .5 + .5 * genetics.profile().riskTolerance();
    double playTarget =
        morph.shrimp()
            ? Math.max(0, (650 - happiness) / 650.0)
                * Math.max(0, (energy - 250) / 750.0)
                * Math.max(0, (800 - hunger) / 800.0)
            : 0;

    foodInterest = approach(foodInterest, foodTarget, .35, .16);
    shellInterest = approach(shellInterest, shellTarget, .30, .12);
    socialDrive = approach(socialDrive, socialTarget, .18, .10);
    territorialDrive = approach(territorialDrive, territorialTarget, .30, .12);
    playDrive = approach(playDrive, playTarget, .20, .12);
  }

  private BlockPos nearbyWater() {
    BlockPos here = blockPosition();
    for (int radius = 1; radius <= 6; radius++)
      for (int dy = -3; dy <= 1; dy++)
        for (int x = -radius; x <= radius; x++)
          for (int z = -radius; z <= radius; z++) {
            if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
            BlockPos q = here.offset(x, dy, z);
            if (!level().hasChunkAt(q)) continue;
            var at = Vec3.atBottomCenterOf(q);
            if (com.taremon.shores.biology.EcosystemWater.water(level(), at.add(0, .12, 0))
                && level().noCollision(this, getBoundingBox().move(at.subtract(position()))))
              return q;
          }
    return null;
  }

  private boolean handleEmersionBehavior() {
    var moisture = environmentMoisture();
    if (!moisture.available() && !morph.shrimp()
        || MoistureTolerance.of(morph)
                .exposure(
                    morph,
                    com.taremon.shores.biology.OrganismPhysics.inWater(this),
                    moisture.available() ? moisture.value() : 0)
            == 0
        || emersionStress < 150) return false;
    BlockPos water = nearbyWater();
    if (state().equals("BURIED") && water != null && emersionStress >= 350) {
      beginEmergence("Emersion stress requires leaving the buried refuge before seeking water");
      return true;
    }
    if (emersionStress >= 600) {
      if (water != null) {
        go(Vec3.atCenterOf(water), morph == ShoreMorph.HERMIT_CRAB || morph.shrimp() ? 1.0 : .55);
        setState("SEEK_WATER", locomotion(), "High emersion stress: actively returning to water");
      } else if (morph.bivalve()) {
        if (!retracted() && !transitioning() && !state().equals("BURIED"))
          beginRetraction(
              "High emersion stress; no reachable wet refuge sampled",
              morph == ShoreMorph.RAZOR_LIMPET);
        else stop();
      } else {
        stop();
        setState("EMERSION_REST", "idle", "High emersion stress; no reachable wet refuge sampled");
      }
      return true;
    }
    if (emersionStress >= 350) {
      if (water != null
          && optionalAction(
              "SEEK_MOISTURE",
              com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENVIRONMENT,
              1,
              emersionStress / 600.,
              .1,
              threatLevel,
              0)) {
        go(Vec3.atCenterOf(water), .55);
        setState("SEEK_MOISTURE", locomotion(), "Moderate emersion stress: prefer nearby water");
      } else if (morph.bivalve()) {
        if (!retracted() && !transitioning() && !state().equals("BURIED"))
          beginRetraction(
              "Moderate emersion stress: reduce exposed soft tissue",
              morph == ShoreMorph.RAZOR_LIMPET);
        else stop();
      } else {
        stop();
        setState("EMERSION_REST", "idle", "Moderate emersion stress: reduce activity");
      }
      return true;
    }
    if (water != null
        && optionalAction(
            "MOISTURE_AWARE",
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENVIRONMENT,
            1,
            emersionStress / 600.,
            .1,
            threatLevel,
            0)) {
      go(Vec3.atCenterOf(water), .45);
      setState(
          "MOISTURE_AWARE", locomotion(), "Early emersion stress: mild preference for moisture");
      return true;
    }
    return false;
  }

  @Override
  public void tick() {
    if (level().isClientSide) {
      previousUprightVisual = uprightVisual;
      double speed = paused() ? 0 : simulationSpeed();
      visualTime += speed;
      uprightVisual =
          Math.max(0, Math.min(1, uprightVisual + (upright() ? .08f : -.08f) * (float) speed));
      super.tick();
      return;
    }
    if (!isPassenger() && isNoGravity()) setNoGravity(false);
    ensureReadableId();
    if (mobile() && !isPassenger() && burial() == 0 && (tickCount <= 1 || tickCount % 20 == 0)) {
      var owner = anchor();
      if (owner != null && !owner.paused() && owner.clock.deltaUnits() > 0)
        com.taremon.shores.biology.BodyClearance.recover(
            this,
            b -> owner.contains(b.minX, b.minY, b.minZ) && owner.contains(b.maxX, b.maxY, b.maxZ));
    }
    long world = level().getGameTime();
    var data = EcosystemData.get((ServerLevel) level());
    var a =
        (tickCount == 0 || SimulationWorkGate.maintenance(world, getUUID(), 20))
            ? data.register(this)
            : anchor();
    boolean pause = debugPaused || a != null && (a.paused() || a.clock.deltaUnits() == 0);
    entityData.set(PAUSED, pause);
    entityData.set(SIMULATION_SPEED, pause ? 0f : (float) (a == null ? 1 : a.clock.speed()));
    if (pause) {
      navigation.stop();
      directPursuit = null;
      setDeltaMovement(Vec3.ZERO);
    }
    super.tick();
    if (!isAlive()) return;
    if (tickCount == 1) {
      getAttribute(Attributes.MAX_HEALTH).setBaseValue(healthFor(morph));
      setHealth(Math.min(getHealth(), getMaxHealth()));
      lastSensorTime = simulationNow();
      nextDecision =
          Math.max(nextDecision, simulationTime.after(SimulationClock.phase(getUUID(), 20)));
    }
    boolean maintenance = tickCount == 1 || SimulationWorkGate.maintenance(world, getUUID(), 20);
    if (maintenance) migrateLegacyTurbanShell();
    if (maintenance && shellId != null) {
      if (shell() != null) missingShellTicks = 0;
      else if (!(morph.guild == ShoreGuilds.GASTROPOD) && (missingShellTicks += 20) >= 200) {
        ShellEntity recovered =
            level()
                .getEntitiesOfClass(
                    ShellEntity.class,
                    getBoundingBox().inflate(16),
                    sh -> getUUID().equals(sh.owner) && sh.spongeId == null)
                .stream()
                .findFirst()
                .orElse(null);
        if (recovered != null) recovered.attach(this);
        else {
          log("MISSING_SHELL_REFERENCE_CLEARED " + shellId);
          shellId = null;
        }
        missingShellTicks = 0;
      }
    }
    if (maintenance
        && morph.guild == ShoreGuilds.GASTROPOD
        && lifeHistory.stage() == AnimalLifeHistory.AgeStage.ADULT
        && shell() != null
        && shell().kind().startsWith("baby_")
        && !maturationTransaction.committed()) {
      if (prepareMaturation()) {
        shelllessTicks = 24000;
        log("LEGACY_MATURATION repaired physical baby shell abandonment");
      }
    }
    if (maintenance) entityData.set(BABY_DEVELOPMENT, (float) lifeHistory.development());
    if (maintenance)
      entityData.set(
          VISUAL_PHENOTYPE,
          com.taremon.shores.genetics.PhenotypeCatalog.index(
              genetics.genome().phenotype(),
              (morph == ShoreMorph.SEA_SLUG || morph == ShoreMorph.HERMIT_CRAB) ? 26 : 4));
    if (maintenance && debugPhenotypeOverride >= 0)
      entityData.set(VISUAL_PHENOTYPE, debugPhenotypeOverride);
    if (maintenance) entityData.set(BABY, lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY);
    if (maintenance) entityData.set(COMPLETE_SHELL, shell() != null && shell().complete());
    simulationDelta = simulationTime.advance(pause ? 0 : a == null ? 2 : a.clock.deltaUnits());
    long now = simulationNow();
    if (pause) {
      lastSensorTime = now;
      return;
    }
    if (com.taremon.shores.ecology.BurrowPose.buried(state()) && !canBurrow()) {
      stop();
      entityData.set(BURIAL, 0f);
      setState(
          "SEEK_SUBSTRATE",
          locomotion(),
          "Sediment contact lost; expose body and settle using gravity");
      forceDecision();
    }
    float targetBurial =
        com.taremon.shores.ecology.BurrowPose.buried(state()) && canBurrow() ? 1 : 0;
    entityData.set(
        BURIAL,
        Math.max(
            0,
            Math.min(
                1,
                burial()
                    + (targetBurial > burial() ? 1f / 24f : targetBurial < burial() ? -1f / 18f : 0)
                        * simulationDelta)));
    entityData.set(
        UPRIGHT,
        morph == ShoreMorph.MUSSEL
            && shell() != null
            && substrate(blockPosition())
            && surfaceSupported()
            && burial() == 0
            && UPRIGHT_MUSSEL_STATES.contains(state()));
    if (morph.shrimp())
      setBoundingBox(
          com.taremon.shores.biology.ShrimpBodyBounds.at(
              morph, babyVisual(), position(), getYRot()));
    long beforeAge = age;
    age += simulationDelta;
    if (shellId == null) shelllessTicks += simulationDelta;
    if (home == null) home = blockPosition();
    if (declining()) {
      stop();
      if (now >= declineAt) hurt(damageSources().generic(), 100);
      return;
    }
    if (maintenance && a != null && morph.territorialShrimp()) {
      if (!territory.owner.equals(getUUID())) territory = new TerritoryDescriptor(getUUID());
      if (territoryYieldUntil > 0 && now >= territoryYieldUntil) {
        territoryYieldUntil = 0;
        home = blockPosition();
      }
      if (lifeHistory.stage() == AnimalLifeHistory.AgeStage.ADULT
          && a.contains(this)
          && now >= territoryYieldUntil) {
        var center = territoryCenter();
        territory.x = center.getX() + .5;
        territory.y = center.getY() + .5;
        territory.z = center.getZ() + .5;
        territory.strength = Math.max(territorialDrive, territory.broodRisk * .7);
        territory.commitment = territorialState() ? 1 : 0;
        a.territories.update(territory, a.pos.getX(), a.pos.getY(), a.pos.getZ());
      } else a.territories.remove(getUUID());
    }
    if (maintenance) {
      sensorPeriods = Math.max(0, now - lastSensorTime) / 20.0;
      previousSensorTime = lastSensorTime;
      lastSensorTime = now;
      substrateValid = !morph.bivalve() || substrate(blockPosition());
      tickEmersion(now);
      tickRespiration(a, now);
      tickSlugPhotosynthesis(a);
      sampleHabitat(a);
      if (morph.shrimp()) updateFamilyColony(a, now);
      if (hunger < 500
          && energy > 600
          && metabolism.reserve > .01
          && getHealth() < getMaxHealth()) {
        float recovery =
            (float)
                Math.min(
                    getMaxHealth() - getHealth(),
                    sensorPeriods * 20 * .0002 * genetics.profile().recovery());
        double paid = Math.min(metabolism.reserve, recovery * .1);
        metabolism.reserve -= paid;
        bodyMass = bodyMass() + paid;
        heal((float) (paid / .1));
      }
      tickThreatMemory();
      tickBehaviorDrives(a);
    }
    boolean inScene = coordinatedScene.tick(this, simulationDelta) || followAttachedYoung();
    if (actualFiltering() && a != null && a.contains(this)) {
      filterTicks += simulationDelta;
      boolean producing =
          morph == ShoreMorph.OYSTER
              && shell() != null
              && shell().complete()
              && pearlProgress < 8400;
      foodDemand +=
          simulationDelta
              * (producing ? 6 : morph.food)
              / 100.0
              * com.taremon.shores.biology.BiologyRates.get("animal_ingestion_scale")
              * Math.max(.1, Math.min(1, hunger / 150.0));
      if (producing) productionTicks += simulationDelta;
    }
    if (morph.bivalve()) {
      if (threatActive()) bivalveDangerTicks += simulationDelta;
      else {
        bivalveDangerTicks = 0;
        failedEscapePaths = 0;
      }
    }
    // Paid gestation continues while a coordinated interaction controls pose and action execution.
    if (simulationDelta > 0 && !(getVehicle() instanceof FlightBody) && reproduction.fertilized)
      reproduction.gestation += simulationDelta;
    if (!inScene && simulationDelta > 0 && !(getVehicle() instanceof FlightBody)) {
      if (reproduction.fertilized
          && (java.util.Set.of("COURTSHIP", "RECEPTIVE").contains(state())
              || state().equals("INSEMINATED") && stateAge() >= 40))
        setState(
            "GESTATING",
            "idle",
            "Paid internal brood developing independently of current activity");
      tickTransitions(now);
      com.taremon.shores.biology.AnimalBehavior.pulse(
          this,
          this,
          moveGoal == null ? null : Vec3.atCenterOf(moveGoal),
          .5,
          () -> {
            tickHandling(now);
            if (pipelineState.brain.motorActive()) tickActions(now);
          },
          this::releaseBehavior);
    }
    if (SimulationClock.intervals(beforeAge, age, 100) > 0) needs();
    tickStarvation();
    if (!isAlive()) return;
    if (lifeHistory.advance(
        simulationDelta,
        age,
        hunger / 1000.,
        energy / 1000.,
        getHealth() / getMaxHealth(),
        threatLevel,
        genetics.profile(),
        ShoreSpeciesProfiles.of(morph).maturationTicks(),
        this::prepareMaturation)) {
      if (morph.guild == ShoreGuilds.GASTROPOD) {
        shelllessTicks = 24000;
        shellGrowthTicks = 0;
      }
      entityData.set(BABY, false);
      log(
          "MATURATION BABY -> ADULT; gastropod baby shell abandoned, new adult construction starts"
              + " empty");
    }
    if (simulationTime.crossed(20) > 0
        && !actionFamily.isEmpty()
        && getDeltaMovement().lengthSqr() > .00001
        && activeLocomotion) {
      double landCost = com.taremon.shores.biology.EmersionLocomotion.cost(morph, isInWater());
      hunger = EcologyMath.clamp(hunger + (int) landCost);
      energy = Math.max(0, energy - locomotionEnergyCost());
      if (landCost > 1 && a != null && a.contains(this)) {
        long key = a.grid(level().dimension().location().toString()).cellAt(getX(), getY(), getZ());
        metabolism.expendInAir(
            a.biology.cell(key),
            getMaxHealth() * (babyVisual() ? .25 : 1),
            20 * (landCost - 1) / genetics.profile().metabolism());
      }
    }
    if (getVehicle() instanceof FlightBody) {
      stop();
      setState(
          "CAPTURED_BEAK",
          "idle",
          "Physically carried by a gull; ordinary gravity resumes on release");
    }
    happiness =
        wellbeing.sample(
            hunger,
            energy,
            happiness,
            threatLevel,
            habitat.limiting().equals("unavailable") ? -1 : habitat.score());
    if (!inScene
        && !(getVehicle() instanceof FlightBody)
        && now >= nextDecision
        && decisionGate.allow(world, 10)) {
      nextDecision = now + (pipelineState.commitment.action().isEmpty() ? 40 : 20);
      decisionPasses++;
      decisionPassWorld = world;
      decide(a, now);
    }
  }

  private void tickStarvation() {
    if (!com.taremon.shores.biology.AnimalPhysiology.depleted(metabolism.reserve)) {
      starvationTicks = 0;
      return;
    }
    starvationTicks += simulationDelta;
    double interval =
        com.taremon.shores.biology.AnimalPhysiology.day(anchor())
            * com.taremon.shores.biology.AnimalPhysiology.of(morph.name()).depletedDays()
            * genetics.profile().resilience();
    if (starvationTicks >= interval) {
      int damage = (int) (starvationTicks / interval);
      starvationTicks -= (int) (damage * interval);
      hurt(damageSources().starve(), damage);
    }
  }

  public void receiveNutrition(double food, double ratio) {
    receiveNutrition(food, ratio, food, food * .2, true);
  }

  public void receiveNutrition(
      double food, double ratio, double nutrition, double assimilable, boolean larval) {
    if (!isAlive() || paused() || filterTicks == 0) return;
    if (food > 0) {
      lifeHistory.ingest(larval ? food : assimilable);
      var a = anchor();
      if (a != null && a.contains(this)) {
        var local =
            a.biology.cell(
                a.grid(level().dimension().location().toString()).cellAt(getX(), getY(), getZ()));
        if (larval) metabolism.ingest(local, food);
        else metabolism.ingest(local, food, assimilable / food);
      }
      nutritionCredit += nutrition * 8 * TestBalance.HUNGER_UNITS_PER_FILTER_FOOD;
      int n = (int) Math.floor(nutritionCredit);
      nutritionCredit -= n;
      hunger = EcologyMath.clamp(hunger - n);
      if (hunger < 1000) starvationTicks = 0;
      nutritionTicks += filterTicks;
      foodlessTicks = 0;
      if (nutritionTicks >= 100) entityData.set(GAPE, false);
    } else {
      nutritionTicks = 0;
      foodlessTicks += filterTicks;
      if (morph == ShoreMorph.MUSSEL)
        entityData.set(GAPE, BivalveBehavior.starvationGape(hunger, foodlessTicks));
    }
    if (morph == ShoreMorph.OYSTER
        && ratio >= .999
        && shell() != null
        && shell().complete()
        && productionTicks > 0
        && pearlProgress < 8400) {
      setPearl(pearlProgress + productionTicks);
      if (pearlProgress == 8400) {
        setState(
            "PEARL_REVEAL",
            "pearl_reveal",
            "8400 active, fully nourished production ticks completed");
        log("PEARL_COMPLETED");
      }
    }
    if (food > 0) {
      if (!pipelineState.commitment.action().isEmpty()) pipelineSuccess(food);
      shellGrowthTicks = GrowthProgress.credit(shellGrowthTicks, filterTicks, ratio);
      if (GrowthProgress.ready(shellGrowthTicks, 80)
          && ConstructionRules.canBuild(hunger, energy)) {
        debugCreateShell();
        if (shell() != null && !shell().complete()) {
          int cycles =
              Math.max(1, Math.min((filterTicks + 99) / 100, (int) (shellGrowthTicks / 80)));
          cycles =
              Math.min(
                  cycles,
                  Math.min(
                      1 + Math.max(0, (energy - TestBalance.GROWTH_ENERGY) / 18),
                      1 + Math.max(0, (TestBalance.GROWTH_HUNGER - 1 - hunger) / 8)));
          if (shell().growWithMinerals(this, cycles)) {
            log("SHELL_GROWTH " + shell().step() + " / " + shell().total());
            shellGrowthTicks -= 80 * cycles;
            hunger = EcologyMath.clamp(hunger + 8 * cycles);
            energy = Math.max(0, energy - 18 * cycles);
          }
        }
      }
    }
  }

  private void needs() {
    if (age >= ShoreSpeciesProfiles.of(morph).lifespan(genetics.profile())) beginDecline();
    var profile = com.taremon.shores.biology.AnimalPhysiology.of(morph.name());
    double satietyFactor =
        morph.bivalve() && !babyVisual() && shell() != null && shell().complete() ? .25 : 1;
    hungerPhysiologyCredit +=
        1000
            * com.taremon.shores.biology.AnimalPhysiology.hunger(
                profile,
                100,
                com.taremon.shores.biology.AnimalPhysiology.day(anchor()),
                genetics.profile().metabolism())
            * satietyFactor;
    int h = (int) hungerPhysiologyCredit;
    hungerPhysiologyCredit -= h;
    hunger = EcologyMath.clamp(hunger + h);
    int delta =
        switch (state()) {
          case "SHELL_PLAY" -> 0;
          case "SLEEP" -> 25;
          case "ACTION_RECOVERY",
                  "EXPLORATION_REST",
                  "REST_FILTERING",
                  "BURIED_REST",
                  "REST",
                  "RECOVER",
                  "BABY_RECOVER",
                  "BABY_REST",
                  "LARVAL_REST",
                  "RETRACTED",
                  "HOLDFAST_RETRACTED" ->
              morph == ShoreMorph.HERMIT_CRAB ? 25 : 20;
          case "FLEE", "PANIC_RUN", "SHELL_FLEE", "ESCAPE" ->
              morph == ShoreMorph.HERMIT_CRAB ? -15 : -12;
          case "BONDED_FOLLOW" -> -10;
          case "REGULATORY_HUNT", "FEEDING_HUNT", "DEFEND_OYSTER", "TERRITORIAL_CHASE" -> -8;
          case "DRILLING", "FEED" -> -8;
          case "FORAGE" -> -4;
          case "APPROACH_PREY" -> -5;
          case "PATROL" -> -3;
          default -> navigation.isDone() ? -1 : morph.bivalve() ? -2 : -3;
        };
    energy = EcologyMath.clamp(energy + delta * 2);
    happiness = wellbeing.comfort(happiness, hunger, energy,
        com.taremon.shores.biology.HabitatSeeking.navigation(habitat), 100,
        com.taremon.shores.biology.AnimalPhysiology.day(anchor()));
    if (morph.shrimp()
        && delta > 0
        && familyColony.comfortable(position(), anchor() == null ? 0 : anchor().clock.now()))
      energy = EcologyMath.clamp(energy + familyColony.restBonus(100, delta * 2 / 100.));
    if (hunger >= 950
        || morph == ShoreMorph.HERMIT_CRAB
            && (shell() == null
                || 1
                        - shell().voxels.presentCount(shell().step())
                            / (double) Math.max(1, shell().total())
                    >= .65
                || shell().step() / (double) Math.max(1, shell().total()) <= .45))
      happiness = EcologyMath.clamp(happiness - 2);
    if (state().equals("SHELL_PLAY")) {
      happiness = EcologyMath.clamp(happiness + 3);
      energy = Math.max(0, energy - 3);
    }
    if (lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY
        && morph.guild == ShoreGuilds.GASTROPOD) {
      if (hunger < 700 && energy > 200 && !threatActive()) {
        debugCreateShell();
        if (shell() != null && !shell().complete() && shell().growWithMinerals(this, 1)) {
          hunger = EcologyMath.clamp(hunger + 4);
          energy = Math.max(0, energy - 8);
        }
      }
      return;
    }
    if (morph.guild == ShoreGuilds.GASTROPOD
        && !morph.shell.isEmpty()
        // Shell-building capability uses the same funded construction contract as other builders.
        // A hidden age delay or an unreachable reserve threshold must not strand a naked adult.
        && ConstructionRules.canBuild(hunger, energy)
        && !threatActive()
        && !Set.of(
                "FLEE",
                "DRILLING",
                "FEED",
                "RETRACTING",
                "RETRACTED",
                "HOLDFAST_RETRACTING",
                "HOLDFAST_RETRACTED")
            .contains(state())) {
      debugCreateShell();
      if (shell() != null && !shell().complete() && shell().growWithMinerals(this, 1)) {
        hunger = EcologyMath.clamp(hunger + (morph == ShoreMorph.TURBAN_SNAIL ? 15 : 12));
        energy = Math.max(0, energy - 20);
      }
    }
  }

  private void tickHandling(long now) {
    if (state().equals("CAMOUFLAGE") && nearbyAnemone() == null) {
      setState("IDLE", "idle", "Anemone moved out of mimicry range");
      forceDecision();
    }
    if (feedingPlan.isEmpty() || !Set.of("GRAZE", "FEED").contains(state())) return;
    var food = com.taremon.shores.biology.LocalFeeding.Food.valueOf(feedingPlan);
    var plan = com.taremon.shores.biology.LocalFeeding.plan(morph, larvalDiet(), food);
    if (plan == null) {
      feedingPlan = "";
      return;
    }
    long elapsed = now - feedingStarted;
    if (elapsed < plan.handlingTicks()) return;
    long cell = localFeedingCell();
    if (cell != feedingCell) {
      feedingPlan = "";
      return;
    }
    int cycles = (int) Math.min(3, elapsed / plan.handlingTicks());
    for (int i = 0; i < cycles; i++) {
      if (payMeal(cell, plan, feedingDemand) <= 0) {
        feedingPlan = "";
        break;
      }
      feedingStarted += plan.handlingTicks();
    }
  }

  /** Physical pose transitions must advance even when their previous Utility goal is terminal. */
  private void tickTransitions(long now) {
    if (state().equals("BURROWING")
        && now - stateStart >= TestBalance.BURROW_TRANSITION_TICKS
        && canBurrow()
        && burial() >= .95) {
      stop();
      setState("BURIED", "burrow", "Burrow transition completed; persistent buried pose");
      nextDecision = Math.max(nextDecision, now + 1);
    }
    if (state().equals("RETRACTING") && now - stateStart >= TestBalance.RETRACT_TRANSITION_TICKS) {
      stop();
      setState("RETRACTED", retract(), "Retraction completed; persistent sheltered pose");
      nextDecision = Math.max(nextDecision, now + 1);
    }
    if (state().equals("HOLDFAST_RETRACTING")
        && now - stateStart >= TestBalance.RETRACT_TRANSITION_TICKS) {
      stop();
      setState(
          "HOLDFAST_RETRACTED",
          retract(),
          "Holdfast retraction completed; persistent anchored pose");
      nextDecision = Math.max(nextDecision, now + 1);
    }
    if (state().equals("EMERGING") && now - stateStart >= TestBalance.EMERGE_TRANSITION_TICKS) {
      setState(
          "IDLE", "idle", "Emergence transition completed; behavior may be selected independently");
      nextDecision = Math.min(nextDecision, now + 1);
    }
    if (state().equals("SHELL_HIDING")
        && now - stateStart >= TestBalance.SHELL_HIDE_TRANSITION_TICKS) {
      stop();
      setState(
          "SHELL_HIDDEN", "shell_hide", "Shell-hide transition completed; persistent hidden pose");
      nextDecision = Math.max(nextDecision, now + 1);
    }
    if (state().equals("SHELL_EMERGING")
        && now - stateStart >= TestBalance.SHELL_EMERGE_TRANSITION_TICKS) {
      ShellEntity s = shell();
      if (s != null && !s.kind().equals("sea_urchin")) dropShell();
      setState("IDLE", "idle", "Shell-emerge transition completed");
      nextDecision = Math.min(nextDecision, now + 1);
    }
  }

  private void tickActions(long now) {
    if (state().equals("SHELL_GROOM") && now - stateStart >= 80) {
      pipelineSuccess(.05);
      pipelineState.commitment = com.taremon.anchorlib.ai.UtilityEngine.Commitment.empty();
      setState("IDLE", "idle", "Shell maintenance completed");
      forceDecision();
    }
    if (morph.muricid()
        && targetId != null
        && Set.of("APPROACH_PREY", "DRILLING", "FEED").contains(state())
        && !targetAllowed(targetCreature())) {
      abandonAction(now, "prey hidden, unavailable or on retry cooldown");
      return;
    }
    if (pendingShell != null
        && level() instanceof ServerLevel sl
        && sl.getEntity(pendingShell) instanceof ShellEntity candidate) {
      if (state().equals("SHELL_SWITCH"))
        com.taremon.shores.biology.CoordinatedScene.begin(
            com.taremon.shores.biology.CoordinatedScene.Kind.HERMIT_EXCHANGE,
            this,
            candidate,
            candidate);
      else if (state().equals("SHELL_SNATCH")
          && candidate.owner != null
          && sl.getEntity(candidate.owner) instanceof ArticulatedBody rival)
        com.taremon.shores.biology.CoordinatedScene.begin(
            com.taremon.shores.biology.CoordinatedScene.Kind.HERMIT_CONTEST,
            this,
            rival,
            candidate);
    }
    if (morph.muricid() && Set.of("DRILLING", "FEED").contains(state())) {
      var prey = targetCreature();
      if (prey != null && !coordinatedScene.active())
        com.taremon.shores.biology.CoordinatedScene.begin(
            com.taremon.shores.biology.CoordinatedScene.Kind.MUREX_DRILL, this, prey, prey.shell());
    }
  }

  public void sceneLostShell() {
    shelllessTicks = 0;
    recentlyRobbedUntil = simulationTime.after(2400);
    energy = Math.max(0, energy - 20);
  }

  public Vec3 sceneDrillGoal(ArticulatedBody prey) {
    targetId = prey.getUUID();
    drillContact(prey);
    var sh = prey.shell();
    Vec3 contact =
        sh != null && borePoint >= 0
            ? shellVoxelPosition(sh, prey, borePoint)
            : prey.getBoundingBox().getCenter();
    return contact.subtract(
        com.taremon.shores.biology.ColonialHost.toWorld(
            new Vec3(0, .18, -.35), Vec3.ZERO, getYRot()));
  }

  public boolean sceneDrill(ArticulatedBody prey, double dt) {
    if (prey == null || !prey.isAlive()) return false;
    targetId = prey.getUUID();
    boolean cavity =
        prey.shell() == null
            || !bore.isEmpty() && bore.stream().noneMatch(prey.shell()::fragmentPresent);
    setState(
        cavity ? "FEED" : "DRILLING",
        cavity ? "feed" : "drill",
        "Selected real shell contact; coordinated drilling");
    tickDrilling(simulationNow(), dt);
    return targetAllowed(prey);
  }

  public void sceneMantisStrike(Entity other) {
    if (morph != ShoreMorph.MANTIS_SHRIMP
        || !other.isAlive()
        || !getBoundingBox().inflate(.25).intersects(other.getBoundingBox())
        || !hasLineOfSight(other)) return;
    other.hurt(damageSources().mobAttack(this), 2);
    var a = anchor();
    if (a != null && level() instanceof ServerLevel sl) {
      var cell =
          a.biology.cached(
              a.grid(sl.dimension().location().toString()).cellAt(getX(), getY(), getZ()));
      if (cell != null) metabolism.respire(cell, 1, 80);
    }
    if (level() instanceof ServerLevel l) {
      var point = other.getBoundingBox().getCenter();
      l.sendParticles(
          net.minecraft.core.particles.ParticleTypes.BUBBLE_POP,
          point.x,
          point.y,
          point.z,
          8,
          .08,
          .08,
          .08,
          .02);
      l.playSound(
          null,
          point.x,
          point.y,
          point.z,
          net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_KNOCKBACK,
          net.minecraft.sounds.SoundSource.NEUTRAL,
          .45f,
          1.7f);
    }
  }

  private String manipulationFailure = "";

  public String sceneManipulationFailure() { return manipulationFailure; }

  public boolean sceneManipulate(
      ShellEntity shell, Entity occupant, double p, Vec3 originalOffset, float sceneYaw) {
    if (shell == null || energy < 200 || morph == ShoreMorph.PRAWN) {
      manipulationFailure = "INVALID_PROP_OR_ENERGY";
      return false;
    }
    var point =
        position()
            .add(com.taremon.shores.biology.SceneMotion.shellOffset(p, originalOffset, sceneYaw));
    float shellYaw = getYRot() + (float) (p * 720);
    if (!level().noCollision(shell, shell.boundsAt(point, shellYaw))) {
      manipulationFailure = "PROP_CLEARANCE";
      return false;
    }
    ArticulatedBody carried = occupant instanceof ArticulatedBody animal && animal != this ? animal : null;
    Vec3 carriedTarget = carried == null ? null
        : point.add(0, -MorphFit.of(carried.morph()).shellAttachY(), 0);
    if (carried != null && !level().noCollision(carried,
        carried.getBoundingBox().move(carriedTarget.subtract(carried.position())))) {
      manipulationFailure = "OCCUPANT_CLEARANCE";
      return false;
    }
    // Both physical preflights precede either mutation: a rejected occupant move
    // must not relocate its shell for free or split the attached pair.
    shell.sceneManipulator(getId());
    shell.setPos(point);
    shell.setYRot(shellYaw);
    if (carried != null) {
      carried.setPos(carriedTarget);
      carried.setDeltaMovement(Vec3.ZERO);
    }
    manipulationFailure = "";
    energy = Math.max(0, energy - 1);
    return true;
  }

  private Vec3 shellVoxelPosition(ShellEntity shell, ArticulatedBody prey, int index) {
    var v = ShellGeometry.voxels(shell.kind()).get(index);
    double yaw = Math.toRadians(180 - prey.yBodyRot),
        x = v.x() * Math.cos(yaw) + v.z() * Math.sin(yaw),
        z = -v.x() * Math.sin(yaw) + v.z() * Math.cos(yaw);
    return prey.position().add(x, MorphFit.of(prey.morph()).shellAttachY() + v.y(), z);
  }

  private boolean drillContact(ArticulatedBody prey) {
    var shell = prey.shell();
    if (shell == null) return getBoundingBox().inflate(.08).intersects(prey.getBoundingBox());
    if (!shell.getUUID().equals(drilledShell) || borePoint < 0 || borePoint >= shell.total()) {
      drilledShell = shell.getUUID();
      borePoint = -1;
      double closest = Double.MAX_VALUE;
      for (var v : ShellGeometry.voxels(shell.kind()))
        if (!v.pearl() && shell.fragmentPresent(v.index())) {
          double d =
              shellVoxelPosition(shell, prey, v.index())
                  .distanceToSqr(getBoundingBox().getCenter());
          if (d < closest) {
            closest = d;
            borePoint = v.index();
          }
        }
      bore = ShellGeometry.bore(shell.kind(), borePoint);
    } else if (bore.isEmpty() && borePoint >= 0) bore = ShellGeometry.bore(shell.kind(), borePoint);
    if (borePoint < 0) return getBoundingBox().inflate(.08).intersects(prey.getBoundingBox());
    return getBoundingBox().inflate(.08).contains(shellVoxelPosition(shell, prey, borePoint));
  }

  private void tickDrilling(long now) {
    tickDrilling(now, simulationDelta);
  }

  private void tickDrilling(long now, double drillingDelta) {
    var prey = targetCreature();
    if (!targetAllowed(prey)) {
      abandonAction(now, "prey hidden, unavailable or on retry cooldown");
      return;
    }
    if (!drillContact(prey)) {
      drillProgress = 0;
      var shell = prey.shell();
      Vec3 contact =
          shell != null && borePoint >= 0
              ? shellVoxelPosition(shell, prey, borePoint)
              : prey.position();
      go(contact, .8);
      setState(
          "APPROACH_PREY",
          "crawl",
          "Reach the selected shell surface before drilling; no remote damage");
      forceDecision();
      return;
    }
    stop();
    var shell = prey.shell();
    if (state().equals("DRILLING")) {
      drillProgress += drillingDelta;
      if (prey.canAbandonShell()
          && shell != null
          && BivalveBehavior.emergencyAbandon(
              prey.getHealth() / prey.getMaxHealth(),
              (double) drillProgress / prey.morph.drillTicks(),
              prey.failedEscapePaths,
              prey.bivalveDangerTicks)) {
        prey.abandonShellAndFlee(this);
        targetId = null;
        setState("REST", "idle", "Prey abandoned its partially drilled shell");
        nextDecision = now + 80;
        return;
      }
      if (simulationTime.crossed(20) > 0) {
        energy = Math.max(0, energy - 2);
        hunger = EcologyMath.clamp(hunger + 2);
      }
      int interval = Math.max(20, prey.morph.drillTicks() / Math.max(1, bore.size()));
      if (SimulationClock.intervals(
                  (long) Math.max(0, drillProgress - drillingDelta), (long) drillProgress, interval)
              > 0
          && shell != null) {
        for (int index : bore)
          if (shell.removeFragment(index)) {
            log("DRILL_VOXEL shell=" + shell.getUUID() + " index=" + index);
            break;
          }
      }
      if (shell == null || bore.stream().noneMatch(shell::fragmentPresent)) {
        setState(
            "FEED", "feed", "Persistent local bore reaches the cavity; begin slow tissue feeding");
        nextDecision = now + 60;
      }
      return;
    }
    if (simulationTime.crossed(20) > 0) prey.hurt(damageSources().mobAttack(this), .05f);
    if (!prey.isAlive()) {
      targetId = null;
      setState("REST", "idle", "Prey consumed; hunger credited only for actual tissue damage");
      nextDecision = now + 30;
    }
  }

  public boolean biologicalActionComplete() {
    if (java.util.Set.of("SOCIAL", "FAMILY_RETURN", "FAMILY")
        .contains(pipelineState.commitment.action()))
      return state().equals("SOCIAL") && stateAge() >= 80;
    return BiologicalOrganism.super.biologicalActionComplete();
  }

  public String physiologicalActionInterrupt() {
    return hypoxiaStress >= hypoxiaGrace() ? "HYPOXIA" : emersionStress >= 600 ? "DESICCATION" : "";
  }

  @Override
  public com.taremon.anchorlib.biology.ai.InstinctSignals decisionPhysiology(
      com.taremon.anchorlib.biology.ai.DecisionContext.BiologicalInputs inputs) {
    return com.taremon.shores.biology.ShoreBrainContext.physiology(inputs,
        com.taremon.shores.biology.ShoreBrainContext.exposureDeadline(
            hypoxiaGrace() - hypoxiaStress, lastRespiratoryDeficit),
        emersionStress >= 600 ? 0 : Double.POSITIVE_INFINITY);
  }

  private void decide(EcosystemData.Anchor a, long now) {
    if (now < escapeUntil) {
      if (morph.bivalve()) {
        Vec3 danger = rememberedThreatPosition();
        if (danger != null) fleeFrom(danger, "shell abandonment", true);
        return;
      }
      setState("ESCAPE", "flee", "Seeking freedom; trust progression blocked");
      return;
    }
    if (a == null) {
      stop();
      setState("UNASSIGNED", "idle", "No Ecosystem Anchor; waiting for assignment");
      return;
    }
    if (!a.contains(this)) {
      go(Vec3.atCenterOf(a.pos), 1);
      setState(
          "RETURN_TO_ECOSYSTEM", locomotion(), "Outside active cylinder; affiliation retained");
      return;
    }
    if (transitioning()
        && energy > 80
        && happiness > 80
        && hunger < 980
        && hypoxiaStress < hypoxiaGrace()) return;
    if (emersionStress >= 600 || hypoxiaStress >= hypoxiaGrace()) {
      handleEmersionBehavior();
      return;
    }

    if (transitioning()) return;
    int hold = behaviorHold();
    if (now - stateStart < hold) return;
    ArticulatedBody urgent = threat(a);
    if (urgent != null) rememberThreat(urgent, TestBalance.THREAT_PREDATOR);
    utilityAct(a, now);
  }

  private ArticulatedBody threat(EcosystemData.Anchor a) {
    return level()
        .getEntitiesOfClass(
            ArticulatedBody.class, getBoundingBox().inflate(8), c -> a.id.equals(c.anchorId()))
        .stream()
        .filter(
            c ->
                c != this
                    && c.isAlive()
                    && getUUID().equals(c.targetId)
                    && Set.of(
                            "DRILLING",
                            "APPROACH_PREY",
                            "FEED",
                            "REGULATORY_HUNT",
                            "FEEDING_HUNT",
                            "DEFEND_OYSTER",
                            "ATTACK")
                        .contains(c.state())
                    && distanceToSqr(c) < TestBalance.THREAT_DISTANCE_SQUARED
                    && com.taremon.shores.biology.AnimalPerception.sees(this, c, 8))
        .findFirst()
        .orElse(null);
  }

  private void fleeFrom(Vec3 source, String label, boolean panic) {
    Vec3 away = position().subtract(source).multiply(1, 0, 1);
    if (away.lengthSqr() < 1.0e-5) away = new Vec3(1, 0, 0);
    away = away.normalize();
    Vec3 target = position().add(away.scale(5));
    if (panic && morph.bivalve() && isInWater()) target = target.add(0, .8, 0);
    go(target, 1.5);
    if (panic && !state().equals("PANIC_RUN")) energy = Math.max(0, energy - 100);
    setState(
        panic ? "PANIC_RUN" : "FLEE",
        panic
            ? "panic_run"
            : morph == ShoreMorph.HERMIT_CRAB ? "run" : morph.shrimp() ? "flee" : "crawl",
        "Remembered threat " + label + " level=" + String.format(Locale.ROOT, "%.2f", threatLevel));
  }

  private void flee(LivingEntity c, boolean panic) {
    fleeFrom(c.position(), c.getName().getString(), panic);
  }

  private boolean canAbandonShell() {
    return morph == ShoreMorph.CLAM || morph == ShoreMorph.MUSSEL || morph == ShoreMorph.OYSTER;
  }

  private boolean surfaceSupported() {
    return com.taremon.shores.biology.OrganismPhysics.supported(this);
  }

  private boolean canBurrow() {
    var moisture = environmentMoisture();
    return capabilities().has(com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.BURROW)
        && !pelagicBaby()
        && (com.taremon.shores.biology.OrganismPhysics.inWater(this)
            || moisture.available() && moisture.value() >= PhysicalModel.FILTER_THRESHOLD)
        && surfaceSupported()
        && level() instanceof ServerLevel sl
        && PhysicalAffordances.allows(sl, blockPosition().below(), PhysicalAffordances.SOFT);
  }

  private void abandonShellAndFlee(LivingEntity attacker) {
    if (!canAbandonShell() || !isAlive()) return;
    dropShell();
    entityData.set(BURIAL, 0f);
    entityData.set(UPRIGHT, false);
    behaviorCommitUntil = 0;
    rememberThreat(attacker, TestBalance.THREAT_DIRECT);
    escapeUntil = simulationNow() + 80;
    flee(attacker, true);
    nextDecision = simulationNow() + 10;
    log("SHELL_ABANDONED_UNDER_ATTACK");
  }

  private void bivalve(EcosystemData.Anchor a, long now) {
    if (transitioning()) {
      stop();
      return;
    }
    ArticulatedBody immediate = threat(a);
    if (immediate != null) rememberThreat(immediate, TestBalance.THREAT_PREDATOR);
    if (state().equals("BURIED") && threatActive()) {
      stop();
      reason = "Buried refuge maintained while remembered threat remains active";
      return;
    }
    if (threatActive()) {
      if (canBurrow()) {
        stop();
        setState("BURROWING", "burrow", "Escape into sediment with the attached shell");
        return;
      }
      if (shell() != null && canAbandonShell()) {
        LivingEntity attacker = immediate;
        if (attacker == null
            && level() instanceof ServerLevel sl
            && rememberedThreat != null
            && sl.getEntity(rememberedThreat) instanceof LivingEntity living) attacker = living;
        if (attacker != null
            && BivalveBehavior.emergencyAbandon(
                getHealth() / getMaxHealth(),
                immediate != null ? (double) immediate.drillingTicks() / morph.drillTicks() : 0,
                failedEscapePaths,
                bivalveDangerTicks)) {
          abandonShellAndFlee(attacker);
          return;
        }
        fleeWithShell(rememberedThreatPosition(), now);
        return;
      }
      if (shell() == null && canAbandonShell()) {
        Vec3 danger = rememberedThreatPosition();
        if (danger != null) fleeFrom(danger, "exposed bivalve", true);
        return;
      }
      if (retracted() || transitioning()) {
        stop();
        return;
      }
      beginRetraction("Closing against remembered threat", morph == ShoreMorph.RAZOR_LIMPET);
      return;
    }
    if (retracted()) {
      beginEmergence("Threat memory decayed below exit threshold");
      return;
    }
    var moisture = environmentMoisture();
    if (!moisture.available()) {
      stop();
      setState("ENVIRONMENT_WAIT", "idle", "Waiting for the shared environmental sample");
      return;
    }
    if (moisture.value() < PhysicalModel.FILTER_THRESHOLD || !substrateValid && !canBurrow()) {
      if (state().equals("BURIED")) {
        beginEmergence("Buried position no longer satisfies moisture/substrate requirements");
        return;
      }
      seekSubstrate(a);
      return;
    }
    if (state().equals("BURIED")) {
      if (shell() == null || !shell().complete()) {
        stop();
        setState(
            "BURIED_FILTERING",
            "filter_cirri",
            "Remain fully buried while constructing the missing shell; expose cirri only");
        return;
      }
      if (now - stateStart >= 80) beginEmergence("Threat cleared; emerge together with shell");
      else stop();
      return;
    }
    stop();
    if (burial() > 0
        && canBurrow()
        && ConstructionRules.needsRest(energy, state().equals("BURIED_REST"))) {
      setState(
          "BURIED_REST",
          retract(),
          "Recover inside sediment; body/shell remain hidden and cirri retracted");
      return;
    }
    if (morph == ShoreMorph.CLAM
        && canBurrow()
        && energy >= TestBalance.GROWTH_ENERGY
        && (shell() == null || !shell().complete() || burial() > 0 || age % 1200 < 600)) {
      stop();
      if (burial() < .95) {
        setState("BURROWING", "burrow", "Complete real sediment burial before filtering");
        return;
      }
      setState(
          "BURIED_FILTERING",
          "filter_cirri",
          "Fully hidden sediment feeding/construction; cirri remain above surface and"
              + " nutrients/minerals are paid");
      return;
    }
    if (shell() == null || !shell().complete()) {
      if (ConstructionRules.needsRest(energy, state().equals("REST_FILTERING"))) {
        setState(
            "REST_FILTERING",
            retract(),
            "Closed-valve rest; filtering resumes after energy recovery");
        return;
      }
      if (hunger < TestBalance.GROWTH_HUNGER) {
        setState(
            "BUILD_SHELL",
            "filter_cirri",
            "Shell construction has priority; progress uses paid filtering time");
        return;
      }
    }
    if (morph == ShoreMorph.MUSSEL) {
      entityData.set(GAPE, BivalveBehavior.starvationGape(hunger, foodlessTicks));
      if (gaping()) {
        setState(
            "FOODLESS_GAPE",
            "foodless_gape",
            "Severe food shortage: hunger >=700 and >=600 unpaid filtering ticks");
        return;
      }
    }
    if (morph == ShoreMorph.CLAM
        && age >= curiousOpenAfter
        && shell() != null
        && shell().complete()
        && optionalAction(
            "CURIOUS_OPEN",
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.CONDITION,
            .65,
            1 - happiness / 1000.,
            .02,
            0,
            0)) {
      curiousOpenAfter = age + 1200;
      setState(
          "CURIOUS_OPEN",
          "curious_open",
          "Safe curious inspection; next optional opening after 1200 ticks");
      return;
    }
    setState(
        "FILTERING",
        "filter_cirri",
        "Settled in moisture >= 0.90; nutrition requires paid marofygna");
  }

  private boolean optionalAction(
      String action,
      com.taremon.anchorlib.biology.genetics.Genome17.Primary need,
      double benefit,
      double urgency,
      double cost,
      double risk,
      double distance) {
    return pipelineState.commitment.action().equals(action);
  }

  private ArticulatedBody selectPrey(EcosystemData.Anchor a, boolean regulation, boolean drilling) {
    return pipelineState.commitment.action().equals("HUNT") ? targetCreature() : null;
  }

  private com.taremon.shores.biology.LocalFeeding.Food selectedFood;

  private record ShoreOpportunity(
      com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate candidate,
      Vec3 destination,
      net.minecraft.world.entity.Entity entity,
      com.taremon.shores.biology.LocalFeeding.Food food) {}

  private final java.util.LinkedHashMap<String, ShoreOpportunity> sensedOpportunities =
      new java.util.LinkedHashMap<>();
  private java.util.List<net.minecraft.world.entity.Entity> localEntities = java.util.List.of();
  private long entitySenseAt;
  private com.taremon.shores.biology.SpatialEcosystem.Support layOpportunitySupport;
  private boolean finalAttachment;
  private long attachmentSince;
  private int habitatSearchFailures;

  public boolean relatedFamily(ArticulatedBody other) {
    return morph.shrimp()
        && other.morph == morph
        && com.taremon.shores.biology.FamilyColonyState.related(
            getUUID(),
            motherId,
            fatherId,
            reproduction.mate,
            other.getUUID(),
            other.motherId,
            other.fatherId,
            other.reproduction.mate);
  }

  private void updateFamilyColony(EcosystemData.Anchor a, long ageNow) {
    if (a == null
        || !(level() instanceof ServerLevel sl)
        || habitat.limiting().equals("unavailable")) return;
    long now = a.clock.now();
    double food =
        habitatMemory.recall(localFeedingCell(), ageNow) == null
            ? 0
            : habitatMemory.recall(localFeedingCell(), ageNow).food();
    familyColony.observe(position(), habitat.score(), food, threatLevel, now);
    if (familyColony.site != null)
      for (var memory :
          habitatMemory.better(
              familyColony.relocationNeeded(now) ? .3 : familyColony.quality, ageNow)) {
        var p = memory.position();
        if (a.contains(p.x, p.y, p.z)
            && sl.hasChunkAt(BlockPos.containing(p))
            && sl.noCollision(this, getBoundingBox().move(p.subtract(position()))))
          familyColony.propose(getUUID(), p, memory.score(), memory.food(), now);
      }
    int checked = 0;
    for (var entity : localEntities) {
      if (checked++ >= 16) break;
      if (!(entity instanceof ArticulatedBody other)
          || !other.isAlive()
          || !Objects.equals(ecosystemId, other.ecosystemId)
          || distanceToSqr(other) > 36
          || !com.taremon.shores.biology.AnimalPerception.sees(this, other, 6)
          || !(relatedFamily(other)
              || familyColony.group != null && familyColony.group.equals(other.familyColony.group)))
        continue;
      familyColony.found(getUUID(), position(), habitat.score(), food, now);
      if (other.familyColony.site == null)
        other.familyColony.found(
            other.getUUID(), familyColony.site, familyColony.quality, familyColony.food, now);
      familyColony.contact(other.getUUID(), now);
      if (state().equals("SOCIAL"))
        com.taremon.shores.biology.PsychologyAwareness.social(this, other);
      other.familyColony.contact(getUUID(), now);
      familyColony.share(getUUID(), other.familyColony, now, true);
      other.familyColony.share(other.getUUID(), familyColony, now, true);
    }
    if (familyColony.comfortable(position(), now)) {
      if (familyColony.reward(now)) wellbeingContact(1);
    }
  }

  private boolean canSurvey(double e) {
    return com.taremon.shores.biology.HabitatSeeking.affordable(e)
        || e > .08 && (hunger >= 900 || !physiologicalActionInterrupt().isEmpty());
  }

  private boolean surveyMobile() {
    return com.taremon.shores.ecology.ShoreBehaviorGates.mobile(
        morph, babyVisual(), pelagicBaby(), false, finalAttachment);
  }

  private Vec3 surveyPoint(Vec3 point) {
    return fullSwimmer()
        ? point
        : com.taremon.shores.biology.OrganismPhysics.floorPoint(this, point, 6).orElse(point);
  }

  private boolean routineMobile() {
    return com.taremon.shores.ecology.ShoreBehaviorGates.mobile(
        morph, babyVisual(), pelagicBaby(), burial() > 0, finalAttachment);
  }

  private net.minecraft.world.entity.Entity pipelineEntity() {
    if (!(level() instanceof ServerLevel sl)) return null;
    var key = pipelineState.commitment.target();
    return key instanceof com.taremon.anchorlib.ai.TargetKey.EntityTarget e
        ? sl.getEntity(e.id())
        : null;
  }

  private void pipelineFailure(String why) {
    var c = pipelineState.commitment;
    pipelineState.outcome(
        new com.taremon.anchorlib.ai.ActionOutcome(
            c.action(),
            c.target(),
            why.equals("NO_ROUTE")
                ? com.taremon.anchorlib.ai.ActionOutcome.Kind.FAIL_ROUTE
                : com.taremon.anchorlib.ai.ActionOutcome.Kind.FAIL_TARGET,
            Math.max(0, simulationNow() - c.started()),
            Math.max(0, actionEnergy - energy) / 1000.,
            0,
            0,
            why),
        simulationNow(),
        getUUID());
    releaseBehavior(why);
  }

  private void releaseBehavior(String why) {
    pipelineState.commitment = com.taremon.anchorlib.ai.UtilityEngine.Commitment.empty();
    targetId = null;
    utilityIntent = "";
    stop();
    behaviorCommitUntil = 0;
    if (!com.taremon.shores.ecology.AnimationCue.sheltered(state()) && !transitioning())
      setState("ASSESS_HABITAT", "sensory_orient", "Action released: " + why);
    nextDecision = simulationNow() + 20;
  }

  private void pipelineSuccess(double benefit) {
    var c = pipelineState.commitment;
    pipelineState.outcome(
        new com.taremon.anchorlib.ai.ActionOutcome(
            c.action(),
            c.target(),
            com.taremon.anchorlib.ai.ActionOutcome.Kind.SUCCESS,
            Math.max(0, simulationNow() - c.started()),
            Math.max(0, actionEnergy - energy) / 1000.,
            benefit,
            0,
            "physical outcome"),
        simulationNow(),
        getUUID());
  }

  private void opportunity(
      String action,
      String target,
      com.taremon.anchorlib.biology.genetics.Genome17.Primary need,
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
      net.minecraft.world.entity.Entity entity,
      com.taremon.shores.biology.LocalFeeding.Food food) {
    Vec3 proposed = at != null ? at : entity != null ? entity.position() : null;
    if (morph.shrimp()
        && proposed != null
        && !com.taremon.shores.biology.EcosystemWater.water(level(), proposed.add(0, .12, 0))) {
      cost += .12 + .18 * Math.min(1, emersionStress / 350.);
      risk = Math.min(1, risk + .15 + .45 * Math.min(1, emersionStress / 600.));
    }
    if (java.util.Set.of("COURT", "RECEPTIVE", "CLONAL_BROOD", "SEEK_MATE").contains(action))
      benefit *=
          com.taremon.anchorlib.biology.ai.NeedCurves.reproductiveDampening(
                  hunger / 1000., energy / 1000., threatLevel, healthScore())
              * (.15 + .85 * habitatSuitability().score());
    var candidate =
        new com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate(
                action, target, need, benefit, urgency, cost, risk, distance, handling, 0, allowed,
                gate)
            .ambient(ambient)
            .interrupt(interrupt);
    var anchor = anchor();
    if (anchor != null && anchor.solar() != null) {
      var phase = anchor.solar().state().phase();
      candidate =
          candidate.circadian(
              phase.name(),
              com.taremon.shores.biology.CircadianProfiles.affinity(morph).name(),
              com.taremon.shores.biology.CircadianProfiles.multiplier(
                  morph,
                  phase,
                  candidate,
                  morph == ShoreMorph.HERMIT_CRAB
                      && (shell() == null
                          || 1
                                  - shell().voxels.presentCount(shell().step())
                                      / (double) Math.max(1, shell().total())
                              >= .65
                          || shell().step() / (double) Math.max(1, shell().total()) <= .45)));
    }
    sensedOpportunities.put(
        action + "/" + target, new ShoreOpportunity(candidate, at, entity, food));
  }

  private double cachedHabitatScore(EcosystemData.Anchor a, long key, BlockPos at) {
    if (!(level() instanceof ServerLevel sl) || !level().hasChunkAt(at)) return -1;
    var c = a.biology.cached(key);
    var f = a.environment(sl).cell(key);
    var d = a.environment(sl).habitatDepth(key, false);
    if (c == null
        || !c.known
        || !c.oxygenKnown
        || !f.temperature().available()
        || !f.moisture().available()
        || !d.available()) return -1;
    var input =
        new HabitatProfiles.Inputs(
                true,
                f.temperature().value(),
                com.taremon.shores.biology.EcosystemWater.water(
                        sl, a, Vec3.atBottomCenterOf(at).add(0, .05, 0))
                    ? 1
                    : f.moisture().value(),
                d.value(),
                c.salinity,
                c.oxygen,
                SubstrateLookup.mask(level().getBlockState(at.below())),
                c.phyto,
                a.biology.macroalgaeMass(key),
                c.detritus,
                c.abiotic,
                morph == ShoreMorph.SEA_SLUG ? c.zoo : 0,
                a.solar() != null ? a.environment(sl).light(key, false).value() : Double.NaN,
                a.biology.coralStructure(key),
                a.livingHabitat.at(sl, a, key))
            .inEnvironment(a.environment(sl), key);
    return com.taremon.shores.biology.HabitatSeeking.navigation(
        HabitatProfiles.evaluate(
            morph,
            babyVisual() ? HabitatProfiles.Context.BABY : HabitatProfiles.Context.ADULT,
            input,
            genetics.profile()));
  }

  private java.util.List<com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate>
      senseOpportunities(EcosystemData.Anchor a, long now) {
    var previousOpportunity =
        sensedOpportunities.get(
            pipelineState.commitment.action() + "/" + pipelineState.commitment.target().encoded());
    sensedOpportunities.clear();
    boolean baby = babyVisual();
    double h = hunger / 1000., e = energy / 1000., p = happiness / 1000.;
    var g = genetics.profile();
    if (entitySenseAt <= now) {
      if (now >= entitySenseAt) {
        long queryStart = System.nanoTime();
        var found =
            level()
                .getEntitiesOfClass(
                    net.minecraft.world.entity.Entity.class,
                    getBoundingBox().inflate(8),
                    v ->
                        v != this
                            && (v
                                    instanceof
                                    com.taremon.anchorlib.biology.organism.BiologicalOrganism
                                || morph == ShoreMorph.SEA_SLUG
                                    && (v instanceof ModularBody
                                        || v instanceof PorousBody
                                        || com.taremon.shores.biology.PlanktonPrey.matches(v))
                                || morph.guild == ShoreGuilds.CRAB
                                    && v instanceof com.taremon.shores.fauna.MetabolicBody n
                                    && n.morph().guild() == ShoreGuilds.CRAB
                                || v instanceof ShellEntity
                                || v instanceof CarcassEntity
                                || v instanceof net.minecraft.world.entity.item.ItemEntity));
        localEntities =
            com.taremon.anchorlib.biology.ai.LocalAttention.select(
                found,
                getUUID(),
                now,
                v ->
                    v.getUUID().equals(rememberedThreat)
                        ? 0
                        : v.getUUID().toString().equals(biologicalTarget()) ? 0 : 1,
                this::distanceToSqr,
                v -> com.taremon.shores.biology.AnimalPerception.sees(this, v, 8));
        entitySenseAt = now + 40;
        com.taremon.anchorlib.biology.ai.IntentRegistry.TELEMETRY.sensor(
            System.nanoTime() - queryStart, localEntities.size());
      }
      var alarm = com.taremon.shores.biology.PsychologyAwareness.observe(this, this, localEntities);
      perceivedThreats = alarm.threats();
      if (alarm.animal() != null && alarm.fear() > .08) {
        threatLevel = Math.max(threatLevel, alarm.fear());
        if (shell() != null || canBurrow()) {
          rememberedThreat = alarm.animal().getUUID();
          lastThreatPosition = alarm.animal().position();
        }
      }
    }
    if (previousOpportunity != null
        && Set.of("SEEK_MATE", "EXPLORE", "FORAGE", "HABITAT")
            .contains(previousOpportunity.candidate().action())
        && previousOpportunity.destination() != null
        && position().distanceToSqr(previousOpportunity.destination()) < .81
        && (fullSwimmer() || surfaceSupported()))
      sampleHabitat(a);
    if (morph.bivalve() && !baby && (!substrateValid || !surfaceSupported())) {
      attachmentSince = 0;
      // Byssal attachment needs continuous residence; oysters retain their cemented rule.
      if (morph == ShoreMorph.MUSSEL) finalAttachment = false;
    }
    if (morph.bivalve() && !baby && substrateValid && surfaceSupported()) {
      if (attachmentSince == 0) attachmentSince = now;
      if (morph == ShoreMorph.OYSTER
          || morph == ShoreMorph.RAZOR_LIMPET
          || morph == ShoreMorph.MUSSEL
              && now - attachmentSince >= 1200
              && shell() != null
              && shell().complete()) finalAttachment = true;
    }
    var safetyShell = shell();
    boolean safetyBurrow = canBurrow();
    if (safetyShell != null || safetyBurrow || perceivedThreats.isEmpty()
        || rememberedThreat != null && perceivedThreats.stream()
            .noneMatch(t -> t.animal().getUUID().equals(rememberedThreat)))
      opportunity(
        "SAFE",
        safetyShell != null ? safetyShell.getUUID().toString()
            : safetyBurrow ? "block:" + blockPosition().below().asLong()
            : rememberedThreat == null ? "" : rememberedThreat.toString(),
        com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY,
        1,
        com.taremon.anchorlib.biology.ai.NeedCurves.safety(threatLevel, g.riskTolerance()),
        .1,
        0,
        0,
        0,
        threatLevel > .08 && (morph.bivalve() || canBurrow() || shell() != null || rememberedThreatPosition() != null),
        "real perceived threat with physical cover or a known escape direction",
        false,
        getLastHurtByMob() != null && tickCount - getLastHurtByMobTimestamp() < 40,
        null,
        null,
        null);
    if (safetyShell == null && !safetyBurrow)
      for (var perceived : perceivedThreats) {
        var danger = perceived.animal();
        if (!danger.isAlive() || danger.isRemoved()) continue;
        boolean pursuing = danger instanceof ArticulatedBody other
            && getUUID().equals(other.targetId)
            && Set.of("DRILLING", "APPROACH_PREY", "FEED", "REGULATORY_HUNT",
                "FEEDING_HUNT", "DEFEND_OYSTER", "ATTACK").contains(other.state())
            && distanceToSqr(other) < TestBalance.THREAT_DISTANCE_SQUARED;
        double fear = pursuing ? Math.max(perceived.fear(), TestBalance.THREAT_PREDATOR)
            : perceived.fear();
        opportunity("SAFE", danger.getUUID().toString(),
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY, 1,
            com.taremon.anchorlib.biology.ai.NeedCurves.safety(fear, g.riskTolerance()),
            .1, 0, 0, 0, fear > .08,
            "perceived concrete threat with physical escape direction", false,
            getLastHurtByMob() == danger && tickCount - getLastHurtByMobTimestamp() < 40,
            null, danger, null);
      }
    opportunity(
        "BURROW_MAINTENANCE",
        "",
        com.taremon.anchorlib.biology.genetics.Genome17.Primary.REPRODUCTION,
        .85,
        .75,
        .03,
        0,
        0,
        .05,
        shrimpBurrow.available(this, a, now),
        "mantis refuge/brood capability",
        false,
        false,
        null,
        null,
        null);
    boolean reproductiveBusy =
        reproduction.fertilized
            || reproduction.mate != null
            || com.taremon.shores.biology.AnimalReproductionController.ready(this)
                && localEntities.stream()
                    .anyMatch(
                        v ->
                            v instanceof ArticulatedBody peer
                                && peer != this
                                && com.taremon.shores.biology.AnimalReproductionController.ready(
                                    peer)
                                && com.taremon.shores.biology.AnimalPerception.sees(this, peer, 8));
    boolean groom =
        com.taremon.shores.ecology.AnimationCue.groomAllowed(
            morph == ShoreMorph.HERMIT_CRAB,
            baby,
            shell() != null && shell().complete(),
            e,
            h,
            threatLevel,
            getDeltaMovement().lengthSqr() > .0004,
            reproductiveBusy,
            now,
            groomAfter);
    if (state().equals("SHELL_GROOM") && now - stateStart < 80)
      groom = energy > 200 && h < .65 && threatLevel < .08 && !reproductiveBusy;
    opportunity(
        "SHELL_GROOM",
        shellId == null ? "" : shellId.toString(),
        com.taremon.anchorlib.biology.genetics.Genome17.Primary.CONDITION,
        .7,
        .65,
        .08,
        threatLevel,
        0,
        .15,
        groom,
        "safe paid shell maintenance; no durability bonus",
        true,
        false,
        null,
        null,
        null);
    if (morph.shrimp()
        && !com.taremon.shores.biology.OrganismPhysics.inWater(this)
        && emersionStress >= 15) {
      var wetRefuge = nearbyWater();
      if (wetRefuge != null)
        opportunity(
            "SEEK_WATER",
            "water:" + wetRefuge.asLong(),
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENVIRONMENT,
            1,
            Math.min(1, .25 + emersionStress / 450.),
            .02,
            threatLevel,
            Math.min(1, Math.sqrt(wetRefuge.distSqr(blockPosition())) / 8),
            0,
            true,
            "Observed water; return preference grows with actual exposure",
            false,
            emersionStress >= 600,
            Vec3.atBottomCenterOf(wetRefuge),
            null,
            null);
    }
    opportunity(
        "REST",
        "",
        com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENERGY,
        1,
        com.taremon.anchorlib.biology.ai.NeedCurves.rest(e),
        0,
        threatLevel,
        0,
        0,
        true,
        "",
        false,
        false,
        null,
        null,
        null);
    opportunity(
        "RECOVER",
        "",
        com.taremon.anchorlib.biology.genetics.Genome17.Primary.CONDITION,
        1,
        com.taremon.anchorlib.biology.ai.NeedCurves.health(healthScore()),
        0,
        threatLevel,
        0,
        0,
        h < .5 && e > .6 && metabolism.reserve > .01,
        "health recovery requires actual reserve and safe nutrition",
        false,
        false,
        null,
        null,
        null);
    long key = localFeedingCell();
    var cell = key == Long.MIN_VALUE ? null : a.biology.cached(key);
    if (morph.bivalve() && !pelagicBaby()) {
      double
          phy =
              cell == null
                  ? 0
                  : com.taremon.shores.biology.LocalFeeding.available(a.biology, key, morph),
          det = 0;
      opportunity(
          "FILTER",
          "cell:" + key,
          com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
          (phy > 0 ? .75 : 0) + (det > 0 ? .25 : 0),
          metabolism.feedingNeed(h),
          .02,
          threatLevel,
          0,
          .02,
          cell != null
              && cell.known
              && cell.aquatic
              && (phy + det) > 0
              && e > .1
              && (substrateValid || canBurrow()),
          "real phyto/detritus and filtering medium",
          false,
          h >= .95 && healthScore() <= .4,
          null,
          null,
          null);
    } else if (cell != null) {
      int foods = 0;
      for (var food : com.taremon.shores.biology.LocalFeeding.Food.values()) {
        var plan = com.taremon.shores.biology.LocalFeeding.plan(morph, larvalDiet(), food);
        if (plan == null) continue;
        if (foods++ >= 3) break;
        double amount = com.taremon.shores.biology.LocalFeeding.amount(a.biology, key, food);
        opportunity(
            "FEED",
            "food:" + key + ":" + food,
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
            com.taremon.shores.biology.LocalFeeding.benefit(plan),
            metabolism.feedingNeed(h),
            plan.energyCost() / 20.,
            territorialRisk(key),
            0,
            plan.handlingTicks() / 100.,
            amount > 0 && energy >= plan.energyCost(),
            "real finite pool and handling energy",
            false,
            h >= .95 && healthScore() <= .4,
            null,
            null,
            food);
      }
    }
    if (morph.bivalve()
        && !pelagicBaby()
        && (substrateValid || canBurrow())
        && cell != null
        && cell.known
        && com.taremon.shores.biology.LocalFeeding.available(a.biology, key, morph) > 0) {
      boolean build = shell() == null || !shell().complete();
      opportunity(
          "SHELL_BUILD",
          "cell:" + key,
          com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY,
          1,
          .8,
          .05,
          threatLevel,
          0,
          .12,
          build && e > .2 && h < .75,
          "incomplete shell with real local filtering materials",
          false,
          false,
          null,
          null,
          null);
      if (canBurrow())
        opportunity(
            "SEDIMENT_FILTER",
            "cell:" + key,
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENVIRONMENT,
            1,
            .55,
            .02,
            threatLevel,
            0,
            .02,
            e > .2 && h < .75,
            "real sediment and paid filtering pool",
            true,
            false,
            null,
            null,
            null);
    }
    if (morph.bivalve() && Set.of("BURIED", "BURIED_FILTERING", "BURIED_REST").contains(state()))
      opportunity(
          "REFUGE_HOLD",
          "block:" + blockPosition().below().asLong(),
          com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY,
          1,
          .85,
          0,
          0,
          0,
          0,
          threatActive(),
          "retain refuge while threatened",
          false,
          false,
          null,
          null,
          null);
    if (morph == ShoreMorph.CHONKY_SHRIMP && shell() != null)
      opportunity(
          "SHELL_PLAY",
          shell().getUUID().toString(),
          com.taremon.anchorlib.biology.genetics.Genome17.Primary.CONDITION,
          1,
          .62,
          .03,
          threatLevel,
          0,
          .05,
          e > .3 && h < .7 && p < .85 && threatLevel < .25,
          "paid safe play with attached shell",
          true,
          false,
          null,
          shell(),
          null);

    var entities = localEntities;
    int seen = 0, preys = 0, shells = 0, mates = 0;
    if (morph == ShoreMorph.SEA_SLUG) {
      var anemone = nearbyAnemone();
      opportunity(
          "CAMOUFLAGE",
          anemone == null ? "" : anemone.getUUID().toString(),
          com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY,
          1,
          Math.max(.12, threatLevel),
          .01,
          0,
          0,
          0,
          anemone != null && energy > 0,
          "stationary mimicry within one block of a real anemone",
          false,
          anemone != null && threatLevel >= .70,
          null,
          anemone,
          null);
      if (!larvalDiet() && key != Long.MIN_VALUE) {
        for (var o : a.biology.at(key))
          if (o.kind == com.taremon.shores.biology.SessileOrganism.Kind.CORAL && o.biomass > 0) {
            var at = new Vec3(a.pos.getX() + o.x, a.pos.getY() + o.y, a.pos.getZ() + o.z);
            opportunity(
                "GRAZE_CORAL",
                "organism:" + o.id,
                com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
                .82,
                metabolism.feedingNeed(h),
                .05,
                threatLevel,
                position().distanceTo(at) / 12,
                .05,
                com.taremon.shores.biology.AnimalPerception.seesPoint(this, at, 8),
                "visible existing finite coral biomass",
                false,
                false,
                at,
                null,
                null);
          }
      }
    }
    for (var entity : entities) {
      if (seen++ >= 16) break;
      boolean visible = com.taremon.shores.biology.AnimalPerception.sees(this, entity, 8);
      boolean rememberedStaticShell =
          entity instanceof ShellEntity
              && entity.getUUID().equals(observedShellId)
              && observedShellPosition != null
              && entity.position().distanceToSqr(observedShellPosition) < .0001
              && position().distanceToSqr(observedShellPosition) <= 64
              && entity.getUUID().equals(shellInspection.candidate);
      if (!a.contains(entity.getX(), entity.getY(), entity.getZ())
          || !visible && !rememberedStaticShell) continue;
      if (visible
          && entity instanceof ShellEntity
          && (shellInspection.candidate == null
              || entity.getUUID().equals(shellInspection.candidate))) {
        observedShellId = entity.getUUID();
        observedShellPosition = entity.position();
      }
      double d = Math.sqrt(distanceToSqr(entity));
      String id = entity.getUUID().toString();
      if (morph == ShoreMorph.SEA_SLUG
          && !larvalDiet()
          && entity instanceof ModularBody cn
          && (!cn.mobile() || com.taremon.shores.biology.PlanktonPrey.matches(cn))) {
        var at = nearestAnemonePoint(cn);
        opportunity(
            cn.morph() == CnidarianMorph.ANEMONE ? "GRAZE_ANEMONE" : "GRAZE_POLYP",
            id,
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
            .86,
            metabolism.feedingNeed(h),
            .05,
            cn.cycle.threat,
            position().distanceTo(at) / 12,
            .08,
            cn.cycle.body > 0,
            "visible finite anemone tissue; contact required",
            false,
            false,
            at,
            cn,
            null);
      }
      if (morph == ShoreMorph.SEA_SLUG
          && !larvalDiet()
          && entity instanceof PorousBody sp
          && sp.cycle.biomass > 0)
        opportunity(
            "GRAZE_SPONGE",
            id,
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
            .84,
            metabolism.feedingNeed(h),
            .05,
            threatLevel,
            d / 12,
            .08,
            true,
            "visible finite sponge biomass; contact required",
            false,
            false,
            sp.position(),
            sp,
            null);
      if ((morph == ShoreMorph.SEA_SLUG
              && !larvalDiet()
              && !(entity instanceof ModularBody)
              && com.taremon.shores.biology.PlanktonPrey.matches(entity)
          || com.taremon.shores.biology.LocalFeeding.plan(
                      morph, larvalDiet(), com.taremon.shores.biology.LocalFeeding.Food.ZOOPLANKTON)
                  != null
              && com.taremon.shores.biology.PlanktonPrey.zooid(entity)))
        opportunity(
            "GRAZE_OPAL",
            id,
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
            .85,
            metabolism.feedingNeed(h),
            .06,
            threatLevel,
            d / 12,
            .08,
            entity.isAlive(),
            "visible opalescent juvenile prey; real paid tissue on contact",
            false,
            false,
            entity.position(),
            entity,
            null);
      if (entity instanceof ArticulatedBody other) {
        if (morph.sameBreedingMorph(other.morph)
            && getUUID().equals(other.reproduction.mate)
            && (morph.bivalve()
                ? getUUID().compareTo(other.getUUID()) > 0
                : lifeHistory.sex() != AnimalLifeHistory.Sex.MALE)
            && courtPartnerAvailable(other)
            && com.taremon.shores.biology.AnimalReproductionController.ready(this)
            && com.taremon.shores.biology.AnimalReproductionController.ready(other))
          opportunity(
              "RECEPTIVE",
              id,
              com.taremon.anchorlib.biology.genetics.Genome17.Primary.REPRODUCTION,
              .9,
              com.taremon.anchorlib.biology.ai.NeedCurves.reproduction(h, e, p, habitat.score()),
              .05,
              threatLevel,
              d / 12,
              .1,
              true,
              "recipient evaluates visible consenting suitor",
              false,
              false,
              other.position(),
              other,
              null);
        if (morph.sameBreedingMorph(other.morph) && d <= 6 && e > .12 && threatLevel < .5)
          opportunity(
              "SOCIAL",
              id,
              com.taremon.anchorlib.biology.genetics.Genome17.Primary.CONDITION,
              .8,
              com.taremon.anchorlib.biology.ai.NeedCurves.wellbeing(p),
              .02,
              0,
              d / 12,
              .02,
              true,
              "nearby visible conspecific",
              true,
              false,
              other.position(),
              other,
              null);
        boolean predatory =
            !larvalDiet()
                && (morph == ShoreMorph.MUREX && other.morph.bivalve()
                    || (morph.predatoryShrimp() || morph == ShoreMorph.HERMIT_CRAB)
                        && (other.morph.guild == ShoreGuilds.GASTROPOD || additionalPrey(other)));
        if (predatory && preys++ < 3) {
          var value =
              com.taremon.shores.ecology.ShorePreyValue.murex(
                  other.bodyMass(),
                  other.shell() == null
                      ? 0
                      : other.shell().voxels.presentCount(other.shell().step())
                          / (double) Math.max(1, other.shell().total()),
                  targetId != null && targetId.equals(other.getUUID()) && drillProgress > 0,
                  other.morph == ShoreMorph.URCHIN ? .65 : .05);
          opportunity(
              "HUNT",
              id,
              com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
              value.benefit()
                  * (.65 + .35 * com.taremon.shores.biology.LocalFeeding.preyPreference(morph)),
              metabolism.feedingNeed(h),
              .02 + d * .012,
              value.risk(),
              d / 12,
              value.handling(),
              targetAllowed(other) && energy > 200,
              "visible real prey, nonburied, loaded",
              false,
              false,
              other.position(),
              other,
              null);
        }
        if (mates < 3
            && morph.sameBreedingMorph(other.morph)
            && com.taremon.shores.biology.AnimalReproductionController.ready(this)) {
          boolean role =
              morph.bivalve()
                  ? getUUID().compareTo(other.getUUID()) < 0
                  : lifeHistory.sex() == AnimalLifeHistory.Sex.MALE
                      && other.lifeHistory.sex() == AnimalLifeHistory.Sex.FEMALE;
          if (role) {
            mates++;
            opportunity(
                "COURT",
                id,
                com.taremon.anchorlib.biology.genetics.Genome17.Primary.REPRODUCTION,
                .9,
                com.taremon.anchorlib.biology.ai.NeedCurves.reproduction(h, e, p, habitat.score()),
                .15 + d * .01,
                threatLevel,
                d / 12,
                .15,
                com.taremon.shores.biology.AnimalReproductionController.ready(other)
                    && !committedToOther(other),
                "adult/role/available reproductive cycle",
                false,
                false,
                other.position(),
                other,
                null);
          }
        }
      }
      if (entity instanceof com.taremon.shores.fauna.MetabolicBody other
          && morph.guild == ShoreGuilds.CRAB
          && com.taremon.shores.biology.CarriedBroodCourtship.compatible(this, other)) {
        boolean female =
            lifeHistory.sex()
                == com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory.Sex.FEMALE;
        if (female && getUUID().equals(other.reproduction.mate))
          opportunity(
              "RECEPTIVE",
              id,
              com.taremon.anchorlib.biology.genetics.Genome17.Primary.REPRODUCTION,
              .9,
              com.taremon.anchorlib.biology.ai.NeedCurves.reproduction(h, e, p, habitat.score()),
              .05,
              threatLevel,
              d / 12,
              .1,
              true,
              "visible chosen CRAB guild suitor",
              false,
              false,
              other.position(),
              other,
              null);
        else if (!female && mates++ < 3)
          opportunity(
              "COURT",
              id,
              com.taremon.anchorlib.biology.genetics.Genome17.Primary.REPRODUCTION,
              .9,
              com.taremon.anchorlib.biology.ai.NeedCurves.reproduction(h, e, p, habitat.score()),
              .15 + d * .01,
              threatLevel,
              d / 12,
              .15,
              true,
              "adult opposite-sex CRAB guild partner",
              false,
              false,
              other.position(),
              other,
              null);
      }
      if (entity instanceof ShellEntity sh
          && morph == ShoreMorph.CHONKY_SHRIMP
          && shells++ < 3
          && sh.spongeId == null
          && distanceToSqr(sh) < 4) {
        var owner =
            sh.owner != null && level() instanceof ServerLevel sl ? sl.getEntity(sh.owner) : null;
        boolean movable =
            owner == null
                || owner instanceof ArticulatedBody occupant
                    && !occupant.morph().bivalve()
                    && occupant.burial() == 0;
        opportunity(
            "SHELL_PLAY",
            sh.getUUID().toString(),
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.CONDITION,
            1,
            .62,
            .03,
            threatLevel,
            0,
            .05,
            movable && e > .5 && h < .7 && p < .85 && threatLevel < .25,
            "safe manipulation of the same real empty or occupied shell",
            true,
            false,
            null,
            sh,
            null);
      }
      if (entity instanceof ArticulatedBody rival
          && morph == ShoreMorph.HERMIT_CRAB
          && rival.morph == morph
          && !baby
          && !rival.babyVisual()
          && rival.shell() != null
          && rival.shell().protectsHermit(this)
          && distanceToSqr(rival) < 9
          && energy > 500
          && now >= rival.recentlyRobbedUntil) {
        double upgrade =
            shell() == null ? 1 : (rival.shell().quality() - (double) shell().quality()) / 1000.;
        opportunity(
            "SHELL_CONTEST",
            rival.getUUID().toString(),
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY,
            .65 + Math.max(0, upgrade) * .3,
            shell() == null ? .95 : .5,
            .12,
            .2,
            Math.sqrt(distanceToSqr(rival)) / 12,
            .2,
            upgrade > .08 && threatLevel < .25,
            "visible protective occupied shell; real contest and possible withdrawal",
            false,
            false,
            rival.position(),
            rival,
            null);
      }
      if (entity instanceof ShellEntity sh && morph == ShoreMorph.HERMIT_CRAB && shells++ < 3) {
        double current = shell() == null ? 0 : shell().quality() / 1000.,
            quality = sh.quality() / 1000.,
            damage =
                shell() == null
                    ? 1
                    : 1
                        - shell().voxels.presentCount(shell().step())
                            / (double) Math.max(1, shell().total()),
            coverage =
                shell() == null
                    ? 0
                    : Math.min(1, shell().step() / (double) Math.max(1, shell().total()));
        boolean critical = damage >= .65 || coverage <= .45;
        double urgency =
            shell() == null
                ? .95
                : com.taremon.anchorlib.ai.UtilityEngine.smoothstep(
                    .10, .70, Math.max(1 - coverage, damage));
        opportunity(
            "SHELL_SEARCH",
            id,
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY,
            shell() == null ? 1 : Math.min(1, .7 + quality - current),
            urgency,
            .03 + d * .01,
            threatLevel,
            d / 12,
            .2,
            sh.owner == null
                && sh.spongeId == null
                && sh.protectsHermit(this)
                && (shell() == null || quality - current >= (critical ? .000001 : .08)),
            "compatible protective cavity, unoccupied, measured upgrade",
            false,
            false,
            sh.position(),
            sh,
            null);
      }
      if (entity instanceof CarcassEntity carcass && morph == ShoreMorph.HERMIT_CRAB && preys++ < 3)
        opportunity(
            "SCAVENGE",
            id,
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
            Math.min(1, carcass.mass() / .35),
            metabolism.feedingNeed(h),
            .02 + d * .01,
            .01,
            d / 12,
            .05,
            carcass.edible(),
            "real edible carcass",
            false,
            false,
            carcass.position(),
            carcass,
            null);
    }
    if (morph == ShoreMorph.CHONKY_SHRIMP
        && lifeHistory.sex() != AnimalLifeHistory.Sex.MALE
        && com.taremon.shores.biology.AnimalReproductionController.ready(this)
        && !reproduction.fertilized
        && mates == 0)
      opportunity(
          "CLONAL_BROOD",
          "clone:" + getUUID(),
          com.taremon.anchorlib.biology.genetics.Genome17.Primary.REPRODUCTION,
          .6,
          com.taremon.anchorlib.biology.ai.NeedCurves.reproduction(h, e, p, habitat.score()),
          .08,
          threatLevel,
          0,
          .1,
          metabolism.reserve >= .5,
          "facultative isolated paid clonal reproduction",
          false,
          false,
          null,
          null,
          null);
    if (reproduction.mate != null
        && level() instanceof ServerLevel sl
        && sl.getEntity(reproduction.mate) instanceof ArticulatedBody partner
        && partner.reproduction.mate != null
        && partner.reproduction.mate.equals(getUUID())
        && !reproduction.fertilized
        && com.taremon.shores.biology.AnimalReproductionController.ready(partner)
        && (morph.bivalve()
            ? getUUID().compareTo(partner.getUUID()) > 0
            : lifeHistory.sex() != AnimalLifeHistory.Sex.MALE)
        && com.taremon.shores.biology.AnimalReproductionController.ready(this))
      opportunity(
          "RECEPTIVE",
          partner.getUUID().toString(),
          com.taremon.anchorlib.biology.genetics.Genome17.Primary.REPRODUCTION,
          .9,
          com.taremon.anchorlib.biology.ai.NeedCurves.reproduction(h, e, p, habitat.score()),
          .05,
          threatLevel,
          Math.sqrt(distanceToSqr(partner)) / 12,
          .1,
          true,
          "actual eligible courtship partner",
          false,
          false,
          partner.position(),
          partner,
          null);
    layOpportunitySupport =
        reproduction.fertilized && reproduction.gestation >= 600
            ? com.taremon.shores.biology.AnimalReproductionController.findLaySupport(
                this, a, (ServerLevel) level())
            : null;
    if (reproduction.fertilized && reproduction.gestation >= 600)
      opportunity(
          "LAY_BROOD",
          layOpportunitySupport == null ? "" : "block:" + layOpportunitySupport.block(),
          com.taremon.anchorlib.biology.genetics.Genome17.Primary.REPRODUCTION,
          1,
          1,
          .1,
          threatLevel,
          0,
          .1,
          layOpportunitySupport != null && reproductiveSafe(),
          "paid mature brood and concrete loaded laying support",
          false,
          false,
          layOpportunitySupport == null
              ? null
              : new Vec3(
                  a.pos.getX() + layOpportunitySupport.x(),
                  a.pos.getY() + layOpportunitySupport.y(),
                  a.pos.getZ() + layOpportunitySupport.z()),
          null,
          null);
    if (morph.shrimp()) {
      var sl = (ServerLevel) level();
      var mother =
          motherId != null && sl.getEntity(motherId) instanceof ArticulatedBody m && m.isAlive()
              ? m
              : null;
      if (baby
          && mother != null
          && com.taremon.shores.biology.AnimalPerception.sees(this, mother, 8)) {
        double d = Math.sqrt(distanceToSqr(mother));
        opportunity(
            "FOLLOW",
            mother.getUUID().toString(),
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY,
            1,
            com.taremon.anchorlib.ai.UtilityEngine.smoothstep(3, 7, d),
            .02 + d * .01,
            threatLevel,
            d / 12,
            0,
            mother.isAlive(),
            "living mother",
            false,
            false,
            mother.position(),
            mother,
            null);
        if (e > .45 && h < .65 && threatLevel < .25)
          opportunity(
              "PLAY",
              mother.getUUID().toString(),
              com.taremon.anchorlib.biology.genetics.Genome17.Primary.CONDITION,
              .6,
              .45,
              .05,
              threatLevel,
              0,
              .05,
              true,
              "safe energized juvenile near mother",
              true,
              false,
              mother.position().add(Math.cos(now * .02) * .6, 0, Math.sin(now * .02) * .6),
              mother,
              null);
      }
      if (baby
          && (mother == null || !com.taremon.shores.biology.AnimalPerception.sees(this, mother, 8))
          && e > .45
          && h < .65
          && threatLevel < .25) {
        var at = position().add(Math.cos(now * .02) * .6, 0, Math.sin(now * .02) * .6);
        opportunity(
            "PLAY",
            "block:" + BlockPos.containing(at).asLong(),
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.CONDITION,
            .9,
            .55,
            .05,
            threatLevel,
            0,
            .05,
            clearExplorationDestination(BlockPos.containing(at)),
            "safe orphan juvenile movement within its local range",
            true,
            false,
            at,
            null,
            null);
      }
      if (!baby && lifeHistory.sex() == AnimalLifeHistory.Sex.FEMALE) {
        territory.broodRisk = 0;
        for (var entity : entities)
          if (entity instanceof ArticulatedBody child
              && child.babyVisual()
              && getUUID().equals(child.motherId)
              && com.taremon.shores.biology.AnimalPerception.sees(this, child, 8)) {
            var attacker = child.getLastHurtByMob();
            if (morph != ShoreMorph.PRAWN
                && attacker != null
                && attacker.isAlive()
                && child.tickCount - child.getLastHurtByMobTimestamp() < 200
                && distanceToSqr(attacker) < 64
                && hasLineOfSight(attacker)) {
              territory.broodRisk = .95;
              opportunity(
                  "DEFEND_BROOD",
                  attacker.getUUID().toString(),
                  com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY,
                  1,
                  1,
                  .1,
                  .1,
                  Math.sqrt(distanceToSqr(attacker)) / 12,
                  .1,
                  e > .15,
                  "direct recent attacker of own baby",
                  false,
                  true,
                  attacker.position(),
                  attacker,
                  null);
              break;
            }
            double d = Math.sqrt(distanceToSqr(child));
            opportunity(
                "FAMILY",
                child.getUUID().toString(),
                com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY,
                1,
                Math.max(.45, com.taremon.anchorlib.ai.UtilityEngine.smoothstep(6, 14, d)),
                .02 + d * .01,
                threatLevel,
                d / 14,
                .1,
                true,
                "living dependent child",
                false,
                false,
                child.position(),
                child,
                null);
          }
      }
      if (!baby && reproduction.brood != null) {
        var clutch = sl.getEntity(reproduction.brood);
        if (clutch != null) {
          double d = position().distanceTo(clutch.position());
          opportunity(
              "FAMILY",
              clutch.getUUID().toString(),
              com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY,
              1,
              Math.max(.45, com.taremon.anchorlib.ai.UtilityEngine.smoothstep(6, 14, d)),
              .02 + d * .01,
              threatLevel,
              d / 14,
              .1,
              true,
              "real maternal brood",
              false,
              false,
              clutch.position(),
              clutch,
              null);
        }
      }
      if (morph.territorialShrimp()
          && !baby
          && e > .30
          && h < .90
          && !threatActive()
          && territorialIntrusion()
          && now >= conflictCooldown) {
        for (var entity : entities)
          if (entity instanceof ArticulatedBody rival
              && rival.morph == morph
              && !relatedFamily(rival)
              && !rival.babyVisual()
              && com.taremon.shores.biology.AnimalPerception.sees(this, rival, 8)) {
            opportunity(
                "TERRITORY",
                rival.getUUID().toString(),
                com.taremon.anchorlib.biology.genetics.Genome17.Primary.CONDITION,
                territorialState() ? 1 : .65,
                Math.max(.65, territorialDrive),
                .2,
                rival.threatLevel(),
                Math.sqrt(distanceToSqr(rival)) / 12,
                .3,
                true,
                "adult energetic real rival",
                false,
                false,
                rival.position(),
                rival,
                null);
            break;
          }
      }
    }
    boolean seekFood =
        sensedOpportunities.values().stream()
            .noneMatch(
                v ->
                    java.util.Set.of(
                                "FEED",
                                "FILTER",
                                "HUNT",
                                "SCAVENGE",
                                "GRAZE_CORAL",
                                "GRAZE_ANEMONE",
                                "GRAZE_POLYP",
                                "GRAZE_SPONGE",
                                "GRAZE_OPAL")
                            .contains(v.candidate().action())
                        && v.candidate().allowed());
    if (surveyMobile()) {
      int offered = 0;
      for (int i = 0; i < 24 && offered < 3; i++) {
        double radius =
            com.taremon.shores.biology.HabitatSeeking.probeDistance(
                i, baby, habitatSearchFailures + visitedZones.size() / 3);
        double angle =
            new java.util.Random(getUUID().getLeastSignificantBits() ^ (now / 20) * 397L + i * 31L)
                    .nextDouble()
                * Math.PI
                * 2;
        Vec3 at =
            surveyPoint(
                position()
                    .add(
                        Math.cos(angle) * radius,
                        fullSwimmer() ? (i % 3 - 1) * .5 : 0,
                        Math.sin(angle) * radius));
        var bp = BlockPos.containing(at);
        if (!a.contains(at.x, at.y, at.z)
            || !level().hasChunkAt(bp)
            || !clearExplorationDestination(bp)
            || distanceToSqr(at) <= .81) continue;
        long ck = a.grid(level().dimension().location().toString()).cellAt(at.x, at.y, at.z);
        double d = position().distanceTo(at);
        var memory = habitatMemory.recall(ck, age);
        double food = memory == null ? 0 : memory.food();
        double observed =
            com.taremon.shores.biology.PsychologyAwareness.seesPoint(this, at)
                ? cachedHabitatScore(a, ck, bp)
                : -1;
        double routeQuality = observed >= 0 ? observed : .45;
        opportunity(
            "FORAGE",
            "cell:" + ck,
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
            memory == null ? .7 : Math.max(.35, Math.min(1, food)),
            com.taremon.anchorlib.biology.ai.NeedCurves.forage(h),
            .02 + d * .012,
            0,
            d / (fullSwimmer() ? 14 : 12),
            .1,
            h > .25 && seekFood && ck != key,
            "random food search only when no local edible pool is available",
            false,
            false,
            at,
            null,
            null);
        opportunity(
            "EXPLORE",
            "block:" + bp.asLong(),
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENVIRONMENT,
            .50 + .50 * routeQuality,
            1,
            .02 + d * .012,
            threatLevel,
            d / (fullSwimmer() ? 14 : 12),
            .1,
            canSurvey(e),
            "Local survey waypoint, including equal/worse transit cells; seek habitat >= "
                + com.taremon.shores.biology.HabitatSeeking.target(habitat.score()),
            false,
            false,
            at,
            null,
            null);
        opportunity(
            "SEEK_MATE",
            "cell:" + ck,
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.REPRODUCTION,
            .7,
            .9,
            .02 + d * .012,
            threatLevel,
            d / 12,
            .05,
            ck != key
                && com.taremon.shores.biology.AnimalReproductionController.ready(this)
                && sensedOpportunities.values().stream()
                    .noneMatch(
                        v -> v.candidate().action().equals("COURT") && v.candidate().allowed()),
            "reproductive instinct: search unknown nearby area for a visible mate",
            false,
            false,
            at,
            null,
            null);
        offered++;
      }
      if (offered == 0) habitatSearchFailures++;
      else habitatSearchFailures = 0;
    }
    if (morph.shrimp()
        && familyColony.site != null
        && !familyColony.relocationNeeded(a.clock.now())
        && (familyColony.due(a.clock.now()) || familyColony.meeting(a.clock.now()))
        && !reproduction.fertilized) {
      var at = familyColony.formation(getUUID());
      if (a.contains(at.x, at.y, at.z)
          && level().hasChunkAt(BlockPos.containing(at))
          && clearExplorationDestination(BlockPos.containing(at)))
        opportunity(
            "FAMILY_RETURN",
            "block:" + BlockPos.containing(at).asLong(),
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.CONDITION,
            .9 * (1 - h) * (.2 + .8 * e),
            .85,
            .015 + position().distanceTo(at) * .004,
            threatLevel,
            position().distanceTo(at) / 14,
            .03,
            threatLevel < .25 && e > .2,
            "Periodic family reunion at communicated territory",
            true,
            false,
            at,
            null,
            null);
    }
    if (surveyMobile())
      for (var memory : habitatMemory.better(habitat.score(), age)) {
        var at = memory.position();
        var bp = BlockPos.containing(at);
        if (!a.contains(at.x, at.y, at.z)
            || !level().hasChunkAt(bp)
            || !clearExplorationDestination(bp)
            || distanceToSqr(at) < .81) continue;
        double d = position().distanceTo(at);
        opportunity(
            "HABITAT",
            "block:" + bp.asLong(),
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENVIRONMENT,
            1,
            1,
            .02 + d * .012,
            threatLevel,
            d / 14,
            .05,
            canSurvey(e),
            "Return to personally observed habitat >= current + 0.01",
            false,
            false,
            at,
            null,
            null);
      }
    if (surveyMobile())
      for (var hint : com.taremon.shores.biology.PsychologyAwareness.hints(this)) {
        var at = surveyPoint(new Vec3(hint.x(), hint.y(), hint.z()));
        var bp = BlockPos.containing(at);
        if (!a.contains(at.x, at.y, at.z)
            || !level().hasChunkAt(bp)
            || !clearExplorationDestination(bp)
            || distanceToSqr(at) < .81) continue;
        double d = position().distanceTo(at);
        opportunity(
            "HABITAT",
            "block:" + bp.asLong(),
            com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENVIRONMENT,
            hint.confidence(),
            1,
            .02 + d * .012,
            threatLevel,
            d / 14,
            .05,
            true,
            "Learned habitat hint; verify actual values on arrival",
            false,
            false,
            at,
            null,
            null);
      }
    if (sensedOpportunities.values().stream()
        .noneMatch(
            v ->
                java.util.Set.of("HABITAT", "EXPLORE", "SHELL_GROOM")
                        .contains(v.candidate().action())
                    && com.taremon.anchorlib.biology.ai.NormalizedUtility.evaluate(
                            v.candidate(),
                            g,
                            pipelineState.commitment.action().equals(v.candidate().action()))
                        .eligible()))
      opportunity(
          "EXPLORE",
          "",
          com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENVIRONMENT,
          .85,
          1,
          .02,
          threatLevel,
          0,
          .05,
          canSurvey(e),
          "Assess local habitat and resample routes; no reachable observed improvement yet",
          false,
          false,
          null,
          null,
          null);
    if (morph.bivalve() && !substrateValid && !finalAttachment) {
      var in = a.spatial((ServerLevel) level()).request(key);
      if (in != null && in.loaded && !in.dirty) {
        int n = 0;
        for (var support : in.supports) {
          if (n >= 3) break;
          var at =
              new Vec3(
                  a.pos.getX() + support.x(),
                  a.pos.getY() + support.y(),
                  a.pos.getZ() + support.z());
          var bp = BlockPos.containing(at);
          if (!substrate(bp) || !clearWetDestination(bp)) continue;
          n++;
          double d = position().distanceTo(at);
          opportunity(
              "SETTLEMENT",
              "block:" + bp.asLong(),
              com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENVIRONMENT,
              1,
              Math.max(.6, com.taremon.anchorlib.biology.ai.NeedCurves.habitat(habitat.score())),
              .02 + d * .01,
              threatLevel,
              d / 12,
              .1,
              !pelagicBaby(),
              "loaded species-compatible settlement surface",
              false,
              false,
              at,
              null,
              null);
        }
      }
    }
    if (previousOpportunity != null
        && java.util.Set.of("SEEK_MATE", "EXPLORE", "FORAGE", "HABITAT")
            .contains(previousOpportunity.candidate().action())
        && previousOpportunity.destination() != null) {
      var at = previousOpportunity.destination();
      double d = position().distanceTo(at);
      var bp = BlockPos.containing(at);
      if (d < .9 && (fullSwimmer() || surfaceSupported())) {
        pipelineSuccess(.3);
        if (previousOpportunity.candidate().action().equals("EXPLORE")) {
          visitedZones.addLast(bp);
          wellbeingEvent(2);
          while (visitedZones.size() > 12) visitedZones.removeFirst();
        }
        pipelineState.commitment =
            new com.taremon.anchorlib.ai.UtilityEngine.Commitment(
                "",
                new com.taremon.anchorlib.ai.TargetKey.NoTarget(),
                now,
                pipelineState.commitment.id());
      } else if (surveyMobile()
          && (energy > 120 || previousOpportunity.candidate().action().equals("SEEK_MATE"))
          && a.contains(at.x, at.y, at.z)
          && level().hasChunkAt(bp)
          && clearExplorationDestination(bp)) {
        var c = previousOpportunity.candidate();
        boolean valid =
            c.action().equals("SEEK_MATE")
                ? com.taremon.shores.biology.AnimalReproductionController.ready(this)
                    && sensedOpportunities.values().stream()
                        .noneMatch(
                            v -> v.candidate().action().equals("COURT") && v.candidate().allowed())
                : c.action().equals("EXPLORE")
                    ? canSurvey(e)
                    : c.action().equals("FORAGE")
                        ? h > .25 && seekFood
                        : c.action().equals("HABITAT") ? canSurvey(e) : c.allowed();
        var held =
            c.target(c.target(), d / (fullSwimmer() ? 14 : 12), .02 + d * .012)
                .gate(valid, "continue selected concrete physical destination");
        if (c.action().equals("SEEK_MATE"))
          opportunity(
              "SEEK_MATE",
              c.target(),
              c.need(),
              .7,
              .9,
              .02 + d * .012,
              threatLevel,
              d / 12,
              .05,
              valid,
              "continue reproductive search with current continuous utility",
              false,
              false,
              at,
              null,
              null);
        else
          sensedOpportunities.put(
              c.action() + "/" + c.target(), new ShoreOpportunity(held, at, null, null));
      }
    }
    return sensedOpportunities.values().stream().map(ShoreOpportunity::candidate).toList();
  }

  private boolean utilityAct(EcosystemData.Anchor a, long now) {
    if (transitioning()) {
      stop();
      return true;
    }
    if (state().equals("LAY_BROOD") && stateAge() < 80) {
      stop();
      return true;
    }
    long thinkStart = System.nanoTime();
    var candidates = senseOpportunities(a, now);
    intentDecision = intentRegistry.decide(this, candidates);
    var selected =
        intentRegistry.execute(
            this,
            intentDecision,
            c -> {
              var op = sensedOpportunities.get(c.action() + "/" + c.target());
              if (op == null) return "STALE";
              if (op.entity() != null && op.entity().isRemoved()) return "INVALID_TARGET";
              if (op.destination() != null
                  && (!level().hasChunkAt(BlockPos.containing(op.destination()))
                      || !a.contains(op.destination().x, op.destination().y, op.destination().z)))
                return "BLOCKED";
              return "READY";
            },
            c -> {
              var op = sensedOpportunities.get(c.action() + "/" + c.target());
              if (op.entity() != null && !c.action().equals(utilityIntent)) {
                getLookControl().setLookAt(op.entity(), 20, 20);
                presentation(com.taremon.shores.ecology.AnimationCue.SENSORY);
              }
              utilityIntent = c.action();
              selectedFood = op.food();
              if (op.entity() instanceof ArticulatedBody prey && c.action().equals("HUNT"))
                targetId = prey.getUUID();
              if (op.destination() != null
                  && distanceToSqr(op.destination()) > .09
                  && propulsionBlocked()) {
                beginEmergence("Complete emergence before travelling");
                return true;
              }
              switch (c.action()) {
                case "BURROW_MAINTENANCE" -> {
                  return shrimpBurrow.decide(this, a, now);
                }
                case "SAFE" -> {
                  if (op.entity() != null) {
                    rememberedThreat = op.entity().getUUID();
                    lastThreatPosition = op.entity().position();
                  }
                  if (morph.bivalve()) bivalve(a, now);
                  else if (canBurrow()) {
                    stop();
                    if (!com.taremon.shores.ecology.BurrowPose.buried(state()))
                      setState("BURROWING", "burrow", "Hide in real wet soft sediment");
                  } else if (shell() != null) beginRetraction("Selected safety response", false);
                  else {
                    var danger = rememberedThreatPosition();
                    if (danger != null) fleeFrom(danger, "selected safety", false);
                  }
                  return true;
                }
                case "FILTER", "SHELL_BUILD", "SEDIMENT_FILTER" -> {
                  bivalve(a, now);
                  return true;
                }
                case "RECOVER" -> {
                  stop();
                  setState(
                      babyVisual() ? "BABY_RECOVER" : "RECOVER",
                      "idle",
                      "Restore actual health using finite organic reserve");
                  if (getHealth() < getMaxHealth() && metabolism.reserve > .01) {
                    double paid =
                        Math.min(metabolism.reserve, .002 * genetics.profile().recovery());
                    metabolism.reserve -= paid;
                    bodyMass = bodyMass() + paid;
                    heal((float) (paid * 10));
                  }
                  return true;
                }
                case "REFUGE_HOLD" -> {
                  stop();
                  return true;
                }
                case "SHELL_GROOM" -> {
                  stop();
                  if (!state().equals("SHELL_GROOM")) {
                    energy = Math.max(0, energy - 4);
                    groomAfter = now + 2400;
                    setState(
                        "SHELL_GROOM",
                        "shell_groom",
                        "Low-priority shell maintenance; energy paid, no shell bonus");
                  } else if (now - stateStart >= 80) {
                    pipelineSuccess(.05);
                    pipelineState.commitment =
                        com.taremon.anchorlib.ai.UtilityEngine.Commitment.empty();
                    setState("IDLE", "idle", "Shell maintenance completed");
                  }
                  return true;
                }
                case "SHELL_PLAY" -> {
                  var sh =
                      op.entity() instanceof ShellEntity selectedShell ? selectedShell : shell();
                  if (sh != null) {
                    Entity participant =
                        sh.owner != null
                                && level() instanceof ServerLevel sl
                                && sl.getEntity(sh.owner) != this
                            ? sl.getEntity(sh.owner)
                            : sh;
                    if (participant != null
                        && com.taremon.shores.biology.CoordinatedScene.begin(
                            com.taremon.shores.biology.CoordinatedScene.Kind.SHELL_PLAY,
                            this,
                            participant,
                            sh)) return true;
                  }
                  stop();
                  setState(
                      "SHELL_PLAY",
                      "shell_play",
                      "Shared condition opportunity; retained shell UUID and paid energy");
                  return true;
                }
                case "CAMOUFLAGE" -> {
                  if (nearbyAnemone() == null) return false;
                  stop();
                  setDeltaMovement(Vec3.ZERO);
                  setState(
                      "CAMOUFLAGE",
                      "camouflage",
                      "Mimic nearby anemone; stationary independent tentacle sway; hidden from"
                          + " predator perception");
                  return true;
                }
                case "GRAZE_OPAL" -> {
                  var prey = op.entity();
                  if (prey == null
                      || !prey.isAlive()
                      || !com.taremon.shores.biology.PlanktonPrey.matches(prey)) return false;
                  if (distanceToSqr(prey) > 1) {
                    go(prey.position(), .65);
                    setState("FORAGE", locomotion(), "Approach visibly sensed opalescent prey");
                    return true;
                  }
                  stop();
                  targetId = prey.getUUID();
                  setState(
                      "GRAZE_OPAL", "graze", "Consume real opalescent juvenile tissue on contact");
                  if (now - slugLastBite < 40) return true;
                  slugLastBite = now;
                  double before = metabolism.reserve;
                  boolean hit = prey.hurt(damageSources().mobAttack(this), .35f);
                  energy = Math.max(0, energy - 1);
                  if (hit) pipelineSuccess(Math.max(.001, metabolism.reserve - before));
                  return hit;
                }
                case "GRAZE_CORAL", "GRAZE_ANEMONE", "GRAZE_POLYP", "GRAZE_SPONGE" -> {
                  if (op.destination() == null) return false;
                  if (position().distanceToSqr(op.destination()) > 1) {
                    if (!go(op.destination(), .65)) {
                      pipelineFailure("NO_ROUTE");
                      return false;
                    }
                    setState("FORAGE", locomotion(), "Approach visibly sensed cnidarian food");
                    return true;
                  }
                  stop();
                  setState("GRAZE", "graze", "Consume actual coral/anemone tissue on contact");
                  if (now - slugLastBite < 40) return true;
                  var digestion=digestionCell();
                  if(digestion==null)return false;
                  slugLastBite = now;
                  double paid = 0;
                  if (op.entity() instanceof ModularBody cn) {
                    if (cn.isRemoved() || position().distanceToSqr(nearestAnemonePoint(cn)) > 1)
                      return false;
                    paid = Math.min(.012, cn.cycle.body);
                    cn.cycle.body -= paid;
                    cn.cycle.threat = Math.max(cn.cycle.threat, .4);
                    if (cn.cycle.body <= 0) cn.biologicalDeath();
                  } else if (op.entity() instanceof PorousBody sp) {
                    if (sp.isRemoved() || distanceToSqr(sp) > 1) return false;
                    paid = Math.min(.012, sp.cycle.biomass);
                    sp.cycle.biomass -= paid;
                    sp.cycleStage(Math.max(1, Math.min(12, (int) (sp.cycle.biomass / .06) + 1)));
                    if (sp.cycle.biomass <= 0) sp.discard();
                  } else {
                    String id = c.target().substring("organism:".length());
                    var coral = a.biology.get(UUID.fromString(id));
                    if (coral == null) return false;
                    paid = Math.min(.012, coral.biomass);
                    coral.biomass -= paid;
                    if (coral.biomass <= 0) a.biology.die(coral.id);
                  }
                  if (paid > 0) {
                    metabolism.ingest(digestion, paid, .65);
                    lifeHistory.ingest(paid * .65);
                    satiateTissue(paid);
                    energy = Math.max(0, energy - 1);
                    digestion.revision++;
                    a.livingHabitat.invalidate();
                    EcosystemData.get((ServerLevel) level()).setDirty();
                    pipelineSuccess(paid);
                  }
                  return paid > 0;
                }
                case "FEED" -> {
                  return grazeLocal(babyVisual() ? .6 : 1.2);
                }
                case "HUNT" -> {
                  if (morph == ShoreMorph.MUREX) gastropod(a, now);
                  else chonky(a, now);
                  return true;
                }
                case "SHELL_CONTEST" -> {
                  if (!(op.entity() instanceof ArticulatedBody rival) || rival.shell() == null)
                    return false;
                  return com.taremon.shores.biology.CoordinatedScene.begin(
                      com.taremon.shores.biology.CoordinatedScene.Kind.HERMIT_CONTEST,
                      this,
                      rival,
                      rival.shell());
                }
                case "SHELL_SEARCH" -> {
                  if (op.entity() instanceof ShellEntity selectedShell) {
                    observedShellId = selectedShell.getUUID();
                    observedShellPosition = op.destination();
                  }
                  hermit(a, now);
                  return true;
                }
                case "CLONAL_BROOD" -> {
                  if (metabolism.reserve < .5) return false;
                  reproduction.reservedMass = .5;
                  metabolism.reserve -= .5;
                  reproduction.fertilize(genetics.genome(), null, true);
                  wellbeingEvent(20);
                  setState(
                      "INSEMINATED",
                      "courtship",
                      "Facultative clonal brood; paid reserve .5 and lower output");
                  pipelineSuccess(.45);
                  return true;
                }
                case "RECEPTIVE" -> {
                  if (op.entity() instanceof com.taremon.shores.fauna.MetabolicBody offered) {
                    if (!com.taremon.shores.biology.CarriedBroodCourtship.accept(this, offered))
                      return false;
                    reproductiveStop();
                    setState("RECEPTIVE", "courtship", "Choose visible mixed-morph guild suitor");
                    return true;
                  }
                  if (!(op.entity() instanceof ArticulatedBody suitor)
                      || !courtPartnerAvailable(suitor)) return false;
                  if (!suitor.getUUID().equals(reproduction.mate))
                    presentation(com.taremon.shores.ecology.AnimationCue.ACCEPT);
                  reproduction.mate = suitor.getUUID();
                  stop();
                  setState(
                      "RECEPTIVE", "courtship", "Continue selected consenting contact courtship");
                  return true;
                }
                case "COURT" -> {
                  if (op.entity() instanceof com.taremon.shores.fauna.MetabolicBody offered)
                    return com.taremon.shores.biology.CarriedBroodCourtship.step(this, offered);
                  if (op.entity() instanceof ArticulatedBody mate) {
                    if (!mate.getUUID().equals(reproduction.mate))
                      reproduction.courtshipStarted = 0;
                    if (committedToOther(mate)) return false;
                    reproduction.mate = mate.getUUID();
                    return com.taremon.shores.biology.AnimalReproductionController.decide(this, a);
                  }
                  return false;
                }
                case "LAY_BROOD" -> {
                  return com.taremon.shores.biology.AnimalReproductionController.decide(
                      this, a, layOpportunitySupport);
                }
                case "SCAVENGE" -> {
                  var carcass = (CarcassEntity) op.entity();
                  if (distanceToSqr(carcass) > 1.5) {
                    if (!go(carcass.position(), .7)) {
                      pipelineFailure("NO_ROUTE");
                      return false;
                    }
                    setState("SCAVENGE", "forage", "Approach selected finite carcass");
                  } else {
                    stop();
                    var local=digestionCell();
                    if(local==null)return false;
                    double paid = carcass.consume(.02);
                    if (paid > 0) {
                      metabolism.ingest(
                          local,
                          paid,
                          (morph == ShoreMorph.SEA_SLUG
                              ? .75
                              : com.taremon.shores.biology.LocalFeeding.preyEfficiency(morph)));
                      lifeHistory.ingest(
                          paid
                              * (morph == ShoreMorph.SEA_SLUG
                                  ? .75
                                  : com.taremon.shores.biology.LocalFeeding.preyEfficiency(morph)));
                      satiateTissue(paid);
                      pipelineSuccess(paid);
                      setState("FEED", "feed", "Eat real finite carcass mass");
                    }
                  }
                  return true;
                }
                case "SETTLEMENT" -> {
                  if (position().distanceToSqr(op.destination()) > .1) {
                    if (!go(op.destination(), .6)) {
                      pipelineFailure("NO_ROUTE");
                      return false;
                    }
                    setState(
                        "SEEK_SUBSTRATE",
                        "foot_walk",
                        "Transfer to globally selected settlement surface");
                  } else {
                    sampleHabitat(a);
                    if (!substrate(blockPosition())) {
                      pipelineFailure("INVALID_TARGET");
                      return false;
                    }
                    stop();
                    setState(
                        "FILTERING",
                        "filter_cirri",
                        "Contact reached; species settlement gate validated");
                  }
                  return true;
                }
                case "DEFEND_BROOD" -> {
                  if (distanceToSqr(op.entity()) > 2) {
                    if (!go(op.destination(), .9)) {
                      pipelineFailure("NO_ROUTE");
                      return false;
                    }
                    setState(
                        "MATERNAL_INTERCEPT",
                        "patrol",
                        "Intercept real recent attacker of own baby");
                  } else {
                    stop();
                    energy = Math.max(0, energy - 10);
                    op.entity().hurt(damageSources().mobAttack(this), .2f);
                    var away = op.entity().position().subtract(position()).normalize().scale(.15);
                    op.entity().push(away.x, away.y, away.z);
                    setState(
                        "MATERNAL_DEFEND",
                        "attack",
                        "Physical protective attack with real energy cost");
                  }
                  return true;
                }
                case "TERRITORY" -> {
                  var rival = (ArticulatedBody) op.entity();
                  targetId = rival.getUUID();
                  if (state().equals("TERRITORIAL_DISPLAY")
                      && now - stateStart < TestBalance.TERRITORIAL_DISPLAY_BEHAVIOR_TICKS)
                    return true;
                  if (state().equals("TERRITORIAL_DISPLAY")
                      || state().equals("TERRITORIAL_FIGHT")
                      || state().equals("TERRITORIAL_CHASE")) territorialFight(a, rival, now);
                  else startTerritorialChallenge(a, rival, now);
                  return true;
                }
                case "FAMILY_RETURN" -> {
                  if (position().distanceToSqr(op.destination()) > 1) {
                    if (!go(op.destination(), .7)) {
                      pipelineFailure("NO_ROUTE");
                      return false;
                    }
                    setState(
                        "FAMILY_TRAVEL", locomotion(), "Return together to known family territory");
                  } else {
                    stop();
                    familyColony.arrived(a.clock.now());
                    setState("SOCIAL", "idle", "Family reunion in shared territory");
                    if (familyColony.nearby(a.clock.now()) > 0) wellbeingContact(3);
                  }
                  return true;
                }
                case "SOCIAL" -> {
                  if (!(op.entity() instanceof ArticulatedBody other) || !other.isAlive())
                    return false;
                  if (distanceToSqr(other) > 4) {
                    go(other.position(), .6);
                    setState(
                        "SOCIAL_APPROACH", locomotion(), "Approach visually perceived conspecific");
                  } else {
                    stop();
                    setState("SOCIAL", "idle", "Real nearby conspecific contact");
                    wellbeingContact(relatedFamily(other) ? 3 : 2);
                    com.taremon.shores.biology.PsychologyAwareness.social(this, other);
                  }
                  return true;
                }
                case "FAMILY" -> {
                  if (op.entity() != null && distanceToSqr(op.entity()) < 4) {
                    stop();
                    setState(
                        "MATERNAL_CARE",
                        "idle",
                        "Reached dependent offspring; actual close parental care");
                    wellbeingContact(3);
                    if (op.entity()
                        instanceof com.taremon.anchorlib.biology.organism.BiologicalOrganism child)
                      com.taremon.shores.biology.PsychologyAwareness.social(this, child);
                    return true;
                  }
                  if (op.destination() == null) return false;
                  if (!go(op.destination(), .7)) {
                    pipelineFailure("NO_ROUTE");
                    return false;
                  }
                  setState("MATERNAL_RETURN", locomotion(), "Return to actual offspring");
                  return true;
                }
                case "HABITAT", "EXPLORE" -> {
                  if (op.destination() != null) {
                    if (position().distanceToSqr(op.destination()) <= .04) {
                      pipelineSuccess(.1);
                      pipelineState.accept(null, simulationNow());
                      utilityIntent = "";
                      stop();
                      setState(
                          "ASSESS_HABITAT",
                          "sensory_orient",
                          "Reached selected waypoint; observe and choose next goal");
                      return true;
                    }
                    if (retracted() || burial() > 0) {
                      beginEmergence("Leave shell or sediment refuge before travelling");
                      return true;
                    }
                    if (!go(op.destination(), .7)) {
                      pipelineFailure("NO_ROUTE");
                      return false;
                    }
                    setState("EXPLORE_HABITAT", locomotion(), c.gate());
                  } else {
                    stop();
                    if (!retracted() && !transitioning() && burial() == 0)
                      setState(
                          "ASSESS_HABITAT",
                          "sensory_orient",
                          routineMobile()
                              ? "Survey local habitat; retry blocked routes"
                              : "Attached organism assesses its current habitat without detaching");
                    else
                      reason = "Assess habitat while preserving current refuge; no feasible route";
                  }
                  return true;
                }
                case "SEEK_WATER", "SEEK_MATE", "FOLLOW", "PLAY", "FORAGE" -> {
                  if (op.destination() != null) {
                    if (!go(op.destination(), .7)) {
                      pipelineFailure("NO_ROUTE");
                      return false;
                    }
                    setState(
                        c.action().equals("SEEK_WATER")
                            ? "SEEK_WATER"
                            : c.action().equals("SEEK_MATE")
                                ? "SEEK_MATE"
                                : c.action().equals("EXPLORE")
                                    ? babyVisual() ? "BABY_EXPLORE" : "EXPLORE_HABITAT"
                                    : c.action().equals("FAMILY")
                                        ? "MATERNAL_RETURN"
                                        : c.action().equals("PLAY")
                                            ? "BABY_PLAY"
                                            : c.action().equals("FOLLOW")
                                                ? "BABY_FOLLOW"
                                                : "FORAGE",
                        locomotion(),
                        "Concrete globally selected destination " + c.target());
                    return true;
                  }
                  return false;
                }
                default -> {
                  restInShelter();
                  return true;
                }
              }
            });
    if (selected == null) {
      utilityIntent = "";
      stop();
      if (energy <= 200 && !threatActive()) {
        utilityIntent = "REST";
        restInShelter();
        reason =
            "No eligible affordable action while exhausted; recover in existing shelter and retry";
      } else if (retracted() || transitioning()) {
        reason = "No eligible action; retain sheltered pose";
      } else {
        utilityIntent = "";
        setState(
            "ASSESS_HABITAT",
            "sensory_orient",
            "Physical proposals failed; observe and retry local goal search");
      }
    } else if (selected != intentDecision.chosen())
      intentDecision =
          new com.taremon.anchorlib.biology.ai.NormalizedUtility.Decision(
              selected, intentDecision.evaluations());
    com.taremon.anchorlib.biology.ai.IntentRegistry.TELEMETRY.fullDecision(
        System.nanoTime() - thinkStart);
    return true;
  }

  public boolean courtPartnerAvailable(ArticulatedBody other) {
    return !committedToOther(other) && !other.committedToOther(this);
  }

  private boolean committedToOther(ArticulatedBody offered) {
    if (morph.guild == ShoreGuilds.CRAB
        && reproduction.mate != null
        && !reproduction.mate.equals(offered.getUUID())
        && level() instanceof ServerLevel l
        && l.getEntity(reproduction.mate) instanceof com.taremon.shores.fauna.MetabolicBody n
        && getUUID().equals(n.reproduction.mate)
        && com.taremon.shores.biology.CarriedBroodCourtship.ready(n)
        && distanceToSqr(n) <= 64) return true;
    return reproduction.mate != null
        && !reproduction.mate.equals(offered.getUUID())
        && level() instanceof ServerLevel sl
        && sl.getEntity(reproduction.mate) instanceof ArticulatedBody chosen
        && getUUID().equals(chosen.reproduction.mate)
        && isAlive()
        && chosen.isAlive()
        && com.taremon.shores.biology.AnimalReproductionController.ready(chosen)
        && distanceToSqr(chosen) <= 64;
  }

  public void restInShelter() {
    if (!java.util.Set.of("REST", "RECOVER").contains(utilityIntent)) {
      utilityIntent = "REST";
      pipelineState.accept(null, simulationNow());
    }
    stop();
    if (burial() > 0 && capabilities().has(
        com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.BURROW)) {
      setState("BURIED_REST", "retract", "Sleep hidden in sediment with retracted cirri");
      return;
    }
    if (!morph.bivalve() && shell() == null && canBurrow()) {
      if (!com.taremon.shores.ecology.BurrowPose.buried(state()))
        setState("BURROWING", "burrow", "Rest in real wet soft sediment");
      return;
    }
    if (shell() != null
        && (morph.bivalve()
            || morph == ShoreMorph.HERMIT_CRAB
            || morph.guild == ShoreGuilds.GASTROPOD)) {
      if (!retracted() && !state().equals("RETRACTING") && !state().equals("HOLDFAST_RETRACTING"))
        beginRetraction(
            "Rest inside shell until another biological action is selected",
            morph == ShoreMorph.RAZOR_LIMPET);
      return;
    }
    setState(
        babyVisual() && morph.shrimp() ? "BABY_REST" : "REST",
        morph.shrimp() ? "sleep" : "idle",
        "Selected shared physiological recovery");
  }

  private boolean clearExplorationDestination(BlockPos p) {
    return clearWetDestination(p)
        || (canUseLand()
            && level().getFluidState(p).isEmpty()
            && level().getBlockState(p.below()).isSolid()
            && level()
                .noCollision(
                    this,
                    getBoundingBox()
                        .move(p.getX() + .5 - getX(), p.getY() - getY(), p.getZ() + .5 - getZ())));
  }

  private boolean clearWetDestination(BlockPos p) {
    return com.taremon.shores.biology.EcosystemWater.water(level(), Vec3.atCenterOf(p))
        && level()
            .noCollision(
                this,
                getBoundingBox()
                    .move(p.getX() + .5 - getX(), p.getY() - getY(), p.getZ() + .5 - getZ()));
  }

  private void seekSubstrate(EcosystemData.Anchor a) {
    long now = simulationNow();
    if (moveGoal != null && !navigation.isDone() && substrate(moveGoal) && now < substrateSearchAt)
      return;
    if (now < substrateSearchAt && state().equals("SEEK_SUBSTRATE")) return;
    substrateSearchAt = now + 80 + getId() % 20;
    java.util.List<BlockPos> candidates = new ArrayList<>();
    BlockPos center = blockPosition();
    for (int x = -6; x <= 6; x++)
      for (int z = -6; z <= 6; z++)
        for (int y = -3; y <= 3; y++) {
          BlockPos p = center.offset(x, y, z);
          if (a.contains(p.getX() + .5, p.getY(), p.getZ() + .5)
              && age >= abandonedDestinations.getOrDefault(p, 0L)
              && substrate(p)
              && clearWetDestination(p)
              && canSee(p)) candidates.add(p);
        }
    candidates.sort(Comparator.comparingDouble(p -> center.distSqr(p)));
    substrateCandidates = candidates.size();
    int checked = 0;
    for (BlockPos p : candidates) {
      if (checked++ >= 16) break;
      var path = budgetPath(p);
      if (path != null && path.canReach()) {
        navigation.moveTo(path, morph == ShoreMorph.RAZOR_LIMPET ? .2 : .65);
        moveGoal = p;
        setState(
            "SEEK_SUBSTRATE",
            "foot_walk",
            "Reachable submerged substrate selected from "
                + substrateCandidates
                + " collision-free candidates; kelp and seagrass are traversable");
        return;
      }
    }
    explore(a, "SUBSTRATE", a.survey.knows(PhysicalAffordances.settlement(morph)));
  }

  private void fleeWithShell(Vec3 danger, long now) {
    if (danger == null) {
      stop();
      return;
    }
    if (lastEscapePosition == null || now - lastEscapeProgressTick >= 20) {
      if (lastEscapePosition != null && distanceToSqr(lastEscapePosition) < .04)
        failedEscapePaths++;
      else failedEscapePaths = 0;
      lastEscapePosition = position();
      lastEscapeProgressTick = now;
    }
    Vec3 away = position().subtract(danger).multiply(1, 0, 1);
    if (away.lengthSqr() < .001) away = new Vec3(1, 0, 0);
    away = away.normalize();
    if (!state().equals("SHELL_FLEE")) navigation.stop();
    if (navigation.isDone() || failedEscapePaths > 0) {
      boolean found = false;
      for (int i = 0; i < 12; i++) {
        BlockPos p =
            BlockPos.containing(
                position()
                    .add(away.scale(3 + i % 3))
                    .add(random.nextInt(5) - 2, random.nextInt(3) - 1, random.nextInt(5) - 2));
        if (!clearWetDestination(p)) continue;
        var path = budgetPath(p);
        if (path != null && path.canReach()) {
          navigation.moveTo(path, 1.1);
          moveGoal = p;
          found = true;
          break;
        }
      }
      if (!found) {
        failedEscapePaths++;
        stop();
      }
    }
    entityData.set(UPRIGHT, false);
    setState(
        "SHELL_FLEE",
        "shell_flee",
        "Escape retaining the same shell UUID; rhythmic valve claps. Blocked escape checks="
            + failedEscapePaths);
    nextDecision = now + 10;
  }

  private void gastropod(EcosystemData.Anchor a, long now) {
    var prey = targetCreature();
    if (!targetAllowed(prey)) return;
    if (!drillContact(prey)) {
      if (!pursue(prey, now)) {
        pipelineFailure("NO_ROUTE");
        return;
      }
      setState("APPROACH_PREY", "crawl", "Approach the globally selected prey UUID");
      return;
    }
    stop();
    if (state().equals("FEED")) return;
    if (!state().equals("DRILLING")) {
      drillProgress = 0;
      setState("DRILLING", "drill", "Contact with selected shell; localized persistent bore");
    }
  }

  private void findForage() {
    BlockPos found = null;
    for (int i = 0; i < 24; i++) {
      BlockPos p =
          blockPosition()
              .offset(random.nextInt(11) - 5, random.nextInt(3) - 1, random.nextInt(11) - 5);
      if (age >= abandonedDestinations.getOrDefault(p, 0L)
          && forage(p)
          && canSee(p)
          && (anchor() == null || anchor().contains(p.getX() + .5, p.getY(), p.getZ() + .5))) {
        found = p;
        break;
      }
    }
    if (found == null) {
      var a = anchor();
      if (a != null) {
        explore(a, "FORAGE", false);
        return;
      }
    }
    if (found != null) go(Vec3.atBottomCenterOf(found), .65);
    commitState(
        "FORAGE",
        morph.shrimp() ? "forage" : locomotion(),
        found == null
            ? "Searching loaded cells for edible biomass"
            : "Local biomass found; move to its cell before eating",
        TestBalance.BEHAVIOR_COMMIT_FORAGE_TICKS);
  }

  private boolean canSee(BlockPos p) {
    return level()
            .clip(
                new net.minecraft.world.level.ClipContext(
                    getEyePosition(),
                    Vec3.atCenterOf(p),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE,
                    this))
            .getType()
        == net.minecraft.world.phys.HitResult.Type.MISS;
  }

  private void explore(EcosystemData.Anchor a, String purpose, boolean known) {
    if (!optionalAction(
        "EXPLORE",
        purpose.equals("HABITAT")
            ? com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENVIRONMENT
            : purpose.equals("SHELL")
                ? com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY
                : com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
        1,
        purpose.equals("SHELL")
            ? shellInterest
            : purpose.equals("HABITAT") ? 1 - habitat.score() : .35 + .65 * hunger / 1000.,
        .2,
        threatLevel,
        .15)) {
      stop();
      restInShelter();
      return;
    }
    long now = simulationNow();
    if (energy < 100 || state().equals("EXPLORATION_REST") && energy < 300) {
      stop();
      restInShelter();
      return;
    }
    if (!purpose.equals(explorationPurpose)
        || explorationZone == null
        || now >= explorationUntil
        || distanceToSqr(Vec3.atCenterOf(explorationZone)) < 9) {
      if (explorationZone != null) {
        visitedZones.addLast(explorationZone);
        while (visitedZones.size() > 12) visitedZones.removeFirst();
      }
      explorationPurpose = purpose;
      explorationZone = null;
      for (int i = 0; i < 32; i++) {
        var q =
            a.pos.offset(
                random.nextInt(a.geometry.sideBlocks()) + a.geometry.minBlock(),
                random.nextInt(a.geometry.sideBlocks()) + a.geometry.minBlock(),
                random.nextInt(a.geometry.sideBlocks()) + a.geometry.minBlock());
        if (!a.contains(q.getX() + .5, q.getY(), q.getZ() + .5)
            || visitedZones.stream().anyMatch(v -> v.distSqr(q) < 64)) continue;
        explorationZone = q;
        break;
      }
      explorationUntil = now + 240;
      if (explorationZone == null) explorationZone = a.pos;
    }
    if (!navigation.isDone() && moveGoal != null) {
      setState(
          "EXPLORE_" + purpose,
          locomotion(),
          known
              ? "Resource exists in ecosystem; exploring until visible"
              : "Surveying ecosystem zones for resources");
      return;
    }
    Vec3 target = Vec3.atCenterOf(explorationZone);
    Vec3 delta = target.subtract(position());
    for (int i = 0; i < 20; i++) {
      var p =
          BlockPos.containing(
              position()
                  .add(
                      ExplorationRules.step(delta.x) + random.nextInt(7) - 3,
                      Math.max(-2, Math.min(2, delta.y)) + random.nextInt(5) - 2,
                      ExplorationRules.step(delta.z) + random.nextInt(7) - 3));
      if (!a.contains(p.getX() + .5, p.getY(), p.getZ() + .5)
          || !level().hasChunkAt(p)
          || !clearExplorationDestination(p)) continue;
      var route = budgetPath(p);
      if (route != null
          && PursuitRules.usableRoute(route.canReach(), route.getNodeCount())
          && navigation.moveTo(route, .65)) {
        moveGoal = p;
        setState(
            "EXPLORE_" + purpose,
            locomotion(),
            known
                ? "Known regional resource; wandering between zones until visual contact"
                : "Exploring a new ecosystem zone; local senses find direct targets");
        return;
      }
    }
    explorationFailures++;
    explorationUntil = now;
    stop();
    setState(
        "EXPLORE_" + purpose,
        "idle",
        "No reachable exploration waypoint; choose another zone. Failed routes="
            + explorationFailures);
  }

  private boolean nearWater() {
    for (int x = -2; x <= 2; x++)
      for (int z = -2; z <= 2; z++)
        if (com.taremon.shores.biology.EcosystemWater.water(
            level(), Vec3.atCenterOf(blockPosition().offset(x, 0, z)))) return true;
    return false;
  }

  private ShellEntity emptyShell(long now) {
    return level()
        .getEntitiesOfClass(
            ShellEntity.class,
            getBoundingBox().inflate(8),
            s ->
                s.owner == null
                    && (anchor() == null || anchor().contains(s.getX(), s.getY(), s.getZ()))
                    && ExplorationRules.visible(distanceToSqr(s), hasLineOfSight(s))
                    && s.protectsHermit(this)
                    && s.spongeId == null
                    && (inspectedShell == null
                        || !s.getUUID().equals(inspectedShell)
                        || now - lastInspection > (shell() == null ? 120 : 1200)))
        .stream()
        .min(Comparator.comparingDouble(this::distanceToSqr))
        .orElse(null);
  }

  private void hermit(EcosystemData.Anchor a, long now) {
    var chosen = pipelineEntity();
    if (!(chosen instanceof ShellEntity candidate)
        || candidate.owner != null
        || candidate.spongeId != null
        || !candidate.protectsHermit(this)) {
      pipelineFailure("INVALID_TARGET");
      return;
    }
    if (babyVisual()) {
      if (!candidate.getUUID().equals(shellInspection.candidate))
        shellInspection.begin(candidate.getUUID(), age);
      com.taremon.shores.biology.JuvenileHermit.decide(this);
      return;
    }
    if (distanceToSqr(candidate) > 2.25
        && !getBoundingBox().inflate(.15).intersects(candidate.getBoundingBox())) {
      if (!approachShell(candidate)) {
        pipelineFailure("NO_ROUTE");
        return;
      }
      setState("SHELL_SEARCH", "walk", "Approach globally selected compatible shell UUID");
      return;
    }
    stop();
    getLookControl().setLookAt(candidate, 20, 20);
    if (shell() == null) {
      if (!com.taremon.shores.biology.CoordinatedScene.begin(
          com.taremon.shores.biology.CoordinatedScene.Kind.HERMIT_EXCHANGE,
          this,
          candidate,
          candidate)) pipelineFailure("CONTACT_UNAVAILABLE");
      return;
    }
    if (!state().equals("INSPECT_SHELL")) {
      energy = Math.max(0, energy - 10);
      setState("INSPECT_SHELL", "inspect_shell", "Inspect selected quality upgrade");
      return;
    }
    if (now - stateStart < 40) return;
    pendingShell = candidate.getUUID();
    setState(
        "SHELL_SWITCH",
        "shell_exchange",
        "Accept already scored upgrade after physical inspection");
    nextDecision = now + 12;
  }

  private boolean approachShell(ShellEntity shell) {
    Vec3 delta = shell.position().subtract(position());
    if (delta.lengthSqr() <= 9 && com.taremon.shores.biology.OrganismObstacles.clear(this, delta)) {
      navigation.stop();
      directPursuit = shell.position();
      moveGoal = shell.blockPosition();
      moveControl.setWantedPosition(directPursuit.x, directPursuit.y, directPursuit.z, .8);
      return true;
    }
    directPursuit = null;
    var center = shell.blockPosition();
    for (int dy = 0; dy <= 1; dy++)
      for (int dx = -1; dx <= 1; dx++)
        for (int dz = -1; dz <= 1; dz++) {
          var p = center.offset(dx, dy, dz);
          if (!level()
              .noCollision(
                  this,
                  getBoundingBox()
                      .move(p.getX() + .5 - getX(), p.getY() - getY(), p.getZ() + .5 - getZ())))
            continue;
          var route = budgetPath(p);
          if (route != null
              && PursuitRules.usableRoute(route.canReach(), route.getNodeCount())
              && navigation.moveTo(route, .8)) {
            moveGoal = p;
            return true;
          }
        }
    return false;
  }

  private boolean territorialState() {
    return Set.of("TERRITORIAL_CHASE", "TERRITORIAL_DISPLAY", "TERRITORIAL_FIGHT")
        .contains(state());
  }

  private boolean surrenderCandidate(ArticulatedBody c) {
    return c.energy <= 100
        || c.getHealth() <= c.getMaxHealth() * TestBalance.TERRITORIAL_SURRENDER_HEALTH_RATIO;
  }

  private void expelChonky(
      EcosystemData.Anchor a, ArticulatedBody loser, ArticulatedBody winner, long now) {
    loser.excludedAnchorId = null;
    loser.expelledUntil = 0;
    loser.conflictCooldown = loser.simulationTime.after(TestBalance.TERRITORIAL_CONFLICT_COOLDOWN);
    loser.territoryYieldUntil = loser.conflictCooldown;
    loser.targetId = null;
    loser.resourceId = null;
    loser.resourceCenter = null;
    loser.behaviorCommitUntil = 0;
    loser.pipelineState.accept(null, loser.simulationNow());
    loser.rememberThreat(winner, TestBalance.THREAT_DIRECT);
    loser.fleeFrom(winner.position(), "lost local territorial contest", false);
    a.territories.remove(loser.getUUID());
    loser.forceDecision();
    winner.targetId = null;
    winner.conflictCooldown =
        winner.simulationTime.after(TestBalance.TERRITORIAL_CONFLICT_COOLDOWN);
    winner.behaviorCommitUntil = 0;
    winner.setState("PATROL", "patrol", "Territorial rival surrendered; retain the resource area");
    winner.log("TERRITORIAL_SURRENDER loser=" + loser.label() + " local retreat");
  }

  private void territorialFight(EcosystemData.Anchor a, ArticulatedBody rival, long now) {
    if (rival == null
        || !rival.isAlive()
        || !a.id.equals(rival.ecosystemId)
        || !a.contains(rival)) {
      targetId = null;
      conflictCooldown = now + 200;
      setState("PATROL", "patrol", "Territorial opponent no longer available");
      return;
    }
    if (distanceToSqr(rival) > 2.25) {
      go(rival.position(), 1.15);
      setState("TERRITORIAL_CHASE", "patrol", "Close distance for a real territorial contest");
      return;
    }
    stop();
    setState(
        "TERRITORIAL_FIGHT", "attack", "Close territorial fight: damage and Energy loss are real");
    if (surrenderCandidate(this)
        && random.nextDouble() < TestBalance.TERRITORIAL_SURRENDER_CHANCE) {
      expelChonky(a, this, rival, now);
      return;
    }
    if (surrenderCandidate(rival)
        && random.nextDouble() < TestBalance.TERRITORIAL_SURRENDER_CHANCE) {
      expelChonky(a, rival, this, now);
      return;
    }
    if (now - lastAttack >= TestBalance.TERRITORIAL_STRIKE_INTERVAL) {
      replay();
      rival.hurt(damageSources().mobAttack(this), 1.0f);
      energy = Math.max(0, energy - 15);
      rival.energy = Math.max(0, rival.energy - 10);
      lastAttack = now;
      nextDecision = now + TestBalance.TERRITORIAL_STRIKE_INTERVAL;
      if (!rival.isAlive()) {
        targetId = null;
        conflictCooldown = now + TestBalance.TERRITORIAL_CONFLICT_COOLDOWN;
        log("TERRITORIAL_FATALITY " + rival.label());
        return;
      }
      if (surrenderCandidate(rival)
          && random.nextDouble() < TestBalance.TERRITORIAL_SURRENDER_CHANCE)
        expelChonky(a, rival, this, now);
    }
  }

  private void startTerritorialChallenge(EcosystemData.Anchor a, ArticulatedBody rival, long now) {
    targetId = rival.getUUID();
    rival.targetId = getUUID();
    stop();
    rival.stop();
    energy = Math.max(0, energy - 20);
    rival.energy = Math.max(0, rival.energy - 10);
    setState(
        "TERRITORIAL_DISPLAY",
        "territorial_display",
        "Perceived unrelated rival: challenge before combat");
    rival.setState(
        "TERRITORIAL_DISPLAY", "territorial_display", "Responding to a territorial challenge");
    nextDecision = now + TestBalance.TERRITORIAL_DISPLAY_BEHAVIOR_TICKS;
    rival.nextDecision = rival.simulationTime.after(TestBalance.TERRITORIAL_DISPLAY_BEHAVIOR_TICKS);
    log("TERRITORIAL_CHALLENGE " + rival.label());
  }

  public boolean familyGraze(double demand) {
    return grazeLocal(demand);
  }

  public Vec3 familyThreatPosition() {
    return rememberedThreatPosition();
  }

  public void familyUtility(com.taremon.anchorlib.biology.ai.NormalizedUtility.Decision d) {
    feedingDecision = d;
  }

  public boolean familyHunt(EcosystemData.Anchor a, long now) {
    if (!pipelineState.commitment.action().equals("HUNT")) return false;
    var prey = targetCreature();
    if (!targetAllowed(prey)) return false;
    attack(prey, "FEEDING_HUNT", now);
    return true;
  }

  private void chonky(EcosystemData.Anchor a, long now) {
    var target = targetCreature();
    if (targetAllowed(target)) attack(target, "FEEDING_HUNT", now);
  }

  private BlockPos territoryCenter() {
    return familyColony.site != null
        ? BlockPos.containing(familyColony.site)
        : resourceCenter != null ? resourceCenter : home != null ? home : blockPosition();
  }

  /** Territorial pressure comes from a perceived intrusion, never a guild population quota. */
  private boolean territorialIntrusion() {
    Vec3 center = Vec3.atCenterOf(territoryCenter());
    double radius = Math.max(1, Math.min(6, territory.radius));
    for (var entity : localEntities)
      if (entity instanceof ArticulatedBody c
          && c != this
          && c.isAlive()
          && c.morph == morph
          && !c.babyVisual()
          && !relatedFamily(c)
          && center.distanceToSqr(c.position()) < radius * radius
          && com.taremon.shores.biology.AnimalPerception.sees(this, c, 8)) return true;
    return false;
  }

  /** Existing opportunistic prey is evaluated by hunger, cost and risk, not an excess count. */
  private boolean additionalPrey(ArticulatedBody c) {
    return c.morph.guild == ShoreGuilds.GASTROPOD || c.morph == ShoreMorph.HERMIT_CRAB;
  }

  private boolean pursue(ArticulatedBody c, long now) {
    double chaseSpeed = morph.muricid() ? .5 : 1.3;
    Vec3 delta = c.position().subtract(position());
    if (PursuitRules.finalApproach(
        delta.lengthSqr(), com.taremon.shores.biology.OrganismObstacles.clear(this, delta))) {
      navigation.stop();
      directPursuit = c.position();
      moveGoal = c.blockPosition();
      moveControl.setWantedPosition(directPursuit.x, directPursuit.y, directPursuit.z, chaseSpeed);
      return true;
    }
    directPursuit = null;
    if (!navigation.isDone() && moveGoal != null && moveGoal.distSqr(c.blockPosition()) <= 2)
      return true;
    java.util.List<BlockPos> candidates = new ArrayList<>();
    BlockPos center = c.blockPosition();
    candidates.add(center);
    for (int y = 0; y <= 1; y++)
      for (Direction d : Direction.Plane.HORIZONTAL) candidates.add(center.relative(d).above(y));
    candidates.sort(Comparator.comparingDouble(p -> p.distSqr(center)));
    for (BlockPos p : candidates) {
      if (!clearWetDestination(p)) continue;
      var route = budgetPath(p);
      if (route != null
          && PursuitRules.usableRoute(route.canReach(), route.getNodeCount())
          && navigation.moveTo(route, chaseSpeed)) {
        moveGoal = p;
        return true;
      }
    }
    return false;
  }

  public boolean consuming(Entity prey) {
    return prey.getUUID().equals(targetId)
        && (state().equals("GRAZE_OPAL")
                && distanceToSqr(prey) <= 1
                && com.taremon.shores.biology.PlanktonPrey.matches(prey)
            || morph.muricid() && state().equals("FEED")
            || (morph.shrimp() || morph == ShoreMorph.HERMIT_CRAB)
                && Set.of("FEEDING_HUNT", "REGULATORY_HUNT").contains(state()));
  }

  public void ingestPreyTissue(double food) {
    if (!(food > 0)) return;
    var a = anchor();
    if (a == null || !a.contains(this)) return;
    if (larvalDiet())
      metabolism.ingest(
          a.biology.cell(
              a.grid(level().dimension().location().toString()).cellAt(getX(), getY(), getZ())),
          food);
    else
      metabolism.ingest(
          a.biology.cell(
              a.grid(level().dimension().location().toString()).cellAt(getX(), getY(), getZ())),
          food,
          (morph == ShoreMorph.SEA_SLUG
              ? .75
              : com.taremon.shores.biology.LocalFeeding.preyEfficiency(morph)));
    lifeHistory.ingest(
        food
            * (larvalDiet()
                ? 1
                : (morph == ShoreMorph.SEA_SLUG
                    ? .75
                    : com.taremon.shores.biology.LocalFeeding.preyEfficiency(morph))));
    satiateTissue(food);
    log("TISSUE_FEED paid mass=" + food);
    EcosystemData.get((ServerLevel) level()).setDirty();
  }

  private void satiateTissue(double food) {
    nutritionCredit += food * 8 * TestBalance.HUNGER_UNITS_PER_FILTER_FOOD;
    int credit = (int) Math.floor(nutritionCredit);
    nutritionCredit -= credit;
    hunger = EcologyMath.clamp(hunger - credit);
    if (hunger < 1000) starvationTicks = 0;
  }

  private void attack(ArticulatedBody c, String purpose, long now) {
    if (morph == ShoreMorph.PRAWN) return;
    if (morph == ShoreMorph.MANTIS_SHRIMP
        && com.taremon.shores.biology.CoordinatedScene.begin(
            com.taremon.shores.biology.CoordinatedScene.Kind.MANTIS_DEFEND, this, c, null)) return;
    if (distanceToSqr(c) > 1.5) {
      if (!pursue(c, now)) {
        blockedPrey = c.getUUID();
        blockedPreyUntil = now + 200;
        targetId = null;
        pursuitRouteFailures++;
        stop();
        setState(
            "HUNT_BLOCKED",
            "idle",
            "No collision-free route to prey; retry another target. Failed routes="
                + pursuitRouteFailures);
        nextDecision = now + 20;
        return;
      }
      setState(
          purpose,
          "walk",
          directPursuitActive()
              ? "Collision-checked precise final approach to prey"
              : "Following visible prey: distance="
                  + String.format(Locale.ROOT, "%.1f", Math.sqrt(distanceToSqr(c)))
                  + "; selected by normalized paid-tissue Utility");
      nextDecision = now + 10;
      return;
    }
    stop();
    setState(purpose, "attack", "Compact " + purpose.toLowerCase(Locale.ROOT) + " strike");
    if (now - lastAttack >= 20) {
      replay();
      c.hurt(damageSources().mobAttack(this), 2);
      energy = Math.max(0, energy - 15);
      lastAttack = now;
    }
    nextDecision = now + 20;
    if (!c.isAlive()) {
      log("PREY_CONSUMED " + c.label() + " | hunger follows actual paid tissue only");
      targetId = null;
    }
  }

  public boolean shellContactApproach(Entity other) {
    return morph.muricid() && other.getUUID().equals(targetId);
  }

  private boolean steeringTurnConstrained;

  boolean steeringTurnConstrained() { return steeringTurnConstrained; }

  @Override
  public void setYRot(float yaw) {
    steeringTurnConstrained = false;
    if (morph != null && morph.shrimp() && entityData != null) {
      float safe =
          com.taremon.shores.biology.BodyClearance.turn(
              this,
              yaw,
              r ->
                  com.taremon.shores.biology.ShrimpBodyBounds.at(
                      morph, babyVisual(), position(), r));
      steeringTurnConstrained = Math.abs(net.minecraft.util.Mth.wrapDegrees(safe - yaw)) > .01;
      super.setYRot(safe);
      setBoundingBox(makeBoundingBox());
    } else super.setYRot(yaw);
  }

  @Override
  protected net.minecraft.world.phys.AABB makeBoundingBox() {
    return morph != null && morph.shrimp() && entityData != null
        ? com.taremon.shores.biology.ShrimpBodyBounds.at(morph, babyVisual(), position(), getYRot())
        : super.makeBoundingBox();
  }

  @Override
  public boolean canBeCollidedWith() {
    return !morph.shrimp()
        && isAlive()
        && !com.taremon.shores.biology.OrganismObstacles.buried(this)
        && !mobile();
  }

  @Override
  public boolean canCollideWith(Entity other) {
    return !com.taremon.shores.biology.CoordinatedScene.contactAllowed(this, other)
        && !com.taremon.shores.biology.OrganismObstacles.feedingContact(this, other)
        && !com.taremon.shores.biology.OrganismObstacles.buried(this)
        && !com.taremon.shores.biology.OrganismObstacles.buried(other)
        && !shellContactApproach(other)
        && super.canCollideWith(other);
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
    if (burial() >= .95f && source.getEntity() != null) return false;
    if (!level().isClientSide && morph == ShoreMorph.RAZOR_LIMPET && source.getEntity() != null) {
      setState("HOLDFAST_RETRACTING", "retract", "Direct attack: deep retraction and adhesion");
      amount *= (float) TestBalance.RAZOR_HOLDFAST_DAMAGE_MULTIPLIER;
      setDeltaMovement(Vec3.ZERO);
    }
    float healthBefore = getHealth();
    boolean hurt = super.hurt(source, amount);
    if (!hurt || level().isClientSide) return hurt;
    nextDecision = simulationNow();
    com.taremon.shores.inspection.ShoreObservations.attacked(this, source);
    if (isAlive()
        && source.getEntity() instanceof com.taremon.shores.biology.PhysicalPredator predator
        && predator.consuming(this)) {
      double food =
          com.taremon.shores.biology.OrganicTissue.removed(
              bodyMass(), Math.max(0, healthBefore - getHealth()), healthBefore);
      bodyMass = Math.max(0, bodyMass() - food);
      predator.ingestPreyTissue(food);
    }
    if (source.getEntity() instanceof LivingEntity attacker) {
      boolean territorialHit =
          attacker instanceof ArticulatedBody c
              && c.morph.territorialShrimp()
              && morph.territorialShrimp()
              && (c.territorialState() || territorialState());
      if (!territorialHit) rememberThreat(attacker, TestBalance.THREAT_DIRECT);
      nextDecision = simulationNow();
    }
    if (isAlive() && canAbandonShell() && source.getEntity() instanceof LivingEntity attacker) {
      if (canBurrow()) {
        stop();
        setState("BURROWING", "burrow", "Direct attack: bury body and shell in sediment");
      } else {
        bivalveDangerTicks = Math.max(1, bivalveDangerTicks);
        fleeWithShell(attacker.position(), simulationNow());
      }
    }
    if (isAlive()
        && morph == ShoreMorph.URCHIN
        && source.getEntity() instanceof LivingEntity attacker
        && source.getDirectEntity() == attacker
        && simulationNow() >= venomUntil) {
      attacker.addEffect(new MobEffectInstance(MobEffects.POISON, 40, 0));
      venomUntil = simulationNow() + TestBalance.URCHIN_COOLDOWN;
      setState("VENOM_DEFENSE", "venom_defense", "Physical attack on a living Urchin Bivalve");
      nextDecision = venomUntil;
    }
    if (morph == ShoreMorph.OYSTER
        && source.getEntity() instanceof ArticulatedBody attacker
        && attacker.morph.muricid()) {
      var a = anchor();
      if (a != null)
        for (ArticulatedBody guard :
            level()
                .getEntitiesOfClass(
                    ArticulatedBody.class,
                    getBoundingBox().inflate(8),
                    c ->
                        c.isAlive()
                            && a.id.equals(c.anchorId())
                            && com.taremon.shores.biology.AnimalPerception.sees(c, attacker, 8)))
          if (guard.morph.territorialShrimp()
              && (getUUID().equals(guard.resourceId)
                  || guard.resourceCenter != null
                      && blockPosition().distSqr(guard.resourceCenter) <= 64)) {
            if (guard.state().equals("SHELL_PLAY")) {
              guard.dropShell();
              guard.playCooldown = guard.simulationTime.after(1200);
            }
            guard.targetId = attacker.getUUID();
            guard.setState("ALERT", "alert", "THREAT_TO_RESOURCE: Oyster suffered actual damage");
            guard.nextDecision = guard.simulationTime.after(20);
            guard.log("DEFEND_OYSTER " + attacker.label());
          }
    }
    return true;
  }

  @Override
  public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
    if (shell() != null && !isInWater()) shell().fractureFromFall(distance);
    return super.causeFallDamage(distance, multiplier, source);
  }

  @Override
  public void knockback(double strength, double x, double z) {
    if (morph == ShoreMorph.RAZOR_LIMPET
        && Set.of("HOLDFAST_RETRACTING", "HOLDFAST_RETRACTED").contains(state())) return;
    super.knockback(strength, x, z);
  }

  @Override
  public void die(DamageSource source) {
    if (!level().isClientSide) {
      if (source.getEntity() instanceof com.taremon.shores.biology.PhysicalPredator predator
          && predator.consuming(this)) {
        double tissue = bodyMass();
        bodyMass = 0;
        predator.ingestPreyTissue(tissue);
      }
      if (!detritusCredited) {
        var a = anchor();
        if (a != null && a.contains(this)) {
          long key =
              a.grid(level().dimension().location().toString()).cellAt(getX(), getY(), getZ());
          double remaining = bodyMass() + metabolism.reserve + reproduction.reservedMass;
          if (remaining > 0) {
            var corpse = ShoreContent.CARCASS.get().create(level());
            if (corpse != null) {
              corpse.initialize(a.id, getUUID(), morph, remaining);
              corpse.setBaby(babyVisual());
              corpse.visualPhenotype(visualPhenotype());
              corpse.setPos(position());
              if (((ServerLevel) level()).getEntity(corpse.getUUID()) == null
                  && level().addFreshEntity(corpse)) a.participants.register(corpse);
            }
          }
          detritusCredited = true;
          EcosystemData.get((ServerLevel) level()).setDirty();
        }
      }
      dropShell();
      log("DIED " + source.getMsgId());
    }
    com.taremon.shores.inspection.ShoreObservations.death(this, source);
    super.die(source);
  }

  /**
   * Bounded flood fill only on feeding, not a per-tick scan; surrounding pens cannot masquerade as
   * freedom.
   */
  public boolean hasFreedomToMove() {
    if (isPassenger() || isLeashed()) return false;
    BlockPos start = blockPosition();
    ArrayDeque<BlockPos> queue = new ArrayDeque<>();
    Set<BlockPos> visited = new HashSet<>();
    Set<Direction> exits = new HashSet<>();
    queue.add(start);
    visited.add(start);
    while (!queue.isEmpty() && visited.size() < 384) {
      BlockPos p = queue.removeFirst();
      int dx = p.getX() - start.getX(), dz = p.getZ() - start.getZ();
      if (Math.abs(dx) >= 5 || Math.abs(dz) >= 5) {
        exits.add(
            Math.abs(dx) > Math.abs(dz)
                ? dx > 0 ? Direction.EAST : Direction.WEST
                : dz > 0 ? Direction.SOUTH : Direction.NORTH);
        if (exits.size() >= 3) return true;
        continue;
      }
      for (Direction d : Direction.Plane.HORIZONTAL)
        for (int dy = -1; dy <= 1; dy++) {
          BlockPos q = p.relative(d).offset(0, dy, 0);
          if (Math.abs(q.getY() - start.getY()) > 2 || visited.contains(q)) continue;
          boolean
              wet = com.taremon.shores.biology.EcosystemWater.water(level(), Vec3.atCenterOf(q)),
              air = shell() != null && shell().complete() && shell().kind().equals("sea_urchin");
          if (!wet && !air) continue;
          if (level()
              .noCollision(
                  this,
                  getBoundingBox()
                      .move(q.getX() - getX() + .5, q.getY() - getY(), q.getZ() - getZ() + .5))) {
            visited.add(q);
            queue.add(q);
          }
        }
    }
    return false;
  }

  @Override
  protected InteractionResult mobInteract(Player player, InteractionHand hand) {
    if (morph.shrimp() && player.getItemInHand(hand).is(Items.COD)) {
      if (!level().isClientSide) {
        if (paused()) return InteractionResult.PASS;
        if (!hasFreedomToMove()) {
          escapeUntil = simulationNow() + 100;
          for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = blockPosition().relative(d, 3);
            if (com.taremon.shores.biology.EcosystemWater.water(level(), Vec3.atCenterOf(p))) {
              go(Vec3.atBottomCenterOf(p), 1.3);
              break;
            }
          }
          setState("ESCAPE", "flee", "Enclosed: trust cannot progress");
          player.displayClientMessage(
              Component.literal("Chonky Shrimp needs freedom to move. Trust did not increase."),
              true);
          return InteractionResult.SUCCESS;
        }
        hunger = Math.max(0, hunger - 50);
        if (simulationNow() - lastTrustFeed >= 100) {
          trustPlayer = player.getUUID();
          trust++;
          lastTrustFeed = simulationNow();
          log("TRUST_FEED " + trust + "; automatic bond threshold remains open");
        }
        if (!player.isCreative()) player.getItemInHand(hand).shrink(1);
      }
      return InteractionResult.sidedSuccess(level().isClientSide);
    }
    return super.mobInteract(player, hand);
  }

  @Override
  public void registerControllers(AnimatableManager.ControllerRegistrar c) {
    c.add(
        new SimulationAnimationController(
            this,
            "behavior",
            3,
            s -> {
              if (babyVisual()) return PlayState.STOP;
              String clip = visualAnimation();
              s.getController()
                  .transitionLength(clip.equals("attack") || clip.equals("ambush") ? 0 : 3);
              if (!paused() && (!clip.equals(seenVisualClip) || seenClip != entityData.get(CLIP))) {
                s.getController().forceAnimationReset();
                seenClip = entityData.get(CLIP);
                seenVisualClip = clip;
              }
              return s.setAndContinue(
                  Set.of(
                              "RETRACTING",
                              "RETRACTED",
                              "HOLDFAST_RETRACTING",
                              "HOLDFAST_RETRACTED",
                              "BURIED_REST",
                              "REST_FILTERING")
                          .contains(state())
                      ? com.taremon.shores.ecology.ImmutableAnimationClips.hold(clip)
                      : com.taremon.shores.ecology.ImmutableAnimationClips.play(clip));
            }));
    c.add(
        new SimulationAnimationController(
            this,
            "attention",
            0,
            s -> {
              byte event = activeVisualCue();
              if (babyVisual()
                  || isDeadOrDying()
                  || com.taremon.shores.ecology.AnimationCue.sheltered(state())
                  || !(event == com.taremon.shores.ecology.AnimationCue.STARTLE
                      || event == com.taremon.shores.ecology.AnimationCue.SENSORY
                          && com.taremon.shores.ecology.AnimationCue.quiet(state())))
                return PlayState.STOP;
              if (!paused() && seenReaction != visualCue.serial()) {
                s.getController().forceAnimationReset();
                seenReaction = visualCue.serial();
              }
              return s.setAndContinue(
                  com.taremon.shores.ecology.ImmutableAnimationClips.play(
                      event == com.taremon.shores.ecology.AnimationCue.STARTLE
                          ? "startle"
                          : "sensory_orient"));
            }));
  }

  @Override
  public AnimatableInstanceCache getAnimatableInstanceCache() {
    return cache;
  }

  private static void uuid(CompoundTag t, String key, UUID id) {
    if (id != null) t.putUUID(key, id);
  }

  private static UUID uuid(CompoundTag t, String key) {
    return t.hasUUID(key) ? t.getUUID(key) : null;
  }

  @Override
  public void addAdditionalSaveData(CompoundTag t) {
    super.addAdditionalSaveData(t);
    coordinatedScene.save(t);
    shrimpBurrow.save(t);
    familyColony.save(t);
    t.putInt("DebugPhenotypeOverride", debugPhenotypeOverride);
    wellbeing.save(t);
    habitatMemory.save(t);
    if (observedShellId != null && observedShellPosition != null) {
      t.putUUID("ObservedShell", observedShellId);
      t.putDouble("ObservedShellX", observedShellPosition.x);
      t.putDouble("ObservedShellY", observedShellPosition.y);
      t.putDouble("ObservedShellZ", observedShellPosition.z);
    }
    t.putBoolean("FinalAttachment", finalAttachment);
    t.putLong("AttachmentSince", attachmentSince);
    pipelineState.save(t);
    t.putInt("BiologyVersion", 1);
    t.putInt("LegacyPersonalityVersion", 1);
    maturationTransaction.save(t);
    com.taremon.anchorlib.biology.extension.BiologyExtensions.save(getUUID(), t);
    genetics.save(t);
    lifeHistory.save(t);
    if (morph.shrimp()) t.put("Territory", territory.save());
    reproduction.save(t);
    shellInspection.save(t);
    t.putDouble("BodyMass", bodyMass());
    if (motherId != null) t.putUUID("Mother", motherId);
    if (fatherId != null) t.putUUID("Father", fatherId);
    if (birthBroodId != null) t.putUUID("BirthBrood", birthBroodId);
    t.putString("UtilityIntent", utilityIntent);
    t.putString("FeedingPlan", feedingPlan);
    t.putLong("FeedingCell", feedingCell);
    t.putLong("FeedingStarted", feedingStarted);
    t.putDouble("FeedingDemand", feedingDemand);
    if (drilledShell != null) t.putUUID("DrilledShell", drilledShell);
    t.putInt("BorePoint", borePoint);
    metabolism.save(t);
    t.putDouble("HungerPhysiologyCredit", hungerPhysiologyCredit);
    if (morph == ShoreMorph.SEA_SLUG) slugPhysiology.save(t);
    ensureReadableId();
    t.putLong("ReadableNumber", readableNumber);
    t.putString("GuildId", morph.guild.id());
    t.putString("MorphId", morph.id());
    t.putLong("SimulationUnits", simulationTime.units());
    t.putLong("LastSensorTime", lastSensorTime);
    t.putString("ActionFamily", actionFamily);
    t.putString("ActionKey", actionKey);
    t.putString("LastAbandonReason", lastAbandonReason);
    t.putLong("ActionStarted", actionStarted);
    t.putLong("ActionRecoveryUntil", actionRecoveryUntil);
    t.putInt("ActionEnergy", actionEnergy);
    t.putInt("ActionHunger", actionHunger);
    t.putFloat("ActionHealth", actionHealth);
    net.minecraft.nbt.ListTag avoided = new net.minecraft.nbt.ListTag();
    abandonedTargets.forEach(
        (id, until) -> {
          CompoundTag q = new CompoundTag();
          q.putUUID("Target", id);
          q.putLong("UntilAge", until);
          avoided.add(q);
        });
    t.put("AbandonedTargets", avoided);
    net.minecraft.nbt.ListTag avoidedPlaces = new net.minecraft.nbt.ListTag();
    abandonedDestinations.forEach(
        (pos, until) -> {
          CompoundTag q = new CompoundTag();
          q.putLong("Position", pos.asLong());
          q.putLong("UntilAge", until);
          avoidedPlaces.add(q);
        });
    t.put("AbandonedDestinations", avoidedPlaces);
    t.putInt("BivalveDangerTicks", bivalveDangerTicks);
    t.putInt("FailedEscapePaths", failedEscapePaths);
    t.putBoolean("DebugPaused", debugPaused);
    net.minecraft.nbt.ListTag history = new net.minecraft.nbt.ListTag();
    inspectionHistory.forEach(v -> history.add(net.minecraft.nbt.StringTag.valueOf(v)));
    t.put("InspectionHistory", history);
    t.putString("Personality", personality);
    t.putString("State", state());
    t.putString("Animation", animation());
    t.putString("Reason", reason);
    t.putInt("Hunger", hunger);
    t.putInt("Energy", energy);
    t.putInt("Happiness", happiness);
    t.putInt("Pearl", pearlProgress);
    t.putInt("Trust", trust);
    t.putDouble("Drill", drillProgress);
    t.putDouble("EmersionStress", emersionStress);
    t.putDouble("HypoxiaStress", hypoxiaStress);
    t.putBoolean("DetritusCredited", detritusCredited);
    t.putDouble("ThreatLevel", threatLevel);
    t.putDouble("FoodInterest", foodInterest);
    t.putDouble("ShellInterest", shellInterest);
    t.putDouble("SocialDrive", socialDrive);
    t.putDouble("TerritorialDrive", territorialDrive);
    t.putDouble("PlayDrive", playDrive);
    t.putString("MoistureState", moistureState);
    t.putInt("Foodless", foodlessTicks);
    t.putInt("StarvationTicks", starvationTicks);
    t.putInt("NutritionTicks", nutritionTicks);
    t.putDouble("NutritionCredit", nutritionCredit);
    t.putDouble("FoodDemand", foodDemand);
    t.putInt("FilterTicks", filterTicks);
    t.putInt("ProductionTicks", productionTicks);
    t.putBoolean("Gape", gaping());
    uuid(t, "Ecosystem", ecosystemId);
    uuid(t, "Shell", shellId);
    uuid(t, "Target", targetId);
    uuid(t, "RememberedThreat", rememberedThreat);
    if (lastThreatPosition != null) {
      t.putDouble("ThreatX", lastThreatPosition.x);
      t.putDouble("ThreatY", lastThreatPosition.y);
      t.putDouble("ThreatZ", lastThreatPosition.z);
    }
    uuid(t, "Resource", resourceId);
    uuid(t, "Bond", bondId);
    uuid(t, "TrustPlayer", trustPlayer);
    uuid(t, "PendingShell", pendingShell);
    uuid(t, "InspectedShell", inspectedShell);
    if (home != null) t.putLong("Home", home.asLong());
    if (resourceCenter != null) t.putLong("ResourceCenter", resourceCenter.asLong());
    t.putFloat("Burial", burial());
    t.putLong("Age", age);
    t.putLong("Shellless", shelllessTicks);
    t.putDouble("ShellGrowthTicks", shellGrowthTicks);
    t.putLong("CuriousOpenAfter", curiousOpenAfter);
    t.putLong("StateStart", stateStart);
    t.putLong("AnimationStart", animationStart);
    t.putLong("BehaviorCommitUntil", behaviorCommitUntil);
    t.putLong("DeclineAt", declineAt);
    t.putLong("TerritoryYieldUntil", territoryYieldUntil);
    t.putLong("ConflictCooldown", conflictCooldown);
    t.putLong("PlayCooldown", playCooldown);
    t.putLong("RobbedUntil", recentlyRobbedUntil);
    t.putLong("VenomUntil", venomUntil);
    t.putLong("LastTrustFeed", lastTrustFeed);
    t.putLong("LastInspection", lastInspection);
    t.putLong("EscapeUntil", escapeUntil);
    t.putLong("NextDecision", nextDecision);
    t.putLong("LastAttack", lastAttack);
  }

  @Override
  public void readAdditionalSaveData(CompoundTag t) {
    super.readAdditionalSaveData(t);
    perceivedThreats = java.util.List.of();
    localEntities = java.util.List.of();
    entitySenseAt = 0;
    coordinatedScene.load(t);
    shrimpBurrow.load(t);
    familyColony.load(t);
    debugPhenotypeOverride =
        t.contains("DebugPhenotypeOverride")
            ? Math.max(-1, Math.min(3, t.getInt("DebugPhenotypeOverride")))
            : -1;
    wellbeing.load(t);
    habitatMemory.load(t);
    observedShellId = t.hasUUID("ObservedShell") ? t.getUUID("ObservedShell") : null;
    observedShellPosition =
        observedShellId != null
            ? new Vec3(
                t.getDouble("ObservedShellX"),
                t.getDouble("ObservedShellY"),
                t.getDouble("ObservedShellZ"))
            : null;
    finalAttachment = t.getBoolean("FinalAttachment");
    attachmentSince = t.getLong("AttachmentSince");
    pipelineState.load(
        t,
        t.getString("UtilityIntent"),
        t.hasUUID("Target") ? t.getUUID("Target").toString() : t.getString("BiologicalTarget"),
        t.contains("SimulationUnits") ? t.getLong("SimulationUnits") / 2 : level().getGameTime());
    maturationTransaction.load(t);
    com.taremon.anchorlib.biology.extension.BiologyExtensions.load(getUUID(), t);
    territory = new TerritoryDescriptor(getUUID());
    if (t.contains("Territory")) {
      var d = TerritoryDescriptor.load(t.getCompound("Territory"));
      territory.x = d.x;
      territory.y = d.y;
      territory.z = d.z;
      territory.strength = d.strength;
      territory.radius = d.radius;
      territory.falloff = d.falloff;
      territory.commitment = d.commitment;
      territory.broodRisk = d.broodRisk;
    }
    lifeHistory.load(t);
    entityData.set(BABY_DEVELOPMENT, (float) lifeHistory.development());
    reproduction.load(t);
    shellInspection.load(t);
    bodyMass =
        t.contains("BodyMass")
            ? com.taremon.shores.biology.CellResources.safe(t.getDouble("BodyMass"))
            : -1;
    entityData.set(BABY, lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY);
    motherId = t.hasUUID("Mother") ? t.getUUID("Mother") : null;
    fatherId = t.hasUUID("Father") ? t.getUUID("Father") : null;
    birthBroodId = t.hasUUID("BirthBrood") ? t.getUUID("BirthBrood") : null;
    utilityIntent = t.getString("UtilityIntent");
    feedingPlan = t.getString("FeedingPlan");
    feedingCell = t.getLong("FeedingCell");
    feedingStarted = t.getLong("FeedingStarted");
    feedingDemand =
        t.contains("FeedingDemand")
            ? com.taremon.shores.biology.CellResources.safe(t.getDouble("FeedingDemand"))
            : 1;
    drilledShell = t.hasUUID("DrilledShell") ? t.getUUID("DrilledShell") : null;
    borePoint = t.contains("BorePoint") ? t.getInt("BorePoint") : -1;
    bore = java.util.List.of();
    genetics.load(t, getUUID().getMostSignificantBits() ^ getUUID().getLeastSignificantBits());
    entityData.set(
        VISUAL_PHENOTYPE,
        com.taremon.shores.genetics.PhenotypeCatalog.index(
            genetics.genome().phenotype(),
            (morph == ShoreMorph.SEA_SLUG || morph == ShoreMorph.HERMIT_CRAB) ? 26 : 4));
    if (morph == ShoreMorph.MUREX && !t.contains("Genome17")) {
      String old = t.contains("MorphId") ? t.getString("MorphId") : t.getString("id");
      genetics.set(
          genetics
              .genome()
              .with(
                  com.taremon.anchorlib.biology.genetics.Genome17.Locus.PHENOTYPIC_VARIANT,
                  com.taremon.shores.genetics.PhenotypeCatalog.oldMurex(old)));
    }
    metabolism.load(t);
    hungerPhysiologyCredit =
        com.taremon.shores.biology.CellResources.clamp(t.getDouble("HungerPhysiologyCredit"));
    if (morph == ShoreMorph.SEA_SLUG) slugPhysiology.load(t, metabolism.reserve);
    readableNumber = t.getLong("ReadableNumber");
    readableRegistered = false;
    simulationTime.restore(
        t.contains("SimulationUnits") ? t.getLong("SimulationUnits") : level().getGameTime() * 2);
    lastSensorTime = t.contains("LastSensorTime") ? t.getLong("LastSensorTime") : simulationNow();
    bivalveDangerTicks = t.getInt("BivalveDangerTicks");
    failedEscapePaths = t.getInt("FailedEscapePaths");
    debugPaused = t.getBoolean("DebugPaused");
    inspectionHistory.clear();
    var history = t.getList("InspectionHistory", 8);
    for (int i = Math.max(0, history.size() - 80); i < history.size(); i++)
      inspectionHistory.addLast(history.getString(i));
    personality = t.contains("Personality") ? t.getString("Personality") : "NORMAL";
    String savedState = t.contains("State") ? t.getString("State") : "IDLE",
        savedAnimation = t.contains("Animation") ? t.getString("Animation") : "idle";
    switch (savedState) {
      case "BURROW" -> {
        savedState = "BURIED";
        savedAnimation = "burrow";
      }
      case "RETRACT" -> {
        savedState = "RETRACTED";
        savedAnimation = retract();
      }
      case "HOLDFAST_RETRACT" -> {
        savedState = "HOLDFAST_RETRACTED";
        savedAnimation = retract();
      }
      case "SHELL_HIDE" -> {
        savedState = "SHELL_HIDDEN";
        savedAnimation = "shell_hide";
      }
      case "EMERGE", "SHELL_EMERGE", "EXPELLED", "DISPLACED" -> {
        savedState = "IDLE";
        savedAnimation = "idle";
      }
      default -> {}
    }
    entityData.set(STATE, savedState);
    entityData.set(ANIMATION, savedAnimation);
    reason = t.getString("Reason");
    hunger = t.contains("Hunger") ? EcologyMath.clamp(t.getInt("Hunger")) : 300;
    energy = t.contains("Energy") ? EcologyMath.clamp(t.getInt("Energy")) : 900;
    happiness = t.contains("Happiness") ? EcologyMath.clamp(t.getInt("Happiness")) : 600;
    setPearl(t.getInt("Pearl"));
    trust = t.getInt("Trust");
    drillProgress = t.getDouble("Drill");
    hypoxiaStress = com.taremon.shores.biology.CellResources.safe(t.getDouble("HypoxiaStress"));
    detritusCredited = t.getBoolean("DetritusCredited");
    emersionStress = t.contains("EmersionStress") ? t.getDouble("EmersionStress") : 0;
    threatLevel = t.contains("ThreatLevel") ? t.getDouble("ThreatLevel") : 0;
    foodInterest = t.getDouble("FoodInterest");
    shellInterest = t.getDouble("ShellInterest");
    socialDrive = t.getDouble("SocialDrive");
    territorialDrive = t.getDouble("TerritorialDrive");
    playDrive = t.getDouble("PlayDrive");
    moistureState = t.contains("MoistureState") ? t.getString("MoistureState") : "SUBMERGED";
    foodlessTicks = t.getInt("Foodless");
    starvationTicks =
        Math.max(
            0,
            Math.min(
                (int) Math.round(200 * genetics.profile().resilience()) - 1,
                t.getInt("StarvationTicks")));
    nutritionTicks = t.getInt("NutritionTicks");
    nutritionCredit = t.getDouble("NutritionCredit");
    foodDemand = t.getDouble("FoodDemand");
    filterTicks = t.getInt("FilterTicks");
    productionTicks = t.getInt("ProductionTicks");
    entityData.set(GAPE, t.getBoolean("Gape"));
    ecosystemId = uuid(t, "Ecosystem");
    // Old territorial defeat excluded an entire Anchor. Preserve the organism, retire that ban.
    excludedAnchorId = null;
    shellId = uuid(t, "Shell");
    targetId = uuid(t, "Target");
    rememberedThreat = uuid(t, "RememberedThreat");
    if (t.contains("ThreatX"))
      lastThreatPosition =
          new Vec3(t.getDouble("ThreatX"), t.getDouble("ThreatY"), t.getDouble("ThreatZ"));
    resourceId = uuid(t, "Resource");
    bondId = uuid(t, "Bond");
    trustPlayer = uuid(t, "TrustPlayer");
    pendingShell = uuid(t, "PendingShell");
    inspectedShell = uuid(t, "InspectedShell");
    home = t.contains("Home") ? BlockPos.of(t.getLong("Home")) : null;
    resourceCenter = t.contains("ResourceCenter") ? BlockPos.of(t.getLong("ResourceCenter")) : null;
    entityData.set(BURIAL, Math.max(0, Math.min(1, t.getFloat("Burial"))));
    age = t.getLong("Age");
    shelllessTicks = t.getLong("Shellless");
    shellGrowthTicks = Math.max(0, t.getDouble("ShellGrowthTicks"));
    curiousOpenAfter = Math.max(0, t.getLong("CuriousOpenAfter"));
    stateStart = t.getLong("StateStart");
    animationStart = t.contains("AnimationStart") ? t.getLong("AnimationStart") : stateStart;
    behaviorCommitUntil = t.getLong("BehaviorCommitUntil");
    // Old saves did not distinguish Anchor culling from senescence. Preserve only age-based
    // decline.
    declineAt =
        age >= ShoreSpeciesProfiles.of(morph).lifespan(genetics.profile())
            ? t.getLong("DeclineAt")
            : 0;
    expelledUntil = 0;
    territoryYieldUntil = t.getLong("TerritoryYieldUntil");
    conflictCooldown = t.getLong("ConflictCooldown");
    playCooldown = t.getLong("PlayCooldown");
    recentlyRobbedUntil = t.getLong("RobbedUntil");
    venomUntil = t.getLong("VenomUntil");
    lastTrustFeed = t.getLong("LastTrustFeed");
    lastInspection = t.getLong("LastInspection");
    escapeUntil = t.getLong("EscapeUntil");
    nextDecision = t.getLong("NextDecision");
    lastAttack = t.getLong("LastAttack");
    actionFamily =
        t.contains("ActionFamily")
            ? t.getString("ActionFamily")
            : ShoreActionPolicy.family(state());
    actionKey =
        t.contains("ActionKey")
            ? t.getString("ActionKey")
            : actionFamily + ":" + Objects.toString(targetId, "");
    actionStarted = t.contains("ActionStarted") ? t.getLong("ActionStarted") : age;
    actionEnergy = t.contains("ActionEnergy") ? t.getInt("ActionEnergy") : energy;
    actionHunger = t.contains("ActionHunger") ? t.getInt("ActionHunger") : hunger;
    actionHealth = t.contains("ActionHealth") ? t.getFloat("ActionHealth") : getHealth();
    actionRecoveryUntil = t.getLong("ActionRecoveryUntil");
    lastAbandonReason = t.contains("LastAbandonReason") ? t.getString("LastAbandonReason") : "none";
    abandonedTargets.clear();
    var avoided = t.getList("AbandonedTargets", 10);
    for (int n = 0; n < Math.min(8, avoided.size()); n++) {
      var q = avoided.getCompound(n);
      if (q.hasUUID("Target")) abandonedTargets.put(q.getUUID("Target"), q.getLong("UntilAge"));
    }
    if (declineAt == 0 && t.getLong("DeclineAt") > 0) {
      pipelineState.accept(null, simulationNow());
      utilityIntent = "";
      nextDecision = simulationNow();
      setState(
          "IDLE", "idle", "Retired Anchor population decline removed; reassess individual needs");
    }
    abandonedDestinations.clear();
    var places = t.getList("AbandonedDestinations", 10);
    for (int n = 0; n < Math.min(8, places.size()); n++) {
      var q = places.getCompound(n);
      abandonedDestinations.put(BlockPos.of(q.getLong("Position")), q.getLong("UntilAge"));
    }
  }

  @Override
  public void remove(RemovalReason reason) {
    super.remove(reason);
    com.taremon.anchorlib.biology.extension.BiologyExtensions.remove(getUUID());
  }
}

