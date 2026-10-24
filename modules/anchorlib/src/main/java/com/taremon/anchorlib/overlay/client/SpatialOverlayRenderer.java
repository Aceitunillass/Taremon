package com.taremon.anchorlib.overlay.client;

import com.taremon.anchorlib.overlay.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.*;
import org.lwjgl.opengl.GL11;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import java.util.*;

/** Bounded regional VBOs with exact local quad ordering and incremental dirty-cell updates. */
public final class SpatialOverlayRenderer {
  private static final class Mesh {
    VertexBuffer buffer;
    MeshData.SortState sort;
    final StableQuadOrder order = new StableQuadOrder();
    ByteBufferBuilder indices;
    long revision = -1;
    int faces;

    void close() {
      if (buffer != null) buffer.close();
      if (indices != null) indices.close();
      buffer = null;
      indices = null;
      sort = null;
      faces = 0;
      order.clear();
    }
  }

  private final ClientOverlayCache cache;
  private final List<Mesh> meshes = new ArrayList<>();
  private OverlayMeshPlan plan;
  private String metric = "";
  private int anchorX, anchorY, anchorZ;
  private OverlayNetwork.Snapshot clockHeader;
  private long clockReceived;
  public final OverlayRenderStats stats = new OverlayRenderStats();

  public SpatialOverlayRenderer(ClientOverlayCache cache) {
    this.cache = cache;
  }

  public void clear() {
    for (var mesh : meshes) mesh.close();
    meshes.clear();
    plan = null;
    metric = "";
    clockHeader = null;
    stats.faces = stats.vertices = stats.drawCalls = 0;
  }

  private static void vertex(BufferBuilder b, float x, float y, float z, int color, int alpha) {
    b.addVertex(x, y, z).setColor(color >> 16 & 255, color >> 8 & 255, color & 255, alpha);
  }

  private static void face(
      BufferBuilder b, int face, float x, float y, float z, float side, int color) {
    float X = x + side, Y = y + side, Z = z + side;
    switch (face) {
      case 0 -> {
        vertex(b, x, y, z, color, color >>> 24);
        vertex(b, x, y, Z, color, color >>> 24);
        vertex(b, x, Y, Z, color, color >>> 24);
        vertex(b, x, Y, z, color, color >>> 24);
      }
      case 1 -> {
        vertex(b, X, y, Z, color, color >>> 24);
        vertex(b, X, y, z, color, color >>> 24);
        vertex(b, X, Y, z, color, color >>> 24);
        vertex(b, X, Y, Z, color, color >>> 24);
      }
      case 2 -> {
        vertex(b, x, y, Z, color, color >>> 24);
        vertex(b, x, y, z, color, color >>> 24);
        vertex(b, X, y, z, color, color >>> 24);
        vertex(b, X, y, Z, color, color >>> 24);
      }
      case 3 -> {
        vertex(b, x, Y, z, color, color >>> 24);
        vertex(b, x, Y, Z, color, color >>> 24);
        vertex(b, X, Y, Z, color, color >>> 24);
        vertex(b, X, Y, z, color, color >>> 24);
      }
      case 4 -> {
        vertex(b, X, y, z, color, color >>> 24);
        vertex(b, x, y, z, color, color >>> 24);
        vertex(b, x, Y, z, color, color >>> 24);
        vertex(b, X, Y, z, color, color >>> 24);
      }
      default -> {
        vertex(b, x, y, Z, color, color >>> 24);
        vertex(b, X, y, Z, color, color >>> 24);
        vertex(b, X, Y, Z, color, color >>> 24);
        vertex(b, x, Y, Z, color, color >>> 24);
      }
    }
  }

