package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.lang.reflect.Method;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Beta3245SpongeVertexParityTest {
  static byte[] vertices(
      Method method,
      PoseStack pose,
      float[] bounds,
      int light,
      int index,
      ByteBufferBuilder storage)
      throws Exception {
    // NEW_ENTITY has one unused native padding byte per vertex. Define the fixture's memory,
    // retaining the complete byte-for-byte assertion rather than comparing uninitialized malloc
    // contents.
    org.lwjgl.system.MemoryUtil.memSet(storage.reserve(8192), 0, 8192);
    try (var initialized = storage.build()) {}
    var builder =
        new BufferBuilder(storage, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
    method.invoke(null, pose, builder, bounds, light, index);
    try (var data = builder.buildOrThrow()) {
      var bytes = data.vertexBuffer();
      byte[] raw = new byte[bytes.remaining()];
      bytes.get(raw);
      return raw;
    }
  }

  @Test
  void allFaceNormalsUvsAndLightingAreByteIdenticalForAttachedAndMobileSponge() throws Exception {
    var old =
        ReferencePorousBodyRenderer3244.class.getDeclaredMethod(
            "box", PoseStack.class, VertexConsumer.class, float[].class, int.class, int.class);
    old.setAccessible(true);
    var next =
        PorousBodyRenderer.class.getDeclaredMethod(
            "box", PoseStack.class, VertexConsumer.class, float[].class, int.class, int.class);
    next.setAccessible(true);
    var random = new Random(3245);
    try (var a = new ByteBufferBuilder(8192);
        var b = new ByteBufferBuilder(8192)) {
      for (int n = 0; n < 512; n++) {
        var p = new PoseStack();
        p.translate(random.nextDouble(), random.nextDouble(), random.nextDouble());
        p.mulPose(Axis.XP.rotationDegrees(n * 13));
        p.mulPose(Axis.ZP.rotationDegrees(n * 27));
        float x = random.nextFloat() - 1, y = random.nextFloat(), z = random.nextFloat() - 1;
        float[] bounds = {x, y, z, x + .25f, y + .25f, z + .25f};
        int light = random.nextInt();
        assertArrayEquals(
            vertices(old, p, bounds, light, n % 12, a),
            vertices(next, p, bounds, light, n % 12, b));
      }
    }
  }
}
