package com.taremon.shores.biology;

import com.mojang.blaze3d.vertex.*;
import java.util.*;

/** Records actual unmodified Sponge renderer box calls without GL or an Entity. */
final class SpongeCapture implements VertexConsumer {
  private float x, y, z, u, v;
  private int color;
  private final List<Float> xyz = new ArrayList<>(), uv = new ArrayList<>();
  final List<VisualFixture.Face> faces = new ArrayList<>();

  public VertexConsumer addVertex(float x, float y, float z) {
    this.x = x;
    this.y = y;
    this.z = z;
    return this;
  }

  public VertexConsumer setColor(int r, int g, int b, int a) {
    color = a << 24 | r << 16 | g << 8 | b;
    return this;
  }

  public VertexConsumer setUv(float u, float v) {
    this.u = u;
    this.v = v;
    return this;
  }

  public VertexConsumer setUv1(int u, int v) {
    return this;
  }

  public VertexConsumer setUv2(int u, int v) {
    return this;
  }

  public VertexConsumer setNormal(float x, float y, float z) {
    Collections.addAll(xyz, this.x, this.y, this.z);
    Collections.addAll(uv, u, v);
    if (xyz.size() == 12) {
      float[] p = new float[12], t = new float[8];
      for (int i = 0; i < 12; i++) p[i] = xyz.get(i);
      for (int i = 0; i < 8; i++) t[i] = uv.get(i);
      faces.add(
          new VisualFixture.Face(
              0, color, "sponge", new BiologyVisuals.Motion(0, 0, 0, 0, 0, 0), p, t));
      xyz.clear();
      uv.clear();
    }
    return this;
  }

  static List<VisualFixture.Face> stage(int stage) throws Exception {
    var cls = Class.forName("com.taremon.shores.client.PorousBodyRenderer");
    var f = cls.getDeclaredField("PIECES");
    f.setAccessible(true);
    var pieces = (float[][]) f.get(null);
    var box =
        cls.getDeclaredMethod(
            "box", PoseStack.class, VertexConsumer.class, float[].class, int.class, int.class);
    box.setAccessible(true);
    var out = new SpongeCapture();
    for (int i = 0; i < stage; i++) box.invoke(null, new PoseStack(), out, pieces[i], 0, i);
    return out.faces;
  }
}
