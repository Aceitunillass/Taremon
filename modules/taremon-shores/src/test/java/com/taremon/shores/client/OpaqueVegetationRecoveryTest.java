package com.taremon.shores.client;

import static com.taremon.shores.client.Beta3245NativeBiologyParityTest.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.*;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.environment.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.*;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;

@org.junit.jupiter.api.condition.EnabledIfSystemProperty(
    named = "taremon.nativeGraphics",
    matches = "true")
class OpaqueVegetationRecoveryTest {
  final OffscreenBiologySupport graphics = new OffscreenBiologySupport();

  @BeforeEach
  void start() throws Exception {
    graphics.start();
    try {
      Tesselator.getInstance();
    } catch (IllegalStateException e) {
      Tesselator.init();
    }
  }

  @AfterEach
  void stop() throws Exception {
    atlasSprites.clear();
    graphics.stop();
  }

  private TextureAtlasSprite makeSprite(String name, int tile) throws Exception {
    var c = bare(SpriteContents.class);
    set(SpriteContents.class, c, "name", ResourceLocation.parse(name));
    set(SpriteContents.class, c, "width", 16);
    set(SpriteContents.class, c, "height", 16);
    var s = bare(TextureAtlasSprite.class);
    set(TextureAtlasSprite.class, s, "contents", c);
    set(TextureAtlasSprite.class, s, "u0", tile % 26 / 26f);
    set(TextureAtlasSprite.class, s, "u1", (tile % 26 + 1) / 26f);
    set(TextureAtlasSprite.class, s, "v0", tile / 26 / 15f);
    set(TextureAtlasSprite.class, s, "v1", (tile / 26 + 1) / 15f);
    return s;
  }

  private BiologyNetwork.Cell cell(int i, int frame) {
    var g = AnchorGeometry.CUBE_75;
    long key = CellKey3D.pack(i % 16 - 8, 0, i / 16 - 4);
    float x = CellKey3D.x(key) * 3, z = CellKey3D.z(key) * 3;
    var os = new ArrayList<BiologyNetwork.Individual>();
    os.add(
        new BiologyNetwork.Individual(
            new UUID(50, i),
            (byte) 0,
            500 + i,
            x,
            0,
            z,
            (byte) 1,
            2,
            1,
            (byte) (1 + i % 25),
            1,
            (byte) (i % AlgalMorph.count())));
    if (i == 0)
      os.add(
          new BiologyNetwork.Individual(
              new UUID(51, 1), (byte) 2, 90, x + .6f + frame * .003f, .3f, z, (byte) 1, .2f, 1));
    return new BiologyNetwork.Cell(
        g.index(key),
        frame,
        0x7ffffff,
        7,
        .65f,
        1,
        0,
        0,
        0,
        0,
        1,
        1,
        1,
        1,
        os,
        BiologyNetwork.State.DEFAULT,
        BiologyNetwork.State.DEFAULT,
        java.util.stream.IntStream.range(0, 26).mapToObj(n -> n == 0 ? 1f : 0f).toList(),
        g);
  }

