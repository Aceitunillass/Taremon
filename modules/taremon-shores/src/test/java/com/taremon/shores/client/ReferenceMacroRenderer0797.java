package com.taremon.shores.client;

import com.taremon.shores.biology.*;
import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.environment.CellKey3D;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import java.util.*;
import com.taremon.shores.client.BiologyGeometryCache.Face;

/** World-anchored material VBO pages; NEW_ENTITY carries atlas UV, real light, and compact motion metadata. */
final class ReferenceMacroRenderer0797 {
  /** Exact predicate used by the previous full scan, now indexed on network reception. */
  static boolean renderCandidate(BiologyNetwork.Cell c) {
    return c != null && (c.phyto() > 0 || c.zoo() > 0 || c.detritus() > 0
        || c.abiotic() > 0 || !c.individuals().isEmpty());
  }

  public static final int FACE_LIMIT = 60000;
  public static ShaderInstance shader;

  private record CoralDecoration(BiologyNetwork.Individual input, List<Face> faces) {}

  private final Map<UUID, CoralDecoration> coralDecorations = new HashMap<>();

  private record Mesh(
      VertexBuffer buffer,
      MeshData.SortState sort,
      int bytes,
      boolean anchored,
      List<Face> faces,
      int[] lights,
      long materialEpoch) {
    boolean same(List<Face> next, int[] nextLights, boolean fixed, long epoch) {
      if (materialEpoch != epoch
          || anchored != fixed
          || faces.size() != next.size()
          || !Arrays.equals(lights, nextLights)) return false;
      for (int i = 0; i < faces.size(); i++) if (!faces.get(i).same(next.get(i))) return false;
      return true;
    }
  }

  private record SolidEntry(
      List<BiologyNetwork.Individual> individuals, List<BiologyLayout.Bounds> bounds) {}

  private final Map<Integer, SolidEntry> solidCells = new HashMap<>();

  private List<BiologyLayout.Bounds> solid(BiologyNetwork.Cell c) {
    var previous = solidCells.get(c.index());
    if (previous != null && previous.individuals.equals(c.individuals())) return previous.bounds;
    var bounds = BiologyLayout.solid(c, () -> grass);
    solidCells.put(c.index(), new SolidEntry(c.individuals(), bounds));
    return bounds;
  }

  private double evaluatedRenderClock = Double.NaN;
  private long materialEpoch;
  private final BiologyGeometryCache geometry = new BiologyGeometryCache();
  public long rebuiltPages, reusedPages, uploadedVertexBytes;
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

  /** Main-thread resource reload: preserve current buffers until their fully lit replacements are ready. */
  public void resourcesReloaded() {
    materialEpoch++;
    geometry.clear();
    solidCells.clear();
    coralDecorations.clear();
    grassModel = null;
    signature = Long.MIN_VALUE;
    checked = -1;
  }

  public void clear() {
    closeMeshes();
    grassModel = null;
    grass = List.of();
    geometry.clear();
    solidCells.clear();
    coralDecorations.clear();
    checked = -1;
  }

