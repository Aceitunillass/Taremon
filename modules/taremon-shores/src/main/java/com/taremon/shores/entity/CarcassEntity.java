package com.taremon.shores.entity;

import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

/** Finite physical food. Slow local decay debits the same mass eaten by predators. */
public final class CarcassEntity extends com.taremon.shores.entity.InterpolatedEntity
    implements software.bernie.geckolib.animatable.GeoEntity,
        com.taremon.anchorlib.ecology.EcologicalParticipant,
        ColonialHost {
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

  private static final EntityDataAccessor<String> REEF_BRANCHES =
      SynchedEntityData.defineId(CarcassEntity.class, EntityDataSerializers.STRING);
  private String reefCache = "";
  private java.util.List<com.taremon.shores.biology.CoralShape.Unit> reefUnits =
      java.util.List.of();

  public String reefBranches() {
    return entityData.get(REEF_BRANCHES);
  }

  public void reefBranches(String value) {
    entityData.set(REEF_BRANCHES, value);
    setBoundingBox(makeBoundingBox());
  }

  public java.util.List<com.taremon.shores.biology.CoralShape.Unit> reefUnits() {
    var value = reefBranches();
    if (!value.equals(reefCache)) {
      var units = new java.util.ArrayList<com.taremon.shores.biology.CoralShape.Unit>();
      for (var part : value.split(";")) {
        var xyz = part.split(",");
        if (xyz.length != 3) continue;
        try {
          int x = Integer.parseInt(xyz[0]),
              y = Integer.parseInt(xyz[1]),
              z = Integer.parseInt(xyz[2]);
          if (Math.abs(x) <= 8 && y >= 0 && y <= 12 && Math.abs(z) <= 8 && units.size() < 96)
            units.add(new com.taremon.shores.biology.CoralShape.Unit(x, y, z));
        } catch (NumberFormatException ignored) {
        }
      }
      reefUnits = java.util.List.copyOf(units);
      reefCache = value;
    }
    return reefUnits;
  }

  private static final EntityDataAccessor<Boolean> SKELETON =
      SynchedEntityData.defineId(CarcassEntity.class, EntityDataSerializers.BOOLEAN);

  public boolean skeleton() {
    return entityData.get(SKELETON);
  }

  public boolean edible() {
    return !skeleton() && !isRemoved() && mass() > 0;
  }

  public double initialMass() {
    return initialMass;
  }

  public long skeletonAge() {
    return skeleton() ? Math.max(0, clock.now() - skeletonSince) : 0;
  }

  private static final EntityDataAccessor<Float> SKIN_SPEED =
      SynchedEntityData.defineId(CarcassEntity.class, EntityDataSerializers.FLOAT);
  private double presentationTicks;

  public double presentationTime(float partial) {
    return presentationTicks + partial * entityData.get(SKIN_SPEED);
  }

  private static final EntityDataAccessor<String>
      SKIN = SynchedEntityData.defineId(CarcassEntity.class, EntityDataSerializers.STRING),
      ALGAE = SynchedEntityData.defineId(CarcassEntity.class, EntityDataSerializers.STRING);

  public String algaeVisual() {
    return entityData.get(ALGAE);
  }

  private String skinCache = "";
  private java.util.List<ColonialHost.Socket> skinSockets = java.util.List.of();

  public java.util.List<ColonialHost.Socket> colonySockets() {
    if (level().isClientSide && !skinCache.equals(entityData.get(SKIN))) {
      skinCache = entityData.get(SKIN);
      var out = new java.util.ArrayList<ColonialHost.Socket>();
      for (var raw : com.google.gson.JsonParser.parseString(skinCache).getAsJsonArray()) {
        var s = raw.getAsJsonArray();
        out.add(
            new ColonialHost.Socket(
                s.get(0).getAsString(),
                new net.minecraft.world.phys.Vec3(
                    s.get(1).getAsDouble(), s.get(2).getAsDouble(), s.get(3).getAsDouble()),
                new net.minecraft.world.phys.Vec3(
                    s.get(4).getAsDouble(), s.get(5).getAsDouble(), s.get(6).getAsDouble()),
                s.get(7).getAsDouble()));
      }
      skinSockets = java.util.List.copyOf(out);
    }
    return skeleton() ? java.util.List.of() : skinSockets;
  }

  public void skinSockets(java.util.List<ColonialHost.Socket> s) {
    skinSockets = java.util.List.copyOf(s);
    var out = new com.google.gson.JsonArray();
    for (var socket : s) {
      var n = new com.google.gson.JsonArray();
      n.add(socket.id());
      for (double v :
          new double[] {
            socket.point().x,
            socket.point().y,
            socket.point().z,
            socket.normal().x,
            socket.normal().y,
            socket.normal().z,
            socket.clearance()
          }) n.add(v);
      out.add(n);
    }
    entityData.set(SKIN, out.toString());
  }

  private double initialMass;
  private long skeletonSince, skeletonYear = 2016000;
  private static final EntityDataAccessor<String> FAUNA =
      SynchedEntityData.defineId(CarcassEntity.class, EntityDataSerializers.STRING);

  public String fauna() {
    return entityData.get(FAUNA);
  }

  public void initializeFauna(UUID anchor, UUID source, String visual, double paid) {
    initialize(anchor, source, ShoreMorph.TURBAN_SNAIL, paid);
    entityData.set(FAUNA, visual);
    setBoundingBox(makeBoundingBox());
  }

  private static final EntityDataAccessor<Boolean> SMALL =
      SynchedEntityData.defineId(CarcassEntity.class, EntityDataSerializers.BOOLEAN);

  public boolean small() {
    return entityData.get(SMALL);
  }

  public void setSmall(boolean value) {
    entityData.set(SMALL, value);
    setBoundingBox(makeBoundingBox());
  }

  private static final EntityDataAccessor<Boolean> BABY =
      SynchedEntityData.defineId(CarcassEntity.class, EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<Integer> PHENOTYPE =
      SynchedEntityData.defineId(CarcassEntity.class, EntityDataSerializers.INT);

  public boolean nativeFaunaGeometry() {
    return java.util.Arrays.stream(com.taremon.shores.fauna.FaunaMorph.values())
            .anyMatch(m -> m.pelagicForaging() && m.key().equals(fauna()))
        || fauna().startsWith("barnacle");
  }

  public int visualPhenotype() {
    return entityData.get(PHENOTYPE);
  }

  public void visualPhenotype(int p) {
    entityData.set(
        PHENOTYPE,
        Math.floorMod(
            p,
            fauna().startsWith("cnidarian")
                    || nativeFaunaGeometry()
                    || fauna().equals("seahorse")
                    || fauna().equals("shore_crab")
                    || fauna().equals("reef_echinoderm")
                    || morph() == ShoreMorph.SEA_SLUG
                    || morph() == ShoreMorph.HERMIT_CRAB
                ? 64
                : 4));
  }

  public boolean baby() {
    return entityData.get(BABY);
  }

  public void setBaby(boolean baby) {
    entityData.set(BABY, baby);
    setBoundingBox(makeBoundingBox());
  }

  private static final EntityDataAccessor<Float> MASS =
      SynchedEntityData.defineId(CarcassEntity.class, EntityDataSerializers.FLOAT);
  private static final EntityDataAccessor<Integer> MORPH =
      SynchedEntityData.defineId(CarcassEntity.class, EntityDataSerializers.INT);
  public UUID ecosystemId, source;
  private double mass;
  private long lastDecay;
  private boolean deathCredited;
  private final com.taremon.anchorlib.time.SimulationTime clock =
      new com.taremon.anchorlib.time.SimulationTime();

  public CarcassEntity(EntityType<? extends CarcassEntity> type, Level level) {
    super(type, level);
  }

  public double mass() {
    return level().isClientSide ? entityData.get(MASS) : mass;
  }

  public boolean gull() {
    return entityData.get(MORPH) == ShoreMorph.values().length;
  }

  public ShoreMorph morph() {
    return gull() ? ShoreMorph.TURBAN_SNAIL : ShoreMorph.values()[entityData.get(MORPH)];
  }

  public void initializeGull(UUID anchor, UUID source, double paid) {
    initialize(anchor, source, ShoreMorph.TURBAN_SNAIL, paid);
    entityData.set(MORPH, ShoreMorph.values().length);
  }

  public void initialize(UUID anchor, UUID source, ShoreMorph morph, double paid) {
    ecosystemId = anchor;
    this.source = source;
    setUUID(
        UUID.nameUUIDFromBytes(
            (source + ":carcass").getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    mass = CellResources.safe(paid);
    initialMass = mass;
    entityData.set(MASS, (float) mass);
    entityData.set(MORPH, morph.ordinal());
  }

  private void becomeSkeleton() {
    if (skeleton() || !RemainsDecay.skeleton(mass, initialMass)) return;
    entityData.set(SKELETON, true);
    skeletonSince = clock.now();
    setBoundingBox(makeBoundingBox());
    com.taremon.shores.biology.SkinColonies.release(this);
    if (level() instanceof ServerLevel l) {
      var a = EcosystemData.get(l).anchors.get(ecosystemId);
      skeletonYear =
          RemainsDecay.year(
              a != null && a.solar() != null
                  ? a.solar().dayLength()
                  : com.taremon.anchorlib.environmentmodule.sky.LocalSunConfig.DAY_LENGTH.get());
    }
  }

  public double consume(double requested) {
    if (level().isClientSide || isRemoved() || skeleton()) return 0;
    double taken = Math.min(Math.max(0, mass - initialMass * .25), CellResources.safe(requested));
    mass -= taken;
    entityData.set(MASS, (float) mass);
    becomeSkeleton();
    if (level() instanceof ServerLevel l) EcosystemData.get(l).setDirty();
    return taken;
  }

  /** Only this real animal may withdraw skeletal material. The ordinary carrion API refuses it. */
  public double consumeSkeleton(double requested, PorousBody sponge) {
    if (level().isClientSide
        || isRemoved()
        || !skeleton()
        || sponge == null
        || sponge.isRemoved()
        || sponge.level() != level()
        || !java.util.Objects.equals(sponge.anchorId(), ecosystemId)
        || !sponge.blockPosition().equals(blockPosition())) return 0;
    double taken = Math.min(mass, CellResources.safe(requested));
    mass -= taken;
    entityData.set(MASS, (float) mass);
    if (mass <= 1e-9) discard();
    if (level() instanceof ServerLevel l) EcosystemData.get(l).setDirty();
    return taken;
  }

  /**
   * Called only at the existing bounded maintenance cadence; useful for real lifecycle
   * verification.
   */
  public void advanceDecay(EcosystemData.Anchor a, double elapsed) {
    if (level().isClientSide || a == null || elapsed <= 0 || !a.contains(getX(), getY(), getZ()))
      return;
    var cell =
        a.biology.cell(
            a.grid(level().dimension().location().toString()).cellAt(getX(), getY(), getZ()));
    if (skeleton()) {
      if (skeletonAge() >= skeletonYear) {
        double released = mass;
        mass = 0;
        entityData.set(MASS, 0f);
        cell.add(CellResources.Resource.ABIOTIC, released);
        deathCredited = true;
        discard();
      }
    } else {
      var transfer = RemainsDecay.decay(mass, initialMass, elapsed);
      mass = transfer.mass();
      entityData.set(MASS, (float) mass);
      cell.add(CellResources.Resource.DETRITUS, transfer.detritus());
      cell.add(CellResources.Resource.ABIOTIC, transfer.abiotic());
      becomeSkeleton();
    }
    if (level() instanceof ServerLevel l) EcosystemData.get(l).setDirty();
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
    return !isRemoved() && mass > 0;
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder builder) {
    builder.define(SKIN_SPEED, 0f);
    builder.define(SKIN, "[]");
    builder.define(ALGAE, "[]");
    builder.define(REEF_BRANCHES, "");
    builder.define(SMALL, false);
    builder.define(SKELETON, false);
    builder.define(FAUNA, "");
    builder.define(BABY, false);
    builder.define(PHENOTYPE, 0);
    builder.define(MASS, 0f);
    builder.define(MORPH, ShoreMorph.TURBAN_SNAIL.ordinal());
  }

  private String physicalKey = "";
  private RemainsGeometry.Shape physicalShape;

  public RemainsGeometry.Shape remainsShape() {
    String key =
        fauna()
            + ":"
            + morph()
            + ":"
            + gull()
            + ":"
            + baby()
            + ":"
            + small()
            + ":"
            + skeleton()
            + ":"
            + visualPhenotype()
            + ":"
            + reefBranches()
            + ":"
            + getUUID();
    if (physicalShape == null || !key.equals(physicalKey)) {
      physicalShape = RemainsGeometry.shape(this);
      physicalKey = key;
    }
    return physicalShape;
  }

  @Override
  public EntityDimensions getDimensions(Pose p) {
    if (entityData == null) return super.getDimensions(p);
    var b = remainsShape().at(net.minecraft.world.phys.Vec3.ZERO, getYRot());
    return EntityDimensions.scalable((float) b.getXsize(), (float) b.getYsize());
  }

  @Override
  protected net.minecraft.world.phys.AABB makeBoundingBox() {
    return entityData == null ? super.makeBoundingBox() : remainsShape().at(position(), getYRot());
  }

  @Override
  public void setYRot(float yaw) {
    super.setYRot(yaw);
    if (entityData != null) setBoundingBox(makeBoundingBox());
  }

  @Override
  public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
    super.onSyncedDataUpdated(key);
    if (entityData != null && physicalKey != null) {
      physicalKey = "";
      setBoundingBox(makeBoundingBox());
    }
  }

  @Override
  public boolean canBeCollidedWith() {
    return false;
  }

  // Vanilla Mob.doPush invokes push on the *other* entity. The animal-side
  // contact guard alone cannot stop a feeding corpse from pushing both bodies.
  @Override
  public void push(Entity other) {
    // Skeleton spacing uses its bounded local separation, not a velocity impulse.
  }

  @Override
  public boolean canCollideWith(Entity other) {
    return skeleton() && other instanceof CarcassEntity c && c.skeleton();
  }

  @Override
  public boolean isPushable() {
    return false;
  }

  private void separateSkeletons(ServerLevel level) {
    if (!skeleton()) return;
    int count = 0;
    for (var other :
        level.getEntitiesOfClass(
            CarcassEntity.class,
            getBoundingBox(),
            e -> e != this && e.skeleton() && !e.isRemoved())) {
      if (count++ >= 8) break;
      var away = position().subtract(other.position());
      if (away.horizontalDistanceSqr() < 1e-8) {
        double angle = Math.floorMod(getUUID().hashCode() ^ other.getUUID().hashCode(), 628) / 100.;
        away =
            new net.minecraft.world.phys.Vec3(Math.cos(angle), 0, Math.sin(angle))
                .scale(getUUID().compareTo(other.getUUID()) < 0 ? 1 : -1);
      }
      var delta = new net.minecraft.world.phys.Vec3(away.x, 0, away.z).normalize().scale(.025);
      boolean clear = true;
      collisionScan:
      for (var shape : level.getBlockCollisions(this, getBoundingBox().expandTowards(delta)))
        for (var box : shape.toAabbs())
          if (com.taremon.shores.biology.OrganismObstacles.hits(getBoundingBox(), delta, box)) {
            clear = false;
            break collisionScan; // Later boxes cannot make a blocked move passable.
          }
      if (clear) setPos(position().add(delta));
    }
  }

  @Override
  public boolean isPickable() {
    return !isRemoved();
  }

  @Override
  public void tick() {
    super.tick();
    if (level().isClientSide) {
      presentationTicks += entityData.get(SKIN_SPEED);
      return;
    }
    var level = (ServerLevel) level();
    var a = EcosystemData.get(level).anchors.get(ecosystemId);
    entityData.set(SKIN_SPEED, a == null || a.paused() ? 0f : (float) a.clock.speed());
    int dt = clock.advance(a == null ? 0 : a.clock.deltaUnits());
    if (a != null) {
      a.participants.register(this);
      if (a.paused()) return;
      if (com.taremon.anchorlib.time.SimulationWorkGate.maintenance(
              level.getGameTime(), getUUID(), 20)
          && a.contains(getX(), getY(), getZ())) {
        long key = a.grid(level.dimension().location().toString()).cellAt(getX(), getY(), getZ());
        long elapsed = Math.max(0, clock.now() - lastDecay);
        lastDecay = clock.now();
        advanceDecay(a, elapsed);
      }
    }
    if (a != null
        && com.taremon.anchorlib.time.SimulationWorkGate.maintenance(
            level.getGameTime(), getUUID(), 20))
      entityData.set(ALGAE, SkinColonies.algaeDescription(this, a));
    separateSkeletons(level);
    double physicsStep = a == null ? 1 : a.clock.speed();
    setDeltaMovement(
        getDeltaMovement().add(0, -.04 * physicsStep, 0).scale(Math.pow(.95, physicsStep)));
    move(MoverType.SELF, getDeltaMovement().scale(physicsStep));
  }

  @Override
  public void remove(RemovalReason reason) {
    if (reason.shouldDestroy()) SkinColonies.release(this);
    if (reason.shouldDestroy()
        && !deathCredited
        && mass > 0
        && level() instanceof ServerLevel level) {
      var a = EcosystemData.get(level).anchors.get(ecosystemId);
      if (a != null && a.contains(getX(), getY(), getZ())) {
        a.biology
            .cell(a.grid(level.dimension().location().toString()).cellAt(getX(), getY(), getZ()))
            .add(
                skeleton() ? CellResources.Resource.ABIOTIC : CellResources.Resource.DETRITUS,
                mass);
        deathCredited = true;
        mass = 0;
        EcosystemData.get(level).setDirty();
      }
    }
    if (reason.shouldDestroy() && level() instanceof ServerLevel l) {
      var a = EcosystemData.get(l).anchors.get(ecosystemId);
      if (a != null) a.participants.remove(getUUID());
    }
    super.remove(reason);
  }

  @Override
  protected void addAdditionalSaveData(CompoundTag tag) {
    if (ecosystemId != null) tag.putUUID("Ecosystem", ecosystemId);
    if (source != null) tag.putUUID("Source", source);
    var sockets = new net.minecraft.nbt.ListTag();
    for (var s : skinSockets) {
      var n = new CompoundTag();
      n.putString("Id", s.id());
      n.putDouble("X", s.point().x);
      n.putDouble("Y", s.point().y);
      n.putDouble("Z", s.point().z);
      n.putDouble("NX", s.normal().x);
      n.putDouble("NY", s.normal().y);
      n.putDouble("NZ", s.normal().z);
      n.putDouble("Clearance", s.clearance());
      sockets.add(n);
    }
    tag.put("SkinSockets", sockets);
    tag.putString("FaunaVisual", fauna());
    tag.putString("ReefBranchesVisual", reefBranches());
    tag.putString("Morph", gull() ? "GULL" : morph().name());
    tag.putBoolean("Small", small());
    tag.putBoolean("Baby", baby());
    tag.putInt("VisualPhenotype", visualPhenotype());
    tag.putDouble("Mass", mass);
    tag.putDouble("InitialMass", initialMass);
    tag.putBoolean("Skeleton", skeleton());
    tag.putLong("SkeletonSince", skeletonSince);
    tag.putLong("SkeletonYear", skeletonYear);
    tag.putLong("SimulationUnits", clock.units());
    tag.putBoolean("DeathCredited", deathCredited);
  }

  @Override
  protected void readAdditionalSaveData(CompoundTag tag) {
    var sockets = new java.util.ArrayList<ColonialHost.Socket>();
    for (var raw : tag.getList("SkinSockets", 10)) {
      var n = (CompoundTag) raw;
      sockets.add(
          new ColonialHost.Socket(
              n.getString("Id"),
              new net.minecraft.world.phys.Vec3(
                  n.getDouble("X"), n.getDouble("Y"), n.getDouble("Z")),
              new net.minecraft.world.phys.Vec3(
                  n.getDouble("NX"), n.getDouble("NY"), n.getDouble("NZ")),
              n.getDouble("Clearance")));
    }
    skinSockets(sockets);
    entityData.set(FAUNA, tag.getString("FaunaVisual"));
    reefBranches(tag.getString("ReefBranchesVisual"));
    setBaby(tag.getBoolean("Baby"));
    setSmall(tag.getBoolean("Small"));
    ecosystemId = tag.hasUUID("Ecosystem") ? tag.getUUID("Ecosystem") : null;
    source = tag.hasUUID("Source") ? tag.getUUID("Source") : null;
    entityData.set(
        MORPH,
        tag.getString("Morph").equals("GULL")
            ? ShoreMorph.values().length
            : ShoreMorph.fromSaved(tag.getString("Morph")).ordinal());
    visualPhenotype(tag.getInt("VisualPhenotype"));
    mass = CellResources.safe(tag.getDouble("Mass"));
    initialMass =
        tag.contains("InitialMass") ? CellResources.safe(tag.getDouble("InitialMass")) : mass;
    entityData.set(SKELETON, tag.getBoolean("Skeleton"));
    skeletonSince = tag.getLong("SkeletonSince");
    skeletonYear =
        tag.contains("SkeletonYear") ? Math.max(1, tag.getLong("SkeletonYear")) : 2016000;
    entityData.set(MASS, (float) mass);
    clock.restore(tag.getLong("SimulationUnits"));
    lastDecay = clock.now();
    deathCredited = tag.getBoolean("DeathCredited");
  }
}
