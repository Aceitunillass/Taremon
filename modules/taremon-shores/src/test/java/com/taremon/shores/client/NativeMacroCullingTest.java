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
class NativeMacroCullingTest {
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
    long key = CellKey3D.pack(i % 16 - 8, 0, i / 16 - 8);
    float x = CellKey3D.x(key) * 3, z = CellKey3D.z(key) * 3;
    var os = new ArrayList<BiologyNetwork.Individual>();
    os.add(
        new BiologyNetwork.Individual(
            new UUID(50, i),
            (byte) 0,
            500 + i,
            x+1,
            0,
            z+1,
            (byte) 1,
            16,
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

  private static void drawCulled(BiologyRenderer renderer,ShaderInstance shader,Matrix4f view,Matrix4f projection,float time,net.minecraft.client.renderer.culling.Frustum frustum,int[] stats,int anchorX) throws Exception {
    shader.getUniform("BioTime").set(time);shader.getUniform("FlowData").set(new float[384]);
    for(boolean anchored:new boolean[]{true,false}) {
      RenderSystem.depthMask(anchored);
      for(var mesh:meshes(renderer))if((boolean)member(mesh,"anchored")==anchored) {
        var check=BiologyRenderer.class.getDeclaredMethod("pageVisible",mesh.getClass(),net.minecraft.client.renderer.culling.Frustum.class,int.class,int.class,int.class);check.setAccessible(true);
        if(!(boolean)check.invoke(renderer,mesh,frustum,anchorX,70,-57)){stats[1]++;continue;}
        if(member(mesh,"localBounds")!=null)stats[0]++;
        var buffer=(VertexBuffer)member(mesh,"buffer");buffer.bind();buffer.drawWithShader(view,projection,shader);
      }
    }
  }

  @Test
  void opaquePagesCullWithoutChangingPixelsAtAllAnchorSides() throws Exception {
    var previous = Minecraft.getInstance();
    int atlas = 0, light = 0;
    var old = new ReferenceMacroRenderer0797();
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
                  (p, m, a) -> m.getName().equals("getQuads") ? List.of() : null);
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
      for (int i = 0; i < 256; i++) {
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
      var output = Path.of("build/validation/macro-culling");
      Files.createDirectories(output);
      try (var shader = graphics.shader("taremon_shores:biology", DefaultVertexFormat.NEW_ENTITY)) {
        int[] culling={0,0};
        for (int f = 0; f < 120; f++) {
          double angle=(f%24)*Math.PI/12;
          eye.set((float)Math.sin(angle)*48,f%3==0?-4:14,(float)Math.cos(angle)*48);
          view.identity().lookAt(eye.x,eye.y,eye.z,0,0,0,0,1,0);
          projection.identity().perspective((float)Math.toRadians(f%24<12?20:90),1,.1f,200);
          int anchorX=f<90?103:-1003;
          var frustum=new net.minecraft.client.renderer.culling.Frustum(view,projection);frustum.prepare(anchorX,70,-57);
          int sampleFrame=f>=30&&f<36?30:f;
          if(f==60){a.loadedCells.removeIf(i->i%2==0);b.loadedCells.removeIf(i->i%2==0);}
          if(f==70){a.loadedCells.addAll(a.cells.keySet());b.loadedCells.addAll(b.cells.keySet());}
          if(f==80){old.resourcesReloaded();next.resourcesReloaded();}
          var c = cell(0, sampleFrame);
          OffscreenBiologySupport.putCell(a, c);
          OffscreenBiologySupport.putCell(b, c);
          final int packedLight=f>=40&&f<60?15728640:15728880;
          a.lighting.refresh(p -> packedLight, Integer.MAX_VALUE);
          b.lighting.refresh(p -> packedLight, Integer.MAX_VALUE);
          long oldBefore = old.uploadedVertexBytes,
              newBefore = next.uploadedVertexBytes,
              allocated = bean.getThreadAllocatedBytes(Thread.currentThread().threadId()),
              cpu = bean.getCurrentThreadCpuTime();
          original.invoke(old, a, eye, sampleFrame / 3.);
          long oldCpu = bean.getCurrentThreadCpuTime() - cpu,
              oldAlloc =
                  bean.getThreadAllocatedBytes(Thread.currentThread().threadId()) - allocated;
          allocated = bean.getThreadAllocatedBytes(Thread.currentThread().threadId());
          cpu = bean.getCurrentThreadCpuTime();
          optimized.invoke(next, b, eye, sampleFrame / 3.);
          long newCpu = bean.getCurrentThreadCpuTime() - cpu,
              newAlloc =
                  bean.getThreadAllocatedBytes(Thread.currentThread().threadId()) - allocated;
          final int frame = sampleFrame;
          resort(old,eye);resort(next,eye);
          if(f%10==0)assertEquals(canonicalVertices(bufferBytes(old,GL15.GL_ARRAY_BUFFER)),canonicalVertices(bufferBytes(next,GL15.GL_ARRAY_BUFFER)),"All vertex attributes, including real packed light, must match at "+f);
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
          byte[] expected=graphics.pixels();
          graphics.clear();
          long newGpu =
              graphics.timed(
                  () -> {
                    try {
                      drawCulled(next, shader, view, projection, frame / 3f,frustum,culling,anchorX);
                    } catch (Exception e) {
                      throw new RuntimeException(e);
                    }
                  });
          byte[] culled=graphics.pixels();
          graphics.clear();draw(next,shader,view,projection,frame/3f);
          assertArrayEquals(expected,graphics.pixels(),"Unculled tile ordering parity at frame "+f);
          assertArrayEquals(expected,culled,"Frustum pixel parity at frame "+f);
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
        assertTrue(culling[0]>0);assertTrue(culling[1]>0,"Must actually reject opaque pages; pages="+meshes(next).size());
        var liveBuffers=new ArrayList<VertexBuffer>();for(var mesh:meshes(next))liveBuffers.add((VertexBuffer)member(mesh,"buffer"));
        next.clear();for(var buffer:liveBuffers)assertTrue(buffer.isInvalid(),"All native VBOs close on clear");
        Files.writeString(output.resolve("culling-counts.txt"),"drawn="+culling[0]+" culled="+culling[1]+" pagesBeforeClear="+liveBuffers.size()+"\n");
      }
      Files.writeString(output.resolve("native-render.csv"), csv);
      Files.writeString(
          output.resolve("gpu.txt"),
          graphics.renderer
              + "\n256 dense resident algae, actual 78-sprite atlas; one moving propagule. Same new art in control/current; isolates batching/cache, not laptop FPS.\n");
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
