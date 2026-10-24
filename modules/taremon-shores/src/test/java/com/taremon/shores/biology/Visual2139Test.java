package com.taremon.shores.biology;

import com.taremon.anchorlib.environmentmodule.client.*;
import com.taremon.anchorlib.environmentmodule.client.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import com.taremon.anchorlib.environmentmodule.client.SunSurface;

class Visual2139Test {
  @Test
  void crownsReserveDistinctSpaceEvenForFutureBabyGrowth() {
    var n = new CnidarianColonyShape.PolypNode(0, 0, 0, 0, 0);
    var a = CnidarianSpace.bounds(Vec3.ZERO, Direction.UP.ordinal(), n);
    assertTrue(a.intersects(CnidarianSpace.bounds(new Vec3(.25, 0, 0), Direction.UP.ordinal(), n)));
    assertFalse(a.intersects(CnidarianSpace.bounds(new Vec3(.5, 0, 0), Direction.UP.ordinal(), n)));
    assertEquals(.75, a.maxY);
    for (var face : Direction.values()) {
      var rotated = CnidarianSpace.bounds(Vec3.ZERO, face.ordinal(), n);
      assertEquals(
          a.getXsize() * a.getYsize() * a.getZsize(),
          rotated.getXsize() * rotated.getYsize() * rotated.getZsize(),
          1e-10);
    }
  }

  @Test
  void plasmaSurfaceMovesAndAlwaysHasBrightHotTexels() {
    boolean changed = false;
    int hot = 0;
    for (int y = 0; y < 8; y++)
      for (int x = 0; x < 8; x++) {
        int v = SunSurface.grayscale(x, y, 0);
        assertTrue(v >= 140 && v <= 255);
        changed |= v != SunSurface.grayscale(x, y, 8);
        if (SunSurface.flare(x, y, 0) > 0) hot++;
      }
    assertTrue(changed);
    assertTrue(hot > 5 && hot < 32);
  }

  @Test
  void faunaEmissionUsesAnimatedFlatNativePixels() {
    for (String morph :
        java.util.List.of(
            "SEA_STAR", "SEA_CUCUMBER", "SHORE_CRAB", "SEAHORSE", "ANEMONE", "JELLYFISH")) {
      assertTrue(ReproductionVisual.emissionRadius(morph) >= .3f);
      var a = ReproductionVisual.emissionSheets(0, ReproductionVisual.emissionRadius(morph));
      var b = ReproductionVisual.emissionSheets(20, ReproductionVisual.emissionRadius(morph));
      assertEquals(24, a.size());
      assertFalse(java.util.Arrays.equals(a.getFirst().xyz(), b.getFirst().xyz()));
    }
  }
}
