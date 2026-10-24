package com.taremon.anchorlib.biology.locomotion;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AerialRecovery0795Test {
  @Test void sidesteppingAnInfiniteWallEventuallyReportsFailure() {
    var controller = new AerialController();
    controller.target(new Vec3(10, 0, 0));
    var profile = new AerialController.Profile(.2, .55, .045, .16, 0, 0, true, 0, .1);
    var environment = new AerialController.Environment() {
      public boolean clear(Vec3 p) { return p.x < 1; }
      public boolean inside(Vec3 p) { return true; }
      public double supportHeight(Vec3 p) { return Double.NaN; }
    };
    Vec3 position = Vec3.ZERO;
    AerialController.Step step = null;
    for (int i = 0; i < 500; i++) {
      step = controller.step(position, 1, profile, environment, false);
      position = position.add(step.motion());
    }
    assertTrue(step.blocked());
    assertEquals(Vec3.ZERO, step.motion());
  }
}
