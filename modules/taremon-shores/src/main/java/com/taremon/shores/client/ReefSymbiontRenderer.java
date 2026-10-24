package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.taremon.shores.biology.SymbiontCloud;
import com.taremon.shores.reef.ReefSymbiontEntity;
import java.util.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;

public final class ReefSymbiontRenderer extends EntityRenderer<ReefSymbiontEntity> {
  private final Map<ReefSymbiontEntity, List<SymbiontCloud.Particle>> layouts = new WeakHashMap<>();
  private final Map<ReefSymbiontEntity, Double> times = new WeakHashMap<>();

  public ReefSymbiontRenderer(EntityRendererProvider.Context c) {
    super(c);
    shadowRadius = 0;
  }

  public ResourceLocation getTextureLocation(ReefSymbiontEntity e) {
    return ResourceLocation.fromNamespaceAndPath(
        "taremon_shores", "textures/entity/reef_symbiont.png");
  }

  @Override
  public boolean shouldRender(
      ReefSymbiontEntity e,
      net.minecraft.client.renderer.culling.Frustum f,
      double x,
      double y,
      double z) {
    return !e.hosted() && e.shouldRender(x, y, z) && f.isVisible(e.getBoundingBox().inflate(1));
  }

  public void render(
      ReefSymbiontEntity e, float yaw, float partial, PoseStack p, MultiBufferSource b, int light) {
    if (e.hosted()) return;
    if (TranslucentCreaturePass.defer(e, p, b, copy -> render(e, yaw, partial, copy, b, light)))
      return;
    var out = b.getBuffer(CreatureTranslucency.skin(getTextureLocation(e)));
    var cloud = layouts.computeIfAbsent(e, s -> SymbiontCloud.layout(s.getUUID()));
    int count =
        Math.min(cloud.size(), Math.max(1, Math.min(12, (int) Math.ceil(e.visibleMass() * 60))));
    boolean paused = net.minecraft.client.Minecraft.getInstance().isPaused();
    double time =
        paused
            ? times.getOrDefault(e, e.visualTicks)
            : e.visualTicks + partial * e.ecologicalRate();
    if (!paused) times.put(e, time);
    int color = e.color();
    for (int i = 0; i < count; i++) {
      var mote = cloud.get(i);
      double angle = mote.yaw() + Math.sin(time * .009 + mote.phase()) * .13,
          c = Math.cos(angle),
          s = Math.sin(angle);
      double cx = mote.x() + Math.sin(time * .021 + mote.phase()) * .01,
          cy = mote.y() + Math.cos(time * .017 + mote.phase()) * .01,
          cz = mote.z() + Math.sin(time * .018 + mote.phase() + 1) * .01;
      for (var cell : SymbiontCloud.SHAPES[mote.shape()]) {
        double x = (cell[0] - SymbiontCloud.CENTER_X[mote.shape()]) * .0625,
            y = (cell[1] - SymbiontCloud.CENTER_Y[mote.shape()]) * .0625,
            d = .0625;
        float[] q = {
          (float) (cx + x * c),
          (float) (cy + y),
          (float) (cz + x * s),
          (float) (cx + (x + d) * c),
          (float) (cy + y),
          (float) (cz + (x + d) * s),
          (float) (cx + (x + d) * c),
          (float) (cy + y + d),
          (float) (cz + (x + d) * s),
          (float) (cx + x * c),
          (float) (cy + y + d),
          (float) (cz + x * s)
        };
        FlatVisuals.quad(
            p,
            out,
            q,
            color,
            light,
            .42f + .2f * e.pigmentation(),
            new float[] {0, 0, 1, 0, 1, 1, 0, 1});
      }
    }
  }
}
