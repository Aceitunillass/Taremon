package com.taremon.shores.ecology;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ShellBodyBounds077Test {
  @Test
  void clamSupportMatchesNativePixelsInsteadOfGenericEntityBox() {
    var box = ShellBodyBounds.local("clam_shell", "A", 100000, new ShellVoxelState());
    assertEquals(10. / 16, box.getXsize(), 1e-6);
    assertEquals(6. / 16, box.getYsize(), 1e-6);
    assertEquals(12. / 16, box.getZsize(), 1e-6);
    var world = ShellBodyBounds.world(box, .5, 2, .5, 0);
    assertTrue(world.minX > 0 && world.maxX < 1, "Adjacent block cannot support a floating clam");
    assertEquals(2 + 1. / 16, world.minY, 1e-6);
  }

  @Test
  void growthDamageAndYawChangeOnlyPhysicalSupport() {
    var state = new ShellVoxelState();
    var first = ShellBodyBounds.local("clam_shell", "A", 1, state);
    assertEquals(1. / 16, first.getXsize(), 1e-6);
    state.remove(0, 1);
    assertTrue(ShellBodyBounds.local("clam_shell", "A", 1, state).getXsize() <= 1. / 16);
    var full = ShellBodyBounds.local("clam_shell", "A", 100000, new ShellVoxelState());
    var turned = ShellBodyBounds.world(full, 0, 0, 0, 90);
    assertEquals(full.getZsize(), turned.getXsize(), 1e-6);
    assertEquals(full.getXsize(), turned.getZsize(), 1e-6);
  }
}
