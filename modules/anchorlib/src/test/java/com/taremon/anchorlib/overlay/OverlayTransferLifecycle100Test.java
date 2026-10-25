package com.taremon.anchorlib.overlay;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class OverlayTransferLifecycle100Test {
  @SuppressWarnings("unchecked")
  @Test void disconnectionRetiresOnlyItsPendingBytesAndShutdownRetiresAll() throws Exception {
    var field = OverlayNetwork.class.getDeclaredField("sending");
    field.setAccessible(true);
    var transfers = (Map<UUID, ArrayDeque<OverlayFragments.Part>>) field.get(null);
    OverlayNetwork.clearServerTransfers();
    try {
      var first = UUID.randomUUID();
      var second = UUID.randomUUID();
      byte[] bytes = new byte[OverlayFragments.CHUNK + 1];
      new Random(100).nextBytes(bytes);
      transfers.put(first, new ArrayDeque<>(OverlayFragments.split(bytes, UUID.randomUUID())));
      transfers.put(second, new ArrayDeque<>(OverlayFragments.split(bytes, UUID.randomUUID())));
      var remaining = transfers.get(second);
      OverlayNetwork.logout(first);
      OverlayNetwork.logout(first);
      assertFalse(transfers.containsKey(first));
      assertSame(remaining, transfers.get(second));
      assertEquals(2, remaining.size());
      OverlayNetwork.clearServerTransfers();
      OverlayNetwork.clearServerTransfers();
      assertTrue(transfers.isEmpty());
    } finally {
      OverlayNetwork.clearServerTransfers();
    }
  }
}
