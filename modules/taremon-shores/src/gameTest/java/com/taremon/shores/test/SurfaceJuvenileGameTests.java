package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.reef.ReefEchinodermEntity;
import com.taremon.shores.fauna.FaunaMorph;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

@GameTestHolder("taremon_surfaces_qa")
@PrefixGameTestTemplate(false)
public final class SurfaceJuvenileGameTests {
  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 40)
  public static void
      opalescentReefJuvenileSwimsConsumesPaidZooAndWaitsForDevelopmentBeforeSettlement(
          GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var l = h.getLevel();
    var e =
        (ReefEchinodermEntity) ShoreContent.FAUNA.get(FaunaMorph.REEF_ECHINODERM).get().create(l);
    e.ecosystemId = a.id;
    e.born(e.genetics.genome(), null, null, .04);
    e.setPos(Vec3.atBottomCenterOf(a.pos).add(0, 1, 0));
    l.addFreshEntity(e);
    a.participants.register(e);
    var c = Reef327GameTests.cell(h, a, e);
    c.zoo = 3;
    c.oxygen = 2;
    c.known = c.aquatic = true;
    Reef327GameTests.field(e, "cell", c);
    h.assertTrue(
        e.mobile() && !e.settle(l, a.pos.below(), Direction.UP),
        "Newborn remains mobile rather than immediately becoming a fixed adult branch");
    var before = e.position();
    Reef327GameTests.field(e, "action", "EXPLORE");
    Reef327GameTests.field(e, "destination", before.add(.75, 0, 0));
    for (int i = 0; i < 20; i++) Reef327GameTests.call(e, "steer", new Class[] {double.class}, 1);
    h.assertTrue(
        e.position().distanceToSqr(before) > .01,
        "Actual production swimming changes the larva's position");
    // Put the tentacle capture point in the same loaded cell, then run real feeding.
    e.setPos(before);
    double zoo = c.zoo;
    Reef327GameTests.field(e, "action", "FEED");
    Reef327GameTests.call(
        e,
        "execute",
        new Class[] {com.taremon.shores.ecology.EcosystemData.Anchor.class, double.class},
        a,
        40.);
    h.assertTrue(
        c.zoo < zoo && e.inspectFields().get("Food consumed").getAsDouble() > 0,
        "Tentacle feeding debits actual zooplankton");
    var tag = e.saveWithoutId(new net.minecraft.nbt.CompoundTag());
    var copy =
        (ReefEchinodermEntity) ShoreContent.FAUNA.get(FaunaMorph.REEF_ECHINODERM).get().create(l);
    copy.load(tag);
    h.assertTrue(
        copy.baby() && copy.mobile() && !copy.settled(), "Pelagic newborn state survives saving");
    e.discard();
    Reef327GameTests.done(h, a);
  }
}
