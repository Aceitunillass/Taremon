package com.taremon.shores.client;

import com.taremon.shores.biology.*;
import com.taremon.anchorlib.environment.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;
import java.lang.reflect.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Function;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/** Actual before/after renderer.update and Minecraft biology shader; software EGL, never laptop FPS. */
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(
    named = "taremon.nativeGraphics",
    matches = "true")
class Beta3245NativeBiologyParityTest {
  final OffscreenBiologySupport graphics = new OffscreenBiologySupport();
  static final sun.misc.Unsafe UNSAFE = unsafe();

  static sun.misc.Unsafe unsafe() {
    try {
      var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
      f.setAccessible(true);
      return (sun.misc.Unsafe) f.get(null);
    } catch (Exception e) {
      throw new ExceptionInInitializerError(e);
    }
  }

  static <T> T bare(Class<T> type) throws Exception {
    return type.cast(UNSAFE.allocateInstance(type));
  }

  static void set(Class<?> type, Object object, String name, Object value) throws Exception {
    var f = type.getDeclaredField(name);
    f.setAccessible(true);
    f.set(object, value);
  }

  static Object get(Class<?> type, Object object, String name) throws Exception {
    var f = type.getDeclaredField(name);
    f.setAccessible(true);
    return f.get(object);
  }

  static final Map<ResourceLocation, TextureAtlasSprite> atlasSprites = new HashMap<>();
  static TextureAtlasSprite sprite;
  static BakedModel model;
  static BlockRenderDispatcher blocks;

  static final class FakeMinecraft extends Minecraft {
    FakeMinecraft() {
      super(null);
    }

    public Function<ResourceLocation, TextureAtlasSprite> getTextureAtlas(ResourceLocation atlas) {
      return k -> atlasSprites.getOrDefault(k, sprite);
    }

    public BlockRenderDispatcher getBlockRenderer() {
      return blocks;
    }
  }

  static final class FakeBlocks extends BlockRenderDispatcher {
    FakeBlocks() {
      super(null, null, null);
    }

    public BakedModel getBlockModel(BlockState state) {
      return model;
    }
  }

  @BeforeEach
  void start() throws Exception {
    graphics.start();
    try {
      Tesselator.getInstance();
    } catch (IllegalStateException uninitialized) {
      Tesselator.init();
    }
  }

  @AfterEach
  void stop() throws Exception {
    graphics.stop();
  }

  static java.util.List<?> meshes(Object renderer) throws Exception {
    return (java.util.List<?>) get(renderer.getClass(), renderer, "meshes");
  }

  static Object member(Object record, String name) throws Exception {
    var m = record.getClass().getDeclaredMethod(name);
    m.setAccessible(true);
    return m.invoke(record);
  }

  static void draw(
      Object renderer,
      net.minecraft.client.renderer.ShaderInstance shader,
      Matrix4f view,
      Matrix4f projection,
      float time)
      throws Exception {
    shader.getUniform("BioTime").set(time);
    shader.getUniform("FlowData").set(new float[384]);
    for (boolean anchored : new boolean[] {true, false}) {
      RenderSystem.depthMask(anchored);
      for (var mesh : meshes(renderer))
        if ((boolean) member(mesh, "anchored") == anchored) {
          var buffer = (VertexBuffer) member(mesh, "buffer");
          buffer.bind();
          buffer.drawWithShader(view, projection, shader);
        }
    }
  }

  static void resort(Object renderer, Vector3f camera) throws Exception {
    var old = (Vector3f) get(renderer.getClass(), renderer, "sortedCamera");
    if (old != null && old.distanceSquared(camera) <= .25f) return;
    for (var mesh : meshes(renderer)) {
      var sort = (MeshData.SortState) member(mesh, "sort");
      if (sort != null) {
        var buffer = (VertexBuffer) member(mesh, "buffer");
        buffer.bind();
        try (var bytes = new ByteBufferBuilder((int) member(mesh, "bytes"))) {
          buffer.uploadIndexBuffer(
              sort.buildSortedIndexBuffer(bytes, VertexSorting.byDistance(camera)));
        }
      }
    }
    set(renderer.getClass(), renderer, "sortedCamera", new Vector3f(camera));
    VertexBuffer.unbind();
  }

