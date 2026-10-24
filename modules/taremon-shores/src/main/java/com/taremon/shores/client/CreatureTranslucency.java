package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;

/** Back-to-front skins drawn after opaque anatomy, retaining depth against later water passes. */
public final class CreatureTranslucency extends RenderType {
  private static final java.util.Map<ResourceLocation, RenderType> TYPES =
      new java.util.HashMap<>();

  private static final java.util.Map<ResourceLocation, RenderType> CULLED =
      new java.util.HashMap<>();

  private static final java.util.Set<RenderType> SKINS =
      java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

  public static RenderType skin(ResourceLocation texture) {
    var type = TYPES.computeIfAbsent(texture, t -> createSkin(t, false));
    SKINS.add(type);
    return type;
  }

  /** Authored front/back UV planes must render one facing surface, not both coincident quads. */
  public static RenderType culledSkin(ResourceLocation texture) {
    var type = CULLED.computeIfAbsent(texture, t -> createSkin(t, true));
    SKINS.add(type);
    return type;
  }

  private static RenderType createSkin(ResourceLocation texture, boolean culled) {
    return create(
        culled ? "taremon_creature_skin_culled" : "taremon_creature_skin",
        DefaultVertexFormat.NEW_ENTITY,
        VertexFormat.Mode.QUADS,
        1536,
        true,
        true,
        CompositeState.builder()
            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
            .setTextureState(new TextureStateShard(texture, false, false))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setCullState(culled ? CULL : NO_CULL)
            .setLightmapState(LIGHTMAP)
            .setOverlayState(OVERLAY)
            .setDepthTestState(LEQUAL_DEPTH_TEST)
            .setWriteMaskState(COLOR_DEPTH_WRITE)
            .createCompositeState(true));
  }

  public static boolean isSkin(RenderType type) {
    return SKINS.contains(type);
  }

  public static void clearCache() {
    SKINS.clear();
    TYPES.clear();
    CULLED.clear();
  }

  private CreatureTranslucency() {
    super(
        "taremon_creature_skin",
        DefaultVertexFormat.NEW_ENTITY,
        VertexFormat.Mode.QUADS,
        1536,
        true,
        true,
        () -> {},
        () -> {});
  }
}
