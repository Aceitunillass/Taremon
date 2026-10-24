package com.taremon.shores.client;

import static org.junit.jupiter.api.Assertions.*;

import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.MetabolicBody;
import com.taremon.shores.reef.ReefSymbiontEntity;
import org.junit.jupiter.api.Test;

class VisualMotion077Test {
  @org.junit.jupiter.api.BeforeAll
  static void bootstrap() {
    net.neoforged.fml.loading.LoadingModList.of(
        java.util.List.of(),
        java.util.List.of(),
        java.util.List.of(),
        java.util.List.of(),
        java.util.Map.of());
    net.minecraft.SharedConstants.tryDetectVersion();
    net.minecraft.server.Bootstrap.bootStrap();
  }

  static final class Probe extends InterpolatedEntity {
    boolean paused;

    Probe(net.minecraft.world.level.Level level) {
      super(net.minecraft.world.entity.EntityType.ITEM, level);
    }

    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {}

    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag t) {}

    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag t) {}

    protected boolean visualPositionPaused() {
      return paused;
    }

    void advance() {
      advanceVisualPosition();
    }
  }

  static Probe probe() throws Exception {
    var level =
        Beta3245NativeBiologyParityTest.bare(net.minecraft.client.multiplayer.ClientLevel.class);
    Beta3245NativeBiologyParityTest.set(
        net.minecraft.world.level.Level.class, level, "isClientSide", true);
    // Only presentation state is needed; the standalone unit JVM has no NeoForge fluid registry.
    var e = Beta3245NativeBiologyParityTest.bare(Probe.class);
    var entity = net.minecraft.world.entity.Entity.class;
    Beta3245NativeBiologyParityTest.set(entity, e, "level", level);
    Beta3245NativeBiologyParityTest.set(
        entity, e, "type", net.minecraft.world.entity.EntityType.PIG);
    Beta3245NativeBiologyParityTest.set(entity, e, "position", net.minecraft.world.phys.Vec3.ZERO);
    Beta3245NativeBiologyParityTest.set(
        entity, e, "blockPosition", net.minecraft.core.BlockPos.ZERO);
    Beta3245NativeBiologyParityTest.set(
        entity, e, "chunkPosition", net.minecraft.world.level.ChunkPos.ZERO);
    Beta3245NativeBiologyParityTest.set(
        entity, e, "dimensions", net.minecraft.world.entity.EntityDimensions.fixed(1, 1));
    Beta3245NativeBiologyParityTest.set(
        entity, e, "levelCallback", net.minecraft.world.level.entity.EntityInLevelCallback.NULL);
    return e;
  }

  @Test
  void actualEntityQueuesPositionTakesShortestYawAndHonoursPresentationPause() throws Exception {
    var e = probe();
    e.setYRot(170);
    e.lerpTo(3, 0, 0, -170, 12, 3);
    assertEquals(0, e.getX());
    assertEquals(3, e.lerpTargetX());
    e.advance();
    assertEquals(1, e.getX(), 1e-9);
    assertEquals(176.66667, e.getYRot(), 1e-4);
    e.paused = true;
    e.advance();
    assertEquals(1, e.getX());
    e.paused = false;
    e.advance();
    assertEquals(2, e.getX());
    e.advance();
    assertEquals(3, e.getX());
    assertEquals(12, e.getXRot());
  }

  @Test
  void slowTrackingIntervalDoesNotFinishItsLerpSevenTicksBeforeTheNextPacket() throws Exception {
    var e = probe();
    var slow = Beta3245NativeBiologyParityTest.bare(net.minecraft.world.entity.EntityType.class);
    Beta3245NativeBiologyParityTest.set(
        net.minecraft.world.entity.EntityType.class,
        slow,
        "updateIntervalSupplier",
        (java.util.function.ToIntFunction<net.minecraft.world.entity.EntityType<?>>) type -> 10);
    Beta3245NativeBiologyParityTest.set(net.minecraft.world.entity.Entity.class, e, "type", slow);
    e.lerpTo(10, 0, 0, 0, 0, 3);
    for (int tick = 1; tick <= 10; tick++) {
      e.advance();
      assertEquals(tick, e.getX(), 1e-9);
    }
  }

  @Test
  void directTeleportCancelsTheQueuedTarget() throws Exception {
    var e = probe();
    e.lerpTo(3, 0, 0, 0, 0, 3);
    e.advance();
    e.lerpTo(20, 4, 2, 30, 8, 0);
    e.advance();
    assertEquals(20, e.getX());
    assertEquals(4, e.getY());
    assertEquals(20, e.lerpTargetX());
    assertEquals(30, e.getYRot());
  }

  @Test
  void receivedPositionAdvancesBetweenPacketsWithoutOvershoot() {
    double position = 0;
    for (int remaining = 3; remaining > 0; remaining--) {
      position = InterpolatedEntity.interpolate(position, 3, remaining);
      assertEquals(4 - remaining, position, 1e-12);
    }
    assertEquals(3, position);
    assertEquals(3, InterpolatedEntity.interpolate(position, 9, 0));
  }

  @Test
  void replacementTargetStartsAtCurrentPresentationPosition() {
    double p = InterpolatedEntity.interpolate(0, 3, 3);
    p = InterpolatedEntity.interpolate(p, -2, 3);
    assertEquals(0, p, 1e-12);
    p = InterpolatedEntity.interpolate(p, -2, 2);
    assertEquals(-1, p, 1e-12);
    assertEquals(-2, InterpolatedEntity.interpolate(p, -2, 1), 1e-12);
  }

  @Test
  void nonLivingEntitiesSharePresentationWhileLivingEntitiesKeepVanillaInterpolation() {
    for (var type :
        new Class<?>[] {
          ModularBody.class,
          PorousBody.class,
          ShellEntity.class,
          CarcassEntity.class,
          EggClutchEntity.class,
          GullNestEntity.class,
          ReefSymbiontEntity.class
        }) assertTrue(InterpolatedEntity.class.isAssignableFrom(type), type.getSimpleName());
    assertFalse(InterpolatedEntity.class.isAssignableFrom(ArticulatedBody.class));
    assertFalse(InterpolatedEntity.class.isAssignableFrom(MetabolicBody.class));
  }
}
