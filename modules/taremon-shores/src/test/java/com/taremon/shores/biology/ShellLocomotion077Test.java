package com.taremon.shores.biology;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ShellLocomotion077Test {
  @Test
  void passiveMotionAndQuietStatesNeverCountAsPaidPropulsion() {
    assertFalse(ShellLocomotion.effort(true, false, new Vec3(1, 0, 0), true, 1));
    assertFalse(ShellLocomotion.effort(false, true, new Vec3(1, 0, 0), true, 1));
    assertFalse(ShellLocomotion.effort(false, false, Vec3.ZERO, false, 1));
    assertTrue(ShellLocomotion.effort(false, false, new Vec3(0, 0, .1), false, 0));
  }

  @Test
  void intactShellAddsOnlyTenPercentAndPartialShellOnlyItsLoad() {
    int bare = 0, full = 0, half = 0;
    for (int i = 0; i < 100; i++) {
      bare += ShellLocomotion.quantizedCost(ShellLocomotion.movementCost(2, 0), i);
      full += ShellLocomotion.quantizedCost(ShellLocomotion.movementCost(2, 1), i);
      half += ShellLocomotion.quantizedCost(ShellLocomotion.movementCost(2, .5), i);
    }
    assertEquals(200, bare);
    assertEquals(220, full);
    assertEquals(210, half);
  }
}
