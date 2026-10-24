package com.taremon.shores.client;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class DeferredPose079Test {
  @Test
  void deferredDrawPreservesUnitNormalsAndIndependentTransforms() {
    var p = new PoseStack();
    p.translate(1, 2, 3);
    p.scale(2, .5f, 3);
    p.mulPose(com.mojang.math.Axis.YP.rotationDegrees(32));
    var copy = TranslucentCreaturePass.snapshot(p);
    var a = p.last().transformNormal(new Vector3f(1, 1, 1).normalize(), new Vector3f());
    var b = copy.last().transformNormal(new Vector3f(1, 1, 1).normalize(), new Vector3f());
    assertEquals(1, a.length(), 1e-6);
    assertEquals(a.x, b.x, 1e-6);
    assertEquals(a.y, b.y, 1e-6);
    assertEquals(a.z, b.z, 1e-6);
    p.translate(7, 0, 0);
    assertNotEquals(p.last().pose(), copy.last().pose());
  }
}
