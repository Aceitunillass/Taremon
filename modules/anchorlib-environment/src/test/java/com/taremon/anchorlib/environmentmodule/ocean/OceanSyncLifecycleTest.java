package com.taremon.anchorlib.environmentmodule.ocean;

import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class OceanSyncLifecycleTest {
  private static final UUID PLAYER = new UUID(1, 2), OTHER = new UUID(3, 4);
  private static final UUID ANCHOR = new UUID(5, 6), SECOND = new UUID(7, 8);
  private static final OceanNetwork.Sent FRAME = new OceanNetwork.Sent(1, 2, 3, 1, 4, 5);
  @BeforeEach void populate() {
    OceanNetwork.clear();
    for (var p : List.of(PLAYER, OTHER))
      for (var d : List.of("minecraft:overworld", "minecraft:the_nether"))
        for (var a : List.of(ANCHOR, SECOND))
          OceanNetwork.sent.put(new OceanNetwork.Key(p, d, a), FRAME);
  }
  @AfterEach void clear() { OceanNetwork.clear(); }
  @Test void returningPlayerNeedsACompleteTidalSnapshotInEveryDimension() {
    OceanNetwork.forgetPlayer(PLAYER);
    assertEquals(4, OceanNetwork.sent.size());
    assertTrue(OceanNetwork.sent.keySet().stream().allMatch(k -> k.player().equals(OTHER)));
    OceanNetwork.forgetPlayer(PLAYER);
    assertEquals(4, OceanNetwork.sent.size());
  }
  @Test void levelUnloadRetiresOnlyItsDeltaBaselines() {
    OceanNetwork.forgetDimension("minecraft:overworld");
    assertEquals(4, OceanNetwork.sent.size());
    assertTrue(OceanNetwork.sent.keySet().stream().allMatch(k -> k.dimension().equals("minecraft:the_nether")));
  }
  @Test void anchorRemovalRetiresOnlyThatAnchorInThatDimension() {
    OceanNetwork.forgetAnchor("minecraft:overworld", ANCHOR);
    assertEquals(6, OceanNetwork.sent.size());
    assertFalse(OceanNetwork.sent.containsKey(new OceanNetwork.Key(PLAYER, "minecraft:overworld", ANCHOR)));
    assertTrue(OceanNetwork.sent.containsKey(new OceanNetwork.Key(PLAYER, "minecraft:the_nether", ANCHOR)));
  }
  @Test void serverRestartCannotRetainThePreviousSessionBaseline() {
    OceanNetwork.clear(); OceanNetwork.clear();
    assertTrue(OceanNetwork.sent.isEmpty());
  }
}
