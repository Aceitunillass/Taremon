package com.taremon.shores.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BivalveAssembly077Test {
  @Test
  void authoredWalkRocksTheAssemblyAndLoopsOnAnchorTime() {
    // Use authored tracks rather than wall-clock animation.
    var r = BivalveAssemblyMotion.sample("foot_walk", .25);
    assertEquals(new BivalveAssemblyMotion.Rotation(0, 0, 12), r);
    assertEquals(r, BivalveAssemblyMotion.sample("foot_walk", 1.25));
    assertEquals(9, BivalveAssemblyMotion.sample("death_reaction", 100).x());
    assertEquals(
        new BivalveAssemblyMotion.Rotation(0, 0, 0),
        BivalveAssemblyMotion.sample("no_such_clip", 100));
  }

  @Test
  void sharedRockingNeverPushesTheNativeShellFloorBelowItsUnposedFloor() {
    for (String kind :
        new String[] {
          "clam_shell", "mussel_shell", "oyster_shell", "razor_limpet_shell", "sea_urchin"
        })
      for (int angle = -16; angle <= 16; angle += 2) {
        var r = new BivalveAssemblyMotion.Rotation(angle, 0, 0);
        float lift = BivalveAssemblyMotion.lift(kind, r, .1875f, .03125f);
        assertTrue(Float.isFinite(lift) && lift >= 0 && lift < .5, kind);
      }
  }
}
