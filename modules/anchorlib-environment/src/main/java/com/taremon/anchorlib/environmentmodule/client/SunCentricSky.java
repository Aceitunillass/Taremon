package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** One cached radial VBO. Direction is a matrix rotation; no per-frame tessellation. */
public final class SunCentricSky {
  private static VertexBuffer mesh;

  private static void create() {
    if (mesh != null) return;
    double[] angles = {0, 12, 35, 60, 85};
    var b =
        Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    for (int ring = 0; ring < 4; ring++)
      for (int n = 0; n < 24; n++)
        for (int k = 0; k < 4; k++) {
          double angle = angles[ring + (k >= 2 ? 1 : 0)],
              az = (n + (k == 1 || k == 2 ? 1 : 0)) * Math.PI / 12,
              rad = Math.toRadians(angle);
          var c = com.taremon.anchorlib.environmentmodule.sky.SunCentricColor.angular(angle);
          float alpha = (float) (1 - angle / 85);
          b.addVertex(
                  (float) (Math.sin(rad) * Math.cos(az) * 180),
                  (float) (Math.sin(rad) * Math.sin(az) * 180),
                  (float) (Math.cos(rad) * 180))
              .setColor((float) c[0], (float) c[1], (float) c[2], alpha);
        }
    mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
    mesh.bind();
    mesh.upload(b.buildOrThrow());
    VertexBuffer.unbind();
  }

  public static void render(Matrix4f view, Matrix4f projection, LocalSkyController.Influence sun) {
    double twilight =
        Math.pow(1 - Math.abs(2 * sun.daylight() - 1), 3)
            * sun.weight()
            * .70
            * (1 - .95 * sun.cloudiness());
    if (twilight < .001) return;
    create();
    var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    var p = BlockPos.of(sun.profile().sunPosition());
    double dx = p.getX() + .5 - eye.x,
        dy = p.getY() + .5 - eye.y,
        dz = p.getZ() + .5 - eye.z,
        len = Math.sqrt(dx * dx + dy * dy + dz * dz);
    if (len < .01) return;
    var q =
        new Quaternionf()
            .rotationTo(0, 0, 1, (float) (dx / len), (float) (dy / len), (float) (dz / len));
    var matrix = new Matrix4f(view).rotate(q);
    RenderSystem.setShader(GameRenderer::getPositionColorShader);
    RenderSystem.setShaderColor(1, 1, 1, (float) twilight);
    mesh.bind();
    mesh.drawWithShader(matrix, projection, GameRenderer.getPositionColorShader());
    VertexBuffer.unbind();
  }
}
