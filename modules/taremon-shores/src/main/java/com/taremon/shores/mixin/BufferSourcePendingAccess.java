package com.taremon.shores.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read-only access: no changes to vanilla buffer ownership, ordering or render state. */
@Mixin(MultiBufferSource.BufferSource.class)
public interface BufferSourcePendingAccess {
  @Accessor("startedBuilders")
  Map<RenderType, BufferBuilder> shores$pendingBuilders();
}
