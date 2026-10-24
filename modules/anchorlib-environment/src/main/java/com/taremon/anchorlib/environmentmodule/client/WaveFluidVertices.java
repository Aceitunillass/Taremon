package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.vertex.VertexConsumer;

/** Reusable per-worker quad filter. Preserve vanilla walls/bottoms; level their upper edge to the wave's static shoulder. */
public final class WaveFluidVertices implements VertexConsumer {
  private static final ThreadLocal<WaveFluidVertices> LOCAL =
      ThreadLocal.withInitial(WaveFluidVertices::new);
  private VertexConsumer target;
  private float floor, flowV;
  private int count;
  private final float[] xyz = new float[12], uv = new float[8], normal = new float[12];
  private final int[] color = new int[16], light = new int[8];

  public static VertexConsumer wrap(VertexConsumer target, int blockY, float flowV) {
    var v = LOCAL.get();
    v.target = target;
    v.floor = blockY & 15;
    v.flowV = flowV;
    v.count = 0;
    return v;
  }

  public static void finish() {
    var v = LOCAL.get();
    v.target = null;
    v.count = 0;
  }

  @Override
  public VertexConsumer addVertex(float x, float y, float z) {
    int i = count * 3;
    xyz[i] = x;
    xyz[i + 1] = y;
    xyz[i + 2] = z;
    return this;
  }

  @Override
  public VertexConsumer setColor(int r, int g, int b, int a) {
    int i = count * 4;
    color[i] = r;
    color[i + 1] = g;
    color[i + 2] = b;
    color[i + 3] = a;
    return this;
  }

  @Override
  public VertexConsumer setUv(float u, float v) {
    uv[count * 2] = u;
    uv[count * 2 + 1] = v;
    return this;
  }

  @Override
  public VertexConsumer setUv2(int a, int b) {
    light[count * 2] = a;
    light[count * 2 + 1] = b;
    return this;
  }

  @Override
  public VertexConsumer setUv1(int a, int b) {
    return this;
  }

  // LiquidBlockRenderer writes the normal last for every vertex.
  @Override
  public VertexConsumer setNormal(float x, float y, float z) {
    int i = count * 3;
    normal[i] = x;
    normal[i + 1] = y;
    normal[i + 2] = z;
    if (++count == 4) flush();
    return this;
  }

  private void flush() {
    boolean cap = true;
    for (int i = 0; i < 4; i++) cap &= xyz[i * 3 + 1] > floor + .01f;
    float shoulderV = flowV;
    int lower = -1, upperIndex = -1;
    for (int i = 0; i < 4; i++) {
      if (xyz[i * 3 + 1] > floor + .01f) upperIndex = i;
      else lower = i;
    }
    if (lower >= 0 && upperIndex >= 0) {
      float slope =
          (uv[lower * 2 + 1] - uv[upperIndex * 2 + 1]) / (xyz[upperIndex * 3 + 1] - floor);
      shoulderV = uv[lower * 2 + 1] - slope;
    }
    if (!cap)
      for (int i = 0; i < 4; i++) {
        int p = i * 3, c = i * 4, t = i * 2;
        boolean upper = xyz[p + 1] > floor + .01f;
        target
            .addVertex(xyz[p], upper ? floor + 1 : xyz[p + 1], xyz[p + 2])
            .setColor(color[c], color[c + 1], color[c + 2], color[c + 3])
            .setUv(uv[t], upper ? shoulderV : uv[t + 1])
            .setUv2(light[t], light[t + 1])
            .setNormal(normal[p], normal[p + 1], normal[p + 2]);
      }
    count = 0;
  }

  private WaveFluidVertices() {}
}
