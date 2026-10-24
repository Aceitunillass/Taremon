package com.taremon.shores.client;

import com.taremon.shores.biology.BiologyVisuals;
import net.minecraft.core.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AlgalAttachmentLightingTest {
  @Test void rootsOnEveryFaceSampleTheExposedSideOfTheirSupportingBlock() {
    for (var face : Direction.values()) {
      float x = .5f + face.getStepX() * .5f,
          y = .5f + face.getStepY() * .5f,
          z = .5f + face.getStepZ() * .5f;
      var motion = new BiologyVisuals.Motion(face.ordinal() + 1, 0, 0, x, y, z);
      var lighting = new BiologyLighting();
      lighting.begin(); lighting.request(x, y, z, motion); lighting.end();
      lighting.refresh(point -> {
        assertEquals(BlockPos.ZERO.relative(face), BlockPos.containing(point[0], point[1], point[2]),
            "An attached frond root must not take the opaque support's light: " + face);
        return 0x00A000A0;
      }, 1);
      assertTrue(lighting.ready());
    }
  }

  @Test void freeSwimmingProbesKeepTheirActualPositions() {
    var lighting = new BiologyLighting();
    lighting.begin();
    lighting.request(0, 0, 0, new BiologyVisuals.Motion(7, 0, 0, 0, 0, 0));
    lighting.end();
    lighting.refresh(point -> {
      assertArrayEquals(new float[] {0, 0, 0}, point); return 0;
    }, 1);
  }
}
