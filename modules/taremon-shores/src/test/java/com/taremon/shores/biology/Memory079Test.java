package com.taremon.shores.biology;

import static org.junit.jupiter.api.Assertions.*;

import com.taremon.shores.fauna.FaunaRouteMemory;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class Memory079Test {
  @Test
  void invalidHabitatNumbersCannotPoisonFoodOrNavigation() {
    var m = new HabitatMemory();
    m.observe(1, .5, Double.NaN, 0);
    assertNull(m.recall(1, 0));
    m.observe(2, .5, 1, 0, new Vec3(Double.NaN, 0, 0));
    assertNull(m.recall(2, 0));
    m.observe(3, .5, 1, 0, new Vec3(1, 2, 3));
    assertEquals(1, m.better(.1, 0).size());
  }

  @Test
  void invalidRouteCoordinatesAreNotSavedOrRecalled() {
    var m = new FaunaRouteMemory();
    m.visit(null, 0);
    m.reject(new Vec3(Double.NaN, 0, 0), 0);
    m.visit(new Vec3(1, 2, 3), 0);
    assertEquals(1, m.size());
    var t = new net.minecraft.nbt.CompoundTag();
    m.save(t);
    var n = new FaunaRouteMemory();
    n.load(t);
    assertEquals(1, n.size());
  }

  @Test
  void futureRoutePenaltyDoesNotTrapAnAnimalAfterClockReset() {
    var m = new FaunaRouteMemory();
    m.reject(Vec3.ZERO, 10000);
    assertFalse(m.blocked(Vec3.ZERO, 1));
    m.visit(Vec3.ZERO, 10000);
    assertEquals(0, m.penalty(Vec3.ZERO, 1));
  }

  @Test
  void sweepMatchesIndependentLegacySlabReference() {
    var rng = new java.util.Random(79);
    for (int n = 0; n < 10000; n++) {
      var a = new net.minecraft.world.phys.AABB(0, 0, 0, 1, 1, 1);
      double x = rng.nextDouble() * 6 - 3,
          y = rng.nextDouble() * 6 - 3,
          z = rng.nextDouble() * 6 - 3;
      var b = new net.minecraft.world.phys.AABB(x, y, z, x + .5, y + .5, z + .5);
      var d =
          new Vec3(rng.nextDouble() * 4 - 2, rng.nextDouble() * 4 - 2, rng.nextDouble() * 4 - 2);
      if (a.deflate(1e-6).intersects(b)) continue;
      assertEquals(reference(a.deflate(1e-6), d, b), OrganismObstacles.hits(a, d, b));
    }
  }

  private boolean reference(
      net.minecraft.world.phys.AABB a, Vec3 d, net.minecraft.world.phys.AABB b) {
    double[] lo = {a.minX, a.minY, a.minZ},
        hi = {a.maxX, a.maxY, a.maxZ},
        ol = {b.minX, b.minY, b.minZ},
        oh = {b.maxX, b.maxY, b.maxZ},
        v = {d.x, d.y, d.z};
    double enter = 0, exit = 1;
    for (int i = 0; i < 3; i++) {
      if (Math.abs(v[i]) < 1e-12) {
        if (hi[i] <= ol[i] || lo[i] >= oh[i]) return false;
      } else {
        double x = (ol[i] - hi[i]) / v[i], y = (oh[i] - lo[i]) / v[i];
        enter = Math.max(enter, Math.min(x, y));
        exit = Math.min(exit, Math.max(x, y));
        if (enter >= exit) return false;
      }
    }
    return enter < 1 && exit > 0;
  }
}
