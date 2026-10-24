package com.taremon.shores.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.taremon.shores.biology.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * World-anchored material VBO pages; NEW_ENTITY carries atlas UV, real light, and compact motion
 * metadata.
 */
public final class ReferenceBiologyRenderer3244 {
  public static final int FACE_LIMIT = 60000;
  public long referenceVertexBytes;
  public static ShaderInstance shader;

  private record Mesh(VertexBuffer buffer, MeshData.SortState sort, int bytes, boolean anchored) {}

  private final List<Mesh> meshes = new ArrayList<>();
  private Vector3f sortedCamera;
  private long signature = Long.MIN_VALUE, checked = -1;
  private Object grassModel;
  private List<BiologyVisuals.ModelQuad> grass = List.of();

  private void closeMeshes() {
    for (var m : meshes) m.buffer.close();
    meshes.clear();
    signature = Long.MIN_VALUE;
  }

  public void invalidate() {
    checked = -1;
  }

  public void clear() {
    closeMeshes();
    grassModel = null;
    grass = List.of();
    checked = -1;
  }

  List<BiologyVisuals.ModelQuad> seagrass() {
    var mc = Minecraft.getInstance();
    var state = Blocks.SEAGRASS.defaultBlockState();
    var model = mc.getBlockRenderer().getBlockModel(state);
    if (model == grassModel) return grass;
    grassModel = model;
    var result = new ArrayList<BiologyVisuals.ModelQuad>();
    var quads = new ArrayList<>(model.getQuads(state, null, RandomSource.create(0)));
    for (var face : net.minecraft.core.Direction.values())
      quads.addAll(model.getQuads(state, face, RandomSource.create(0)));
    for (var quad : quads) {
      int[] data = quad.getVertices();
      int stride = data.length / 4;
      float[] xyz = new float[12], uv = new float[8];
      var sprite = quad.getSprite();
      for (int i = 0; i < 4; i++) {
        for (int a = 0; a < 3; a++) xyz[i * 3 + a] = Float.intBitsToFloat(data[i * stride + a]);
        uv[i * 2] =
            (Float.intBitsToFloat(data[i * stride + 4]) - sprite.getU0())
                / (sprite.getU1() - sprite.getU0());
        uv[i * 2 + 1] =
            (Float.intBitsToFloat(data[i * stride + 5]) - sprite.getV0())
                / (sprite.getV1() - sprite.getV0());
      }
      result.add(new BiologyVisuals.ModelQuad(xyz, uv));
    }
    grass = List.copyOf(result);
    signature = Long.MIN_VALUE;
    return grass;
  }

  private static float encoded(int value) {
    return value == 0 ? 0 : (value + Math.copySign(.25f, value)) / 127f;
  }

  private record Face(
      int color, String texture, BiologyVisuals.Motion motion, float[] xyz, float[] uv) {}

  private void update(BiologyClient.View view, Vector3f camera, double renderClock) {
    seagrass();
    var selected =
        view.loadedCells.stream()
            .filter(
                i -> {
                  var c = view.cells.get(i);
                  return c != null
                      && (c.phyto() > 0
                          || c.zoo() > 0
                          || c.detritus() > 0
                          || c.abiotic() > 0
                          || !c.individuals().isEmpty());
                })
            .sorted()
            .toList();
    long hash = view.lighting.revision;
    for (var t : view.transits.values()) {
      hash = 31 * hash + t.event.sequence();
      hash = 31 * hash + t.slot;
    }
    for (int i : selected) {
      hash = 31 * hash + i;
      hash = 31 * hash + BiologyVisuals.visualSignature(view.visible(i, renderClock));
    }
    if (hash == signature) return;
    var groups =
        List.of(
            new ArrayList<Face>(),
            new ArrayList<Face>(),
            new ArrayList<Face>(),
            new ArrayList<Face>());
    var reservations = new ArrayList<BiologyLayout.Bounds>(view.reservations());
    for (var c : view.cells.values())
      if (!c.individuals().isEmpty()) reservations.addAll(BiologyLayout.solid(c, () -> grass));
    for (var t : view.transits.values())
      if (view.loadedCells.contains(t.event.from()) && view.loadedCells.contains(t.event.to()))
        t.geometry((g, c, tex, m, xyz, uv) -> groups.get(g).add(new Face(c, tex, m, xyz, uv)));
    for (int i : selected)
      BiologyVisuals.cell(
          view.visible(i, renderClock),
          () -> grass,
          reservations,
          (g, c, t, m, xyz, uv) -> {
            if ((c >>> 24) > 0)
              groups
                  .get(g == 0 && m.type() >= 1 && m.type() <= 6 && (c >>> 24) == 255 ? 3 : g)
                  .add(new Face(c, t, m, xyz, uv));
          });
    // Beta 3.26.3 adds visible coral polyps to both paths. The reference intentionally regenerates
    // them without the production cache.
    for (int i : selected)
      for (var organism : view.visible(i, renderClock).individuals())
        if (organism.kind() == 1)
          CoralExpressions.emit(
              organism, (g, c, t, m, xyz, uv) -> groups.get(0).add(new Face(c, t, m, xyz, uv)));
    view.lighting.begin();
    for (var group : groups)
      for (var f : group)
        for (int i = 0; i < 4; i++)
          view.lighting.request(f.xyz[i * 3], f.xyz[i * 3 + 1], f.xyz[i * 3 + 2], f.motion);
    view.lighting.end();
    if (!view.lighting.ready()) return;
    var mc = Minecraft.getInstance();
    var sprites = new HashMap<String, TextureAtlasSprite>();
    var next = new ArrayList<Mesh>();
    // R2 reference follows the intentional opaque-vegetation material policy; remains uncached.
    try {
      for (var group : List.of(groups.get(3), groups.get(0), groups.get(1), groups.get(2)))
        for (int start = 0; start < group.size(); start += FACE_LIMIT) {
          var b =
              Tesselator.getInstance()
                  .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
          for (var f : group.subList(start, Math.min(group.size(), start + FACE_LIMIT))) {
            var sprite =
                sprites.computeIfAbsent(
                    f.texture,
                    t ->
                        mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                            .apply(
                                t.contains(":")
                                    ? ResourceLocation.parse(t)
                                    : ResourceLocation.withDefaultNamespace(
                                        "block/" + (t.equals("white") ? "white_concrete" : t))));
            int pivot = f.motion.pivot();
            for (int i = 0; i < 4; i++) {
              float x = f.xyz[i * 3], y = f.xyz[i * 3 + 1], z = f.xyz[i * 3 + 2];
              b.addVertex(x, y, z)
                  .setColor(f.color)
                  .setUv(sprite.getU(f.uv[i * 2]), sprite.getV(f.uv[i * 2 + 1]))
                  .setUv1(pivot & 65535, pivot >>> 16)
                  .setLight(view.lighting.request(x, y, z, f.motion))
                  .setNormal(
                      encoded(f.motion.type()),
                      encoded(f.motion.phaseCode()),
                      f.motion.interactionCode());
            }
          }
          var data = b.build();
          if (data == null) continue;
          int bytes = data.drawState().indexCount() * data.drawState().indexType().bytes;
          try (var indices = new ByteBufferBuilder(bytes)) {
            var sort = data.sortQuads(indices, VertexSorting.byDistance(camera));
            var buffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
            next.add(
                new Mesh(buffer, sort, bytes, (group == groups.get(0) || group == groups.get(3))));
            buffer.bind();
            referenceVertexBytes += data.vertexBuffer().remaining();
            buffer.upload(data);
            VertexBuffer.unbind();
          }
        }
    } catch (RuntimeException ex) {
      next.forEach(m -> m.buffer.close());
      throw ex;
    }
    closeMeshes();
    meshes.addAll(next);
    signature = hash;
    sortedCamera = new Vector3f(camera);
  }

