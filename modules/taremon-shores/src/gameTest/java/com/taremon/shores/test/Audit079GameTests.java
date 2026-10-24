package com.taremon.shores.test;

import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_audit079_qa")
@PrefixGameTestTemplate(false)
public final class Audit079GameTests {
  @GameTest(template = "empty", timeoutTicks = 30)
  public static void followerCancellationReleasesBothSceneActors(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var pos = Coordinated019GameTests.center(a);
    var owner = Coordinated019GameTests.whale(h, a, pos.add(0, 1, 0));
    var peer = Coordinated019GameTests.whale(h, a, pos.add(2, 1, 0));
    h.assertTrue(
        CoordinatedScene.begin(CoordinatedScene.Kind.WHALE_TOUCH, owner, peer, null),
        "Valid two actor scene begins");
    peer.setPos(peer.position().add(30, 0, 0));
    peer.scene().tick(peer, 1);
    h.assertTrue(
        !peer.scene().active() && !owner.scene().active(),
        "Follower cancellation releases both ends immediately");
    h.assertTrue(
        peer.sceneVisual().isEmpty() && owner.sceneVisual().isEmpty(),
        "Both visual reservations cleared");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void sceneCannotReserveAPropFromAnotherAnchor(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var pos = Coordinated019GameTests.center(a);
    var murex = Coordinated019GameTests.creature(h, a, ShoreMorph.MUREX, pos);
    var clam = Coordinated019GameTests.creature(h, a, ShoreMorph.CLAM, pos.add(1, 0, 0));
    var prop = Coordinated019GameTests.shell(h, a, pos.add(1, 0, 0));
    Reef327GameTests.field(prop, "ecosystemId", new java.util.UUID(79, 999));
    h.assertTrue(
        !CoordinatedScene.begin(CoordinatedScene.Kind.MUREX_DRILL, murex, clam, prop),
        "A foreign ecosystem prop cannot be reserved even when actors match");
    h.assertTrue(
        !murex.scene().active() && !clam.scene().active(), "Rejection leaves actors unreserved");
    Reef327GameTests.done(h, a);
  }
}