  static byte[] bufferBytes(Object renderer, int target) throws Exception {
    var out = new java.io.ByteArrayOutputStream();
    for (var mesh : meshes(renderer)) {
      ((VertexBuffer) member(mesh, "buffer")).bind();
      if (target == GL15.GL_ARRAY_BUFFER) {
        int binding = GL20.glGetVertexAttribi(0, GL15.GL_VERTEX_ATTRIB_ARRAY_BUFFER_BINDING);
        GL15.glBindBuffer(target, binding);
      }
      int size = GL15.glGetBufferParameteri(target, GL15.GL_BUFFER_SIZE);
      var bytes = MemoryUtil.memAlloc(size);
      try {
        GL15.glGetBufferSubData(target, 0, bytes);
        byte[] raw = new byte[size];
        bytes.get(raw);
        out.write(raw);
      } finally {
        MemoryUtil.memFree(bytes);
      }
    }
    VertexBuffer.unbind();
    return out.toByteArray();
  }

  static Map<String, Integer> canonicalVertices(byte[] data) {
    int stride = DefaultVertexFormat.NEW_ENTITY.getVertexSize();
    assertEquals(0, data.length % stride);
    var result = new HashMap<String, Integer>();
    for (int i = 0; i < data.length; i += stride)
      result.merge(
          Base64.getEncoder().encodeToString(Arrays.copyOfRange(data, i, i + stride)),
          1,
          Integer::sum);
    return result;
  }

