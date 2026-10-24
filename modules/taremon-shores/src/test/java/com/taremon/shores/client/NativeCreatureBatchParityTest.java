package com.taremon.shores.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.util.*;
import net.minecraft.client.renderer.*;
import org.joml.Matrix4f;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/** Real BufferSource, vanilla shader and overlapping alpha/depth layers in EGL; no game window. */
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="taremon.nativeGraphics",matches="true")
class NativeCreatureBatchParityTest {
  final OffscreenBiologySupport graphics = new OffscreenBiologySupport();
  ShaderInstance shader;
  net.minecraft.client.Minecraft previous;
  @BeforeEach void start() throws Exception {
    graphics.start();
    previous = net.minecraft.client.Minecraft.getInstance();
    Beta3245NativeBiologyParityTest.set(net.minecraft.client.Minecraft.class, null, "instance",
        Beta3245NativeBiologyParityTest.bare(net.minecraft.client.Minecraft.class));
    shader = graphics.shader("position_color", DefaultVertexFormat.POSITION_COLOR);
    RenderSystem.setProjectionMatrix(new Matrix4f().identity(), VertexSorting.ORTHOGRAPHIC_Z);
    RenderSystem.getModelViewStack().identity(); RenderSystem.applyModelViewMatrix();
    RenderSystem.setShaderColor(1, 1, 1, 1);
  }
  @AfterEach void stop() throws Exception {
    try { if(shader!=null)shader.close(); } finally {
      Beta3245NativeBiologyParityTest.set(net.minecraft.client.Minecraft.class,null,"instance",previous);
      graphics.stop();
    }
  }

  RenderType material(String name, boolean transparent) {
    return new RenderType(name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 256,
        false, transparent, () -> {
          RenderSystem.setShader(() -> shader); RenderSystem.enableDepthTest();
          RenderSystem.depthMask(true); RenderSystem.disableCull();
          if(transparent){RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();}
          else RenderSystem.disableBlend();
        }, () -> {}) {};
  }
  static void quad(MultiBufferSource.BufferSource source, RenderType type,
      float x, float z, float red, float green, float blue, float alpha) {
    var v = source.getBuffer(type);
    v.addVertex(x-.45f,-.65f,z).setColor(red,green,blue,alpha);
    v.addVertex(x+.45f,-.65f,z).setColor(red,green,blue,alpha);
    v.addVertex(x+.45f,.65f,z).setColor(red,green,blue,alpha);
    v.addVertex(x-.45f,.65f,z).setColor(red,green,blue,alpha);
  }

  @SuppressWarnings("unchecked")
  byte[] image(boolean optimized, boolean fixed) throws Exception {
    var skin = material("qa_skin",true); var organs = material("qa_organs",false);
    var a = material("qa_fixed_a",true); var b = material("qa_fixed_b",true);
    var shared = new ByteBufferBuilder(2048); var fa = new ByteBufferBuilder(2048); var fb = new ByteBufferBuilder(2048);
    var fixedBuffers = new LinkedHashMap<RenderType,ByteBufferBuilder>();
    // Intentionally differ from submission order, proving the fixed-buffer order is retained.
    fixedBuffers.put(b,fb); fixedBuffers.put(a,fa);
    var source = MultiBufferSource.immediateWithBuffers(fixedBuffers,shared);
    var field = MultiBufferSource.BufferSource.class.getDeclaredField("startedBuilders");field.setAccessible(true);
    var pending = (Map<RenderType,BufferBuilder>)field.get(source);
    int fullWalks=0;graphics.clear();
    try {
      for(int i=0;i<4;i++) {
        float x=-.30f+i*.20f,z=.4f-i*.15f;
        quad(source,organs,x,z-.01f,.1f,.25f,.9f,1);source.endBatch(organs);
        quad(source,skin,x,z,1,.2f+i*.15f,.15f,.35f);
        if(fixed){quad(source,a,x,z-.02f,.3f,1,.5f,.25f);quad(source,b,x,z-.03f,.5f,.2f,1,.3f);}
        if(optimized){if(CreatureBatchBoundary.finishKnown(source,pending))fullWalks++;}
        else {source.endBatch();fullWalks++;}
      }
      assertTrue(pending.isEmpty());
      assertEquals(optimized&&!fixed?0:4,fullWalks);
      byte[] pixels = graphics.pixels();
      assertFalse(Arrays.equals(Arrays.copyOfRange(pixels, 0, 4),
          Arrays.copyOfRange(pixels, (64*128+64)*4, (64*128+64)*4+4)), "Scene must actually draw, not compare empty frames");
      return pixels;
    } finally {shared.close();fa.close();fb.close();}
  }
  @Test void overlappingSkinOrgansAndFixedLayersKeepIdenticalPixels() throws Exception {
    assertArrayEquals(image(false,false),image(true,false));
    assertArrayEquals(image(false,true),image(true,true));
  }
}
