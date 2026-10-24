package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.*;
import java.util.*;
import net.minecraft.client.renderer.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CreatureBatchBoundaryTest {
  static final class Source extends MultiBufferSource.BufferSource implements AutoCloseable {
    final ByteBufferBuilder allocation;
    final Map<RenderType, BufferBuilder> pending = new IdentityHashMap<>();
    final List<String> calls = new ArrayList<>();
    boolean sharedClears;
    Source() { this(new ByteBufferBuilder(128)); }
    private Source(ByteBufferBuilder b) { super(b, new LinkedHashMap<>()); allocation = b; }
    @Override public void endLastBatch() { calls.add("shared"); if (sharedClears) pending.clear(); }
    @Override public void endBatch() { calls.add("full"); pending.clear(); }
    public void close() { allocation.close(); }
  }

  @Test void anEmptyFixedSetDoesNotReceiveAnotherFullFlush() {
    try (var source = new Source()) {
      source.pending.put(null, null); source.sharedClears = true;
      assertFalse(CreatureBatchBoundary.finishKnown(source, source.pending));
      assertEquals(List.of("shared"), source.calls);
    }
  }

  @Test void fixedLayersKeepTheirVanillaFlushAfterTheSharedLayer() {
    try (var source = new Source()) {
      source.pending.put(null, null);
      assertTrue(CreatureBatchBoundary.finishKnown(source, source.pending));
      assertEquals(List.of("shared", "full"), source.calls);
      assertTrue(source.pending.isEmpty());
    }
  }

  @Test void aThirdPartySubclassKeepsItsOriginalEndBatchContract() {
    try (var source = new Source()) {
      assertTrue(CreatureBatchBoundary.finish(source));
      assertEquals(List.of("full"), source.calls);
    }
  }
}
