package com.taremon.shores.entity;

import com.google.gson.*;
import com.taremon.shores.ecology.MorphFit;
import com.taremon.shores.ecology.ShellFit;
import com.taremon.shores.ecology.ShellVoxelState;
import com.taremon.shores.ecology.ShoreMorph;
import java.io.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

public final class ShellEntity extends com.taremon.shores.entity.InterpolatedEntity
    implements com.taremon.anchorlib.attachment.AnchoredEntity {
  private static final EntityDataAccessor<String> KIND =
      SynchedEntityData.defineId(ShellEntity.class, EntityDataSerializers.STRING);
  private static final EntityDataAccessor<Integer>
      STEP = SynchedEntityData.defineId(ShellEntity.class, EntityDataSerializers.INT),
      QUALITY = SynchedEntityData.defineId(ShellEntity.class, EntityDataSerializers.INT),
      OWNER = SynchedEntityData.defineId(ShellEntity.class, EntityDataSerializers.INT);

  private long readableNumber;
  private boolean readableRegistered;
  private final com.taremon.anchorlib.attachment.AttachmentState attachment =
      new com.taremon.anchorlib.attachment.AttachmentState();
  private static final EntityDataAccessor<String> PHENOTYPE =
      SynchedEntityData.defineId(ShellEntity.class, EntityDataSerializers.STRING);

  public void persistPhenotype(String variant) {
    String allele = variant == null ? "A" : variant;
    com.taremon.shores.genetics.PhenotypeCatalog.index(allele, 4);
    entityData.set(PHENOTYPE, allele);
  }

  public String phenotype() {
    return entityData.get(PHENOTYPE);
  }

  public com.taremon.anchorlib.attachment.AttachmentState attachment() {
    return attachment;
  }

  public String readableLabel() {
    ensureReadableId();
    return shellLabel() + " #" + readableNumber;
  }

  private String shellLabel() {
    String text = kind().replace('_', ' ');
    return Character.toUpperCase(text.charAt(0)) + text.substring(1);
  }

  private void ensureReadableId() {
    if (!readableRegistered && level() instanceof ServerLevel sl) {
      readableNumber =
          com.taremon.anchorlib.identity.ReadableIds.get(sl)
              .assign(getUUID(), "taremon_shores:shell/" + kind(), shellLabel(), readableNumber);
      readableRegistered = true;
    }
  }

  private double growthCredit, restoredStepScale = 1;
  private boolean legacyJuvenileRecovery;
  private static final Map<String, Double> LEGACY_SCALES =
      new java.util.concurrent.ConcurrentHashMap<>();

  public double restoredStepScale() {
    if (restoredStepScale != 1) return restoredStepScale;
    return LEGACY_SCALES.computeIfAbsent(
        kind(),
        k -> {
          try (var in =
              ShellEntity.class.getResourceAsStream(
                  "/assets/taremon_shores/shell_growth/" + k + ".json")) {
            String path = "/assets/taremon_shores/shell_growth/" + k + ".json";
            if (in == null) throw new IOException("Missing legacy shell resource: " + path);
            var d =
                JsonParser.parseReader(new InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
                    .getAsJsonObject();
            return com.taremon.shores.ecology.LegacyShellScale.read(d, path);
          } catch (Exception e) {
            throw new IllegalStateException("Cannot read legacy shell scale: /assets/taremon_shores/shell_growth/" + k + ".json", e);
          }
        });
  }

  private int growthCycles() {
    return com.taremon.shores.ecology.ShellGrowthMetadata.of(kind()).cycles();
  }

  public static final int INCOMPLETE_EMPTY_DESPAWN_TICKS = 6000;

  public UUID sceneAnchorId() {
    return ecosystemId;
  }

  private UUID ecosystemId;
  private final com.taremon.anchorlib.time.SimulationTime simulationTime =
      new com.taremon.anchorlib.time.SimulationTime();
  public double visualTicks;
  private static final EntityDataAccessor<String> VOXEL_MASK =
      SynchedEntityData.defineId(ShellEntity.class, EntityDataSerializers.STRING);
  public final ShellVoxelState voxels = new ShellVoxelState();

  public boolean fragmentPresent(int index) {
    return voxels.present(index, step());
  }

  private net.minecraft.world.phys.AABB nativeBounds;
  private String boundsKind;

  @Override
  protected net.minecraft.world.phys.AABB makeBoundingBox() {
    if (voxels == null || entityData == null) return super.makeBoundingBox();
    return boundsAt(position(), getYRot());
  }

  /** Native geometry at a proposed pose; does not mutate the prop during preflight. */
  public net.minecraft.world.phys.AABB boundsAt(net.minecraft.world.phys.Vec3 point, float yaw) {
    var host = level().getEntity(ownerId());
    String visualKind =
        com.taremon.shores.ecology.ShellBodyBounds.visualKind(
            kind(),
            host instanceof ArticulatedBody,
            host instanceof ArticulatedBody c && c.babyVisual(),
            step());
    if (nativeBounds == null || !visualKind.equals(boundsKind)) {
      boundsKind = visualKind;
      nativeBounds =
          com.taremon.shores.ecology.ShellBodyBounds.local(visualKind, phenotype(), step(), voxels);
    }
    return com.taremon.shores.ecology.ShellBodyBounds.world(
        nativeBounds, point.x, point.y, point.z, yaw);
  }

  @Override
  public void setYRot(float yaw) {
    super.setYRot(yaw);
    if (voxels != null) setBoundingBox(makeBoundingBox());
  }

  public void updateVoxelMask() {
    nativeBounds = null;
    setBoundingBox(makeBoundingBox());
    entityData.set(VOXEL_MASK, voxels.synchronizedMask());
  }

  @Override
  public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
    super.onSyncedDataUpdated(key);
    if (VOXEL_MASK.equals(key) && level().isClientSide)
      voxels.synchronizedMask(entityData.get(VOXEL_MASK), total());
    if (voxels != null
        && (KIND.equals(key)
            || STEP.equals(key)
            || PHENOTYPE.equals(key)
            || VOXEL_MASK.equals(key))) {
      nativeBounds = null;
      setBoundingBox(makeBoundingBox());
    }
  }

  public boolean removeFragment(int index) {
    if (!fragmentPresent(index)) return false;
    removeFragments(java.util.List.of(index));
    return true;
  }

  private void removeFragments(java.util.Collection<Integer> hits) {
    int mineral = voxels.mineral(step()), tissue = voxels.tissue(step());
    var removed = com.taremon.shores.ecology.ShellSupports.remove(kind(), voxels, step(), hits);
    if (removed.isEmpty()) return;
    updateVoxelMask();
    if (level() instanceof ServerLevel sl) {
      var data = com.taremon.shores.ecology.EcosystemData.get(sl);
      var a = data.anchors.get(ecosystemId);
      if (a != null && a.contains(getX(), getY(), getZ())) {
        var cell =
            a.biology.cell(
                a.grid(level().dimension().location().toString()).cellAt(getX(), getY(), getZ()));
        cell.add(
            com.taremon.shores.biology.CellResources.Resource.ABIOTIC,
            (mineral - voxels.mineral(step())) * .002);
        if (spongeId != null && sl.getEntity(spongeId) instanceof PorousBody sponge) {
          double lost = Math.min(sponge.cycle.biomass, (tissue - voxels.tissue(step())) * .0005);
          sponge.cycle.biomass -= lost;
          cell.add(com.taremon.shores.biology.CellResources.Resource.DETRITUS, lost);
        }
        data.setDirty();
      }
    }
  }

  public boolean replaceFragment(int index) {
    boolean changed = voxels.replace(index, step());
    if (changed) updateVoxelMask();
    return changed;
  }

  public int nextGrowthFragments(int cycles) {
    return Math.min(
        Math.max(0, constructionLimit() - step()),
        (int)
            Math.floor(
                growthCredit
                    + cycles
                        * (double) constructionLimit()
                        / (constructionLimit() < total() ? 80 : growthCycles())
                    + 1e-9));
  }

  public boolean growWithMinerals(ArticulatedBody c, int cycles) {
    var a =
        com.taremon.shores.ecology.EcosystemData.get((ServerLevel) level())
            .anchors
            .get(c.ecosystemId);
    if (a == null || !a.contains(c) || cycles <= 0) return false;
    long key =
        a.grid(level().dimension().location().toString()).cellAt(c.getX(), c.getY(), c.getZ());
    var cell = a.biology.cached(key);
    if (cell == null || !cell.known || !cell.aquatic) return false;
    int requested = nextGrowthFragments(cycles);
    int count = Math.min(requested, (int) Math.min(Integer.MAX_VALUE,
        Math.floor((cell.abiotic + 1e-12) / .002)));
    if (requested > 0 && count == 0) return false;
    double required = count * .002;
    cell.take(com.taremon.shores.biology.CellResources.Resource.ABIOTIC, required);
    int before = step();
    grow(c, cycles, count);
    int placed = step() - before;
    if (placed < count)
      cell.add(com.taremon.shores.biology.CellResources.Resource.ABIOTIC, (count - placed) * .002);
    return true;
  }

  public void fractureFromFall(float distance) {
    if (level().isClientSide || isInWater()) return;
    var hit = com.taremon.shores.ecology.ShellImpact.fracture(kind(), voxels, step(), distance);
    removeFragments(hit);
  }

  @Override
  public boolean causeFallDamage(
      float distance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
    fractureFromFall(distance);
    return super.causeFallDamage(distance, multiplier, source);
  }

  public int mineralFragments() {
    return voxels.mineral(step());
  }

  private static final EntityDataAccessor<Integer> MANIPULATOR =
      SynchedEntityData.defineId(ShellEntity.class, EntityDataSerializers.INT);

  public int sceneManipulator() {
    return entityData.get(MANIPULATOR);
  }

  public void sceneManipulator(int id) {
    entityData.set(MANIPULATOR, id);
  }

  public UUID owner, creator, spongeId;
  public double qualitySum;
  public int samples, emptyAge, abandonedTicks;
  public double defenseTicks;
  public float open, previousOpen;

  public ShellEntity(EntityType<? extends ShellEntity> t, Level l) {
    super(t, l);
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder b) {
    b.define(MANIPULATOR, -1);
    b.define(VOXEL_MASK, ":");
    b.define(PHENOTYPE, "A");
    b.define(KIND, "mollusk_shell");
    b.define(STEP, 0);
    b.define(QUALITY, 0);
    b.define(OWNER, -1);
  }

  public String kind() {
    return entityData.get(KIND);
  }

  public void kind(String k) {
    entityData.set(KIND, k);
  }

  public int step() {
    return entityData.get(STEP);
  }

  public void step(int n) {
    entityData.set(STEP, Math.max(0, Math.min(total(), n)));
  }

  public int quality() {
    return entityData.get(QUALITY);
  }

  public int ownerId() {
    return entityData.get(OWNER);
  }

  public void quality(int n) {
    entityData.set(QUALITY, Math.max(0, Math.min(1000, n)));
    samples = Math.max(1, step());
    qualitySum = samples * quality();
  }

  public int total() {
    return totalForKind(kind());
  }

  public static int totalForKind(String kind) {
    return com.taremon.shores.ecology.ShellGrowthMetadata.of(kind).count();
  }

  public int constructionLimit() {
    if (!kind().startsWith("baby_")
        || kind().equals("baby_mollusk_shell")
        || kind().equals("baby_murex_shell")) return total();
    net.minecraft.world.entity.Entity carrier =
        level().isClientSide
            ? level().getEntity(ownerId())
            : level() instanceof ServerLevel sl && owner != null ? sl.getEntity(owner) : null;
    if (!(carrier instanceof ArticulatedBody c) || !c.babyVisual()) return total();
    return com.taremon.shores.ecology.ShellGrowthMetadata.of(kind()).juvenileLimit();
  }

  public boolean complete() {
    return step() >= constructionLimit();
  }

  public boolean halfBuiltOrMore() {
    return (long) step() * 2L >= total();
  }

  public ShellFit fit() {
    return com.taremon.shores.ecology.ShellGrowthMetadata.of(kind()).fit();
  }

  private void loadGeometryMask(CompoundTag tag, int oldTotal) {
    if (!kind().equals("sea_urchin") || oldTotal == total()) {
      voxels.load(tag, total());
      return;
    }
    try (var in =
        ShellEntity.class.getResourceAsStream(
            "/assets/taremon_shores/shell_growth/sea_urchin.json")) {
      var data =
          JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in)))
              .getAsJsonObject();
      if (oldTotal != data.get("legacy_total").getAsInt()) {
        voxels.load(tag, total());
        return;
      }
      var old = new ShellVoxelState();
      old.load(tag, oldTotal);
      var sources = data.getAsJsonArray("legacy_sources");
      for (int i = 0; i < Math.min(step(), sources.size()); i++) {
        int source = sources.get(i).getAsInt();
        if (!old.present(source, oldTotal)) voxels.remove(i, step());
        else if (old.living(source, oldTotal)) voxels.replace(i, step());
      }
    } catch (IOException ex) {
      throw new IllegalStateException("Cannot migrate urchin material history", ex);
    }
  }

  public boolean reusable() {
    return fit().possible(total());
  }

  public boolean protectsHermit() {
    return fit().accepts(step(), total()) && voxels.presentCount(step()) >= fit().minimumStep();
  }

  public boolean protectsHermit(ArticulatedBody c) {
    return c.lifeHistory.stage()
            == com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory.AgeStage.BABY
        ? com.taremon.shores.ecology.JuvenileShellCavity.fits(kind())
            && step() >= Math.ceil(total() * .75)
            && voxels.presentCount(step()) >= Math.ceil(total() * .65)
        : protectsHermit();
  }

  public String fitStatus() {
    return (protectsHermit() ? "Fits hermit" : "Does not fit hermit")
        + " | "
        + fit().reason()
        + " | minimum protective fragments="
        + fit().minimumStep()
        + " / "
        + total();
  }

  public void grow(ArticulatedBody c) {
    grow(c, 1);
  }

  public void grow(ArticulatedBody c, int cycles) {
    grow(c, cycles, Integer.MAX_VALUE);
  }

  private void grow(ArticulatedBody c, int cycles, int fundedFragments) {
    if (complete() || cycles <= 0) return;
    if (creator == null) creator = c.getUUID();
    qualitySum += cycles * ((1000 - c.hunger) * .6 + c.energy * .4);
    samples += cycles;
    entityData.set(QUALITY, (int) Math.round(qualitySum / samples));
    growthCredit +=
        cycles
            * (double) constructionLimit()
            / (constructionLimit() < total() ? 80 : growthCycles());
    int amount = (int) Math.floor(growthCredit + 1e-9);
    growthCredit = Math.max(0, growthCredit - amount);
    step(Math.min(constructionLimit(), step() + Math.min(amount, fundedFragments)));
  }

  public void attach(ArticulatedBody c) {
    if (spongeId != null && voxels.tissue(step()) < voxels.presentCount(step())
        || c.morph() == ShoreMorph.HERMIT_CRAB && !protectsHermit(c)) return;
    if (owner != null
        && level() instanceof ServerLevel sl
        && sl.getEntity(owner) instanceof ArticulatedBody old) old.shellId = null;
    ShellEntity old = c.shell();
    if (old != null && old != this) old.detach();
    owner = c.getUUID();
    attachment.attach(
        owner,
        0,
        c.lifeHistory.stage()
                == com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory.AgeStage.BABY
            ? 0
            : MorphFit.of(c.morph()).shellAttachY(),
        0);
    ecosystemId = c.ecosystemId;
    emptyAge = 0;
    abandonedTicks = 0;
    entityData.set(OWNER, c.getId());
    c.shellId = getUUID();
    setNoGravity(true);
    // The target object is already authoritative here, even before UUID lookup is
    // published by the server. Establish the same canonical pose as follow(), now.
    setPos(c.getX() + attachment.dx(), c.getY() + attachment.dy(), c.getZ() + attachment.dz());
    setYRot(c.getYRot());
    setDeltaMovement(0, 0, 0);
  }

  public void detach() {
    if (owner != null
        && level() instanceof ServerLevel sl
        && sl.getEntity(owner) instanceof ArticulatedBody c) c.shellId = null;
    owner = null;
    attachment.detach();
    emptyAge = 0;
    abandonedTicks = 0;
    entityData.set(OWNER, -1);
    setNoGravity(false);
  }

  @Override
  public void tick() {
    super.tick();
    if (!level().isClientSide) ensureReadableId();
    if (level().isClientSide) {
      previousOpen = open;
      Entity own = level().getEntity(ownerId());
      double speed = own instanceof ArticulatedBody c ? c.simulationSpeed() : 1;
      visualTicks += speed;
      if (own instanceof ArticulatedBody c && c.paused()) return;
      defenseTicks =
          own instanceof ArticulatedBody c && c.state().equals("VENOM_DEFENSE")
              ? Math.min(Integer.MAX_VALUE, defenseTicks + speed)
              : 0;
      float wanted =
          own instanceof ArticulatedBody c
              ? com.taremon.shores.ecology.BivalveBehavior.opening(
                  kind(), c.state(), c.gaping(), (long) c.visualStateAge())
              : 0;
      open += Math.max(-(float) speed / 8, Math.min((float) speed / 8, wanted - open));
      return;
    }

    if (sceneManipulator() >= 0
        && !(level().getEntity(sceneManipulator())
                instanceof com.taremon.shores.biology.SceneActor a
            && ((Entity) a).isAlive()
            && a.scene().active())) sceneManipulator(-1);
    boolean unresolvedOwner = false;
    if (sceneManipulator() < 0 && owner != null && level() instanceof ServerLevel sl) {
      Entity e = sl.getEntity(owner);
      if (e instanceof ArticulatedBody c && c.isAlive() && getUUID().equals(c.shellId)) {
        if (c.babyVisual()
            && (c.morph().bivalve()
                || c.morph().guild == com.taremon.shores.ecology.ShoreGuilds.GASTROPOD)
            && !kind().startsWith("baby_")) {
          legacyJuvenileRecovery = true;
          detach();
          c.shellGrowthTicks = 0;
          c.log(
              "LEGACY_JUVENILE_SHELL_ABANDONED same UUID="
                  + getUUID()
                  + "; kind/mask/material preserved; new juvenile shell starts from paid"
                  + " construction");
          com.taremon.shores.ecology.EcosystemData.get(sl).setDirty();
          return;
        }
        if (c.morph() == ShoreMorph.HERMIT_CRAB && !protectsHermit(c)) {
          c.log("SHELL_REJECTED insufficient protective coverage");
          detach();
          return;
        }
        emptyAge = 0;
        abandonedTicks = 0;
        entityData.set(OWNER, c.getId());
        attachment.attach(
            owner,
            0,
            c.lifeHistory.stage()
                    == com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory.AgeStage.BABY
                ? 0
                : MorphFit.of(c.morph()).shellAttachY(),
            0);
        com.taremon.anchorlib.attachment.AttachmentSync.follow(this, attachment);
      } else if (e != null) detach();
      else {
        // Keep the UUID for a temporarily unloaded host, but an unresolved relation cannot suspend
        // physics.
        unresolvedOwner = true;
        entityData.set(OWNER, -1);
      }
    }
    if (sceneManipulator() < 0 && (owner == null || unresolvedOwner)) {
      var data = com.taremon.shores.ecology.EcosystemData.get((ServerLevel) level());
      var anchor = data.anchors.get(ecosystemId);
      if (anchor == null
          && com.taremon.anchorlib.time.SimulationWorkGate.maintenance(
              level().getGameTime(), getUUID(), 20)) {
        for (var candidate : data.anchors.values())
          if (candidate.contains(getX(), getY(), getZ())) {
            anchor = candidate;
            ecosystemId = candidate.id;
            break;
          }
      }
      int delta = simulationTime.advance(anchor == null ? 2 : anchor.clock.deltaUnits());
      double physicsStep = anchor == null ? 1 : anchor.paused() ? 0 : anchor.clock.speed();
      if (!(physicsStep > 0)) return;
      if (!unresolvedOwner) {
        abandonedTicks += delta;
        if (!legacyJuvenileRecovery
            && spongeId == null
            && !kind().startsWith("baby_")
            && !halfBuiltOrMore()) {
          if ((emptyAge += delta) >= INCOMPLETE_EMPTY_DESPAWN_TICKS) {
            discard();
            return;
          }
        } else emptyAge = 0;
      }
      if (spongeId != null && onGround()) {
        setDeltaMovement(0, 0, 0);
        return;
      }
      setDeltaMovement(getDeltaMovement().add(0, -.04 * physicsStep, 0));
      move(MoverType.SELF, getDeltaMovement().scale(physicsStep));
      setDeltaMovement(getDeltaMovement().scale(Math.pow(.8, physicsStep)));
    }
  }

  @Override
  protected void addAdditionalSaveData(CompoundTag t) {
    t.putString("ShellPhenotype", phenotype());
    ensureReadableId();
    voxels.save(t);
    t.putBoolean("LegacyJuvenileRecovery", legacyJuvenileRecovery);
    t.putLong("ReadableNumber", readableNumber);
    attachment.save(t);
    if (ecosystemId != null) t.putUUID("Ecosystem", ecosystemId);
    t.putLong("SimulationUnits", simulationTime.units());
    t.putDouble("GrowthCredit", growthCredit);
    t.putString("Kind", kind());
    t.putInt("Step", step());
    t.putInt("GrowthTotal", total());
    t.putInt("Quality", quality());
    t.putDouble("QualitySum", qualitySum);
    t.putInt("Samples", samples);
    t.putInt("EmptyAge", emptyAge);
    t.putInt("AbandonedTicks", abandonedTicks);
    if (spongeId != null) t.putUUID("Sponge", spongeId);
    if (owner != null) t.putUUID("Owner", owner);
    if (creator != null) t.putUUID("Creator", creator);
  }

  @Override
  protected void readAdditionalSaveData(CompoundTag t) {
    persistPhenotype(t.contains("ShellPhenotype") ? t.getString("ShellPhenotype") : "A");
    legacyJuvenileRecovery = t.getBoolean("LegacyJuvenileRecovery");
    readableNumber = t.getLong("ReadableNumber");
    readableRegistered = false;
    attachment.load(t);
    ecosystemId = t.hasUUID("Ecosystem") ? t.getUUID("Ecosystem") : null;
    simulationTime.restore(t.getLong("SimulationUnits"));
    growthCredit = t.getDouble("GrowthCredit");
    kind(t.getString("Kind"));
    int oldTotal =
        t.contains("GrowthTotal")
            ? t.getInt("GrowthTotal")
            : kind().equals("razor_limpet_shell") ? 163 : total();
    int oldStep = t.getInt("Step");
    restoredStepScale = oldTotal > 0 ? (double) total() / oldTotal : 1;
    step(oldTotal > 0 ? (int) Math.round((double) oldStep * total() / oldTotal) : oldStep);
    loadGeometryMask(t, oldTotal);
    updateVoxelMask();
    entityData.set(QUALITY, t.getInt("Quality"));
    qualitySum = t.getDouble("QualitySum");
    samples = t.getInt("Samples");
    emptyAge = t.getInt("EmptyAge");
    abandonedTicks = t.getInt("AbandonedTicks");
    spongeId = t.hasUUID("Sponge") ? t.getUUID("Sponge") : null;
    owner = t.hasUUID("Owner") ? t.getUUID("Owner") : null;
    creator = t.hasUUID("Creator") ? t.getUUID("Creator") : null;
    if (owner != null) attachment.attach(owner, attachment.dx(), attachment.dy(), attachment.dz());
    else if (attachment.mode() == com.taremon.anchorlib.attachment.AttachmentState.Mode.ENTITY)
      owner = attachment.target();
    setNoGravity(owner != null);
  }
}

