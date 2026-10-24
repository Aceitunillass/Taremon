package com.taremon.shores.client;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.*;
import org.lwjgl.opengl.GL11;

@org.junit.jupiter.api.condition.EnabledIfSystemProperty(
    named = "taremon.nativeGraphics",
    matches = "true")
class CreatureTranslucency077Test extends OffscreenBiologySupport {
  static Object field(Object value, String name) throws Exception {
    var f = value.getClass().getDeclaredField(name);
    f.setAccessible(true);
    return f.get(value);
  }

  @Test
  void deferredSkinRetainsDepthAgainstLaterWater() throws Exception {
    var type =
        CreatureTranslucency.skin(
            ResourceLocation.parse("taremon_shores:textures/entity/cnidarian_jellyfish.png"));
    var state = field(type, "state");
    var write = (RenderStateShard) field(state, "writeMaskState");
    var depth = (RenderStateShard) field(state, "depthTestState");
    var cull = (RenderStateShard) field(state, "cullState");
    // Each test owns a fresh EGL context; synchronize Minecraft's process-wide GL cache first.
    com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
    com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
    com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
    com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
    com.mojang.blaze3d.systems.RenderSystem.disableCull();
    com.mojang.blaze3d.systems.RenderSystem.enableCull();
    com.mojang.blaze3d.systems.RenderSystem.depthFunc(GL11.GL_ALWAYS);
    com.mojang.blaze3d.systems.RenderSystem.depthFunc(GL11.GL_LESS);
    write.setupRenderState();
    depth.setupRenderState();
    cull.setupRenderState();
    assertTrue(GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK));
    assertTrue(GL11.glIsEnabled(GL11.GL_DEPTH_TEST));
    assertEquals(GL11.GL_LEQUAL, GL11.glGetInteger(GL11.GL_DEPTH_FUNC));
    assertFalse(GL11.glIsEnabled(GL11.GL_CULL_FACE));
    write.clearRenderState();
    depth.clearRenderState();
    cull.clearRenderState();
    assertTrue(GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK));
  }

  @Test
  void planulaDrawsOnlyTheFacingSideOfItsDoubleSidedPlanes() throws Exception {
    var type =
        CreatureTranslucency.culledSkin(
            ResourceLocation.parse("taremon_shores:textures/entity/cnidarian_planula.png"));
    var cull = (RenderStateShard) field(field(type, "state"), "cullState");
    com.mojang.blaze3d.systems.RenderSystem.disableCull();
    com.mojang.blaze3d.systems.RenderSystem.enableCull();
    cull.setupRenderState();
    assertTrue(GL11.glIsEnabled(GL11.GL_CULL_FACE));
    cull.clearRenderState();
  }

  @Test
  void bivalveVolumeCullsBackfacesButItsFootAndCirriStayVisibleFromBothSides() throws Exception {
    var texture = ResourceLocation.parse("taremon_shores:textures/entity/bivalve_body_cirri.png");
    for (String name : new String[] {"body", "face", "foot", "cirrus_1", "left_feeler"}) {
      com.mojang.blaze3d.systems.RenderSystem.disableCull();
      com.mojang.blaze3d.systems.RenderSystem.enableCull();
      var type = CreatureRenderer.bivalveSurface(name, texture);
      var cull = (RenderStateShard) field(field(type, "state"), "cullState");
      cull.setupRenderState();
      assertEquals(
          name.equals("body") || name.equals("face"), GL11.glIsEnabled(GL11.GL_CULL_FACE), name);
      cull.clearRenderState();
    }
  }

  @Test
  void textureStateIsCachedAndReloadInvalidatesIt() {
    var id = ResourceLocation.parse("taremon_shores:textures/entity/test.png");
    var first = CreatureTranslucency.skin(id);
    assertSame(first, CreatureTranslucency.skin(id));
    CreatureTranslucency.clearCache();
    assertNotSame(first, CreatureTranslucency.skin(id));
  }
}
