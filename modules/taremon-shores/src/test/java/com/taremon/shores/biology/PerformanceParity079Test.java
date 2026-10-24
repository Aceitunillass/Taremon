package com.taremon.shores.biology;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Membership-cache regressions; no economics, cursor ordering or lifecycle rules change. */
class PerformanceParity079Test {
  private static SessileOrganism ready(BiologyStore store) {
    var o = store.spawn(0, SessileOrganism.Kind.CORAL);
    assertNotNull(o);
    o.maturity = 1;
    o.biomass = 6;
    o.reproductionProgress = 6000;
    return o;
  }

  @Test
  void propaguleSnapshotIsStableUntilMembershipChangesAndPreservesInsertionOrder() {
    var store = new BiologyStore(new UUID(0, 79));
    var p1 = store.release(ready(store), 0, .5, .5, .5, 10);
    assertNotNull(p1);
    var first = store.propaguleSnapshot();
    assertSame(first, store.propaguleSnapshot());
    assertEquals(List.of(p1), first);

    // Motion mutates the propagule itself, not membership of its ordered cohort.
    p1.x += .25;
    assertSame(first, store.propaguleSnapshot());
    assertSame(p1, store.propaguleSnapshot().getFirst());

    var p2 = store.release(ready(store), 0, 1, .5, .5, 10);
    assertNotNull(p2);
    var second = store.propaguleSnapshot();
    assertNotSame(first, second);
    assertEquals(List.of(p1, p2), second);
    assertEquals(List.of(p1), first); // Original iteration remains isolated from additions.
    assertThrows(UnsupportedOperationException.class, () -> second.remove(p2));

    assertTrue(store.expire(p1));
    assertEquals(List.of(p2), store.propaguleSnapshot());
    assertEquals(List.of(p1, p2), second); // Original iteration also survives removal.
  }

  @Test
  void algaeMotionReusesSnapshotButLandingAndReattachmentInvalidateMembership() {
    var store = new BiologyStore(new UUID(0, 80));
    var alga = store.spawn(0, SessileOrganism.Kind.MACROALGAE);
    assertNotNull(alga);
    store.attachSkin(alga, null, "");
    var falling = store.mobileSkin();
    assertEquals(List.of(alga), falling);
    assertSame(falling, store.mobileSkin());

    alga.y -= .01;
    assertSame(falling, store.mobileSkin());
    store.skinLanded(alga);
    assertTrue(store.mobileSkin().isEmpty());
    assertEquals(List.of(alga), falling);

    store.attachSkin(alga, null, "");
    var resumed = store.mobileSkin();
    assertEquals(List.of(alga), resumed);
    assertNotSame(falling, resumed);
  }

  @Test
  void loadDoesNotRetainThePreviousWorldsTransientSnapshots() {
    var store = new BiologyStore(new UUID(0, 81));
    var p = store.release(ready(store), 0, .5, .5, .5, 10);
    assertNotNull(p);
    var before = store.propaguleSnapshot();
    var saved = store.save();
    store.load(saved, 10);
    assertEquals(1, store.propaguleSnapshot().size());
    assertNotSame(before, store.propaguleSnapshot());
    assertEquals(p.id, store.propaguleSnapshot().getFirst().id);
  }
}