  List<BiologyVisuals.ModelQuad> seagrass() {
    var mc = Minecraft.getInstance();
    var state = Blocks.SEAGRASS.defaultBlockState();
    var model = mc.getBlockRenderer().getBlockModel(state);
    if (model == grassModel) return grass;
    grassModel = model;
    materialEpoch++;
    geometry.clear();
    solidCells.clear();
    coralDecorations.clear();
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

  static boolean residentVegetation(Face face) {
    return face.motion().type() >= 1 && face.motion().type() <= 6 && (face.color() >>> 24) == 255;
  }

  private static float encoded(int value) {
    return value == 0 ? 0 : (value + Math.copySign(.25f, value)) / 127f;
  }

  /** Bounded CPU mesh preparation during client initialization/ticks; GPU sway remains continuous. */
  public void prewarm(BiologyClient.View view) {
    long deadline=System.nanoTime()+2_000_000;
    // Only warm entries the live renderer will retain. Invisible biomass has no faces;
    // a later threshold crossing is handled by the regular invalidation path.
    var pending = view.renderCandidates.stream()
        .filter(view.loadedCells::contains)
        .filter(i -> !geometry.contains(i))
        .filter(i -> {
          var cell = view.cells.get(i);
          return cell != null && (!cell.individuals().isEmpty()
              || geometry.appearance(cell).suspended());
        })
        .sorted().limit(4).toList();
    if (pending.isEmpty()) return;
    var grass=(BiologyVisuals.Seagrass)this::seagrass;
    var reservations=new ArrayList<BiologyLayout.Bounds>(view.reservations());
    for(int i:view.loadedCells) {
      var cell=view.cells.get(i);
      if(cell!=null)reservations.addAll(solid(cell));
    }
    for(int i:pending) {
      if(System.nanoTime()>deadline && geometry.contains(pending.getFirst()))break;
      var cell=view.visible(i,view.visualClock);
      if(cell!=null)geometry.cell(cell,grass,reservations);
    }
  }

  private void update(BiologyClient.View view, Vector3f camera, double renderClock) {
    seagrass();
    // Candidate membership is maintained when network snapshots arrive, not on every frame.
    // Keeping this predicate identical preserves selection, render order and visual signatures.
    var selected = view.renderCandidates.stream()
        .filter(view.loadedCells::contains)
        .sorted().toList();
    long hash = view.lighting.revision;
    for (var t : view.transits.values()) {
      hash = 31 * hash + t.event.sequence();
      hash = 31 * hash + t.slot;
    }
    var presented = new HashMap<Integer, BiologyNetwork.Cell>();
    for (int i : selected) {
      var c = view.visible(i, renderClock);
      presented.put(i, c);
      hash = 31 * hash + i;
      hash = 31 * hash + geometry.visualSignature(c);
    }
    if (hash == signature) return;
    var groups =
        List.of(
            new ArrayList<Face>(),
            new ArrayList<Face>(),
            new ArrayList<Face>(),
            new ArrayList<Face>());
    var reservations = new ArrayList<BiologyLayout.Bounds>(view.reservations());
    for (var c : view.cells.values()) if (!c.individuals().isEmpty()) reservations.addAll(solid(c));
    for (var t : view.transits.values())
      if (view.loadedCells.contains(t.event.from()) && view.loadedCells.contains(t.event.to()))
        t.geometry((g, c, tex, m, xyz, uv) -> groups.get(g).add(new Face(c, tex, m, xyz, uv)));
    geometry.retain(new HashSet<>(selected));
    var reservationIndex = new BiologyReservationIndex(reservations);
    for (int i : selected) {
      var cellGroups =
          geometry.cell(presented.get(i), () -> grass, reservationIndex.at(presented.get(i)));
      for (int g = 0; g < 3; g++)
        for (var face : cellGroups.get(g))
          groups.get(g == 0 && residentVegetation(face) ? 3 : g).add(face);
    }
    solidCells.keySet().retainAll(view.cells.keySet());
    var livingCorals = new HashSet<UUID>();
    for (int selectedCell : selected)
      for (var organism : presented.get(selectedCell).individuals())
        if (organism.kind() == 1) {
          livingCorals.add(organism.id());
          var decoration = coralDecorations.get(organism.id());
          if (decoration == null || !decoration.input.equals(organism)) {
            var faces = new ArrayList<Face>();
            CoralExpressions.emit(
                organism, (g, c, t, m, xyz, uv) -> faces.add(new Face(c, t, m, xyz, uv)));
            decoration = new CoralDecoration(organism, List.copyOf(faces));
            coralDecorations.put(organism.id(), decoration);
          }
          groups.get(0).addAll(decoration.faces);
        }
    coralDecorations.keySet().retainAll(livingCorals);
    view.lighting.begin();
    for (var group : groups)
      for (var f : group)
        for (int i = 0; i < 4; i++)
          view.lighting.request(f.xyz()[i * 3], f.xyz()[i * 3 + 1], f.xyz()[i * 3 + 2], f.motion());
    view.lighting.end();
    if (!view.lighting.ready()) return;
    var mc = Minecraft.getInstance();
    var sprites = new HashMap<String, TextureAtlasSprite>();
    var next = new ArrayList<Mesh>();
    var created = new ArrayList<Mesh>();
    int page = 0;
    try {
      // Opaque resident vegetation first; moving and partially transparent material keeps
      // the original globally sorted page, including its interleaved effectors.
      for (var group : List.of(groups.get(3), groups.get(0), groups.get(1), groups.get(2)))
        for (int start = 0; start < group.size(); start += FACE_LIMIT) {
          var faces = group.subList(start, Math.min(group.size(), start + FACE_LIMIT));
          int[] lights = new int[faces.size() * 4];
          int li = 0;
          for (var f : faces)
            for (int i = 0; i < 4; i++)
              lights[li++] =
                  view.lighting.request(
                      f.xyz()[i * 3], f.xyz()[i * 3 + 1], f.xyz()[i * 3 + 2], f.motion());
          boolean anchored = group == groups.get(0) || group == groups.get(3);
          var old = page < meshes.size() ? meshes.get(page) : null;
          page++;
          if (old != null && old.same(faces, lights, anchored, materialEpoch)) {
            if (old.sort != null && (sortedCamera == null || !sortedCamera.equals(camera))) {
              old.buffer.bind();
              try (var indices = new ByteBufferBuilder(old.bytes)) {
                old.buffer.uploadIndexBuffer(
                    old.sort.buildSortedIndexBuffer(indices, VertexSorting.byDistance(camera)));
              }
              VertexBuffer.unbind();
            }
            next.add(old);
            reusedPages++;
            continue;
          }
          var b =
              Tesselator.getInstance()
                  .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
          li = 0;
          for (var f : faces) {
            var sprite =
                sprites.computeIfAbsent(
                    f.texture(),
                    t ->
                        mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                            .apply(
                                t.contains(":")
                                    ? ResourceLocation.parse(t)
                                    : ResourceLocation.withDefaultNamespace(
                                        "block/" + (t.equals("white") ? "white_concrete" : t))));
            int pivot = f.motion().pivot();
            for (int i = 0; i < 4; i++) {
              float x = f.xyz()[i * 3], y = f.xyz()[i * 3 + 1], z = f.xyz()[i * 3 + 2];
              b.addVertex(x, y, z)
                  .setColor(f.color())
                  .setUv(sprite.getU(f.uv()[i * 2]), sprite.getV(f.uv()[i * 2 + 1]))
                  .setUv1(pivot & 65535, pivot >>> 16)
                  .setLight(lights[li++])
                  .setNormal(
                      encoded(f.motion().type()),
                      encoded(f.motion().phaseCode()),
                      f.motion().interactionCode());
            }
          }
          var data = b.build();
          if (data == null) continue;
          uploadedVertexBytes += data.vertexBuffer().remaining();
          int bytes = data.drawState().indexCount() * data.drawState().indexType().bytes;
          try (var indices = new ByteBufferBuilder(bytes)) {
            // Fully opaque resident fronds already write depth. Sorting them on each camera
            // move only rebuilds/uploads indices; preserve sorting for every other material.
            var sort = group == groups.get(3) ? null
                : data.sortQuads(indices, VertexSorting.byDistance(camera));
            var buffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
            var mesh =
                new Mesh(buffer, sort, bytes, anchored, List.copyOf(faces), lights, materialEpoch);
            next.add(mesh);
            created.add(mesh);
            buffer.bind();
            buffer.upload(data);
            VertexBuffer.unbind();
            rebuiltPages++;
          }
        }
    } catch (RuntimeException ex) {
      created.forEach(m -> m.buffer.close());
      throw ex;
    }
    for (var old : meshes) if (!next.contains(old)) old.buffer.close();
    meshes.clear();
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
    boolean moving = view.header.speed() > 0 && view.hasMovingIndividuals();
    double renderClock =
        view.visualClock
            + event.getPartialTick().getGameTimeDeltaPartialTick(false) * view.header.speed();
    if ((moving && Double.compare(evaluatedRenderClock, renderClock) != 0)
        || checked != BiologyClient.ticks / 5) {
      update(view, camera, renderClock);
      checked = BiologyClient.ticks / 5;
      evaluatedRenderClock = renderClock;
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
