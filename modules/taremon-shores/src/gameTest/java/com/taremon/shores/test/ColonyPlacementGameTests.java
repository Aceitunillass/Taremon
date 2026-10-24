package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.inspection.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_rework")
@PrefixGameTestTemplate(false)
public final class ColonyPlacementGameTests {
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
    for (var id : List.copyOf(a.spongeColonies)) {
      var e = h.getLevel().getEntity(id);
      if (e != null) e.discard();
    }
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 40)
  public static void sandFloorOutsideCellAcceptsExactTopFace(GameTestHelper h) {
    var a = arena(h);
    var floor = a.pos.below(2);
    h.getLevel().setBlock(floor, Blocks.SAND.defaultBlockState(), 2);
    h.getLevel().setBlock(floor.above(), Blocks.WATER.defaultBlockState(), 2);
    h.assertTrue(
        BiologySpawnItem.introduceOn(h.getLevel(), floor, Direction.UP, "macroalgae"),
        "Sand support outside water cell is eligible");
    var o = a.biology.organisms().iterator().next();
    h.assertTrue(
        o.support == floor.asLong()
            && o.target == floor.above().asLong()
            && o.face == Direction.UP.ordinal()
            && Math.abs(o.y + 1) < 1e-8,
        "Exact clicked face and rooted collision surface");
    a.spatial(h.getLevel()).invalidate(floor);
    h.assertTrue(
        a.spatial(h.getLevel()).cached(o.cellKey).dirty,
        "Changing exterior substrate invalidates target cell");
    h.getLevel().setBlock(floor, Blocks.AIR.defaultBlockState(), 2);
    a.spatial(h.getLevel()).request(o.cellKey);
    h.assertTrue(!o.attachmentValid, "Removed support cannot remain valid");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 40)
  public static void clickedSideIsNeverReplacedByAnotherFreeSupport(GameTestHelper h) {
    var a = arena(h);
    var wall = a.pos.offset(-1, 0, 0);
    h.getLevel().setBlock(wall, Blocks.ANDESITE.defaultBlockState(), 2);
    h.getLevel().setBlock(wall.east(), Blocks.WATER.defaultBlockState(), 2);
    var floor = a.pos.below(2);
    h.getLevel().setBlock(floor, Blocks.SAND.defaultBlockState(), 2);
    h.getLevel().setBlock(floor.above(), Blocks.WATER.defaultBlockState(), 2);
    h.assertTrue(
        BiologySpawnItem.introduceOn(h.getLevel(), wall, Direction.EAST, "coral"),
        "Clicked vertical face eligible");
    var o = a.biology.organisms().iterator().next();
    h.assertTrue(
        o.face == Direction.EAST.ordinal() && o.support == wall.asLong() && Math.abs(o.x) < 1e-8,
        "Clicked side preserved despite other free supports");
    h.assertTrue(
        BiologySpawnItem.introduceOn(h.getLevel(), floor, Direction.UP, "macroalgae"),
        "Independent sand top accepted");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 40)
  public static void coloniesContainFiveLivingKindsAndOpenRealPlankton(GameTestHelper h) {
    var a = arena(h);
    var floor = a.pos.below(2);
    for (int x = 0; x < 3; x++) {
      h.getLevel().setBlock(floor.offset(x, 0, 0), Blocks.SAND.defaultBlockState(), 2);
      h.getLevel().setBlock(floor.offset(x, 1, 0), Blocks.WATER.defaultBlockState(), 2);
    }
    h.assertTrue(
        BiologySpawnItem.introduceOn(h.getLevel(), floor, Direction.UP, "macroalgae"),
        "Alga on sand");
    h.assertTrue(
        BiologySpawnItem.introduceOn(h.getLevel(), floor.east(), Direction.UP, "coral"),
        "Coral on sand");
    h.assertTrue(
        BiologySpawnItem.introduceOn(h.getLevel(), floor.east(2), Direction.UP, "boring_sponge"),
        "Sponge on sand");
    for (var id : a.spongeColonies) {
      var e = h.getLevel().getEntity(id);
      if (e != null) ShoreObservations.observe(h.getLevel(), a, e);
    }
    for (var o : a.biology.organisms()) ShoreObservations.observeColony(h.getLevel(), a, o);
    var c = a.biology.cell(0);
    c.phyto = 10;
    c.zoo = 5;
    c.detritus = 20;
    c.abiotic = 20;
    PlanktonColony.observe(h.getLevel(), a);
    var page =
        ShoreWorkspace.section(
                h.getLevel(), a, a.id, true, "individuals", 0, 0, "Colonies", "", 0, List.of())
            .ui()
            .getAsJsonArray("cards");
    h.assertTrue(page.size() == 5, "All five colony kinds; detritus/minerals excluded: " + page);
    h.assertTrue(
        a.observations.subjects.search("Animals", "").isEmpty(),
        "Cell populations never become animals");
    for (boolean zoo : new boolean[] {false, true}) {
      var id = BiomassInspection.aggregateId(a.id, 0, zoo);
      h.assertTrue(
          ShoreWorkspace.subject(h.getLevel(), a, id) instanceof PlanktonColony,
          "Opens existing aggregate");
      var fields = ShoreWorkspace.overview(h.getLevel(), a, id).getAsJsonObject("fields");
      h.assertTrue(
          fields.get("Biomass availability").getAsDouble() == CellResources.normalize(zoo ? 5 : 10)
              && c.amount(
                      zoo
                          ? CellResources.Resource.ZOOPLANKTON
                          : CellResources.Resource.PHYTOPLANKTON)
                  == (zoo ? 5 : 10)
              && fields.has("Happiness")
              && !fields.has("Health"),
          "Real biomass/stats; no invented HP");
    }
    c.phyto = 0;
    PlanktonColony.observe(h.getLevel(), a);
    h.assertTrue(
        a.observations.subjects.search("Colonies", "Phytoplankton").isEmpty(),
        "Empty migrated population leaves live list");
    done(h, a);
  }
}
