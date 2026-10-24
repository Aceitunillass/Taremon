package com.taremon.shores.entity;

import com.taremon.anchorlib.time.SimulationTime;
import com.taremon.anchorlib.time.SimulationWorkGate;
import com.taremon.shores.ecology.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

/** A sessile colony: erodes a discarded shell, then survives by filtering. */
public final class PorousBody extends InterpolatedEntity
    implements com.taremon.anchorlib.biology.organism.DecisionAgent,
        com.taremon.anchorlib.biology.inspection.BiologicallyInspectable,
        com.taremon.anchorlib.attachment.AnchoredEntity {
  @Override
  public void push(net.minecraft.world.entity.Entity other) {
    /* Passive overlap is not a force. */
  }

  @Override
  public com.taremon.anchorlib.biology.organism.CreatureCapabilities capabilities() {
    return com.taremon.shores.biology.CreatureProfiles.of(morph());
  }

  private static final EntityDataAccessor<Integer> STAGE =
      SynchedEntityData.defineId(PorousBody.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Boolean> PAUSED =
      SynchedEntityData.defineId(PorousBody.class, EntityDataSerializers.BOOLEAN);

  private long readableNumber;
  private boolean readableRegistered;
  private final com.taremon.anchorlib.attachment.AttachmentState attachment =
      new com.taremon.anchorlib.attachment.AttachmentState();

  public com.taremon.anchorlib.attachment.AttachmentState attachment() {
    return attachment;
  }

  public void attachToSurface() {
    attachment.substrate(
        net.minecraft.core.BlockPos.containing(position().add(0, -.01, 0)).asLong());
  }

  private void ensureReadableId() {
    if (!readableRegistered && level() instanceof ServerLevel sl) {
      readableNumber =
          com.taremon.anchorlib.identity.ReadableIds.get(sl)
              .assign(getUUID(), morph().id(), morph().displayName(), readableNumber);
      readableRegistered = true;
    }
  }

  public com.taremon.anchorlib.identity.Morph morph() {
    return ShoreGuilds.BORING_SPONGE;
  }

  public UUID ecologicalId() {
    return getUUID();
  }

  public void manualAnchor(EcosystemData.Anchor anchor) {
    ecosystemId = anchor == null ? null : anchor.id;
    if (anchor != null) anchor.spongeColonies.add(getUUID());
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
    return !isRemoved();
  }

  public long ecologicalAge() {
    return lifeTicks;
  }

  public double ecologicalTime() {
    return simulationTime.units() / 2.0;
  }

  public double ecologicalRate() {
    return entityData.get(SPEED);
  }

  public boolean mobile() {
    return level().isClientSide
        ? lifeMode() == 1
        : cycle.mode == PorousFilterFeeding.Mode.PROPAGULE;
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

  public com.taremon.anchorlib.biology.ai.BiologicalDecisionState decisionState() {
    return cycle.decisions;
  }

  public String readableLabel() {
    ensureReadableId();
    return "Boring Sponge #" + readableNumber;
  }

  private UUID ecosystemId, shellId;
  private boolean deathMassCredited;

  public void initializeManual(EcosystemData.Anchor anchor) {
    ecosystemId = anchor == null ? null : anchor.id;
    attachToSurface();
    if (anchor != null) anchor.spongeColonies.add(getUUID());
  }

  public final PorousFilterFeeding cycle = new PorousFilterFeeding();
  private static final EntityDataAccessor<Boolean> PUMPING =
      SynchedEntityData.defineId(PorousBody.class, EntityDataSerializers.BOOLEAN);

  public void feedingVisual(boolean active) {
    entityData.set(PUMPING, active);
  }

  public String visualActivity() {
    return entityData.get(PUMPING) ? "FEED" : "REST";
  }

  private static final EntityDataAccessor<Integer> SURFACE_FACE =
      SynchedEntityData.defineId(PorousBody.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Integer> LIFE_MODE =
      SynchedEntityData.defineId(PorousBody.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Boolean> SKIN_HOST =
      SynchedEntityData.defineId(PorousBody.class, EntityDataSerializers.BOOLEAN);

  public boolean skinHosted() {
    return entityData.get(SKIN_HOST);
  }

  public int lifeMode() {
    return entityData.get(LIFE_MODE);
  }

  public void syncLifeMode() {
    entityData.set(LIFE_MODE, cycle.mode.ordinal());
    entityData.set(
        SKIN_HOST,
        cycle.mode == PorousFilterFeeding.Mode.HOSTED
            && cycle.host != null
            && level() instanceof ServerLevel sl
            && sl.getEntity(cycle.host) instanceof com.taremon.shores.biology.ColonialHost);
    if (cycle.mode == PorousFilterFeeding.Mode.PROPAGULE) attachment.detach();
    setBoundingBox(physicalBounds());
  }

  public net.minecraft.core.Direction surfaceFace() {
    if (level().isClientSide)
      return net.minecraft.core.Direction.from3DDataValue(entityData.get(SURFACE_FACE));
    if (cycle.host != null
        && level() instanceof ServerLevel l
        && l.getEntity(cycle.host) instanceof com.taremon.shores.biology.ColonialHost reef) {
      var socket = reef.socket(cycle.reefSocket);
      if (socket != null)
        return net.minecraft.core.Direction.getNearest(
            socket.normal().x, socket.normal().y, socket.normal().z);
    }
    if (attachment.mode() != com.taremon.anchorlib.attachment.AttachmentState.Mode.SUBSTRATE)
      return net.minecraft.core.Direction.UP;
    var p = net.minecraft.core.BlockPos.of(attachment.substrate());
    var delta = position().subtract(net.minecraft.world.phys.Vec3.atCenterOf(p));
    return net.minecraft.core.Direction.getNearest(delta.x, delta.y, delta.z);
  }

  public int cycleHunger() {
    return hunger;
  }

  public int cycleEnergy() {
    return energy;
  }

  public int cycleHappiness() {
    return happiness;
  }

  public void cycleStats(int h, int e, int happiness) {
    hunger = h;
    energy = e;
    this.happiness = happiness;
  }

  public void cycleStage(int stage) {
    entityData.set(STAGE, Math.max(1, Math.min(12, stage)));
  }

  public void cycleRecord(String text) {
    record(text);
  }

  private int originalShellSteps, lifeTicks, growthTicks, starvationTicks;
  private int hunger = 500, energy = 900, happiness = 600, feedingTicks, mealTicks;
  private boolean resting;
  private final SimulationTime simulationTime = new SimulationTime();
  private long lastMetabolismTime;
  private int metabolismRemainder;
  private static final EntityDataAccessor<Float> SPEED =
      SynchedEntityData.defineId(PorousBody.class, EntityDataSerializers.FLOAT);
  public double visualTicks;
  public boolean debugPaused;
  private final ArrayDeque<String> inspectionHistory = new ArrayDeque<>();

  private void record(String text) {
    inspectionHistory.addLast(simulationTime.now() + " | " + text);
    while (inspectionHistory.size() > 80) inspectionHistory.removeFirst();
  }

  public void debugPause() {
    debugPaused = !debugPaused;
    record("DEBUG pause=" + debugPaused);
  }

  public void clearInspectionHistory() {
    inspectionHistory.clear();
  }

  @Override
  public boolean canBeCollidedWith() {
    return !isRemoved() && lifeMode() != 2;
  }

  @Override
  public boolean isPushable() {
    return mobile();
  }

  @Override
  public net.minecraft.world.entity.EntityDimensions getDimensions(Pose p) {
    return entityData != null && mobile()
        ? EntityDimensions.scalable(.25f, .25f)
        : super.getDimensions(p);
  }

  @Override
  protected boolean visualPositionPaused() {
    return paused();
  }

  public net.minecraft.world.phys.AABB physicalBounds() {
    if (mobile()) return getDimensions(getPose()).makeBoundingBox(position());
    var face = surfaceFace();
    net.minecraft.world.phys.AABB box = null;
    for (double x : new double[] {-.375, .375})
      for (double y : new double[] {.002, .5})
        for (double z : new double[] {-.375, .375}) {
          var v =
              com.taremon.shores.entity.ModularBody.rotatePoint(face.ordinal(), x, y, z)
                  .add(position());
          var corner = new net.minecraft.world.phys.AABB(v, v);
          box = box == null ? corner : box.minmax(corner);
        }
    return box;
  }

  @Override
  public boolean isPickable() {
    return !isRemoved();
  }

  private final com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Cache habitatCache =
      new com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Cache();

  public void sampleBiologicalHabitat(com.taremon.shores.biology.CellResources cell) {
    if (!habitatCache.due(level().getGameTime()) || !(level() instanceof ServerLevel l)) return;
    var a = EcosystemData.get(l).anchors.get(ecosystemId);
    boolean available = false;
    double temperature = Double.NaN, metres = Double.NaN;
    if (a != null && a.contains(getX(), getY(), getZ())) {
      long key = a.grid(l.dimension().location().toString()).cellAt(getX(), getY(), getZ());
      var env = a.environment(l);
      var t = env.cached(key).temperature();
      var depth = env.cachedWaterDepthMetres(key);
      available = t.available() && depth.available();
      if (available) {
        temperature = t.value();
        metres = depth.value();
      }
    }
    var result =
        com.taremon.shores.biology.SpongeHabitat.evaluate(
            available,
            cell.aquatic,
            cell.oxygenKnown,
            temperature,
            metres,
            cell.salinity,
            cell.oxygen,
            cell.detritus,
            cell.abiotic,
            genetics.profile());
    habitatCache.update(result, l.getGameTime(), 20);
  }

  public double environmentalStrain() {
    return habitatCache
        .value()
        .filter(v -> v.hardGate().isEmpty())
        .map(
            v -> {
              double score = 1;
              for (String f : java.util.List.of("temperature", "salinity", "depth"))
                score = Math.min(score, v.factors().getOrDefault(f, 1.));
              return 1 - score;
            })
        .orElse(0.);
  }

  public com.taremon.anchorlib.biology.inspection.BiologyDiagnostics.State biologyDiagnostics() {
    var habitat =
        habitatCache
            .value()
            .orElseGet(
                () ->
                    new com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Result(
                        0, "unavailable", "awaiting cell sample", java.util.Map.of()))
            .inspect();
    return new com.taremon.anchorlib.biology.inspection.BiologyDiagnostics.State(
        getUUID(),
        readableLabel(),
        morph().id(),
        cycle.mode == PorousFilterFeeding.Mode.PROPAGULE ? "BABY" : "ADULT",
        lifeTicks,
        cycle.mode == PorousFilterFeeding.Mode.PROPAGULE ? 0 : 1,
        hungerScore(),
        energyScore(),
        happinessScore(),
        cycle.mode.name(),
        cycle.mode.name(),
        cycle.mode == PorousFilterFeeding.Mode.PROPAGULE ? "AQUATIC" : "SESSILE",
        Objects.toString(cycle.host, ""),
        cycle.emitted ? "EMITTED" : cycle.cooldown > lifeTicks ? "COOLDOWN" : "AVAILABLE",
        genetics
            .genome()
            .inspect(
                java.util.EnumSet.allOf(
                    com.taremon.anchorlib.biology.genetics.Genome17.Locus.class)),
        new com.google.gson.JsonArray(),
        habitat);
  }

  public com.google.gson.JsonObject inspection() {
    var d = com.taremon.anchorlib.biology.inspection.InspectorSnapshot.individual(this);
    d.addProperty("uuid", getUUID().toString());
    d.addProperty("name", readableLabel());
    d.addProperty("morph", "BORING_SPONGE");
    d.addProperty(
        "state",
        paused()
            ? "PAUSED"
            : shellId == null ? "NO_SHELL_FOOD" : resting ? "RESTING" : "EATING_SHELL");
    var anchor =
        level() instanceof ServerLevel sl ? EcosystemData.get(sl).anchors.get(ecosystemId) : null;
    d.addProperty(
        "reason",
        paused()
            ? "Colony paused"
            : anchor == null
                ? "No ecosystem"
                : shellId == null
                    ? "No abandoned shell food in reach"
                    : resting
                        ? "Resting to recover energy or waiting for hunger"
                        : "Eating shell fragments: hunger decreases and energy is spent");
    d.addProperty("ecosystem", Objects.toString(ecosystemId, "none"));
    d.addProperty("shellUUID", Objects.toString(shellId, "none"));
    d.addProperty("growth", stage());
    d.addProperty("total", SpongeRules.GROWTH_STAGES);
    d.addProperty("age", lifeTicks);
    d.addProperty("simulationTime", simulationTime.units() / 2.0);
    d.addProperty("simulationRate", entityData.get(SPEED));
    d.addProperty("growthTicks", growthTicks);
    d.addProperty("starvationTicks", starvationTicks);
    d.addProperty("lifetime", SpongeRules.LIFETIME);
    d.addProperty("hunger", hunger);
    d.addProperty("energy", energy);
    d.addProperty("happiness", happiness);
    d.addProperty("feedingTicks", feedingTicks);
    d.addProperty("mealTicks", mealTicks);
    d.addProperty("paused", paused());
    d.addProperty("debugPaused", debugPaused);
    d.addProperty("position", position().toString());
    d.add(
        "genome",
        genetics
            .genome()
            .inspect(
                java.util.EnumSet.of(
                    com.taremon.anchorlib.biology.genetics.Genome17.Locus.METABOLIC_EFFICIENCY,
                    com.taremon.anchorlib.biology.genetics.Genome17.Locus.OXYGEN_TOLERANCE,
                    com.taremon.anchorlib.biology.genetics.Genome17.Locus.MATURATION_RATE,
                    com.taremon.anchorlib.biology.genetics.Genome17.Locus.FERTILITY)));
    d.addProperty("state", cycle.mode.name());
    d.addProperty(
        "reason",
        cycle.mode == PorousFilterFeeding.Mode.COLLAPSE
            ? "Terminal collapse after accumulated severe hunger/hypoxia"
            : cycle.mode == PorousFilterFeeding.Mode.PROPAGULE
                ? "Local paid propagule seeking physical shell contact"
                : cycle.mode == PorousFilterFeeding.Mode.HOSTED
                    ? "Living shell colony needs real food and oxygen"
                    : "Sessile filtering colony");
    d.addProperty("biomass", cycle.biomass);
    d.addProperty("Feeding action", cycle.foodAction);
    d.addProperty("Detritus consumed", cycle.detritusConsumed);
    d.addProperty("Abiotic consumed", cycle.abioticConsumed);
    d.addProperty("Food assimilated", cycle.foodAssimilated);
    d.addProperty("Biogenic salt emitted", cycle.saltEmitted);
    d.addProperty("Skeleton consumed", cycle.bonesConsumed);
    d.addProperty("stress", cycle.stress);
    d.addProperty("shellUUID", Objects.toString(cycle.host, "none"));
    d.addProperty("matureTicks", cycle.matureTicks);
    if (level() instanceof ServerLevel sl
        && cycle.host != null
        && sl.getEntity(cycle.host) instanceof ShellEntity host) {
      int present = host.voxels.presentCount(host.step());
      d.addProperty(
          "shellConversion", present == 0 ? 0 : host.voxels.tissue(host.step()) / (double) present);
    }
    return d;
  }

  public java.util.List<String> inspectionHistory() {
    return java.util.List.copyOf(inspectionHistory);
  }

  public final com.taremon.anchorlib.biology.genetics.GeneticState genetics;

  public PorousBody(EntityType<? extends PorousBody> type, Level level) {
    super(type, level);
    genetics =
        new com.taremon.anchorlib.biology.genetics.GeneticState(
            getUUID().getMostSignificantBits() ^ getUUID().getLeastSignificantBits());
    setNoGravity(true);
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder b) {
    b.define(SKIN_HOST, false);
    b.define(SURFACE_FACE, net.minecraft.core.Direction.UP.ordinal());
    b.define(LIFE_MODE, 0);
    b.define(PUMPING, false);
    b.define(STAGE, 1);
    b.define(PAUSED, false);
    b.define(SPEED, 1f);
  }

  public int stage() {
    return entityData.get(STAGE);
  }

  public boolean paused() {
    return entityData.get(PAUSED);
  }

  private int missingSkinHost;
  private int originalShellTotal;
  private boolean sourceGeometryChecked;

  private void alignSourceGeometry(ShellEntity shell) {
    if (sourceGeometryChecked) return;
    double ratio =
        originalShellTotal > 0
            ? (double) shell.total() / originalShellTotal
            : shell.restoredStepScale();
    originalShellSteps = Math.max(1, (int) Math.round(originalShellSteps * ratio));
    originalShellTotal = shell.total();
    sourceGeometryChecked = true;
  }

  public static void colonize(ServerLevel level, EcosystemData data, EcosystemData.Anchor anchor) {
    // Legacy colonization deliberately disabled for the controlled D23D laboratory.

  }

  @Override
  public void tick() {
    super.tick();
    if (level().isClientSide) {
      setBoundingBox(physicalBounds());
      if (!paused()) visualTicks += entityData.get(SPEED);
      return;
    }
    ensureReadableId();
    entityData.set(LIFE_MODE, cycle.mode.ordinal());
    entityData.set(
        SKIN_HOST,
        cycle.mode == PorousFilterFeeding.Mode.HOSTED
            && cycle.host != null
            && level() instanceof ServerLevel sl
            && sl.getEntity(cycle.host) instanceof com.taremon.shores.biology.ColonialHost);
    entityData.set(SURFACE_FACE, surfaceFace().ordinal());
    ServerLevel level = (ServerLevel) level();
    EcosystemData data = EcosystemData.get(level);
    EcosystemData.Anchor anchor = data.anchors.get(ecosystemId);
    if (SimulationWorkGate.maintenance(level.getGameTime(), getUUID(), 20) || tickCount == 1) {
      if (cycle.mode == PorousFilterFeeding.Mode.HOSTED
          && cycle.host != null
          && level.getEntity(cycle.host) instanceof ShellEntity shell) {
        if (shell.spongeId == null || getUUID().equals(shell.spongeId)) {
          shell.spongeId = getUUID();
          attachment.attach(shell.getUUID(), 0, 0, 0);
          com.taremon.anchorlib.attachment.AttachmentSync.follow(this, attachment);
        } else {
          cycle.host = null;
          cycle.mode = PorousFilterFeeding.Mode.COLONY;
          attachToSurface();
          cycleRecord("HOST_CONFLICT existing biological owner retained");
        }
      }
      UUID next = anchor != null && anchor.contains(getX(), getY(), getZ()) ? anchor.id : null;
      if (next == null)
        for (var candidate : data.anchors.values())
          if (candidate.contains(getX(), getY(), getZ())) {
            next = candidate.id;
            break;
          }
      if (!Objects.equals(next, ecosystemId)) {
        if (anchor != null) {
          anchor.spongeColonies.remove(getUUID());
          anchor.participants.remove(getUUID());
        }
        ecosystemId = next;
        anchor = data.anchors.get(next);
        data.setDirty();
      }
      if (anchor != null) {
        anchor.spongeColonies.add(getUUID());
        data.register(this);
      }
    }
    entityData.set(
        PAUSED,
        debugPaused || anchor != null && (anchor.paused() || anchor.clock.deltaUnits() == 0));
    entityData.set(SPEED, paused() ? 0f : anchor == null ? 1f : (float) anchor.clock.speed());
    int delta =
        simulationTime.advance(paused() ? 0 : anchor == null ? 2 : anchor.clock.deltaUnits());
    if (paused()) return;
    lifeTicks += delta;
    if (cycle.mode == PorousFilterFeeding.Mode.HOSTED && cycle.host != null) {
      if (level.getEntity(cycle.host) instanceof ShellEntity shell) setPos(shell.position());
      else if (level.getEntity(cycle.host) instanceof com.taremon.shores.biology.ColonialHost) {
        if (!com.taremon.shores.biology.SkinColonies.followSponge(this))
          com.taremon.shores.biology.SkinColonies.detachSponge(this);
      } else if (++missingSkinHost > 100)
        com.taremon.shores.biology.SkinColonies.detachSponge(this);
    }
    setBoundingBox(physicalBounds());
    if (cycle.mode == PorousFilterFeeding.Mode.COLONY
        && !com.taremon.shores.biology.OrganismPhysics.attachmentValid(this, attachment)) {
      attachment.detach();
      com.taremon.shores.biology.OrganismPhysics.fall(this, entityData.get(SPEED));
    }
    if (cycle.mode == PorousFilterFeeding.Mode.PROPAGULE && anchor != null) {
      attachment.detach();
      var velocity = getDeltaMovement().scale(entityData.get(SPEED));
      if (!com.taremon.shores.biology.OrganismPhysics.inWater(this))
        velocity =
            com.taremon.shores.biology.OrganismPhysics.gravityVelocity(
                this, velocity, entityData.get(SPEED));
      var next = position().add(velocity);
      if (level.hasChunkAt(net.minecraft.core.BlockPos.containing(next))
          && anchor.contains(next.x, next.y, next.z)
          && com.taremon.shores.biology.SessileClearance.free(
              level, anchor, getBoundingBox().move(velocity), getUUID()))
        move(MoverType.SELF, velocity);
      else setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
      if (!com.taremon.shores.biology.OrganismPhysics.inWater(this)) setDeltaMovement(velocity);
    }
    if (!SimulationWorkGate.maintenance(level.getGameTime(), getUUID(), 20)) return;
    if (anchor != null)
      com.taremon.shores.biology.SessileClearance.repairSponge(level, anchor, this);
    long elapsed = simulationTime.now() - lastMetabolismTime;
    lastMetabolismTime = simulationTime.now();
    metabolismRemainder += (int) Math.min(2000, elapsed);
    int periods = metabolismRemainder / 20;
    metabolismRemainder %= 20;
    if (periods == 0) return;
    cycle.tick(this, level, anchor, periods * 20);
    entityData.set(LIFE_MODE, cycle.mode.ordinal());
    entityData.set(
        SKIN_HOST,
        cycle.mode == PorousFilterFeeding.Mode.HOSTED
            && cycle.host != null
            && level() instanceof ServerLevel sl
            && sl.getEntity(cycle.host) instanceof com.taremon.shores.biology.ColonialHost);
  }

  @Override
  public void remove(RemovalReason reason) {
    com.taremon.anchorlib.biology.extension.BiologyExtensions.remove(getUUID());
    if (reason.shouldDestroy() && level() instanceof ServerLevel level) {
      EcosystemData data = EcosystemData.get(level);
      EcosystemData.Anchor anchor = data.anchors.get(ecosystemId);
      if (anchor != null) {
        if (!deathMassCredited && anchor.contains(getX(), getY(), getZ())) {
          long key =
              anchor.grid(level.dimension().location().toString()).cellAt(getX(), getY(), getZ());
          var corpse = com.taremon.shores.ShoreContent.CARCASS.get().create(level);
          boolean kept = false;
          if (corpse != null && cycle.mass() > 0) {
            corpse.initializeFauna(anchor.id, getUUID(), "boring_sponge", cycle.mass());
            corpse.setSmall(cycle.mode == PorousFilterFeeding.Mode.PROPAGULE);
            corpse.setPos(position());
            kept = level.addFreshEntity(corpse);
            if (kept) anchor.participants.register(corpse);
          }
          if (!kept) {
            anchor
                .biology
                .cell(key)
                .add(com.taremon.shores.biology.CellResources.Resource.ABIOTIC, cycle.mass() * .2);
            anchor
                .biology
                .cell(key)
                .add(com.taremon.shores.biology.CellResources.Resource.DETRITUS, cycle.mass() * .8);
          }
          deathMassCredited = true;
        }
        anchor.spongeColonies.remove(getUUID());
        data.setDirty();
      }
      if (cycle.host != null
          && level.getEntity(cycle.host) instanceof ShellEntity host
          && getUUID().equals(host.spongeId)) {
        host.voxels.killTissue(host.step());
        host.updateVoxelMask();
        host.spongeId = null;
      }
      if (shellId != null
          && level.getEntity(shellId) instanceof ShellEntity shell
          && getUUID().equals(shell.spongeId)) shell.spongeId = null;
    }
    super.remove(reason);
  }

  @Override
  protected void addAdditionalSaveData(CompoundTag t) {
    t.putInt("BiologyVersion", 1);
    com.taremon.anchorlib.biology.extension.BiologyExtensions.save(getUUID(), t);
    if (level() instanceof ServerLevel sl
        && shellId != null
        && sl.getEntity(shellId) instanceof ShellEntity source) alignSourceGeometry(source);
    genetics.save(t);
    cycle.save(t);
    t.putBoolean("DeathMassCredited", deathMassCredited);
    ensureReadableId();
    t.putLong("ReadableNumber", readableNumber);
    t.putString("GuildId", morph().guild().id());
    t.putString("MorphId", morph().id());
    attachment.save(t);
    t.putLong("SimulationUnits", simulationTime.units());
    t.putLong("LastMetabolismTime", lastMetabolismTime);
    t.putInt("MetabolismRemainder", metabolismRemainder);
    t.putBoolean("DebugPaused", debugPaused);
    net.minecraft.nbt.ListTag history = new net.minecraft.nbt.ListTag();
    inspectionHistory.forEach(v -> history.add(net.minecraft.nbt.StringTag.valueOf(v)));
    t.put("InspectionHistory", history);
    if (ecosystemId != null) t.putUUID("Ecosystem", ecosystemId);
    if (shellId != null) t.putUUID("Shell", shellId);
    t.putInt("OriginalShellTotal", originalShellTotal);
    t.putInt("Stage", stage());
    t.putInt("OriginalShellSteps", originalShellSteps);
    t.putInt("LifeTicks", lifeTicks);
    t.putInt("GrowthTicks", growthTicks);
    t.putInt("Hunger", hunger);
    t.putInt("Energy", energy);
    t.putInt("Happiness", happiness);
    t.putInt("FeedingTicks", feedingTicks);
    t.putInt("MealTicks", mealTicks);
    t.putBoolean("Resting", resting);
    t.putInt("StarvationTicks", starvationTicks);
  }

  @Override
  protected void readAdditionalSaveData(CompoundTag t) {
    com.taremon.anchorlib.biology.extension.BiologyExtensions.load(getUUID(), t);
    genetics.load(t, getUUID().getMostSignificantBits() ^ getUUID().getLeastSignificantBits());
    cycle.load(t);
    entityData.set(LIFE_MODE, cycle.mode.ordinal());
    entityData.set(
        SKIN_HOST,
        cycle.mode == PorousFilterFeeding.Mode.HOSTED
            && cycle.host != null
            && level() instanceof ServerLevel sl
            && sl.getEntity(cycle.host) instanceof com.taremon.shores.biology.ColonialHost);
    deathMassCredited = t.getBoolean("DeathMassCredited");
    readableNumber = t.getLong("ReadableNumber");
    readableRegistered = false;
    attachment.load(t);
    if (!t.contains("Attachment")) attachToSurface();
    simulationTime.restore(t.getLong("SimulationUnits"));
    lastMetabolismTime =
        t.contains("LastMetabolismTime") ? t.getLong("LastMetabolismTime") : simulationTime.now();
    metabolismRemainder = t.getInt("MetabolismRemainder");
    debugPaused = t.getBoolean("DebugPaused");
    inspectionHistory.clear();
    var history = t.getList("InspectionHistory", 8);
    for (int i = Math.max(0, history.size() - 80); i < history.size(); i++)
      inspectionHistory.addLast(history.getString(i));
    ecosystemId = t.hasUUID("Ecosystem") ? t.getUUID("Ecosystem") : null;
    shellId = t.hasUUID("Shell") ? t.getUUID("Shell") : null;
    entityData.set(STAGE, Math.max(1, Math.min(SpongeRules.GROWTH_STAGES, t.getInt("Stage"))));
    originalShellTotal = t.getInt("OriginalShellTotal");
    sourceGeometryChecked = false;
    originalShellSteps = t.getInt("OriginalShellSteps");
    lifeTicks = t.getInt("LifeTicks");
    growthTicks = t.getInt("GrowthTicks");
    hunger = t.contains("Hunger") ? EcologyMath.clamp(t.getInt("Hunger")) : 500;
    energy = t.contains("Energy") ? EcologyMath.clamp(t.getInt("Energy")) : 900;
    happiness = t.contains("Happiness") ? EcologyMath.clamp(t.getInt("Happiness")) : 600;
    feedingTicks =
        t.contains("FeedingTicks")
            ? t.getInt("FeedingTicks")
            : Math.max(0, (stage() - 1) * SpongeRules.GROWTH_INTERVAL + growthTicks);
    mealTicks = t.getInt("MealTicks");
    resting = t.getBoolean("Resting");
    starvationTicks = t.getInt("StarvationTicks");
  }
}
