package com.taremon.shores.entity;

import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

/** One persistent AnchoredEntity per macroscopic egg mass/clutch, never per microscopic egg. */
public final class EggClutchEntity extends com.taremon.shores.entity.InterpolatedEntity
    implements software.bernie.geckolib.animatable.GeoEntity,
        com.taremon.anchorlib.attachment.AnchoredEntity,
        com.taremon.anchorlib.ecology.EcologicalParticipant {
  private static final EntityDataAccessor<Integer>
      KIND = SynchedEntityData.defineId(EggClutchEntity.class, EntityDataSerializers.INT),
      EGGS = SynchedEntityData.defineId(EggClutchEntity.class, EntityDataSerializers.INT),
      FACE = SynchedEntityData.defineId(EggClutchEntity.class, EntityDataSerializers.INT),
      CARRIER_ID = SynchedEntityData.defineId(EggClutchEntity.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Float> PROGRESS =
      SynchedEntityData.defineId(EggClutchEntity.class, EntityDataSerializers.FLOAT);
  private final com.taremon.anchorlib.attachment.AttachmentState attachment =
      new com.taremon.anchorlib.attachment.AttachmentState();
  private final com.taremon.anchorlib.time.SimulationTime clock =
      new com.taremon.anchorlib.time.SimulationTime();
  public BroodRecord brood;
  public UUID ecosystemId;
  private java.util.Map<com.taremon.anchorlib.identity.Morph, Double> hatchWeights =
      java.util.Map.of();
  private boolean deathCredited;
  private UUID carrier;
  private int carryTicks;
  private boolean pelagic;
  private long lastFan = -10000;
  private static final EntityDataAccessor<Boolean> PELAGIC =
      SynchedEntityData.defineId(EggClutchEntity.class, EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<Float> SPEED =
      SynchedEntityData.defineId(EggClutchEntity.class, EntityDataSerializers.FLOAT);
  private final software.bernie.geckolib.animatable.instance.AnimatableInstanceCache cache =
      software.bernie.geckolib.util.GeckoLibUtil.createInstanceCache(this);

  public software.bernie.geckolib.animatable.instance.AnimatableInstanceCache
      getAnimatableInstanceCache() {
    return cache;
  }

  public void registerControllers(
      software.bernie.geckolib.animation.AnimatableManager.ControllerRegistrar r) {
    r.add(
        new software.bernie.geckolib.animation.AnimationController<EggClutchEntity>(
            this,
            "larva",
            0,
            s ->
                s.setAndContinue(
                    software.bernie.geckolib.animation.RawAnimation.begin().thenLoop("drift"))) {
          private final com.taremon.anchorlib.time.SimulationPlaybackClock playback =
              new com.taremon.anchorlib.time.SimulationPlaybackClock();

          @Override
          protected double adjustTick(double tick) {
            return super.adjustTick(playback.sample(tick, entityData.get(SPEED)));
          }
        });
  }

  public boolean pelagic() {
    return entityData.get(PELAGIC);
  }

  public void releasePelagic() {
    pelagic = true;
    entityData.set(PELAGIC, true);
    carrier = null;
    carryTicks = 0;
    attachment.detach();
    entityData.set(CARRIER_ID, -1);
  }

  public EggClutchEntity(EntityType<? extends EggClutchEntity> type, Level level) {
    super(type, level);
    setNoGravity(true);
  }

  public com.taremon.anchorlib.attachment.AttachmentState attachment() {
    return attachment;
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
    return !isRemoved();
  }

  public void initialize(
      EcosystemData.Anchor anchor,
      BroodRecord brood,
      BlockPos support,
      int face,
      double x,
      double y,
      double z) {
    this.brood = brood;
    ecosystemId = anchor.id;
    setUUID(brood.id);
    setPos(x, y, z);
    attachment.substrate(support.asLong());
    entityData.set(FACE, face);
    sync();
    anchor.participants.register(this);
  }

  public int kind() {
    return entityData.get(KIND);
  }

  public int eggs() {
    return entityData.get(EGGS);
  }

  public int face() {
    return entityData.get(FACE);
  }

  public float progress() {
    return entityData.get(PROGRESS);
  }

  public boolean carried() {
    return carrier != null || entityData.get(CARRIER_ID) >= 0;
  }

  public int carrierId() {
    return entityData.get(CARRIER_ID);
  }

  public void carryBy(Mob mother) {
    carrier = mother.getUUID();
    carryTicks =
        brood != null
                && (brood.retainedMorph().equals(ShoreMorph.MANTIS_SHRIMP.id())
                    || brood.retainedMorph().equals(ShoreMorph.CRAYFISH.id()))
            ? 0
            : 1200;
    var o = BroodAttachment.offset(kind(), mother);
    attachment.attach(carrier, 0, o.y(), o.z());
    follow(mother);
  }

  private void follow(Mob mother) {
    var o = BroodAttachment.offset(kind(), mother);
    double yaw = Math.toRadians(mother.yBodyRot);
    setPos(
        mother.getX() + Math.sin(yaw) * o.z(),
        mother.getY() + o.y(),
        mother.getZ() - Math.cos(yaw) * o.z());
    entityData.set(FACE, 1);
    entityData.set(CARRIER_ID, mother.getId());
  }

  public void fanBy(com.taremon.shores.fauna.ForagingBody father) {
    if (brood != null
        && brood.kind == BroodRecord.Kind.FISH
        && father.getUUID().equals(brood.father)
        && father.distanceToSqr(this) <= 1
        && father.hasLineOfSight(this)
        && level().getFluidState(blockPosition()).is(net.minecraft.tags.FluidTags.WATER))
      lastFan = clock.now();
  }

  private boolean deposit(ServerLevel level) {
    var at = blockPosition();
    double nearest = Double.POSITIVE_INFINITY;
    BlockPos selected = null;
    int side = 1;
    double px = 0, py = 0, pz = 0;
    for (int x = -1; x <= 1; x++)
      for (int y = -1; y <= 1; y++)
        for (int z = -1; z <= 1; z++) {
          var block = at.offset(x, y, z);
          if (!level.hasChunkAt(block)) continue;
          var shape = level.getBlockState(block).getCollisionShape(level, block);
          if (shape.isEmpty()) continue;
          var b = shape.bounds();
          for (var face : net.minecraft.core.Direction.values()) {
            var free = block.relative(face);
            if (!level.hasChunkAt(free)
                || !level.getBlockState(free).getCollisionShape(level, free).isEmpty()) continue;
            double X = block.getX() + (b.minX + b.maxX) * .5,
                Y = block.getY() + (b.minY + b.maxY) * .5,
                Z = block.getZ() + (b.minZ + b.maxZ) * .5;
            switch (face) {
              case DOWN -> Y = block.getY() + b.minY - .002;
              case UP -> Y = block.getY() + b.maxY + .002;
              case NORTH -> Z = block.getZ() + b.minZ - .002;
              case SOUTH -> Z = block.getZ() + b.maxZ + .002;
              case WEST -> X = block.getX() + b.minX - .002;
              case EAST -> X = block.getX() + b.maxX + .002;
            }
            double d = position().distanceToSqr(X, Y, Z);
            if (d < nearest) {
              nearest = d;
              selected = block;
              side = face.get3DDataValue();
              px = X;
              py = Y;
              pz = Z;
            }
          }
        }
    if (selected == null) return false;
    setPos(px, py, pz);
    attachment.substrate(selected.asLong());
    entityData.set(FACE, side);
    carrier = null;
    carryTicks = 0;
    entityData.set(CARRIER_ID, -1);
    return true;
  }

  private void sync() {
    if (brood == null) return;
    entityData.set(KIND, brood.kind.ordinal());
    entityData.set(EGGS, brood.eggs - brood.consumed);
    entityData.set(PROGRESS, (float) brood.development);
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder b) {
    b.define(PELAGIC, false);
    b.define(SPEED, 1f);
    b.define(KIND, BroodRecord.Kind.GASTROPOD.ordinal());
    b.define(EGGS, 1);
    b.define(FACE, 1);
    b.define(PROGRESS, 0f);
    b.define(CARRIER_ID, -1);
  }

  @Override
  public boolean isPickable() {
    return !isRemoved();
  }

  @Override
  public void tick() {
    super.tick();
    if (level().isClientSide || brood == null) return;
    var level = (ServerLevel) level();
    var data = EcosystemData.get(level);
    var anchor = data.anchors.get(ecosystemId);
    if (anchor == null) return;
    anchor.participants.register(this);
    entityData.set(SPEED, anchor.paused() ? 0f : (float) anchor.clock.speed());
    int dt = clock.advance(anchor.paused() ? 0 : anchor.clock.deltaUnits());
    if (anchor.paused() || dt <= 0) return;
    if ((brood.kind == BroodRecord.Kind.FISH
            || brood.kind == BroodRecord.Kind.HAGFISH
            || brood.kind == BroodRecord.Kind.ZOOID)
        && carrier == null
        && !pelagic
        && attachment.mode() != com.taremon.anchorlib.attachment.AttachmentState.Mode.DETACHED
        && !OrganismPhysics.attachmentValid(this, attachment)) releasePelagic();
    if (carrier != null) {
      var mother = level.getEntity(carrier);
      if (mother instanceof Mob c && c.isAlive()) {
        if (brood.kind == BroodRecord.Kind.HERMIT
            && c instanceof com.taremon.shores.fauna.MetabolicBody animal
            && animal.morph().guild() == ShoreGuilds.SYNGNATHID) {
          brood = brood.withKind(BroodRecord.Kind.SYNGNATHID);
          sync();
        }
        follow(c);
        carryTicks = Math.max(0, carryTicks - dt);
        if (carryTicks > 0 && brood.kind != BroodRecord.Kind.ZOOID) return;
      } else if (mother == null) return;
      if (brood.kind == BroodRecord.Kind.ZOOID && carryTicks > 0) {
      } else if (brood.kind == BroodRecord.Kind.HERMIT || brood.kind == BroodRecord.Kind.ZOOID)
        releasePelagic();
      else if (brood.kind == BroodRecord.Kind.SYNGNATHID) {
        // Old carried pouch representations remain with the father until hatching.
      } else if (brood.kind == BroodRecord.Kind.CHONKY
          && (brood.retainedMorph().equals(ShoreMorph.MANTIS_SHRIMP.id())
              || brood.retainedMorph().equals(ShoreMorph.CRAYFISH.id()))) {
      } else if (brood.retainedMorph().equals(ShoreMorph.PRAWN.id())) releasePelagic();
      else if (!deposit(level)) return;
    }
    if (pelagic
        && (brood.kind == BroodRecord.Kind.ZOOID
            || brood.retainedMorph().equals(ShoreMorph.PRAWN.id()))) {
      var flow =
          com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
              this,
              anchor.environment(level),
              com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC);
      var effect =
          com.taremon.anchorlib.biology.environment.FlowResponse.evaluate(
              CurrentDrift.traits(false), 0, 0, 0, flow);
      var delta =
          new net.minecraft.world.phys.Vec3(
              effect.driftX() * dt, effect.driftY() * dt, effect.driftZ() * dt);
      if (anchor.contains(getX() + delta.x, getY() + delta.y, getZ() + delta.z))
        move(MoverType.SELF, delta);
    } else if (pelagic) {
      var below = BlockPos.containing(getX(), getY() - .01, getZ());
      var shape = level.getBlockState(below).getCollisionShape(level, below);
      if (shape.isEmpty())
        move(MoverType.SELF, new net.minecraft.world.phys.Vec3(0, -.004 * dt, 0));
      else {
        pelagic = false;
        entityData.set(PELAGIC, false);
        attachment.substrate(below.asLong());
      }
    }
    boolean maintenance =
        com.taremon.anchorlib.time.SimulationWorkGate.maintenance(
            level.getGameTime(), getUUID(), 20);
    if (maintenance)
      hatchWeights = HatchingEnvironment.weights(level, anchor, brood, getX(), getY(), getZ());
    brood.advance(
        dt,
        hatchWeights.values().stream().mapToDouble(Double::doubleValue).max().orElse(0)
            * (brood.kind == BroodRecord.Kind.FISH && clock.now() - lastFan > 40 ? .65 : 1));
    if (maintenance) {
      var birth = brood.next(hatchWeights);
      if (birth.isPresent())
        AnimalBirth.spawn(level, anchor, brood, birth.get(), getX(), getY(), getZ());
      if (brood.consumed >= brood.eggs || brood.age > 72000) {
        discard();
        return;
      }
    }
    if (maintenance) sync();
  }

  @Override
  public void remove(RemovalReason reason) {
    if (reason.shouldDestroy()
        && !deathCredited
        && brood != null
        && level() instanceof ServerLevel level) {
      var a = EcosystemData.get(level).anchors.get(ecosystemId);
      if (a != null && a.contains(getX(), getY(), getZ()))
        a.biology
            .cell(a.grid(level.dimension().location().toString()).cellAt(getX(), getY(), getZ()))
            .add(CellResources.Resource.DETRITUS, brood.mass);
      deathCredited = true;
    }
    super.remove(reason);
  }

  @Override
  protected void addAdditionalSaveData(CompoundTag tag) {
    if (brood != null) tag.put("Brood", brood.save());
    if (ecosystemId != null) tag.putUUID("Ecosystem", ecosystemId);
    tag.putLong("LastPaternalFan", lastFan);
    tag.putLong("SimulationUnits", clock.units());
    tag.putInt("Face", face());
    tag.putBoolean("DeathCredited", deathCredited);
    if (carrier != null) tag.putUUID("Carrier", carrier);
    tag.putInt("CarryTicks", carryTicks);
    tag.putBoolean("Pelagic", pelagic);
    attachment.save(tag);
  }

  @Override
  protected void readAdditionalSaveData(CompoundTag tag) {
    lastFan = tag.contains("LastPaternalFan") ? tag.getLong("LastPaternalFan") : -10000;
    brood = tag.contains("Brood") ? BroodRecord.load(tag.getCompound("Brood")) : null;
    ecosystemId = tag.hasUUID("Ecosystem") ? tag.getUUID("Ecosystem") : null;
    clock.restore(tag.getLong("SimulationUnits"));
    entityData.set(FACE, Math.max(0, Math.min(5, tag.getInt("Face"))));
    deathCredited = tag.getBoolean("DeathCredited");
    attachment.load(tag);
    carrier = tag.hasUUID("Carrier") ? tag.getUUID("Carrier") : null;
    carryTicks = Math.max(0, tag.getInt("CarryTicks"));
    pelagic = tag.getBoolean("Pelagic");
    entityData.set(PELAGIC, pelagic);
    sync();
  }
}
