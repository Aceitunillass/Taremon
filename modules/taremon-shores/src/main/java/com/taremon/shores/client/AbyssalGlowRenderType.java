package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;

/** Self-emission is visible through dark water; terrain still depth-occludes it.
 * Cached per atlas, one existing emission pass, no dynamic world lights. */
public final class AbyssalGlowRenderType extends RenderType {
  public static ShaderInstance shader;
  private static final java.util.function.Function<ResourceLocation, RenderType> TYPES =
      net.minecraft.Util.memoize(
          texture ->
              create(
                  "taremon_abyssal_glow",
                  DefaultVertexFormat.NEW_ENTITY,
                  VertexFormat.Mode.QUADS,
                  1536,
                  false,
                  true,
                  CompositeState.builder()
                      .setShaderState(new ShaderStateShard(() -> shader))
                      .setTextureState(new TextureStateShard(texture, false, false))
                      .setTransparencyState(ADDITIVE_TRANSPARENCY)
                      .setCullState(NO_CULL)
                      .setDepthTestState(LEQUAL_DEPTH_TEST)
                      .setWriteMaskState(COLOR_WRITE)
                      .createCompositeState(false)));

  public static RenderType of(ResourceLocation texture) {
    return TYPES.apply(texture);
  }

  private AbyssalGlowRenderType() {
    super(
        "taremon_abyssal_glow",
        DefaultVertexFormat.NEW_ENTITY,
        VertexFormat.Mode.QUADS,
        1536,
        false,
        true,
        () -> {},
        () -> {});
  }
}