  public void render(BiologyClient.View view, RenderLevelStageEvent event) {
    if (shader == null) return;
    boolean anchored = event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES;
    var h = view.header;
    if (!event
        .getFrustum()
        .isVisible(
            new AABB(
                h.x() + h.geometry().minBlock() - 1,
                h.y() + h.geometry().minBlock() - 1,
                h.z() + h.geometry().minBlock() - 1,
                h.x() + h.geometry().maxBlockExclusive() + 1,
                h.y() + h.geometry().maxBlockExclusive() + 1,
                h.z() + h.geometry().maxBlockExclusive() + 1))) return;
    var eye = event.getCamera().getPosition();
    var camera =
        new Vector3f((float) (eye.x - h.x()), (float) (eye.y - h.y()), (float) (eye.z - h.z()));
    boolean moving =
        view.header.speed() > 0
            && view.cells.values().stream()
                .anyMatch(
                    c -> c.individuals().stream().anyMatch(o -> o.kind() == 2 || o.kind() == 3));
    if (moving || checked != BiologyClient.ticks / 5) {
      update(
          view,
          camera,
          view.visualClock
              + event.getPartialTick().getGameTimeDeltaPartialTick(false) * view.header.speed());
      checked = BiologyClient.ticks / 5;
    }
    var model = new Matrix4f(event.getModelViewMatrix()).translate(-camera.x, -camera.y, -camera.z);
    boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST),
        write = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
    float[] tint = RenderSystem.getShaderColor().clone();
    var type = RenderType.debugQuads();
    type.setupRenderState();
    RenderSystem.enableDepthTest();
    RenderSystem.depthMask(anchored);
    RenderSystem.setShaderColor(1, 1, 1, 1);
    int oldTexture = RenderSystem.getShaderTexture(0), oldLight = RenderSystem.getShaderTexture(2);
    var light = Minecraft.getInstance().gameRenderer.lightTexture();
    light.turnOnLightLayer();
    RenderSystem.setShaderTexture(0, InventoryMenu.BLOCK_ATLAS);
    boolean resort = sortedCamera == null || sortedCamera.distanceSquared(camera) > .25f;
    try {
      double partial =
          event.getPartialTick().getGameTimeDeltaPartialTick(false) * view.header.speed();
      shader.getUniform("BioTime").set((float) ((view.time + partial) % 24000));
      shader.getUniform("FlowData").set(view.flowData(view.visualClock + partial));
      for (var m : meshes) {
        if (m.anchored != anchored) continue;
        m.buffer.bind();
        if (m.sort != null && resort)
          try (var indices = new ByteBufferBuilder(m.bytes)) {
            m.buffer.uploadIndexBuffer(
                m.sort.buildSortedIndexBuffer(indices, VertexSorting.byDistance(camera)));
          }
        m.buffer.drawWithShader(model, event.getProjectionMatrix(), shader);
      }
      if (resort && !anchored) sortedCamera = new Vector3f(camera);
    } finally {
      VertexBuffer.unbind();
      light.turnOffLightLayer();
      type.clearRenderState();
      RenderSystem.setShaderTexture(0, oldTexture);
      RenderSystem.setShaderTexture(2, oldLight);
      RenderSystem.depthMask(write);
      if (depth) RenderSystem.enableDepthTest();
      else RenderSystem.disableDepthTest();
      RenderSystem.setShaderColor(tint[0], tint[1], tint[2], tint[3]);
    }
  }
}
