package com.taremon.shores.entity;

import com.google.gson.*;
import com.taremon.anchorlib.attachment.*;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.anchorlib.biology.locomotion.LocomotionMode;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.anchorlib.biology.reproduction.AnimalReproduction;
import com.taremon.anchorlib.time.*;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;

/** The single CNIDARIAN entity adapter: no Mob/PathNavigation or second ecology registry. */
public final class ModularBody extends InterpolatedEntity
    implements BiologicalOrganism, AnchoredEntity, GeoEntity, PhysicalPredator {
  @Override
  public void push(net.minecraft.world.entity.Entity other) {
    /* Passive overlap is not a force. */
  }

  @Override
  public com.taremon.anchorlib.biology.organism.CreatureCapabilities capabilities() {
    return com.taremon.shores.biology.CreatureProfiles.of(morph());
  }

  private static final EntityDataAccessor<Boolean> ATTACHED =
      SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<Boolean> ROUTING =
      SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<Integer> SIZE =
      SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Integer>
      MORPH = SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.INT),
      FACE = SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.INT),
      MODE = SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.INT),
      VARIANT = SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Boolean>
      PAUSED = SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.BOOLEAN),
      BABY = SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.BOOLEAN),
      RETRACTED = SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.BOOLEAN),
      HOSTED = SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<String> SKIN_SOCKETS =
      SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.STRING);
  private static final EntityDataAccessor<Integer> HOST =
      SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<String> SHELL_GROWTH =
      SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.STRING);
  private static final EntityDataAccessor<Float> SPEED =
      SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.FLOAT);
  private static final EntityDataAccessor<String>
      ROOTS = SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.STRING),
      NODES = SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.STRING),
      ACTION = SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.STRING);
  // A colony repeats different rigs in one frame; each visual module needs its own bone/controller
  // state.
  private final AnimatableInstanceCache animationCache =
      new software.bernie.geckolib.animatable.instance.SingletonAnimatableInstanceCache(this);
  public final GeneticState genetics;
  public final AnimalLifeHistory life;
  public final ModularFeeding cycle = new ModularFeeding();
  private final AttachmentState attachment = new AttachmentState();
  private final SimulationTime clock = new SimulationTime();
  private static long clientAttachmentRevision;

  public static long clientAttachmentRevision() {
    return clientAttachmentRevision;
  }

  @Override
  public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
    super.onSyncedDataUpdated(key);
    if (level().isClientSide && (key == HOST || key == HOSTED)) clientAttachmentRevision++;
  }

  private UUID ecosystem;
  private long lastPass, readableNumber;
  private boolean readableRegistered, deathCredited;
  public boolean debugPaused, planulaExpired;
  private Vec3 lastThreatPosition, escapeGoal;
  private double emissionTicks = -1;
  private int hurtFlash;
  private double contactDamageUntil = -1;

  public boolean hurtFlashing() {
    return hurtFlash > 0;
  }

  public double emissionTime() {
    return emissionTicks;
  }

  public void reproductiveEmission() {
    if (level() instanceof ServerLevel l) l.broadcastEntityEvent(this, (byte) 79);
  }

  @Override
  public void handleEntityEvent(byte event) {
    if (event == 2) {
      hurtFlash = 10;
      return;
    }
    if (event == 79) {
      emissionTicks = 0;
      return;
    }
    super.handleEntityEvent(event);
  }

  private double visualTicks;
  private final ArrayDeque<String> history = new ArrayDeque<>();
  private String lastRoots;
  private List<CnidarianColonyShape.Voxel> visualRoots = List.of();
  private String lastNodes = "";
  private List<CnidarianColonyShape.PolypNode> visualNodes = List.of();

  public ModularBody(EntityType<? extends ModularBody> t, Level l) {
    super(t, l);
    genetics = new GeneticState(getUUID().getLeastSignificantBits());
    life = new AnimalLifeHistory(false, getUUID().getLeastSignificantBits());
    setNoGravity(true);
  }

  private static final EntityDataAccessor<Float> STRANDING =
      SynchedEntityData.defineId(ModularBody.class, EntityDataSerializers.FLOAT);
  private double dryExposure;

  public double stranding() {
    return entityData.get(STRANDING);
  }

  protected void defineSynchedData(SynchedEntityData.Builder b) {
    b.define(ATTACHED, false);
    b.define(SKIN_SOCKETS, "[]");
    b.define(STRANDING, 0f);
    b.define(HOST, -1);
    b.define(SHELL_GROWTH, "{\"P\":[],\"T\":[]}");
    b.define(FACE, net.minecraft.core.Direction.UP.ordinal());
    b.define(VARIANT, 0);
    b.define(ROUTING, false);
    b.define(SIZE, 0);
    b.define(MORPH, 0);
    b.define(MODE, 1);
    b.define(PAUSED, false);
    b.define(BABY, false);
    b.define(RETRACTED, false);
    b.define(HOSTED, false);
    b.define(SPEED, 1f);
    b.define(ROOTS, "[]");
    b.define(NODES, "[[0,0,0,0,1]]");
    b.define(ACTION, "");
  }

  public void initialize(EcosystemData.Anchor a, CnidarianMorph morph, boolean adult) {
    ecosystem = a == null ? null : a.id;
    setMorph(morph);
    cycle.sourceMorph = morph;
    cycle.mode =
        adult && morph == CnidarianMorph.JELLYFISH
            ? ModularFeeding.LifeMode.MEDUSA
            : ModularFeeding.LifeMode.POLYP;
    if (!adult) life.newborn();
    if (a != null) {
      a.participants.register(this);
      a.livingHabitat.invalidate();
    }
    readableLabel();
    sync();
    updateBounds();
  }

  public int supportFace() {
    return entityData.get(FACE);
  }

  public void supportFace(int face) {
    entityData.set(FACE, Math.floorMod(face, 6));
  }

  public Vec3 localPoint(double x, double y, double z) {
    return rotatePoint(supportFace(), x, y, z);
  }

  public static Vec3 rotatePoint(int face, double x, double y, double z) {
    return CnidarianColonyShape.rotatePoint(face, x, y, z);
  }

  public void born(double paid, CnidarianMorph source) {
    life.newborn();
    cycle.newborn(paid, source);
    sync();
    if (source == CnidarianMorph.BARNACLE_COLONY) updateBounds();
  }

  public CnidarianMorph morph() {
    return CnidarianMorph.values()[
        Math.floorMod(entityData.get(MORPH), CnidarianMorph.values().length)];
  }

  public void setMorph(CnidarianMorph m) {
    entityData.set(MORPH, m.ordinal());
    if (m == CnidarianMorph.JELLYFISH || m == CnidarianMorph.BARNACLE_COLONY)
      life.sex(AnimalLifeHistory.Sex.HERMAPHRODITE);
    else if (Math.floorMod(getUUID().hashCode(), 3) == 0)
      life.sex(AnimalLifeHistory.Sex.HERMAPHRODITE);
    else if (life.sex() == AnimalLifeHistory.Sex.HERMAPHRODITE)
      life.sex(
          (getUUID().getLeastSignificantBits() & 1) == 0
              ? AnimalLifeHistory.Sex.FEMALE
              : AnimalLifeHistory.Sex.MALE);
  }

  public ModularFeeding.LifeMode lifeMode() {
    return ModularFeeding.LifeMode.values()[Math.floorMod(entityData.get(MODE), 4)];
  }

  public boolean baby() {
    return entityData.get(BABY);
  }

  public boolean retracted() {
    return entityData.get(RETRACTED);
  }

  public boolean hosted() {
    return entityData.get(HOSTED);
  }

  public boolean paused() {
    return entityData.get(PAUSED);
  }

  public void makeAdult() {
    var t = new CompoundTag();
    life.save(t);
    t.putString("AgeStage", "ADULT");
    t.putLong("AdultSince", clock.now());
    life.load(t);
  }

  public AttachmentState attachment() {
    return attachment;
  }

  public UUID ecologicalId() {
    return getUUID();
  }

  public void manualAnchor(EcosystemData.Anchor anchor) {
    ecosystem = anchor == null ? null : anchor.id;
  }

  public UUID anchorId() {
    return ecosystem;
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
    return !isRemoved();
  }

  public long ecologicalAge() {
    return clock.now();
  }

  public double ecologicalTime() {
    return clock.units() / 2.;
  }

  public double ecologicalRate() {
    return entityData.get(SPEED);
  }

  public boolean mobile() {
    return lifeMode() == ModularFeeding.LifeMode.MEDUSA
        || lifeMode() == ModularFeeding.LifeMode.PLANULA
        || (level().isClientSide
            ? !entityData.get(ATTACHED)
            : attachment.mode() == AttachmentState.Mode.DETACHED);
  }

  @Override
  public com.taremon.anchorlib.biology.environment.FlowResponse.Traits flowTraits(
      LocomotionMode mode) {
    return mobile() && mode == LocomotionMode.AQUATIC
        ? CurrentDrift.traits(activeSwimming())
        : BiologicalOrganism.super.flowTraits(mode);
  }

  public boolean routeActive() {
    return level().isClientSide
        ? entityData.get(ROUTING)
        : mobile()
            && !paused()
            && ModularFeeding.travels(biologicalAction())
            && cycle.movementTarget != null
            && cycle.movementTarget.distanceToSqr(position()) >= .002;
  }

  private int missingSkinHost;

  private boolean activeSwimming() {
    String action = biologicalAction();
    return (action.equals("FLEE")
            || action.equals("FORAGE")
            || action.equals("HABITAT")
            || action.equals("DRIFT")
            || action.equals("SEEK_HABITAT")
            || action.equals("SEEK_SUPPORT"))
        && cycle.movementTarget != null
        && cycle.movementTarget.distanceToSqr(position()) >= .002;
  }

  public int anemoneSize() {
    return level().isClientSide
        ? entityData.get(SIZE)
        : baby() || hosted()
            ? 0
            : cycle.body / Math.max(1, cycle.colony.nodes.size()) >= .4
                ? 2
                : cycle.body / Math.max(1, cycle.colony.nodes.size()) >= .24 ? 1 : 0;
  }

  public String adultAnemoneAsset() {
    return anemoneSize() == 0
        ? "cnidarian_anemone"
        : anemoneSize() == 1 ? "cnidarian_anemone_medium" : "cnidarian_anemone_large";
  }

  @Override
  public boolean orderedLifeGoals() {
    return true;
  }

  @Override
  public boolean biologicalActionComplete() {
    return biologicalAction().equals("FEED") && cycle.hunger <= .15
        || BiologicalOrganism.super.biologicalActionComplete();
  }

  public String physiologicalActionInterrupt() {
    return ModularFeeding.hypoxia(cycle.localOxygen, genetics.profile().oxygenTolerance()) > .8
        ? "HYPOXIA"
        : stranding() > 0 ? "DESICCATION" : "";
  }

  @Override
  public com.taremon.anchorlib.biology.ai.InstinctSignals decisionPhysiology(
      com.taremon.anchorlib.biology.ai.DecisionContext.BiologicalInputs inputs) {
    var signals = new java.util.ArrayList<>(com.taremon.shores.biology.ShoreBrainContext.physiology(inputs,
        Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY).signals());
    if (inputs.biology().simulationTime() <= contactDamageUntil && inputs.biology().threat() >= .70)
      signals.add(new com.taremon.anchorlib.biology.ai.InstinctSignals.Signal(
          com.taremon.anchorlib.biology.ai.InstinctSignals.Hazard.DAMAGE,
          com.taremon.anchorlib.biology.ai.InstinctSignals.Urgency.CRITICAL, 1, 0,
          java.util.Set.of("FLEE", "RETRACT"), "Recorded contact; existing .70 threat and .001 decay budget"));
    return new com.taremon.anchorlib.biology.ai.InstinctSignals(signals);
  }

  public boolean passiveFlowAvailable() {
    return com.taremon.shores.biology.PsychologyAwareness.flowAvailable(this, this);
  }

  public String learningAction() {
    return com.taremon.shores.biology.PsychologyAwareness.action(this, this);
  }

  public double hungerScore() {
    return cycle.hunger;
  }

  public double energyScore() {
    return cycle.energy;
  }

  public double happinessScore() {
    return cycle.happiness;
  }

  public double healthScore() {
    return cycle.condition;
  }

  public double threatScore() {
    return cycle.threat;
  }

  public GeneticState geneticState() {
    return genetics;
  }

  public AnimalLifeHistory lifeHistoryState() {
    return life;
  }

  public AnimalReproduction reproductionState() {
    return cycle.reproduction;
  }

  public BiologicalDecisionState decisionState() {
    return cycle.decisions;
  }

  public Set<LocomotionMode> locomotionModes() {
    return Set.of(LocomotionMode.SESSILE, LocomotionMode.AQUATIC);
  }

  public LocomotionMode currentLocomotionMode() {
    return mobile() ? LocomotionMode.AQUATIC : LocomotionMode.SESSILE;
  }

  public String visualAction() {
    String a = entityData.get(ACTION);
    return a.isEmpty() ? "IDLE" : a;
  }

  public String biologicalIntent() {
    return cycle.decisions.commitment.action();
  }

  public String biologicalAction() {
    if (stranding() > 0) return "STRANDED";
    return biologicalIntent().isEmpty() ? "INSPECT" : biologicalIntent();
  }

  public String biologicalTarget() {
    return cycle.decisions.commitment.target().encoded();
  }

  public NormalizedUtility.Decision biologicalDecision() {
    return cycle.decision;
  }

  @Override
  public double respiratoryStressScore() {
    return ModularFeeding.hypoxia(cycle.localOxygen, genetics.profile().oxygenTolerance());
  }

  public JsonObject biologicalSuitability() {
    return cycle.habitat.value().map(v -> v.inspect()).orElseGet(JsonObject::new);
  }

  public String readableLabel() {
    if (!readableRegistered && level() instanceof ServerLevel l) {
      readableNumber =
          com.taremon.anchorlib.identity.ReadableIds.get(l)
              .assign(getUUID(), morph().id(), morph().displayName(), readableNumber);
      readableRegistered = true;
    }
    return morph().displayName() + " #" + readableNumber;
  }

  public boolean isPickable() {
    return !isRemoved();
  }

  @Override
  public boolean canBeCollidedWith() {
    return !isRemoved() && !hosted() && !mobile();
  }

  @Override
  public boolean isPushable() {
    return false;
  }

  @Override
  public EntityDimensions getDimensions(Pose pose) {
    if (entityData == null) return super.getDimensions(pose);
    return lifeMode() == ModularFeeding.LifeMode.MEDUSA
        ? EntityDimensions.scalable(
            stranding() > 0 ? 20 / 16f : 10 / 16f,
            stranding() > 0 ? (float) (10 / 16f * (1 - .6 * stranding())) : 20 / 16f)
        : lifeMode() == ModularFeeding.LifeMode.PLANULA
            ? EntityDimensions.scalable(.25f, 3 / 16f)
            : super.getDimensions(pose);
  }

  @Override
  protected AABB makeBoundingBox() {
    return entityData != null
            && (lifeMode() == ModularFeeding.LifeMode.MEDUSA
                || lifeMode() == ModularFeeding.LifeMode.PLANULA)
        ? getDimensions(getPose()).makeBoundingBox(position())
        : super.makeBoundingBox();
  }

  /** Local body exclusion also separates medusae loaded/spawned at the same origin. */
  private Vec3 separation(ServerLevel l) {
    if (!mobile()) return Vec3.ZERO;
    Vec3 result = Vec3.ZERO;
    int count = 0;
    for (var other :
        l.getEntities(
            this,
            getBoundingBox().inflate(.12),
            e ->
                e instanceof ModularBody m && m.mobile()
                    || (e instanceof ModularBody || e instanceof PorousBody)
                        && e.canBeCollidedWith())) {
      if (count++ >= 16) break;
      if (!getBoundingBox().inflate(.06).intersects(other.getBoundingBox())) continue;
      Vec3 away = position().subtract(other.position());
      if (away.lengthSqr() < .0001) {
        double angle = Math.floorMod(getUUID().hashCode() ^ other.getUUID().hashCode(), 628) / 100.;
        away =
            new Vec3(Math.cos(angle), 0, Math.sin(angle))
                .scale(getUUID().compareTo(other.getUUID()) < 0 ? 1 : -1);
      }
      result = result.add(away.normalize());
    }
    return result.lengthSqr() < 1e-8
        ? Vec3.ZERO
        : result.normalize().scale(.012 * entityData.get(SPEED));
  }

  public void record(String s) {
    history.addLast(clock.now() + " | " + s);
    while (history.size() > 64) history.removeFirst();
  }

  public List<String> inspectionHistory() {
    return List.copyOf(history);
  }

  @Override
  protected boolean visualPositionPaused() {
    return paused();
  }

  public void tick() {
    super.tick();
    if (hurtFlash > 0) hurtFlash--;
    if (level().isClientSide) {
      if (!paused()) visualTicks += entityData.get(SPEED);
      if (emissionTicks >= 0 && !paused()) {
        emissionTicks += entityData.get(SPEED);
        if (emissionTicks >= 160) emissionTicks = -1;
      }
      updateBounds();
      return;
    }
    var l = (ServerLevel) level();
    var data = EcosystemData.get(l);
    var a = data.anchors.get(ecosystem);
    boolean pass = SimulationWorkGate.maintenance(l.getGameTime(), getUUID(), 20);
    if (pass || tickCount == 1) {
      if (a == null || !a.contains(getX(), getY(), getZ())) {
        if (a != null) a.participants.remove(getUUID());
        a =
            data.anchors.values().stream()
                .filter(v -> v.contains(getX(), getY(), getZ()))
                .findFirst()
                .orElse(null);
        ecosystem = a == null ? null : a.id;
      }
      if (a != null) a.participants.register(this);
    }
    boolean freeze = debugPaused || a == null || a.paused() || a.clock.deltaUnits() == 0;
    entityData.set(PAUSED, freeze);
    entityData.set(SPEED, freeze ? 0f : (float) a.clock.speed());
    clock.advance(freeze ? 0 : a.clock.deltaUnits());
    if (freeze) {
      if (a == null
          && !debugPaused
          && !hosted()
          && !OrganismPhysics.inWater(this)
          && !OrganismPhysics.attachmentValid(this, attachment)) {
        attachment.detach();
        entityData.set(PAUSED, false);
        OrganismPhysics.fall(this, 1);
      } else setDeltaMovement(Vec3.ZERO);
      return;
    }
    if (cycle.skinHost != null && l.getEntity(cycle.skinHost) == null) {
      if (++missingSkinHost < 100) {
        lastPass = clock.now();
        setDeltaMovement(Vec3.ZERO);
        return;
      }
      SettlementFilterFeeding.detach(this);
    } else missingSkinHost = 0;
    if (cycle.skinHost == null
        && attachment.mode() != AttachmentState.Mode.DETACHED
        && !OrganismPhysics.attachmentValid(this, attachment)) {
      attachment.detach();
      cycle.supportValid = false;
      cycle.movementTarget = null;
      supportFace(net.minecraft.core.Direction.UP.ordinal());
      record("SUPPORT_LOST physical detachment");
      refreshVisualState();
    }
    if (attachment.mode() == AttachmentState.Mode.ENTITY
        && !SettlementFilterFeeding.follow(this, l)) {
      if (!CnidarianShellGrowth.follow(this, l)) AttachmentSync.follow(this, attachment);
    }
    if (pass) {
      if (cycle.colony.stolons.isEmpty()) cycle.buildRoots(this, l);
      checkStolonBreak(l, a);
      double dt = clock.now() - lastPass;
      lastPass = clock.now();
      if (morph() != CnidarianMorph.BARNACLE_COLONY)
        com.taremon.shores.biology.CnidarianSpace.repair(l, this, a);
      cycle.tick(this, l, a, dt);
      if (isRemoved()) return;
      sync();
      data.setDirty();
    }
    double dryDt = entityData.get(SPEED);
    boolean stranded =
        morph() == CnidarianMorph.JELLYFISH
            && lifeMode() == ModularFeeding.LifeMode.MEDUSA
            && !OrganismPhysics.inWater(this);
    if (stranded) {
      dryExposure += dryDt;
      cycle.condition =
          CellResources.clamp(cycle.condition - dryDt * .00008 / genetics.profile().resilience());
      if (dryExposure > 2400 * genetics.profile().resilience() || cycle.condition <= 0) {
        biologicalDeath();
        return;
      }
      if (routeActive()) cycle.blockedRoute(this, "Stranded medusa: no aerial propulsion");
      entityData.set(ACTION, "STRANDED");
    } else dryExposure = Math.max(0, dryExposure - dryDt * 2);
    entityData.set(STRANDING, stranded ? (float) Math.min(1, .02 + dryExposure / 1200) : 0f);
    steer(l, a);
    entityData.set(ROUTING, routeActive());
    updateBounds();
  }

  private void steer(ServerLevel l, EcosystemData.Anchor a) {
    if (!mobile()) {
      if (attachment.mode() == AttachmentState.Mode.DETACHED)
        OrganismPhysics.fall(this, entityData.get(SPEED));
      else setDeltaMovement(Vec3.ZERO);
      return;
    }
    if (!l.getFluidState(blockPosition()).is(net.minecraft.tags.FluidTags.WATER)) {
      if (routeActive()) {
        cycle.blockedRoute(this, "body outside water; gravity takes precedence");
        entityData.set(ACTION, biologicalAction());
        escapeGoal = null;
      }
      OrganismPhysics.fall(this, entityData.get(SPEED));
      return;
    }
    double rate = entityData.get(SPEED);
    String action = biologicalAction();
    if (action.equals("FLEE")) ensureEscapeTarget(l, a);
    else escapeGoal = null;
    if (RestingMotion.quiet(biologicalAction())) cycle.movementTarget = null;
    var target = cycle.movementTarget;
    boolean travel = ModularFeeding.travels(action);
    Vec3 exclusion = separation(l);
    if (!travel) target = null;
    var diff = target == null ? Vec3.ZERO : target.subtract(position());
    double pulse =
        action.equals("REST")
            ? .001
            : lifeMode() == ModularFeeding.LifeMode.PLANULA
                ? .006
                : .022 * (.55 + .45 * Math.sin(clock.now() * .08) * Math.sin(clock.now() * .08));
    if (morph() == CnidarianMorph.ANEMONE && lifeMode() == ModularFeeding.LifeMode.POLYP)
      pulse *= .5;
    if (action.equals("FLEE")) pulse *= 2.5;
    boolean preciseSupport = action.equals("SEEK_SUPPORT")
        && (lifeMode() == ModularFeeding.LifeMode.POLYP
            || lifeMode() == ModularFeeding.LifeMode.STROBILATING);
    var propulsion = diff.lengthSqr() < (preciseSupport ? 1e-8 : .002)
        ? Vec3.ZERO : diff.normalize().scale(preciseSupport ? Math.min(diff.length(), pulse * rate) : pulse * rate);
    var velocity = propulsion.add(exclusion);
    var current =
        com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
            this, a.environment(l), LocomotionMode.AQUATIC);
    velocity =
        com.taremon.anchorlib.biology.environment.FlowLocomotion.motion(
            this, this, a.environment(l), velocity, rate);
    var next = position().add(velocity);
    var p = BlockPos.containing(next);
    if (!a.contains(next.x, next.y, next.z)) {
      velocity =
          new Vec3(a.pos.getX() + .5 - getX(), 0, a.pos.getZ() + .5 - getZ())
              .normalize()
              .scale(pulse * rate);
      next = position().add(velocity);
      p = BlockPos.containing(next);
    }
    if (!a.contains(next.x, next.y, next.z) || !l.hasChunkAt(p)) {
      if (routeActive()) {
        cycle.blockedRoute(this, "loaded water route unavailable");
        entityData.set(ACTION, biologicalAction());
        escapeGoal = null;
      }
      setDeltaMovement(Vec3.ZERO);
      return;
    }
    boolean polyp =
        lifeMode() == ModularFeeding.LifeMode.POLYP
            || lifeMode() == ModularFeeding.LifeMode.STROBILATING;
    if (polyp)
      velocity =
          OrganismPhysics.gravityVelocity(
              this,
              new Vec3(velocity.x, Math.min(.025, velocity.y + getDeltaMovement().y), velocity.z),
              rate);
    setDeltaMovement(velocity);
    Vec3 before = position();
    move(MoverType.SELF, polyp ? new Vec3(velocity.x, velocity.y * rate, velocity.z) : velocity);
    double travelled = position().distanceTo(before);
    double effort =
        mobile()
            ? CurrentDrift.effort(propulsion, current, rate)
            : travelled > 0 && diff.lengthSqr() > .002 && !action.equals("REST") ? travelled : 0;
    if (effort > 0) {
      cycle.energy =
          CellResources.clamp(
              cycle.energy - effort * .003 * AquaticEffort.multiplier(morph(), baby()));
      cycle.hunger =
          CellResources.clamp(
              cycle.hunger + effort * .0006 * AquaticEffort.multiplier(morph(), baby()));
    }
  }

  /**
   * Contact escape is a physical local route, independent of neighboring habitat cache readiness.
   */
  public void perceivedDanger(Vec3 point) {
    if (point != null) lastThreatPosition = point;
  }

  public void ensureEscapeTarget(ServerLevel l, EcosystemData.Anchor a) {
    if (lifeMode() != ModularFeeding.LifeMode.MEDUSA) return;
    if (escapeGoal != null
        && escapeGoal.distanceToSqr(position()) > .01
        && escapeStepFree(l, a, escapeGoal.subtract(position()))) {
      cycle.movementTarget = escapeGoal;
      return;
    }
    Vec3 away = lastThreatPosition == null ? Vec3.ZERO : position().subtract(lastThreatPosition);
    if (away.lengthSqr() < .0001) {
      double angle = Math.floorMod(getUUID().hashCode(), 628) / 100.;
      away = new Vec3(Math.cos(angle), 0, Math.sin(angle));
    }
    away = away.normalize();
    for (int turn : new int[] {0, 1, -1, 2, -2, 3, -3, 4, 5, -5}) {
      Vec3 direction =
          Math.abs(turn) == 5
              ? new Vec3(0, Math.signum(turn), 0)
              : away.yRot((float) (turn * Math.PI / 4));
      if (!escapeStepFree(l, a, direction)) continue;
      escapeGoal = position().add(direction.scale(.75));
      cycle.movementTarget = escapeGoal;
      cycle.targetCell =
          a.grid(l.dimension().location().toString())
              .cellAt(escapeGoal.x, escapeGoal.y, escapeGoal.z);
      return;
    }
    escapeGoal = null;
    cycle.movementTarget = null;
  }

  private boolean escapeStepFree(ServerLevel l, EcosystemData.Anchor a, Vec3 direction) {
    Vec3 step = direction.normalize().scale(.12), next = position().add(step);
    BlockPos p = BlockPos.containing(next);
    return a.contains(next.x, next.y, next.z)
        && l.hasChunkAt(p)
        && l.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)
        && l.noCollision(this, getBoundingBox().move(step));
  }

  public void refreshVisualState() {
    sync();
    updateBounds();
  }

  public int visualVariant() {
    return entityData.get(VARIANT);
  }

  private void sync() {
    entityData.set(ATTACHED, attachment.mode() != AttachmentState.Mode.DETACHED);
    var roots = new JsonArray();
    for (var v : cycle.colony.stolons) {
      var row = new JsonArray();
      row.add(v.x());
      row.add(v.y());
      row.add(v.z());
      roots.add(row);
    }
    entityData.set(ROOTS, roots.toString());
    if (morph() == CnidarianMorph.JELLYFISH) life.sex(AnimalLifeHistory.Sex.HERMAPHRODITE);
    var shell = level() instanceof ServerLevel sl ? CnidarianShellGrowth.host(this, sl) : null;
    var skin =
        cycle.skinHost != null && level() instanceof ServerLevel sl
            ? sl.getEntity(cycle.skinHost)
            : null;
    entityData.set(HOST, skin != null ? skin.getId() : shell == null ? -1 : shell.getId());
    entityData.set(SKIN_SOCKETS, new com.google.gson.Gson().toJson(cycle.skinSockets));
    var growth = new JsonObject();
    for (String key : List.of("P", "T")) {
      var sockets = new JsonArray();
      for (var socket : key.equals("P") ? cycle.colony.shellPolyps : cycle.colony.shellTentacles) {
        var row = new JsonArray();
        row.add(socket.voxel());
        row.add(socket.face());
        sockets.add(row);
      }
      growth.add(key, sockets);
    }
    entityData.set(SHELL_GROWTH, growth.toString());
    entityData.set(SIZE, anemoneSize());
    entityData.set(VARIANT, genetics.genome().value(Genome17.Locus.PHENOTYPIC_VARIANT));
    entityData.set(MODE, cycle.mode.ordinal());
    entityData.set(BABY, life.stage() == AnimalLifeHistory.AgeStage.BABY);
    entityData.set(RETRACTED, cycle.retracted);
    entityData.set(HOSTED, attachment.mode() == AttachmentState.Mode.ENTITY);
    entityData.set(ACTION, biologicalAction());
    var arr = new JsonArray();
    for (var n : cycle.colony.nodes) {
      var row = new JsonArray();
      row.add(n.dx16());
      row.add(n.dy16());
      row.add(n.dz16());
      row.add(n.yawQuarter());
      row.add(n.maturity());
      arr.add(row);
    }
    entityData.set(NODES, arr.toString());
  }

  public List<CnidarianColonyShape.Voxel> renderRoots() {
    String json = entityData.get(ROOTS);
    if (!json.equals(lastRoots)) {
      var result = new ArrayList<CnidarianColonyShape.Voxel>();
      for (var raw : JsonParser.parseString(json).getAsJsonArray()) {
        var v = raw.getAsJsonArray();
        result.add(
            new CnidarianColonyShape.Voxel(
                v.get(0).getAsInt(), v.get(1).getAsInt(), v.get(2).getAsInt()));
      }
      visualRoots = List.copyOf(result);
      lastRoots = json;
    }
    return visualRoots;
  }

  private boolean rootsExposed;

  private void checkStolonBreak(ServerLevel l, EcosystemData.Anchor a) {
    if (morph() != CnidarianMorph.ANEMONE && morph() != CnidarianMorph.BARNACLE_COLONY
        || hosted()
        || cycle.colony.nodes.size() < 2) return;
    boolean exposed = false;
    for (var v : cycle.colony.stolons) {
      var p =
          BlockPos.containing(
              localPoint((v.x() + .5) / 16., v.y() / 16., (v.z() + .5) / 16.).add(position()));
      if (l.hasChunkAt(p) && l.getBlockState(p).getCollisionShape(l, p).isEmpty()) {
        exposed = true;
        break;
      }
    }
    boolean newlyExposed = exposed && !rootsExposed;
    rootsExposed = exposed;
    if (!exposed) return;
    boolean unsupported = false;
    for (var n : cycle.colony.nodes) {
      var p =
          BlockPos.containing(
              localPoint(n.dx16() / 16., n.dy16() / 16. - .01, n.dz16() / 16.).add(position()));
      if (l.hasChunkAt(p) && l.getBlockState(p).getCollisionShape(l, p).isEmpty()) {
        unsupported = true;
        break;
      }
    }
    if (unsupported && attachment.mode() == AttachmentState.Mode.SUBSTRATE) {
      attachment.detach();
      cycle.supportValid = false;
      cycle.movementTarget = null;
      record("STOLONS_EXPOSED colony falls intact until a connection tears");
    }
    if ((newlyExposed || unsupported || getDeltaMovement().lengthSqr() > .000001)
        && getRandom().nextFloat() < .15f) {
      var affected = new ArrayList<Integer>();
      for (int i = 1; i < cycle.colony.nodes.size(); i++) {
        var path =
            AnemoneStolons.generate(
                List.of(cycle.colony.nodes.get(i)), getUUID().getLeastSignificantBits());
        for (var v : path) {
          var p =
              BlockPos.containing(
                  localPoint((v.x() + .5) / 16., v.y() / 16., (v.z() + .5) / 16.).add(position()));
          if (l.hasChunkAt(p) && l.getBlockState(p).getCollisionShape(l, p).isEmpty()) {
            affected.add(i);
            break;
          }
        }
      }
      if (!affected.isEmpty())
        fragmentPolyp(l, a, affected.get(getRandom().nextInt(affected.size())));
    }
  }

  /** Exact inherited memories/genome/clock; extensive tissue stocks are divided, never copied. */
  public ModularBody fragmentPolyp(ServerLevel l, EcosystemData.Anchor a, int index) {
    if (index <= 0
        || index >= cycle.colony.nodes.size()
        || hosted()
        || morph() != CnidarianMorph.ANEMONE && morph() != CnidarianMorph.BARNACLE_COLONY)
      return null;
    var node = cycle.colony.nodes.get(index);
    int size = anemoneSize();
    double share =
        morph() == CnidarianMorph.BARNACLE_COLONY
            ? BarnacleGrowth.fraction(cycle.colony.nodes, index)
            : AnemoneStolons.fraction(cycle.colony.nodes, index, size);
    var child = ShoreContent.CNIDARIAN.get().create(l);
    if (child == null) return null;
    var tag = new CompoundTag();
    addAdditionalSaveData(tag);
    double developmentalFood = tag.getDouble("DevelopmentNutrition");
    tag.putDouble("DevelopmentNutrition", developmentalFood * share);
    child.readAdditionalSaveData(tag);
    child.readableNumber = 0;
    child.readableRegistered = false;
    child.deathCredited = true;
    child.genetics.set(genetics.genome());
    child.cycle.colony.nodes.clear();
    child.cycle.colony.nodes.add(new CnidarianColonyShape.PolypNode(0, 0, 0, 0, node.maturity()));
    child.cycle.colony.stolons.clear();
    child.cycle.body = cycle.body * share;
    child.cycle.metabolism.reserve = cycle.metabolism.reserve * share;
    child.cycle.reproduction.reservedMass = cycle.reproduction.reservedMass * share;
    child.setPos(
        localPoint(node.dx16() / 16., node.dy16() / 16., node.dz16() / 16.).add(position()));
    child.setYRot(getYRot() + node.yawQuarter() * 90);
    child.supportFace(supportFace());
    child.attachment.detach();
    if (node.maturity() < .5) {
      var stage = new CompoundTag();
      child.life.save(stage);
      stage.putString("AgeStage", "BABY");
      stage.putDouble("Development", Math.min(node.maturity(), stage.getDouble("Development")));
      child.life.load(stage);
    }
    var floor = BlockPos.containing(child.localPoint(0, -.01, 0).add(child.position()));
    if (l.hasChunkAt(floor)
        && CnidarianHabitat.support(
                morph(),
                com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(
                    l.getBlockState(floor)))
            > 0) child.attachment.substrate(floor.asLong());
    child.cycle.movementTarget = cycle.movementTarget;
    child.cycle.decisions.decisions = cycle.decisions.decisions;
    child.cycle.decisions.lastOutcome = cycle.decisions.lastOutcome;
    child.cycle.decision = cycle.decision;
    child.cycle.decisionStatus = cycle.decisionStatus;
    cycle.habitat.value().ifPresent(v -> child.cycle.habitat.update(v, l.getGameTime(), 20));
    child.setDeltaMovement(getDeltaMovement());
    child.cycle.buildRoots(child, l);
    child.sync();
    child.updateBounds();
    if (!l.addFreshEntity(child)) return null;
    child.deathCredited = false;
    child.rootsExposed = rootsExposed;
    var parentStage = new CompoundTag();
    life.save(parentStage);
    parentStage.putDouble("DevelopmentNutrition", developmentalFood * (1 - share));
    life.load(parentStage);
    cycle.body -= child.cycle.body;
    cycle.metabolism.reserve -= child.cycle.metabolism.reserve;
    cycle.reproduction.reservedMass -= child.cycle.reproduction.reservedMass;
    cycle.colony.nodes.remove(index);
    cycle.buildRoots(this, l);
    sync();
    a.participants.register(child);
    a.livingHabitat.invalidate();
    record("STOLON_FRAGMENT clone=" + child.getUUID() + " fraction=" + share);
    child.record("STOLON_FRAGMENT inherited exact genotype and memories from " + getUUID());
    return child;
  }

  public int hostEntityId() {
    return entityData.get(HOST);
  }

  private String lastShellGrowth = "";
  private List<ShellCnidarianSurface.Socket> visualShellPolyps = List.of(),
      visualShellTentacles = List.of();

  public List<ShellCnidarianSurface.Socket> renderShellSockets(boolean polyps) {
    String value = entityData.get(SHELL_GROWTH);
    if (!value.equals(lastShellGrowth)) {
      var json = JsonParser.parseString(value).getAsJsonObject();
      for (String key : List.of("P", "T")) {
        var out = new ArrayList<ShellCnidarianSurface.Socket>();
        for (var row : json.getAsJsonArray(key)) {
          var pair = row.getAsJsonArray();
          out.add(new ShellCnidarianSurface.Socket(pair.get(0).getAsInt(), pair.get(1).getAsInt()));
        }
        if (key.equals("P")) visualShellPolyps = List.copyOf(out);
        else visualShellTentacles = List.copyOf(out);
      }
      lastShellGrowth = value;
    }
    return polyps ? visualShellPolyps : visualShellTentacles;
  }

  private List<float[]> visualConnections = List.of();

  public List<float[]> renderConnections() {
    renderNodes();
    return visualConnections;
  }

  public List<CnidarianColonyShape.PolypNode> renderNodes() {
    String json = entityData.get(NODES);
    if (!json.equals(lastNodes)) {
      var out = new ArrayList<CnidarianColonyShape.PolypNode>();
      for (var e : JsonParser.parseString(json).getAsJsonArray()) {
        var r = e.getAsJsonArray();
        out.add(
            new CnidarianColonyShape.PolypNode(
                r.get(0).getAsInt(),
                r.get(1).getAsInt(),
                r.get(2).getAsInt(),
                r.get(3).getAsInt(),
                r.get(4).getAsDouble()));
      }
      visualNodes = List.copyOf(out);
      visualConnections = com.taremon.shores.biology.AnemoneStolons.connections(visualNodes);
      lastNodes = json;
    }
    return visualNodes;
  }

  /** Presentation reach is independent of the soft body's physical contact box. */
  public AABB renderBounds() { return getBoundingBox().inflate(1); }

  private void updateBounds() {
    if (lifeMode() == ModularFeeding.LifeMode.MEDUSA
        || lifeMode() == ModularFeeding.LifeMode.PLANULA) {
      setBoundingBox(makeBoundingBox());
      return;
    }
    // Soft cirri/tentacles retain their full render/feeding reach but cannot form a rigid floor.
    double height =
        morph() == CnidarianMorph.BARNACLE_COLONY
            ? .65
            : baby() ? 3 / 16. : (5 + anemoneSize() * 2) / 16.;
    double minX = -.35, maxX = .35, minZ = -.35, maxZ = .35, minY = 0, maxY = height;
    double radius =
        morph() == CnidarianMorph.BARNACLE_COLONY
            ? .18
            : baby() ? 1 / 16. : (3 + anemoneSize() * 2) / 16.;
    minX = minZ = -radius;
    maxX = maxZ = radius;
    for (var n : level().isClientSide ? renderNodes() : cycle.colony.nodes) {
      minY = Math.min(minY, n.dy16() / 16.);
      maxY = Math.max(maxY, n.dy16() / 16. + height);
      minX = Math.min(minX, n.dx16() / 16. - radius);
      maxX = Math.max(maxX, n.dx16() / 16. + radius);
      minZ = Math.min(minZ, n.dz16() / 16. - radius);
      maxZ = Math.max(maxZ, n.dz16() / 16. + radius);
    }
    Vec3
        low =
            new Vec3(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY),
        high =
            new Vec3(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY);
    for (double x : new double[] {minX, maxX})
      for (double y : new double[] {minY, maxY})
        for (double z : new double[] {minZ, maxZ}) {
          var v = localPoint(x, y, z).add(position());
          low = new Vec3(Math.min(low.x, v.x), Math.min(low.y, v.y), Math.min(low.z, v.z));
          high = new Vec3(Math.max(high.x, v.x), Math.max(high.y, v.y), Math.max(high.z, v.z));
        }
    setBoundingBox(new AABB(low, high));
  }

  public boolean hurt(DamageSource source, float amount) {
    if (level().isClientSide || amount <= 0 || isInvulnerableTo(source)) return false;
    hurtFlash = 10;
    level().broadcastEntityEvent(this, (byte) 2);
    com.taremon.shores.biology.PsychologyAwareness.attacked(this, source.getEntity());
    cycle.threat = 1;
    // Existing interrupt budget (1-.70)/.001, recorded independently of animation timing.
    contactDamageUntil = ecologicalTime() + 300;
    lastThreatPosition = source.getSourcePosition();
    escapeGoal = null;
    cycle.movementTarget = null;
    double before = cycle.condition;
    cycle.condition = Math.max(0, cycle.condition - amount * .12);
    if (source.getEntity() instanceof PhysicalPredator predator && predator.consuming(this)) {
      double paid = OrganicTissue.removed(cycle.body, before - cycle.condition, before);
      cycle.body -= paid;
      predator.ingestPreyTissue(paid);
    }
    if (cycle.condition <= 0) biologicalDeath();
    record("CONTACT_DAMAGE retract interrupt");
    return true;
  }

  private Entity contactPrey;
  private CellResources feedingCell;

  /** Local tentacle contact only; no distant target acquisition or pursuit for a sessile animal. */
  public boolean senseContactPrey(EcosystemData.Anchor a) {
    contactPrey = null;
    if ((morph() != CnidarianMorph.ANEMONE || baby() || mobile())
            && !(morph() == CnidarianMorph.JELLYFISH
                && lifeMode() == ModularFeeding.LifeMode.MEDUSA)
        || cycle.retracted) return false;
    for (var e :
        com.taremon.anchorlib.biology.ai.LocalAttention.select(
            level()
                .getEntities(
                    this,
                    getBoundingBox().inflate(.6 + anemoneSize() * .2),
                    candidate -> candidate.isAlive() && candidate instanceof BiologicalOrganism),
            getUUID(),
            ecologicalAge(),
            candidate -> candidate.getUUID().toString().equals(biologicalTarget()) ? 0 : 1,
            this::distanceToSqr,
            candidate -> true)) {
      if (!a.contains(e.getX(), e.getY(), e.getZ())) continue;
      boolean
          juvenile =
              PlanktonPrey.matches(e)
                  || e instanceof com.taremon.shores.fauna.ForagingBody z && z.morph().zooid(),
          large =
              anemoneSize() == 2
                      && e instanceof ArticulatedBody c
                      && (c.morph() == ShoreMorph.HERMIT_CRAB
                          || c.morph().guild == ShoreGuilds.GASTROPOD)
                  || anemoneSize() == 2
                      && e instanceof com.taremon.shores.fauna.MetabolicBody n
                      && n.morph() == com.taremon.shores.fauna.FaunaMorph.SHORE_CRAB;
      if (!juvenile && !large || e.getBbWidth() > getBbWidth() * 1.5) continue;
      for (var node : cycle.colony.nodes) {
        var center =
            localPoint(node.dx16() / 16., node.dy16() / 16. + .2, node.dz16() / 16.)
                .add(position());
        double reach = .6 + anemoneSize() * .2;
        if (e.getBoundingBox().inflate(reach).contains(center)
            && level()
                    .clip(
                        new ClipContext(
                            center,
                            e.getBoundingBox().getCenter(),
                            ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE,
                            this))
                    .getType()
                == HitResult.Type.MISS) {
          contactPrey = e;
          return true;
        }
      }
    }
    return false;
  }

  public boolean captureContactPrey(CellResources c, double dt) {
    if (contactPrey == null || !contactPrey.isAlive() || cycle.retracted || cycle.threat > .7)
      return false;
    feedingCell = c;
    boolean hit =
        contactPrey.hurt(
            damageSources().indirectMagic(this, this), (float) Math.min(.25, dt * .008));
    if (hit && anemoneSize() == 2 && contactPrey instanceof LivingEntity living)
      living.addEffect(
          new net.minecraft.world.effect.MobEffectInstance(
              net.minecraft.world.effect.MobEffects.POISON, 80, 0));
    feedingCell = null;
    return hit;
  }

  public boolean consuming(Entity prey) {
    return feedingCell != null && prey == contactPrey;
  }

  public void ingestPreyTissue(double paid) {
    if (feedingCell == null || paid <= 0) return;
    cycle.metabolism.ingest(feedingCell, paid, .75);
    cycle.hunger = CellResources.clamp(cycle.hunger - paid * 4);
    life.ingest(paid * .75);
    record("TENTACLE_CAPTURE paid=" + paid);
  }

  public void biologicalDeath() {
    if (deathCredited || !(level() instanceof ServerLevel l)) {
      discard();
      return;
    }
    var a = EcosystemData.get(l).anchors.get(ecosystem);
    if (a == null) {
      discard();
      return;
    }
    double remaining = cycle.mass();
    var nodes =
        mobile() ? List.of(new CnidarianColonyShape.PolypNode(0, 0, 0, 0, 1)) : cycle.colony.nodes;
    for (int i = 0; i < nodes.size() && remaining > 0; i++) {
      var n = nodes.get(i);
      double share = remaining / (nodes.size() - i);
      var corpse = ShoreContent.CARCASS.get().create(l);
      if (corpse == null) continue;
      corpse.initializeFauna(
          a.id,
          UUID.nameUUIDFromBytes(
              (getUUID() + ":polyp:" + i).getBytes(java.nio.charset.StandardCharsets.UTF_8)),
          visualAsset(),
          share);
      corpse.visualPhenotype(
          genetics.genome().value(Genome17.Locus.PHENOTYPIC_VARIANT)
              + (com.taremon.shores.ecology.CnidarianAppearance.opal(
                      visualAsset(), morph() == CnidarianMorph.JELLYFISH, baby())
                  ? 32
                  : 0));
      corpse.setSmall(cycle.mode == ModularFeeding.LifeMode.PLANULA);
      corpse.setPos(localPoint(n.dx16() / 16., n.dy16() / 16., n.dz16() / 16.).add(position()));
      corpse.setYRot(getYRot() + n.yawQuarter() * 90);
      if (l.addFreshEntity(corpse)) {
        remaining -= share;
        a.participants.register(corpse);
      }
    }
    if (remaining > 0 && a.contains(getX(), getY(), getZ()))
      a.biology
          .cell(a.grid(l.dimension().location().toString()).cellAt(getX(), getY(), getZ()))
          .add(CellResources.Resource.DETRITUS, remaining);
    deathCredited = true;
    a.participants.remove(getUUID());
    var subject =
        a.observations.subjects.update(
            getUUID(),
            morph().displayName(),
            mobile()
                ? com.taremon.anchorlib.inspection.workspace.InspectableSubject.Kind.ENTITY
                : com.taremon.anchorlib.inspection.workspace.InspectableSubject.Kind.COLONY,
            false,
            false,
            getX(),
            getY(),
            getZ(),
            a.clock.now());
    com.taremon.shores.inspection.ShoreObservations.event(
        a, subject, "DIED", "Finite carcass tissue retained", true, true);
    discard();
  }

  public void remove(RemovalReason reason) {
    if (level().isClientSide) clientAttachmentRevision++;
    if (reason.shouldDestroy() && !deathCredited && level() instanceof ServerLevel l) {
      var a = EcosystemData.get(l).anchors.get(ecosystem);
      if (a != null && a.contains(getX(), getY(), getZ())) {
        var cell =
            a.biology.cell(
                a.grid(l.dimension().location().toString()).cellAt(getX(), getY(), getZ()));
        double mass = cycle.mass();
        boolean kept = false;
        if (cycle.mode == ModularFeeding.LifeMode.PLANULA && !planulaExpired && mass > 0) {
          var remains = ShoreContent.CARCASS.get().create(l);
          if (remains != null) {
            remains.initializeFauna(a.id, getUUID(), "cnidarian_planula", mass);
            remains.setSmall(true);
            remains.setPos(position());
            kept = l.addFreshEntity(remains);
            if (kept) a.participants.register(remains);
          }
        }
        if (!kept) {
          cell.add(CellResources.Resource.DETRITUS, mass * (planulaExpired ? 1 : .8));
          cell.add(CellResources.Resource.ABIOTIC, mass * (planulaExpired ? 0 : .2));
        }
        deathCredited = true;
        var subject =
            a.observations.subjects.update(
                getUUID(),
                morph().displayName(),
                mobile()
                    ? com.taremon.anchorlib.inspection.workspace.InspectableSubject.Kind.ENTITY
                    : com.taremon.anchorlib.inspection.workspace.InspectableSubject.Kind.COLONY,
                false,
                false,
                getX(),
                getY(),
                getZ(),
                a.clock.now());
        com.taremon.shores.inspection.ShoreObservations.event(
            a, subject, "DIED", "Finite local mass returned", true, true);
        a.participants.remove(getUUID());
        a.livingHabitat.invalidate();
        EcosystemData.get(l).setDirty();
      }
    }
    super.remove(reason);
    com.taremon.anchorlib.biology.extension.BiologyExtensions.remove(getUUID());
  }

  protected void addAdditionalSaveData(CompoundTag t) {
    com.taremon.anchorlib.biology.extension.BiologyExtensions.save(getUUID(), t);
    t.putDouble("DryExposure", dryExposure);
    if (contactDamageUntil >= ecologicalTime()) t.putDouble("ContactDamageUntil", contactDamageUntil);
    t.putInt("CnidarianVersion", 1);
    t.putBoolean("RootsExposed", rootsExposed);
    t.putInt("SupportFace", supportFace());
    t.putString("Morph", morph().name());
    if (ecosystem != null) t.putUUID("Ecosystem", ecosystem);
    t.putLong("SimulationUnits", clock.units());
    t.putLong("LastPass", lastPass);
    t.putLong("ReadableNumber", readableNumber);
    t.putBoolean("DeathCredited", deathCredited);
    t.putBoolean("DebugPaused", debugPaused);
    genetics.save(t);
    life.save(t);
    cycle.save(t);
    attachment.save(t);
    var h = new ListTag();
    history.forEach(v -> h.add(StringTag.valueOf(v)));
    t.put("History", h);
  }

  protected void readAdditionalSaveData(CompoundTag t) {
    com.taremon.anchorlib.biology.extension.BiologyExtensions.load(getUUID(), t);
    dryExposure = CellResources.safe(t.getDouble("DryExposure"));
    rootsExposed = t.getBoolean("RootsExposed");
    supportFace(t.contains("SupportFace") ? t.getInt("SupportFace") : 1);
    setMorph(CnidarianMorph.valueOf(t.getString("Morph")));
    ecosystem = t.hasUUID("Ecosystem") ? t.getUUID("Ecosystem") : null;
    clock.restore(t.getLong("SimulationUnits"));
    double savedContact = t.contains("ContactDamageUntil") ? t.getDouble("ContactDamageUntil") : -1;
    contactDamageUntil = Double.isFinite(savedContact)
        ? Math.max(-1, Math.min(ecologicalTime() + 300, savedContact)) : -1;
    lastPass = t.getLong("LastPass");
    readableNumber = t.getLong("ReadableNumber");
    deathCredited = t.getBoolean("DeathCredited");
    debugPaused = t.getBoolean("DebugPaused");
    genetics.load(t, getUUID().getLeastSignificantBits());
    life.load(t);
    if (morph() == CnidarianMorph.JELLYFISH) life.sex(AnimalLifeHistory.Sex.HERMAPHRODITE);
    cycle.load(t);
    cycle.decisions.load(t, "", "", clock.now());
    attachment.load(t);
    history.clear();
    var h = t.getList("History", 8);
    for (int i = Math.max(0, h.size() - 64); i < h.size(); i++) history.addLast(h.getString(i));
    refreshVisualState();
  }

  public JsonObject inspection() {
    var d = com.taremon.anchorlib.biology.inspection.InspectorSnapshot.individual(this);
    d.addProperty("uuid", getUUID().toString());
    d.addProperty("name", readableLabel());
    d.addProperty("biological", true);
    d.addProperty("guild", "CNIDARIAN");
    if (morph() == CnidarianMorph.BARNACLE_COLONY) {
      d.addProperty("Filtered food", cycle.filteredFood);
      d.addProperty("Biogenic salt", cycle.emittedSalt);
      d.addProperty("Skin host", Objects.toString(cycle.skinHost, "None"));
    }
    d.addProperty("morph", morph().name());
    d.addProperty("lifeMode", cycle.mode.name());
    d.addProperty("state", biologicalAction());
    d.addProperty("hunger", cycle.hunger * 1000);
    d.addProperty("energy", cycle.energy * 1000);
    d.addProperty("happiness", cycle.happiness * 1000);
    d.addProperty("condition", cycle.condition);
    d.addProperty("health", cycle.condition);
    d.addProperty(
        "hypoxiaSeverity",
        ModularFeeding.hypoxia(cycle.localOxygen, genetics.profile().oxygenTolerance()));
    d.addProperty("OrganicReserve", cycle.metabolism.reserve);
    d.addProperty("stress", cycle.stress);
    d.addProperty("localZoo", cycle.localZoo);
    d.addProperty("oxygen", cycle.localOxygen);
    d.addProperty("age", clock.now());
    d.addProperty("sex", life.sex().name());
    d.addProperty("mother", Objects.toString(cycle.mother, ""));
    d.addProperty("father", Objects.toString(cycle.father, ""));
    d.addProperty("attachmentMode", cycle.attachmentMode.name());
    d.addProperty("hostShellUUID", Objects.toString(attachment.target(), ""));
    d.addProperty("supportValid", cycle.supportValid);
    d.addProperty(
        "visualPhenotype",
        morph() == CnidarianMorph.BARNACLE_COLONY
            ? com.taremon.shores.ecology.BarnacleAppearance.description(visualVariant())
            : com.taremon.shores.ecology.CnidarianAppearance.description(
                morph() == CnidarianMorph.JELLYFISH,
                genetics.genome().value(Genome17.Locus.PHENOTYPIC_VARIANT)));
    d.addProperty(
        "juvenileOpal",
        com.taremon.shores.ecology.CnidarianAppearance.opal(
            visualAsset(), morph() == CnidarianMorph.JELLYFISH, baby()));
    d.addProperty("anemoneSize", anemoneSize());
    d.addProperty("aquaticEffort", AquaticEffort.multiplier(morph(), baby()));
    d.addProperty("polypCount", cycle.colony.nodes.size());
    d.addProperty("polypMax", hosted() ? 4 : 12);
    d.addProperty("shellTentacles", cycle.colony.shellTentacles.size());
    d.addProperty("shellTentacleMax", 64);
    d.addProperty(
        "habitatCoverage",
        morph() == CnidarianMorph.ANEMONE && !mobile()
            ? AnemoneHabitat.coverage(cycle.body, cycle.condition)
            : 0);
    d.addProperty("occupiedSolidVoxels", cycle.colony.occupied());
    d.addProperty("stolonNodes", cycle.colony.stolons.size());
    d.addProperty("colonyRadius", 1.75);
    d.addProperty("tentacleState", cycle.retracted ? "RETRACTED" : "EMERGED");
    d.add("polypNodes", JsonParser.parseString(entityData.get(NODES)));
    d.addProperty("budCooldown", Math.max(0, cycle.budUntil - clock.now()));
    d.addProperty("spawnCooldown", Math.max(0, cycle.spawnUntil - clock.now()));
    d.addProperty("freeSite", cycle.freeSiteReason);
    d.addProperty("strobilationProgress", cycle.strobilation / 600);
    d.addProperty("tempTrend", cycle.tempTrend);
    d.addProperty(
        "tempCue",
        ModularFeeding.cue(
            cycle.tempTrend,
            cycle.readyAge,
            biologicalSuitability().has("score")
                ? biologicalSuitability().get("score").getAsDouble()
                : 0));
    d.addProperty("sourceMorph", cycle.sourceMorph.name());
    d.addProperty("morphCommitted", cycle.committed);
    d.addProperty("planulaMaxAge", 5600);
    d.addProperty("anemoneSettlement", cycle.anemoneSettlement);
    d.addProperty("jellySettlement", cycle.jellySettlement);
    d.addProperty("settlementReason", cycle.siteReason);
    d.addProperty("decisionCount", cycle.decisions.decisions);
    d.addProperty("decisionStatus", paused() ? "PAUSED" : cycle.decisionStatus);
    d.add("decisionCandidates", cycle.decision.debug());
    d.addProperty("paused", paused());
    return d;
  }

  public JsonObject movementDiagnostics() {
    var d = BiologicalOrganism.super.movementDiagnostics();
    d.addProperty("velocity", getDeltaMovement().toString());
    d.addProperty("routeActive", routeActive());
    d.addProperty("target", cycle.movementTarget == null ? "" : cycle.movementTarget.toString());
    d.addProperty("phase", routeActive() ? "TRAVEL" : "LOCAL_ACTION_OR_PASSIVE_DRIFT");
    d.addProperty("animation", visualAction());
    if (routeActive()) d.addProperty("targetCell", cycle.targetCell);
    else d.add("targetCell", com.google.gson.JsonNull.INSTANCE);
    return d;
  }

  public AnimatableInstanceCache getAnimatableInstanceCache() {
    return animationCache;
  }

  public double getTick(Object e) {
    return visualTicks;
  }

  private String lastSkinDescription = "";
  private java.util.List<String> cachedSkinSockets = java.util.List.of();

  public java.util.List<String> renderSkinSockets() {
    String value = entityData.get(SKIN_SOCKETS);
    if (!value.equals(lastSkinDescription)) {
      var out = new java.util.ArrayList<String>();
      for (var v : JsonParser.parseString(value).getAsJsonArray()) out.add(v.getAsString());
      cachedSkinSockets = java.util.List.copyOf(out);
      lastSkinDescription = value;
    }
    return cachedSkinSockets;
  }

  public String visualAsset() {
    if (morph() == CnidarianMorph.BARNACLE_COLONY)
      return lifeMode() == ModularFeeding.LifeMode.PLANULA
          ? "barnacle_larva"
          : baby() ? "barnacle_baby" : "barnacle_colony";
    return lifeMode() == ModularFeeding.LifeMode.PLANULA
        ? "cnidarian_planula"
        : lifeMode() == ModularFeeding.LifeMode.MEDUSA
            ? "cnidarian_jellyfish"
            : hosted()
                ? "cnidarian_shell_attached_polyp"
                : morph() == CnidarianMorph.ANEMONE && !baby()
                    ? adultAnemoneAsset()
                    : "cnidarian_baby_polyp";
  }

  public String animationClip() {
    if (morph() == CnidarianMorph.BARNACLE_COLONY) return SettlementFilterFeeding.clip(this);
    String action = visualAction();
    return stranding() > 0
        ? "idle"
        : emissionTicks >= 0 && !retracted()
            ? "broadcast_spawn"
            : action.equals("REST") && !retracted()
                ? "rest"
                : lifeMode() == ModularFeeding.LifeMode.STROBILATING
                    ? "metamorphosis_contract"
                    : lifeMode() == ModularFeeding.LifeMode.MEDUSA && action.equals("STROBILATE")
                        ? "metamorphosis_emerge"
                        : lifeMode() == ModularFeeding.LifeMode.MEDUSA && action.equals("FLEE")
                            ? "hurt"
                            : retracted()
                                ? "retract"
                                : action.equals("EMERGE")
                                    ? "emerge"
                                    : action.equals("FEED")
                                        ? "feed"
                                        : lifeMode() == ModularFeeding.LifeMode.PLANULA
                                                && action.equals("DRIFT")
                                            ? "drift"
                                            : mobile() && routeActive() ? "swim" : "idle";
  }

  public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    controllers.add(
        new AnimationController<>(
            this,
            "life",
            0,
            state -> {
              String action = entityData.get(ACTION);
              String clip = animationClip();
              boolean hold = retracted() || clip.startsWith("metamorphosis");
              return state.setAndContinue(
                  hold
                      ? com.taremon.shores.ecology.ImmutableAnimationClips.hold(clip)
                      : com.taremon.shores.ecology.ImmutableAnimationClips.loop(clip));
            }));
  }
}

