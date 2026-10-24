package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.inspection.*;
import com.taremon.shores.entity.*;
import com.taremon.anchorlib.inspection.workspace.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.core.BlockPos;
import java.util.*;

@GameTestHolder("taremon_inspector062_qa")
@PrefixGameTestTemplate(false)
public final class Inspector062GameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var a =
        EcosystemData.get(h.getLevel())
            .add(
                h.absolutePos(new BlockPos(32, 20, 32)),
                com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    return a;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_inspector062_qa", timeoutTicks = 40)
  public static void spongeUsesPhysiologicalScaleWithoutChangingRawStress(GameTestHelper h) {
    var a = arena(h);
    var e = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(e);
    e.cycle.stress = 1200;
    e.cycle.biomass = 80;
    e.cycleStats(750, 600, 400);
    var f = ShoreWorkspace.overview(h.getLevel(), a, e.getUUID()).getAsJsonObject("fields");
    h.assertTrue(
        f.get("Health").getAsDouble() == .5
            && f.get("Hunger").getAsDouble() == .75
            && f.get("Energy").getAsDouble() == .6,
        "Correct existing physiological scales");
    h.assertTrue(
        e.cycle.stress == 1200 && e.cycle.biomass == 80, "Presentation cannot mutate ecology");
    h.assertTrue(
        f.get("Biomass availability").getAsDouble() < 1,
        "Unbounded mass presented as availability");
    e.discard();
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_inspector062_qa", timeoutTicks = 40)
  public static void repairsTheLarvaAndCarcassSubjectCases(GameTestHelper h) {
    var a = arena(h);
    for (var type : List.of(ShoreContent.FAUNA_LARVA.get(), ShoreContent.CARCASS.get())) {
      var e = type.create(h.getLevel());
      e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
      h.getLevel().addFreshEntity(e);
      a.observations.subjects.update(
          e.getUUID(),
          "Subject",
          InspectableSubject.Kind.ENTITY,
          true,
          true,
          e.getX(),
          e.getY(),
          e.getZ(),
          0);
      var root = ShoreWorkspace.overview(h.getLevel(), a, e.getUUID());
      h.assertTrue(
          !root.get("name").getAsString().contains("Subject"), "Real type replaces generic name");
      h.assertTrue(!root.getAsJsonObject("fields").isEmpty(), "Every supported entity has fields");
      h.assertTrue(
          a.observations.subjects.living().isEmpty(),
          "Neither larvae aggregate nor carcass counted as live animal");
      e.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_inspector062_qa", timeoutTicks = 40)
  public static void chartDenominatorsAndClickedFiltersAgree(GameTestHelper h) {
    var a = arena(h);
    var e = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setNoAi(true);
    e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(e);
    ShoreObservations.identify(a, e);
    var c = a.biology.cell(0);
    c.phyto = 50;
    c.zoo = 20;
    PlanktonColony.observe(h.getLevel(), a);
    var data = EcosystemDashboard.capture(h.getLevel(), a);
    h.assertTrue(
        data.get("observed").getAsInt() == 1 && data.get("cellPopulations").getAsInt() == 2,
        "Population cells separate from individual counts");
    for (var chart : data.getAsJsonArray("charts")) {
      int total = 0;
      for (var v : chart.getAsJsonObject().getAsJsonArray("slices")) {
        var row = v.getAsJsonObject();
        total += row.get("count").getAsInt();
        var page =
            ShoreWorkspace.section(
                    h.getLevel(),
                    a,
                    a.id,
                    true,
                    "individuals",
                    0,
                    0,
                    row.get("filter").getAsString(),
                    "",
                    0,
                    List.of())
                .ui();
        h.assertTrue(
            page.get("total").getAsInt() == row.get("count").getAsInt(),
            "Clickable category matches subjects");
      }
      h.assertTrue(total == 1, "Complete non-overlapping denominator");
    }
    e.discard();
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_inspector062_qa", timeoutTicks = 40)
  public static void remoteLinkRequiresMatchingHeldClock(GameTestHelper h) throws Exception {
    var a = arena(h);
    var p = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
    var old = p.getMainHandItem();
    var off = p.getOffhandItem();
    var pos = p.position();
    try {
      var stack = new net.minecraft.world.item.ItemStack(ShoreContent.FIELD_CLOCK.get());
      FieldClockItem.bind(stack, h.getLevel(), a);
      p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
      p.setItemInHand(
          net.minecraft.world.InteractionHand.OFF_HAND, net.minecraft.world.item.ItemStack.EMPTY);
      p.setPos(a.pos.getX() + 1024, a.pos.getY(), a.pos.getZ());
      var type = Class.forName("com.taremon.shores.network.InspectorNetwork$Subscription");
      var ctor =
          type.getDeclaredConstructor(UUID.class, net.minecraft.server.level.ServerPlayer.class);
      ctor.setAccessible(true);
      var sub = ctor.newInstance(a.id, p);
      var remote = type.getDeclaredField("remote");
      remote.setAccessible(true);
      remote.setBoolean(sub, true);
      var method =
          com.taremon.shores.network.InspectorNetwork.class.getDeclaredMethod(
              "remoteAccess", net.minecraft.server.level.ServerPlayer.class, type);
      method.setAccessible(true);
      h.assertTrue((boolean) method.invoke(null, p, sub), "Bound clock works beyond regular range");
      h.assertTrue(
          !FieldClockItem.linked(p, UUID.randomUUID()), "No access to an arbitrary Anchor");
      p.setItemInHand(
          net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
      h.assertTrue(!(boolean) method.invoke(null, p, sub), "Removing clock revokes access");
    } finally {
      p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, old);
      p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, off);
      p.setPos(pos);
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_inspector062_qa", timeoutTicks = 40)
  public static void clockSharesAnchorPhaseAndPause(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    TerrainFixture.ready(h.getLevel(), a);
    TerrainFixture.moon(h.getLevel(), a);
    a.clock.restore(4, 8000);
    var stack = new net.minecraft.world.item.ItemStack(ShoreContent.FIELD_CLOCK.get());
    FieldClockItem.bind(stack, h.getLevel(), a);
    var t = FieldClockItem.data(stack);
    h.assertTrue(
        t.getDouble("ClockProgress") == a.solar().state().dayProgress()
            && t.getDouble("ClockSpeed") == 2,
        "Anchor phase and rate, not vanilla time");
    a.simulationRate(0);
    FieldClockItem.bind(stack, h.getLevel(), a);
    h.assertTrue(FieldClockItem.data(stack).getDouble("ClockSpeed") == 0, "Pause stops clock");
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_inspector062_qa", timeoutTicks = 40)
  public static void climateRecordsSurviveRealAnchorSerialization(GameTestHelper h)
      throws Exception {
    var a = arena(h);
    h.assertTrue(a.climateHistory.window(1000, 0, 96).isEmpty(), "No invented past");
    a.climateWaterKey = 45L;
    a.climateHistory.sample(100, Map.of("Temperature", .6, "Water level (Y)", 104.25));
    a.climateHistory.sample(200, Map.of("Temperature", .7, "Water level (Y)", 104.5));
    var store = EcosystemData.get(h.getLevel());
    var nbt = store.save(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess());
    var load =
        EcosystemData.class.getDeclaredMethod(
            "load",
            net.minecraft.nbt.CompoundTag.class,
            net.minecraft.core.HolderLookup.Provider.class);
    load.setAccessible(true);
    var copy = (EcosystemData) load.invoke(null, nbt, h.getLevel().registryAccess());
    var rows = copy.anchors.get(a.id).climateHistory.window(200, 0, 96);
    h.assertTrue(
        copy.anchors.get(a.id).climateWaterKey == 45L
            && rows.size() == 2
            && rows.get(1).values().get("Water level (Y)") == 104.5,
        "Exact records in saved Anchor");
    done(h, a);
  }
}
