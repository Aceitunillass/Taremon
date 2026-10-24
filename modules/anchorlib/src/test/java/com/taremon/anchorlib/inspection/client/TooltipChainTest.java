package com.taremon.anchorlib.inspection.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TooltipChainTest {
  private final TooltipChain.Rect anchor = new TooltipChain.Rect(10, 10, 20, 10);

  @Test
  void pinRequiresDwell() {
    var c = new TooltipChain();
    c.hover(0, "a", anchor, 640, 400, 0);
    c.tick(15, 15, 2499);
    assertFalse(c.cards().getFirst().pinned);
    c.tick(15, 15, 2500);
    assertTrue(c.cards().getFirst().pinned);
  }

  @Test
  void childRequiresPinnedParent() {
    var c = new TooltipChain();
    c.hover(0, "a", anchor, 640, 400, 0);
    c.hover(1, "b", anchor, 640, 400, 0);
    assertEquals(1, c.cards().size());
    c.tick(15, 15, 2500);
    c.hover(1, "b", anchor, 640, 400, 2501);
    assertEquals(2, c.cards().size());
  }

  @Test
  void graceAllowsCrossingGap() {
    var c = new TooltipChain();
    c.hover(0, "a", anchor, 640, 400, 0);
    c.tick(0, 0, 239);
    assertEquals(1, c.cards().size());
    c.tick(0, 0, 241);
    assertTrue(c.cards().isEmpty());
  }

  @Test
  void descendantKeepsParent() {
    var c = new TooltipChain();
    c.hover(0, "a", anchor, 640, 400, 0);
    c.tick(15, 15, 2500);
    c.hover(1, "b", new TooltipChain.Rect(40, 40, 20, 10), 640, 400, 2501);
    var r = c.cards().get(1).rect;
    c.tick(r.x() + 2, r.y() + 2, 6000);
    assertEquals(2, c.cards().size());
    assertTrue(c.pop());
    assertEquals(1, c.cards().size());
  }

  @Test
  void replacedBranchAndScreenBounds() {
    var c = new TooltipChain();
    c.hover(0, "a", new TooltipChain.Rect(633, 392, 2, 2), 640, 400, 0);
    var r = c.cards().getFirst().rect;
    assertTrue(r.x() >= 0 && r.x() + r.width() <= 640);
    assertTrue(r.y() >= 0 && r.y() + r.height() <= 400);
    c.hover(0, "b", anchor, 640, 400, 1);
    assertEquals(1, c.cards().size());
    assertEquals("b", c.cards().getFirst().key);
  }

  @Test
  void depthIsBounded() {
    var c = new TooltipChain();
    for (int i = 0; i < 20; i++) {
      c.hover(i, "a" + i, anchor, 640, 400, i * 3000);
      c.tick(15, 15, i * 3000 + 2500);
    }
    assertEquals(TooltipChain.MAX_DEPTH, c.cards().size());
  }
}
