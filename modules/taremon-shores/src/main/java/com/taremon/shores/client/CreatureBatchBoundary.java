package com.taremon.shores.client;

import com.taremon.shores.mixin.BufferSourcePendingAccess;
import java.util.Map;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;

/** Preserve every entity boundary. Skip the fixed-buffer walk only after all buffers are empty. */
final class CreatureBatchBoundary {
  private CreatureBatchBoundary() {}

  /** @return whether the full vanilla endBatch path was necessary. */
  static boolean finish(MultiBufferSource.BufferSource source) {
    // A third-party subclass can give endBatch additional meaning. Keep its original contract.
    if (source.getClass() == MultiBufferSource.BufferSource.class
        && source instanceof BufferSourcePendingAccess access)
      return finishKnown(source, access.shores$pendingBuilders());
    source.endBatch();
    return true;
  }

  static boolean finishKnown(MultiBufferSource.BufferSource source, Map<RenderType, BufferBuilder> pending) {
    // This is also the FIRST operation of vanilla endBatch. Keep its upload/sort/draw intact.
    source.endLastBatch();
    if (pending.isEmpty()) return false;
    // Pending fixed layers still go through vanilla, in the ORIGINAL fixed-buffer order.
    source.endBatch();
    return true;
  }
}