  private void rebuild(OverlayMeshPlan.Region region, Mesh mesh, Vector3f camera) {
    mesh.close();
    mesh.revision = region.revision;
    long before = System.nanoTime();
    boolean arrows = plan.arrows();
    var b =
        Tesselator.getInstance()
            .begin(
                VertexFormat.Mode.QUADS,
                arrows
                    ? DefaultVertexFormat.POSITION_TEX_COLOR
                    : DefaultVertexFormat.POSITION_COLOR);
    if (arrows)
      plan.arrows(
          region,
          (xyz, color, uv) -> {
            for (int i = 0; i < 4; i++)
              b.addVertex(xyz[i * 3], xyz[i * 3 + 1], xyz[i * 3 + 2])
                  .setColor(color)
                  .setUv(uv[i * 2], uv[i * 2 + 1]);
          });
    else
      plan.cubes(
          region,
          (x, y, z, side, color, mask) -> {
            for (int f = 0; f < 6; f++)
              if ((mask & (1 << f)) != 0) face(b, f, x, y, z, side, color);
          });
    var data = b.build();
    stats.buildMs += (System.nanoTime() - before) / 1e6;
    stats.rebuilds++;
    if (data == null) return;
    mesh.faces = data.drawState().indexCount() / 6;
    mesh.indices =
        new ByteBufferBuilder(data.drawState().indexCount() * data.drawState().indexType().bytes);
    mesh.order.camera(camera.x, camera.y, camera.z);
    before = System.nanoTime();
    mesh.sort = data.sortQuads(mesh.indices, mesh.order);
    stats.sortMs += (System.nanoTime() - before) / 1e6;
    mesh.buffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
    mesh.buffer.bind();
    before = System.nanoTime();
    stats.uploadedBytes +=
        data.vertexBuffer().remaining()
            + (data.indexBuffer() == null ? 0 : data.indexBuffer().remaining());
    mesh.buffer.upload(data);
    stats.uploadMs += (System.nanoTime() - before) / 1e6;
    VertexBuffer.unbind();
  }

  private AABB regionBounds(OverlayMeshPlan.Region region, OverlayNetwork.Snapshot header) {
    double half = cache.geometry().cellSize() * .5;
    return new AABB(
        header.x() + .5 + region.x - half,
        header.y() + .5 + region.y - half,
        header.z() + .5 + region.z - half,
        header.x() + .5 + region.x + region.size - half,
        header.y() + .5 + region.y + region.size - half,
        header.z() + .5 + region.z + region.size - half);
  }

