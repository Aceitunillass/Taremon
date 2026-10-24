package com.taremon.shores.entity;

import com.taremon.anchorlib.biology.reproduction.BirthBudget;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

public final class GullNestEntity extends com.taremon.shores.entity.InterpolatedEntity
    implements com.taremon.anchorlib.ecology.EcologicalParticipant {
  private static final EntityDataAccessor<Integer> EGGS =
      SynchedEntityData.defineId(GullNestEntity.class, EntityDataSerializers.INT);
  public GullBrood brood;
  public UUID ecosystemId;
  private boolean deathCredited;
  private boolean supported = true;
  private final com.taremon.anchorlib.time.SimulationTime clock =
      new com.taremon.anchorlib.time.SimulationTime();

  public GullNestEntity(EntityType<? extends GullNestEntity> t, Level l) {
    super(t, l);
    setNoGravity(true);
  }

  public void initialize(EcosystemData.Anchor a, GullBrood b) {
    brood = b;
    ecosystemId = a.id;
    setUUID(b.id);
    entityData.set(EGGS, b.eggs);
    a.participants.register(this);
  }

  public int eggs() {
    return entityData.get(EGGS);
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

  public boolean needsFeeding(ServerLevel level) {
    if (brood == null) return false;
    for (var id : brood.children)
      if (level.getEntity(id) instanceof FlightBody chick && chick.baby() && chick.hunger > 350)
        return true;
    return false;
  }

  public boolean dependent() {
    if (brood == null) return false;
    if (brood.hatched < brood.eggs) return true;
    for (var id : brood.children) {
      var child = ((ServerLevel) level()).getEntity(id);
      if (child instanceof FlightBody chick && !chick.baby()) brood.independentChildren.add(id);
      if (!brood.independentChildren.contains(id)) return true;
    }
    return false;
  }

  private boolean caregiver(ServerLevel level, UUID id) {
    return id != null
        && level.getEntity(id) instanceof FlightBody parent
        && parent.isAlive()
        && !parent.baby()
        && parent.distanceToSqr(this) < 2.25
        && parent.energy > 200
        && !parent.flying()
        && java.util.Set.of("INCUBATE", "GUARD_NEST").contains(parent.action());
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder b) {
    b.define(EGGS, 0);
  }

  @Override
  public boolean isPickable() {
    return !isRemoved();
  }

  @Override
  public void tick() {
    super.tick();
    if (!(level() instanceof ServerLevel level) || brood == null) return;
    var a = EcosystemData.get(level).anchors.get(ecosystemId);
    if (a == null) return;
    a.participants.register(this);
    if (com.taremon.anchorlib.time.SimulationWorkGate.maintenance(
            level.getGameTime(), getUUID(), 20)
        || tickCount == 1) {
      var below = blockPosition().below();
      supported =
          level.hasChunkAt(below)
              && level.getBlockState(below).isSolid()
              && level.getFluidState(blockPosition()).isEmpty()
              && level.getFluidState(below).isEmpty();
      setNoGravity(supported);
    }
    int dt = clock.advance(a.clock.deltaUnits());
    if (a.paused()) return;
    if (!supported) {
      double physicsStep = a.clock.speed();
      setDeltaMovement(
          getDeltaMovement().add(0, -.04 * physicsStep, 0).scale(Math.pow(.98, physicsStep)));
      move(MoverType.SELF, getDeltaMovement().scale(physicsStep));
      if (onGround()) setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
    }
    brood.incubate(
        dt, supported && (caregiver(level, brood.mother) || caregiver(level, brood.father)));
    if (!com.taremon.anchorlib.time.SimulationWorkGate.maintenance(
            level.getGameTime(), getUUID(), 20)
        || !supported
        || brood.incubation < 1
        || brood.hatched >= brood.eggs
        || !BirthBudget.acquire(level, a.id)) return;
    UUID id = brood.nextId();
    if (level.getEntity(id) != null) {
      brood.consume();
      entityData.set(EGGS, brood.eggs - brood.hatched);
      return;
    }
    var chick = ShoreContent.GULL.get().create(level);
    if (chick == null) return;
    chick.setUUID(id);
    var genome = brood.nextGenome();
    double share = brood.mass / (brood.eggs - brood.hatched);
    chick.newborn(a.id, getUUID(), brood.mother, brood.father, genome, share);
    boolean placed = false;
    for (int i = 0; i < 16; i++) {
      double angle = 2 * Math.PI * (i % 8) / 8, radius = i < 8 ? .6 : .85;
      chick.setPos(
          getX() + Math.cos(angle) * radius, getY() + .0625, getZ() + Math.sin(angle) * radius);
      if (level.noCollision(chick, chick.getBoundingBox())) {
        placed = true;
        break;
      }
    }
    if (!placed) {
      chick.discard();
      return;
    }
    double paid = brood.consume();
    entityData.set(EGGS, brood.eggs - brood.hatched);
    if (level.addFreshEntity(chick)) {
      a.participants.register(chick);
      com.taremon.shores.inspection.ShoreObservations.observe(level, a, chick);
      if (brood.mother != null && level.getEntity(brood.mother) instanceof FlightBody parent)
        parent.wellbeingEvent(20);
      if (brood.father != null && level.getEntity(brood.father) instanceof FlightBody parent)
        parent.wellbeingEvent(20);
    } else
      a.biology
          .cell(a.grid(level.dimension().location().toString()).cellAt(getX(), getY(), getZ()))
          .add(CellResources.Resource.DETRITUS, paid);
    EcosystemData.get(level).setDirty();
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
  protected void addAdditionalSaveData(CompoundTag t) {
    if (brood != null) t.put("Brood", brood.save());
    if (ecosystemId != null) t.putUUID("Ecosystem", ecosystemId);
    t.putBoolean("DeathCredited", deathCredited);
    t.putLong("SimulationUnits", clock.units());
  }

  @Override
  protected void readAdditionalSaveData(CompoundTag t) {
    brood = t.contains("Brood") ? GullBrood.load(t.getCompound("Brood")) : null;
    ecosystemId = t.hasUUID("Ecosystem") ? t.getUUID("Ecosystem") : null;
    deathCredited = t.getBoolean("DeathCredited");
    clock.restore(t.getLong("SimulationUnits"));
    entityData.set(EGGS, brood == null ? 0 : brood.eggs - brood.hatched);
  }
}
