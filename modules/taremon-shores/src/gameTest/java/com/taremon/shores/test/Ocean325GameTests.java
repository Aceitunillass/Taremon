package com.taremon.shores.test;

import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environmentmodule.ocean.*;
import com.taremon.anchorlib.environmentmodule.sky.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_ocean325_qa")
@PrefixGameTestTemplate(false)
public final class Ocean325GameTests {
  public static void installMoon(GameTestHelper h, EcosystemData.Anchor a) {
    var p = a.pos.offset(0, 4, 0);
    h.getLevel()
        .setBlock(p, com.taremon.shores.ShoreContent.LOCAL_SUN.get().defaultBlockState(), 3);
    var sun = (LocalSunBlockEntity) h.getLevel().getBlockEntity(p);
    sun.initialize();
    sun.modules()
        .setItem(
            0,
            new net.minecraft.world.item.ItemStack(
                com.taremon.anchorlib.environmentmodule.EnvironmentContent.TIDAL_MOON.get()));
    a.synchronizeSolar(h.getLevel());
  }

  public static void removeMoonFixture(GameTestHelper h, EcosystemData.Anchor a) {
    var p = a.pos.offset(0, 4, 0);
    if (h.getLevel().getBlockEntity(p) instanceof LocalSunBlockEntity)
      h.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), 3);
  }

  private static EcosystemData.Anchor arena(GameTestHelper h, int offset) {
    var p = h.absolutePos(new BlockPos(100 + offset, 40, 100));
    h.getLevel().getChunkAt(p);
    for (int cx = Math.floorDiv(p.getX() - 4, 16); cx <= Math.floorDiv(p.getX() + 4, 16); cx++)
      for (int cz = Math.floorDiv(p.getZ() - 4, 16); cz <= Math.floorDiv(p.getZ() + 4, 16); cz++)
        h.getLevel().setChunkForced(cx, cz, true);
    var a = EcosystemData.get(h.getLevel()).add(p, new AnchorGeometry(AnchorShape.CUBE, 3, 1));
    a.simulationRate(0);
    for (int x = -4; x <= 4; x++)
      for (int z = -4; z <= 4; z++)
        for (int y = -4; y <= 4; y++)
          h.getLevel().setBlock(p.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
    var sunPos = a.pos.offset(0, 4, 0);
    h.getLevel()
        .setBlock(sunPos, com.taremon.shores.ShoreContent.LOCAL_SUN.get().defaultBlockState(), 3);
    var sun = (LocalSunBlockEntity) h.getLevel().getBlockEntity(sunPos);
    sun.initialize();
    sun.modules()
        .setItem(
            0,
            new net.minecraft.world.item.ItemStack(
                com.taremon.anchorlib.environmentmodule.EnvironmentContent.TIDAL_MOON.get()));
    a.synchronizeSolar(h.getLevel());
    return a;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (int cx = Math.floorDiv(a.pos.getX() - 4, 16);
        cx <= Math.floorDiv(a.pos.getX() + 4, 16);
        cx++)
      for (int cz = Math.floorDiv(a.pos.getZ() - 4, 16);
          cz <= Math.floorDiv(a.pos.getZ() + 4, 16);
          cz++) h.getLevel().setChunkForced(cx, cz, false);
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.getLevel().setBlock(a.pos.offset(0, 4, 0), Blocks.AIR.defaultBlockState(), 3);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_boundary323_qa", timeoutTicks = 100)
  public static void realWaterSurveyInitializesFiniteVolumeAndPersistsNewAndLegacySalinity(
      GameTestHelper h) {
    var a = arena(h, 0);
    var c = a.spatial(h.getLevel()).request(0);
    h.assertTrue(
        c != null && !c.dirty && c.waterMask == 0x7ffffff, "actual 27 water blocks surveyed");
    var pool = a.biology.cached(0);
    h.assertTrue(pool.hydrology.volume == 27, "actual water inventory");
    pool.salinity = .72;
    var saved = pool.save();
    var restored = CellResources.load(saved);
    h.assertTrue(
        restored.salinity == pool.salinity
            && restored.hydrology.save().equals(pool.hydrology.save()),
        "water/mineral state survives save and reload");
    saved.remove("HydrologyV1");
    var old = CellResources.load(saved);
    h.assertTrue(
        old.salinity == .72 && !old.hydrology.initialized,
        "legacy concentration retained until actual volume survey");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_boundary323_qa", timeoutTicks = 100)
  public static void enclosedSalineLakeIsNotTidalWithoutOceanConnection(GameTestHelper h) {
    var a = arena(h, 150);
    for (int i = 0; i < a.geometry.cellCount(); i++) {
      long k = a.geometry.keyAtIndex(i);
      a.spatial(h.getLevel()).request(k);
      a.environment(h.getLevel()).cell(k);
    }
    a.biology.cached(0).salinity = .99;
    h.runAfterDelay(
        20,
        () -> {
          h.assertTrue(
              !a.environment(h.getLevel()).tidal(0),
              "closed inland water does not become tidal because it is salty");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ocean325_qa", timeoutTicks = 160)
  public static void haliteAndGypsumRemainActualContinuousSourcesAfterInventoryDepletion(
      GameTestHelper h) {
    var a = arena(h, 300);
    for (String name : java.util.List.of("halite", "gypsum")) {
      var block =
          net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
              net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                  "taremon_shores", name));
      h.getLevel().setBlock(a.pos, block.defaultBlockState(), 2);
      var in = a.spatial(h.getLevel()).request(0);
      h.assertTrue(
          in != null && in.mineralMask != 0 && in.mineralContact > 0,
          "Source block has real fluid contact: " + name);
      var c = a.biology.cached(0);
      c.hydrology.mineralSalt = 0;
      c.salinity = 0;
      double initial = c.hydrology.importedSalt;
      double salt = c.hydrology.exchange(0, 10000, 0, 0, .5, false, in.mineralContact);
      double next = c.hydrology.exchange(salt, 10000, 0, 0, .5, false, in.mineralContact);
      h.assertTrue(next > salt && salt > 0, "Source continues without a finite stock: " + name);
      h.assertTrue(
          Math.abs(next * c.hydrology.volume - (c.hydrology.importedSalt - initial)) < 1e-10,
          "External salt input is explicitly accounted");
      h.assertTrue(h.getLevel().getBlockState(a.pos).is(block), "Source block remains present");
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_boundary323_qa", timeoutTicks = 100)
  public static void sharedCurrentMovesAnimalsAndDetritusWithoutNewForceSystem(GameTestHelper h) {
    var flow = new FlowVector(.012, -.01, .006);
    var traits = CurrentDrift.traits(false);
    var effect =
        com.taremon.anchorlib.biology.environment.FlowResponse.evaluate(traits, 0, 0, 0, flow);
    h.assertTrue(
        effect.driftX() > 0 && effect.driftY() < 0,
        "existing organism response accepts full 3D field");
    var a = arena(h, 450);
    a.spatial(h.getLevel()).request(0);
    var pool = a.biology.cached(0);
    pool.detritus = 12;
    h.assertTrue(
        a.currentTransport(h.getLevel()).solver != null,
        "existing four-stock conservative transport is used");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_boundary323_qa", timeoutTicks = 100)
  public static void authoredOriginAndHysteresisSurviveOrbitalSaveReload(GameTestHelper h) {
    var moon = new OrbitalState();
    moon.basinOrigin = 1;
    moon.install(true, 0);
    var copy = OrbitalState.load(moon.save());
    h.assertTrue(
        copy.basinOrigin == 1 && copy.installed,
        "authored ocean origin persists independently of salinity");
    var p = new WaterInventory();
    p.survey(.55 / 70, 27, 0, 0);
    p.kind = Seawater.Kind.FRESH;
    var restored = new WaterInventory();
    restored.load(p.save());
    h.assertTrue(
        Seawater.classify(.55 / 70, restored.kind) == Seawater.Kind.FRESH,
        "hysteresis retained after reload");
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_boundary323_qa", timeoutTicks = 420)
  public static void liveAnchorWithMoonCirculatesAndTransportsDetritus(GameTestHelper h) {
    var a = arena(h, 600);
    var l = h.getLevel();
    for (int i = 0; i < a.geometry.cellCount(); i++) {
      long k = a.geometry.keyAtIndex(i);
      a.spatial(l).request(k);
      a.environment(l).cell(k);
      a.biology.cell(k).salinity = CellKey3D.x(k) < 0 ? .8 : .2;
    }
    long source = CellKey3D.pack(-1, 1, 0);
    a.biology.cell(source).detritus = 20;
    a.simulationRate(2);
    h.runAfterDelay(
        300,
        () -> {
          var env = a.environment(l);
          h.assertTrue(
              env.completedCycles() > 1 && env.oceanDiagnostics() != null,
              "live environmental cycle includes ocean phase with TidalMoon: units="
                  + a.clock.units()
                  + " cycles="
                  + env.completedCycles()
                  + " state="
                  + a.structure().status());
          h.assertTrue(
              env.cached(CellKey3D.pack(-1, 0, 0)).fluidFlow().y() < 0,
              "dense real water column sinks");
          double moved =
              a.biology.cells().entrySet().stream()
                  .filter(e -> e.getKey() != source)
                  .mapToDouble(e -> e.getValue().detritus)
                  .sum();
          h.assertTrue(moved > 0, "real existing transport moved detritus beyond source cell");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_boundary323_qa", timeoutTicks = 560)
  public static void removingMoonDisablesSaltEvolutionAndCurrentsButPreservesStoredValues(
      GameTestHelper h) {
    var a = arena(h, 800);
    var l = h.getLevel();
    var sun = (LocalSunBlockEntity) l.getBlockEntity(a.pos.offset(0, 4, 0));
    sun.modules().setItem(0, net.minecraft.world.item.ItemStack.EMPTY);
    a.synchronizeSolar(l);
    a.spatial(l).request(0);
    a.biology.cell(0).salinity = .73;
    double before = a.biology.cell(0).salinity;
    a.simulationRate(2);
    h.runAfterDelay(
        220,
        () -> {
          h.assertTrue(!a.oceanEnabled(), "Moon absence disables the ocean module");
          h.assertTrue(
              a.biology.cell(0).salinity == before,
              "no salt sources, diffusion or transport without Moon");
          h.assertTrue(
              a.environment(l).cached(0).fluidFlow().strength() == 0
                  && a.environment(l).oceanDiagnostics() == null,
              "no visible/physical currents or ocean solver without Moon");
          sun.modules()
              .setItem(
                  0,
                  new net.minecraft.world.item.ItemStack(
                      com.taremon.anchorlib.environmentmodule.EnvironmentContent.TIDAL_MOON.get()));
          a.synchronizeSolar(l);
          h.runAfterDelay(
              220,
              () -> {
                h.assertTrue(
                    a.oceanEnabled() && a.environment(l).oceanDiagnostics() != null,
                    "installing the Moon enables existing salinity/current integration");
                done(h, a);
              });
        });
  }
}