  public void render(RenderLevelStageEvent event) {
    stats.beginFrame();
    long start = System.nanoTime();
    stats.buildMs = stats.sortMs = stats.uploadMs = 0;
    stats.drawCalls = stats.visibleRegions = 0;
    if (cache.header() == null) {
      clear();
      return;
    }
    var header = cache.header();
    var level = net.minecraft.client.Minecraft.getInstance().level;
    if (clockHeader != header) {
      clockHeader = header;
      clockReceived = level == null ? 0 : level.getGameTime();
    }
    if (!event
        .getFrustum()
        .isVisible(bounds(cache.geometry().box(), header.x(), header.y(), header.z()))) return;
    Vec3 camera = event.getCamera().getPosition();
    var local =
        new Vector3f(
            (float) (camera.x - header.x() - .5),
            (float) (camera.y - header.y() - .5),
            (float) (camera.z - header.z() - .5));
    if (plan == null
        || !plan.shape().equals(cache.geometry())
        || !metric.equals(cache.selection().metric())
        || anchorX != header.x()
        || anchorY != header.y()
        || anchorZ != header.z()) {
      clear();
      plan = new OverlayMeshPlan(cache);
      metric = cache.selection().metric();
      anchorX = header.x();
      anchorY = header.y();
      anchorZ = header.z();
      clockHeader = header;
      clockReceived = level == null ? 0 : level.getGameTime();
    }
    var options = OverlayClientOptions.view();
    plan.update(options, local.x, local.y, local.z);
    while (meshes.size() < plan.regions().size()) meshes.add(new Mesh());
    var visible = new ArrayList<OverlayMeshPlan.Region>();
    for (var region : plan.regions()) {
      var mesh = meshes.get(region.id);
      boolean inView = event.getFrustum().isVisible(regionBounds(region, header));
      if (mesh.revision != region.revision) {
        boolean wanted = inView;
        if (!wanted && options.radius() != 0) {
          double dx = region.centerX() - local.x,
              dy = region.centerY() - local.y,
              dz = region.centerZ() - local.z;
          double preload = options.radius() + region.size + 6.;
          wanted = dx * dx + dy * dy + dz * dz < preload * preload;
        }
        if (wanted) rebuild(region, mesh, local);
      }
      if (inView && mesh.buffer != null && mesh.revision == region.revision) visible.add(region);
    }
    visible.sort((a, b) -> Double.compare(distance(b, local), distance(a, local)));
    stats.visibleRegions = visible.size();
    stats.faces = 0;
    for (var r : visible) stats.faces += meshes.get(r.id).faces;
    stats.vertices = stats.faces * 4;
    var shader = plan.arrows() ? OverlayShaders.arrows : GameRenderer.getPositionColorShader();
    if (shader == null) return;
    var modelView =
        worldTransform(
            event.getModelViewMatrix(),
            header.x(),
            header.y(),
            header.z(),
            camera.x,
            camera.y,
            camera.z);
    if (plan.arrows()) {
      double elapsed =
          level == null
              ? 0
              : java.lang.Math.max(
                  0,
                  java.lang.Math.min(
                      20,
                      level.getGameTime()
                          - clockReceived
                          + event.getPartialTick().getGameTimeDeltaPartialTick(false)));
      shader
          .getUniform("ArrowTime")
          .set((float) ((header.time() + elapsed * header.speed()) % 24000));
    }
    var type = RenderType.debugQuads();
    boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST),
        write = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
    float[] tint = RenderSystem.getShaderColor().clone();
    type.setupRenderState();
    if (options.xray()) RenderSystem.disableDepthTest();
    else RenderSystem.enableDepthTest();
    RenderSystem.depthMask(false);
    RenderSystem.setShaderColor(1, 1, 1, 1);
    try {
      for (var region : visible) {
        var mesh = meshes.get(region.id);
        mesh.buffer.bind();
        long before = System.nanoTime();
        boolean changed = mesh.order.camera(local.x, local.y, local.z);
        stats.sortMs += (System.nanoTime() - before) / 1e6;
        if (changed && mesh.sort != null) {
          before = System.nanoTime();
          mesh.buffer.uploadIndexBuffer(mesh.sort.buildSortedIndexBuffer(mesh.indices, mesh.order));
          stats.uploadMs += (System.nanoTime() - before) / 1e6;
          stats.indexUploads++;
          stats.uploadedBytes += mesh.faces * 6L * mesh.sort.indexType().bytes;
        }
        mesh.buffer.drawWithShader(modelView, event.getProjectionMatrix(), shader);
        stats.drawCalls++;
      }
    } finally {
      VertexBuffer.unbind();
      type.clearRenderState();
      RenderSystem.depthMask(write);
      if (depth) RenderSystem.enableDepthTest();
      else RenderSystem.disableDepthTest();
      RenderSystem.setShaderColor(tint[0], tint[1], tint[2], tint[3]);
    }
    stats.frames++;
    stats.cpuMs = (System.nanoTime() - start) / 1e6;
    stats.sample(
        net.minecraft.client.Minecraft.getInstance().getFps(),
        net.minecraft.client.Minecraft.getInstance().getFrameTimeNs());
  }

  private static double distance(OverlayMeshPlan.Region r, Vector3f camera) {
    double x = r.centerX() - camera.x, y = r.centerY() - camera.y, z = r.centerZ() - camera.z;
    return x * x + y * y + z * z;
  }

  public static AABB bounds(BlockBox b, int x, int y, int z) {
    return new AABB(
        x + b.minX(),
        y + b.minY(),
        z + b.minZ(),
        x + b.minX() + b.sizeX(),
        y + b.minY() + b.sizeY(),
        z + b.minZ() + b.sizeZ());
  }

  public static VertexSorting faceOrder(Vector3f camera) {
    return VertexSorting.byDistance(camera);
  }

  public static Matrix4f worldTransform(
      Matrix4f view, int x, int y, int z, double cameraX, double cameraY, double cameraZ) {
    return new Matrix4f(view)
        .translate(
            (float) (x + .5 - cameraX), (float) (y + .5 - cameraY), (float) (z + .5 - cameraZ));
  }
}