  @Test
  void opaqueFrondsKeepExactPixelsWithoutCameraIndexResorts() throws Exception {
    var previous = Minecraft.getInstance();
    int atlas = 0, light = 0;
    var old = new Reference0791Renderer();
    var next = new BiologyRenderer();
    var csv =
        new StringBuilder(
            "frame,control_cpu_ns,current_cpu_ns,control_allocated,current_allocated,control_vertex_bytes,current_vertex_bytes,control_gpu_ns,current_gpu_ns\n");
    long controlBytes = 0, currentBytes = 0;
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
      sprite = makeSprite("minecraft:block/white_concrete", 364);
      var pixels = MemoryUtil.memCalloc(416 * 240 * 4);
      try {
        for (int m = 0; m < AlgalMorph.count(); m++)
          for(int material=0;material<2;material++)
          for (int v = 0; v < 26; v++) {
            String name =
                "taremon_shores:block/algae/"
                    + AlgalMorph.values()[m].name().toLowerCase(java.util.Locale.ROOT)
                    + (material==0 ? "_mat_p" : "_tile_p")
                    + v;
            atlasSprites.put(ResourceLocation.parse(name), makeSprite(name, (m*2+material) * 26 + v));
            try (var in =
                getClass()
                    .getResourceAsStream(
                        "/assets/taremon_shores/textures/" + name.split(":")[1] + ".png")) {
              var im = ImageIO.read(in);
              for (int y = 0; y < 16; y++)
                for (int x = 0; x < 16; x++) {
                  int c = im.getRGB(x, y), offset = (((m*2+material) * 16 + y) * 416 + v * 16 + x) * 4;
                  pixels.put(offset, (byte) (c >> 16));
                  pixels.put(offset + 1, (byte) (c >> 8));
                  pixels.put(offset + 2, (byte) c);
                  pixels.put(offset + 3, (byte) (c >>> 24));
                }
            }
          }
        for (int y = 224; y < 240; y++)
          for (int x = 0; x < 16; x++)
            for (int a = 0; a < 4; a++) pixels.put((y * 416 + x) * 4 + a, (byte) 255);
        atlas = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, atlas);
        GL11.glTexImage2D(
            GL11.GL_TEXTURE_2D,
            0,
            GL11.GL_RGBA8,
            416,
            240,
            0,
            GL11.GL_RGBA,
            GL11.GL_UNSIGNED_BYTE,
            pixels);
      } finally {
        MemoryUtil.memFree(pixels);
      }
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
      light = GL11.glGenTextures();
      GL11.glBindTexture(GL11.GL_TEXTURE_2D, light);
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
      RenderSystem.setShaderTexture(0, atlas);
      RenderSystem.setShaderTexture(2, light);
      RenderSystem.setShaderFogStart(100);
      RenderSystem.setShaderFogEnd(200);
      RenderSystem.setShaderColor(1, 1, 1, 1);
      for (var renderer : List.of(old, next)) {
        set(renderer.getClass(), renderer, "grassModel", model);
        set(renderer.getClass(), renderer, "grass", Beta3245Fixtures.grass().quads());
      }
      var original =
          old.getClass()
              .getDeclaredMethod("update", BiologyClient.View.class, Vector3f.class, double.class);
      original.setAccessible(true);
      var optimized =
          next.getClass()
              .getDeclaredMethod("update", BiologyClient.View.class, Vector3f.class, double.class);
      optimized.setAccessible(true);
      var a = new BiologyClient.View();
      var b = new BiologyClient.View();
      for (int i = 0; i < 128; i++) {
        var c = cell(i, 0);
        OffscreenBiologySupport.putCell(a, c);
        OffscreenBiologySupport.putCell(b, c);
        a.loadedCells.add(c.index());
        b.loadedCells.add(c.index());
      }
      var eye = new Vector3f(0, 14, 48);
      var view = new Matrix4f().lookAt(eye.x, eye.y, eye.z, 0, 0, 0, 0, 1, 0);
      var projection = new Matrix4f().perspective((float) Math.toRadians(65), 1, .1f, 200);
      var bean =
          (com.sun.management.ThreadMXBean)
              java.lang.management.ManagementFactory.getThreadMXBean();
      var output = Path.of("build/validation/opaque-recovery");
      Files.createDirectories(output);
      try (var shader = graphics.shader("taremon_shores:biology", DefaultVertexFormat.NEW_ENTITY)) {
        for (int f = 0; f < 60; f++) {
          var c = cell(0, f);
          OffscreenBiologySupport.putCell(a, c);
          OffscreenBiologySupport.putCell(b, c);
          a.lighting.refresh(p -> 15728880, Integer.MAX_VALUE);
          b.lighting.refresh(p -> 15728880, Integer.MAX_VALUE);
          long oldBefore = old.uploadedVertexBytes,
              newBefore = next.uploadedVertexBytes,
              allocated = bean.getThreadAllocatedBytes(Thread.currentThread().threadId()),
              cpu = bean.getCurrentThreadCpuTime();
          eye.set((float)Math.sin(f * .06) * 8, 14, 48);
          view.identity().lookAt(eye.x, eye.y, eye.z, 0, 0, 0, 0, 1, 0);
          original.invoke(old, a, eye, f / 3.);
          long oldCpu = bean.getCurrentThreadCpuTime() - cpu,
              oldAlloc =
                  bean.getThreadAllocatedBytes(Thread.currentThread().threadId()) - allocated;
          allocated = bean.getThreadAllocatedBytes(Thread.currentThread().threadId());
          cpu = bean.getCurrentThreadCpuTime();
          optimized.invoke(next, b, eye, f / 3.);
          long newCpu = bean.getCurrentThreadCpuTime() - cpu,
              newAlloc =
                  bean.getThreadAllocatedBytes(Thread.currentThread().threadId()) - allocated;
          final int frame = f;
          graphics.clear();
          long oldGpu =
              graphics.timed(
                  () -> {
                    try {
                      draw(old, shader, view, projection, frame / 3f);
                    } catch (Exception e) {
                      throw new RuntimeException(e);
                    }
                  });
          byte[] referencePixels = graphics.pixels();
          graphics.clear();
          long newGpu =
              graphics.timed(
                  () -> {
                    try {
                      draw(next, shader, view, projection, frame / 3f);
                    } catch (Exception e) {
                      throw new RuntimeException(e);
                    }
                  });
          assertArrayEquals(referencePixels, graphics.pixels(), "Opaque ordering must preserve the framebuffer at frame " + f);
          if (f == 30) {
            var raw = graphics.pixels();
            graphics.clear();
            assertFalse(
                Arrays.equals(raw, graphics.pixels()), "Actual atlas must produce visible fronds");
            var im = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < 128; y++)
              for (int x = 0; x < 128; x++) {
                int n = ((127 - y) * 128 + x) * 4;
                im.setRGB(
                    x,
                    y,
                    (raw[n + 3] & 255) << 24
                        | (raw[n] & 255) << 16
                        | (raw[n + 1] & 255) << 8
                        | raw[n + 2] & 255);
              }
            ImageIO.write(im, "png", output.resolve("native-fronds.png").toFile());
          }
          if (f >= 20) {
            controlBytes += old.uploadedVertexBytes - oldBefore;
            currentBytes += next.uploadedVertexBytes - newBefore;
            csv.append(
                f
                    + ","
                    + oldCpu
                    + ","
                    + newCpu
                    + ","
                    + oldAlloc
                    + ","
                    + newAlloc
                    + ","
                    + (old.uploadedVertexBytes - oldBefore)
                    + ","
                    + (next.uploadedVertexBytes - newBefore)
                    + ","
                    + oldGpu
                    + ","
                    + newGpu
                    + "\n");
          }
        }
      }
      boolean opaquePageFound = false;
      for (var mesh : meshes(next)) {
        @SuppressWarnings("unchecked") var faces = (java.util.List<BiologyGeometryCache.Face>) member(mesh, "faces");
        if (!faces.isEmpty() && faces.stream().allMatch(BiologyRenderer::residentVegetation)) {
          opaquePageFound = true;
          assertNull(member(mesh, "sort"), "Opaque vegetation must not allocate camera sort state");
        }
      }
      assertTrue(opaquePageFound, "Fixture must exercise opaque vegetation pages");
      Files.writeString(output.resolve("native-render.csv"), csv);
      Files.writeString(
          output.resolve("gpu.txt"),
          graphics.renderer
              + "\n128 resident algae, actual 78-sprite atlas; one moving propagule. Identical hotfix.1 geometry versus opaque-index optimization. Framebuffer equality on 60 camera positions; not laptop FPS.\n");
    } finally {
      old.clear();
      next.clear();
      atlasSprites.clear();
      if (atlas != 0) GL11.glDeleteTextures(atlas);
      if (light != 0) GL11.glDeleteTextures(light);
      set(Minecraft.class, null, "instance", previous);
    }
  }
}
