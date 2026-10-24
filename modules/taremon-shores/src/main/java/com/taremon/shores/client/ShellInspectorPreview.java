package com.taremon.shores.client;

import com.google.gson.*;
import java.util.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.*;
import com.taremon.shores.entity.ShellEntity;

/** World lookup only on tick; drawing consumes immutable canonical shell faces. */
public final class ShellInspectorPreview
    implements com.taremon.anchorlib.inspection.client.InspectorWorkspaceScreen.Preview {
  private List<ShellRenderer.PreviewFace> faces = List.of();
  private long revision = Long.MIN_VALUE;
  private int entityId = -1;
  private String mask = "";
  private float open = -1;
  private long checked = -1;

  public void update(JsonObject document) {
    var mc = Minecraft.getInstance();
    if (mc.level == null || !document.has("shellEntity")) {
      faces = List.of();
      return;
    }
    long now = mc.level.getGameTime();
    if (now == checked) return;
    checked = now;
    int id = document.get("shellEntity").getAsInt();
    var e = mc.level.getEntity(id);
    if (!(e instanceof ShellEntity shell)) {
      faces = List.of();
      entityId = -1;
      return;
    }
    long rev = document.get("shellRevision").getAsLong();
    String current = shell.voxels.synchronizedMask();
    if (id == entityId
        && rev == revision
        && mask.equals(current)
        && Math.abs(open - shell.open) < .01f) return;
    entityId = id;
    revision = rev;
    mask = current;
    open = shell.open;
    faces = ShellRenderer.previewFaces(shell);
  }

  public boolean ready() {
    return !faces.isEmpty();
  }

  private record Projected(ShellRenderer.PreviewFace face, float[] xy, float depth) {}

  public void render(GuiGraphics g, int x, int y, int width, int height, float angle, float zoom) {
    if (height < 20) return;
    double theta = Math.toRadians(angle),
        tilt = Math.toRadians(23),
        cos = Math.cos(theta),
        sin = Math.sin(theta);
    var projected = new ArrayList<Projected>();
    float scale = Math.min(width, height) * .78f * zoom;
    for (var face : faces) {
      float[] xy = new float[8];
      float depth = 0;
      for (int i = 0; i < 4; i++) {
        double px = face.xyz()[i * 3] - .5,
            py = face.xyz()[i * 3 + 1] - .3,
            pz = face.xyz()[i * 3 + 2] - .5;
        double xx = px * cos + pz * sin,
            zz = -px * sin + pz * cos,
            yy = py * Math.cos(tilt) - zz * Math.sin(tilt);
        depth += zz * Math.cos(tilt) + py * Math.sin(tilt);
        xy[i * 2] = x + width / 2f + (float) xx * scale;
        xy[i * 2 + 1] = y + height / 2f - (float) yy * scale;
      }
      projected.add(new Projected(face, xy, depth / 4));
    }
    projected.sort(Comparator.comparingDouble(Projected::depth));
    g.flush();
    g.enableScissor(x, y, x + width, y + height);
    RenderSystem.enableBlend();
    RenderSystem.defaultBlendFunc();
    RenderSystem.disableDepthTest();
    RenderSystem.disableCull();
    RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
    for (var item : projected) {
      var face = item.face;
      RenderSystem.setShaderTexture(0, face.texture());
      var b =
          Tesselator.getInstance()
              .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
      for (int i = 0; i < 4; i++)
        b.addVertex(item.xy[i * 2], item.xy[i * 2 + 1], 0)
            .setUv(face.uv()[i * 2], face.uv()[i * 2 + 1])
            .setColor(face.red(), face.green(), face.blue(), 1);
      BufferUploader.drawWithShader(b.buildOrThrow());
    }
    RenderSystem.enableCull();
    RenderSystem.enableDepthTest();
    RenderSystem.disableBlend();
    g.disableScissor();
  }
}