  @Test
  void completeAnimatedSequencesKeepExactVerticesAndFramebuffersWithFewerCellBuilds()
      throws Exception {
    var retained =
        new StringBuilder(
            "scene,cached_cells,unique_cached_faces,unique_float_array_bytes,retained_page_light_array_bytes\n");
    var previous = Minecraft.getInstance();
    int texture = 0;
    var csv =
        new StringBuilder(
            "scene,frame,reference_update_ns,optimized_update_ns,reference_allocated_bytes,optimized_allocated_bytes,reference_vertex_bytes,optimized_vertex_bytes,new_pages,reused_pages,generated_cells,reused_cells,reference_gpu_ns,optimized_gpu_ns\n");
    try {
      var mc = bare(FakeMinecraft.class);
      blocks = bare(FakeBlocks.class);
      model =
          (BakedModel)
              Proxy.newProxyInstance(
                  getClass().getClassLoader(),
                  new Class<?>[] {BakedModel.class},
                  (p, m, a) -> null);
      set(Minecraft.class, null, "instance", mc);
      var contents = bare(SpriteContents.class);
      set(
          SpriteContents.class,
          contents,
          "name",
          ResourceLocation.withDefaultNamespace("block/white_concrete"));
      set(SpriteContents.class, contents, "width", 16);
      set(SpriteContents.class, contents, "height", 16);
      sprite = bare(TextureAtlasSprite.class);
      set(TextureAtlasSprite.class, sprite, "contents", contents);
      set(TextureAtlasSprite.class, sprite, "u0", 0f);
      set(TextureAtlasSprite.class, sprite, "u1", 1f);
      set(TextureAtlasSprite.class, sprite, "v0", 0f);
      set(TextureAtlasSprite.class, sprite, "v1", 1f);
      texture = GL11.glGenTextures();
      GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
      var white = MemoryUtil.memAlloc(16 * 16 * 4);
      try {
        while (white.hasRemaining()) white.put((byte) 255);
        white.flip();
        GL11.glTexImage2D(
            GL11.GL_TEXTURE_2D,
            0,
            GL11.GL_RGBA8,
            16,
            16,
            0,
            GL11.GL_RGBA,
            GL11.GL_UNSIGNED_BYTE,
            white);
      } finally {
        MemoryUtil.memFree(white);
      }
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
      RenderSystem.setShaderTexture(0, texture);
      RenderSystem.setShaderTexture(2, texture);
      RenderSystem.setShaderFogStart(100);
      RenderSystem.setShaderFogEnd(200);
      RenderSystem.setShaderColor(1, 1, 1, 1);
      try (var shader = graphics.shader("taremon_shores:biology", DefaultVertexFormat.NEW_ENTITY)) {
        var thread =
            (com.sun.management.ThreadMXBean)
                java.lang.management.ManagementFactory.getThreadMXBean();
        for (int count : new int[] {8, 48, 256}) {
          var old = new ReferenceBiologyRenderer3244();
          var next = new BiologyRenderer();
          var a = new BiologyClient.View();
          var b = new BiologyClient.View();
          for (var renderer : java.util.List.of(old, next)) {
            set(renderer.getClass(), renderer, "grassModel", model);
            set(renderer.getClass(), renderer, "grass", Beta3245Fixtures.grass().quads());
          }
          var original =
              old.getClass()
                  .getDeclaredMethod(
                      "update", BiologyClient.View.class, Vector3f.class, double.class);
          original.setAccessible(true);
          var optimized =
              next.getClass()
                  .getDeclaredMethod(
                      "update", BiologyClient.View.class, Vector3f.class, double.class);
          optimized.setAccessible(true);
          var geometry = count >= 128 ? AnchorGeometry.CUBE_93 : AnchorGeometry.CUBE_75;
          var indices = new ArrayList<Integer>();
          for (int i = 0; i < count; i++) {
            int index = geometry.index(CellKey3D.pack(i % 8 - 4, i / 64, i / 8 % 8 - 4));
            indices.add(index);
            var cell = Beta3245Fixtures.cell(geometry, index, 0);
            OffscreenBiologySupport.putCell(a, cell);
            OffscreenBiologySupport.putCell(b, cell);
            a.loadedCells.add(index);
            b.loadedCells.add(index);
          }
          // Normal biomass is invisible now. A separate stable bloom explicitly exercises
          // reusable suspended-material pages while the colony page changes every frame.
          if (count >= 128) {
            int index = geometry.index(CellKey3D.pack(10, 10, 10));
            var bloom =
                new BiologyNetwork.Cell(
                    index,
                    0,
                    0x7ffffff,
                    991L,
                    .65f,
                    .8f,
                    2000,
                    2000,
                    0,
                    0,
                    .8f,
                    .7f,
                    .5f,
                    .7f,
                    List.of(),
                    BiologyNetwork.State.DEFAULT,
                    BiologyNetwork.State.DEFAULT,
                    java.util.stream.IntStream.range(0, 26)
                        .mapToObj(i -> i == 0 ? 1f : 0f)
                        .toList(),
                    geometry);
            OffscreenBiologySupport.putCell(a, bloom);
            OffscreenBiologySupport.putCell(b, bloom);
            a.loadedCells.add(index);
            b.loadedCells.add(index);
          }
          try {
            for (int frame = 0; frame < 160; frame++) {
              double clock = frame / 3.;
              a.visualClock = b.visualClock = clock;
              a.time = b.time = clock;
              if (count == 48 && frame == 80) {
                set(TextureAtlasSprite.class, sprite, "u1", .5f);
                model =
                    (BakedModel)
                        Proxy.newProxyInstance(
                            getClass().getClassLoader(),
                            new Class<?>[] {BakedModel.class},
                            (p, m, args) ->
                                m.getName().equals("getQuads") ? java.util.List.of() : null);
              }
              if (count == 48 && frame == 110) {
                set(TextureAtlasSprite.class, sprite, "v1", .5f);
                next.resourcesReloaded();
                set(ReferenceBiologyRenderer3244.class, old, "signature", Long.MIN_VALUE);
              }
              if (frame % 5 == 0) {
                int changed = indices.get((frame / 5) % count);
                var cell = Beta3245Fixtures.cell(geometry, changed, frame);
                OffscreenBiologySupport.putCell(a, cell);
                OffscreenBiologySupport.putCell(b, cell);
              }
              final int f = frame;
              java.util.function.ToIntFunction<float[]> light =
                  p ->
                      (int) Math.floor(p[0]) == -12
                              && (int) Math.floor(p[1]) == 0
                              && (int) Math.floor(p[2]) == -12
                          ? ((f % 2 == 0 ? 12 : 10) * 16 | 240 << 16)
                          : 15728880;
              a.lighting.refresh(light, Integer.MAX_VALUE);
              b.lighting.refresh(light, Integer.MAX_VALUE);
              var eye = new Vector3f((float) Math.sin(frame * .05) * 8, 16, 35);
              var view = new Matrix4f().lookAt(eye.x, eye.y, eye.z, 0, 0, 0, 0, 1, 0);
              var projection = new Matrix4f().perspective((float) Math.toRadians(70), 1, .1f, 200);
              long oldUploadBefore = old.referenceVertexBytes;
              long allocated = thread.getThreadAllocatedBytes(Thread.currentThread().threadId()),
                  start = System.nanoTime();
              original.invoke(old, a, eye, clock);
              long oldNs = System.nanoTime() - start,
                  oldBytes =
                      thread.getThreadAllocatedBytes(Thread.currentThread().threadId()) - allocated;
              long vertexBefore = next.uploadedVertexBytes,
                  pagesBefore = next.rebuiltPages,
                  reusedBefore = next.reusedPages;
              var cache = (BiologyGeometryCache) get(BiologyRenderer.class, next, "geometry");
              long generated = cache.generated, reused = cache.reused;
              allocated = thread.getThreadAllocatedBytes(Thread.currentThread().threadId());
              start = System.nanoTime();
              optimized.invoke(next, b, eye, clock);
              long newNs = System.nanoTime() - start,
                  newBytes =
                      thread.getThreadAllocatedBytes(Thread.currentThread().threadId()) - allocated;
              resort(old, eye);
              resort(next, eye);
              assertEquals(a.lighting.size(), b.lighting.size());
              assertEquals(a.lighting.ready(), b.lighting.ready());
              var oldVertices = bufferBytes(old, GL15.GL_ARRAY_BUFFER);
              if (frame >= 40)
                assertTrue(oldVertices.length > 0, "Fixture must render real geometry");
              assertEquals(
                  canonicalVertices(oldVertices),
                  canonicalVertices(bufferBytes(next, GL15.GL_ARRAY_BUFFER)),
                  "All vertex attributes preserved across static/moving pages, count="
                      + count
                      + ", frame="
                      + frame);
              graphics.clear();
              long oldGpu =
                  graphics.timed(
                      () -> {
                        try {
                          draw(old, shader, view, projection, (float) (f * 23.3));
                        } catch (Exception e) {
                          throw new RuntimeException(e);
                        }
                      });
              var pixels = graphics.pixels();
              if (frame == 40) {
                graphics.clear();
                assertFalse(
                    Arrays.equals(pixels, graphics.pixels()),
                    "Fixture must produce visible non-background pixels");
              }
              graphics.clear();
              long newGpu =
                  graphics.timed(
                      () -> {
                        try {
                          draw(next, shader, view, projection, (float) (f * 23.3));
                        } catch (Exception e) {
                          throw new RuntimeException(e);
                        }
                      });
              assertArrayEquals(
                  pixels,
                  graphics.pixels(),
                  "animated framebuffer count=" + count + ", frame=" + frame);
              if (frame >= 40)
                csv.append(
                    count
                        + ","
                        + frame
                        + ","
                        + oldNs
                        + ","
                        + newNs
                        + ","
                        + oldBytes
                        + ","
                        + newBytes
                        + ","
                        + (old.referenceVertexBytes - oldUploadBefore)
                        + ","
                        + (next.uploadedVertexBytes - vertexBefore)
                        + ","
                        + (next.rebuiltPages - pagesBefore)
                        + ","
                        + (next.reusedPages - reusedBefore)
                        + ","
                        + (cache.generated - generated)
                        + ","
                        + (cache.reused - reused)
                        + ","
                        + oldGpu
                        + ","
                        + newGpu
                        + "\n");
            }
            var retainedCache = (BiologyGeometryCache) get(BiologyRenderer.class, next, "geometry");
            var entries =
                (java.util.Map<?, ?>) get(BiologyGeometryCache.class, retainedCache, "entries");
            var faceSet =
                java.util.Collections.newSetFromMap(
                    new java.util.IdentityHashMap<Object, Boolean>());
            var arrays =
                java.util.Collections.newSetFromMap(
                    new java.util.IdentityHashMap<float[], Boolean>());
            for (var entry : entries.values())
              for (var group : (java.util.List<?>) member(entry, "groups"))
                for (var face : (java.util.List<?>) group) {
                  faceSet.add(face);
                  arrays.add((float[]) member(face, "xyz"));
                  arrays.add((float[]) member(face, "uv"));
                }
            long arrayBytes = 0, lightBytes = 0;
            for (var array : arrays) arrayBytes += array.length * 4L;
            for (var mesh : meshes(next))
              lightBytes += ((int[]) member(mesh, "lights")).length * 4L;
            retained.append(
                count
                    + ","
                    + entries.size()
                    + ","
                    + faceSet.size()
                    + ","
                    + arrayBytes
                    + ","
                    + lightBytes
                    + "\n");
            assertTrue(
                ((BiologyGeometryCache) get(BiologyRenderer.class, next, "geometry")).reused > 0);
            if (count >= 128)
              assertTrue(next.reusedPages > 0, "Large scenes must exercise unchanged GPU pages");
          } finally {
            old.clear();
            next.clear();
            a.renderer.clear();
            b.renderer.clear();
          }
        }
      }
    } finally {
      if (texture != 0) GL11.glDeleteTextures(texture);
      set(Minecraft.class, null, "instance", previous);
    }
    var out = Path.of("build/validation/beta3245");
    Files.createDirectories(out);
    Files.writeString(out.resolve("biology-native.csv"), csv);
    Files.writeString(out.resolve("biology-cache-retained.csv"), retained);
    Files.writeString(
        out.resolve("biology-gpu.txt"),
        graphics.renderer
            + "\nReal ShaderInstance and production update/VBO. Synthetic lighting/atlas, software EGL; not Minecraft FPS.\n");
  }
}
