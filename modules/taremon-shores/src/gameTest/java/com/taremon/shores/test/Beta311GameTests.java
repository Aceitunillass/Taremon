package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.inspection.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.environment.CellKey3D;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_beta311_qa")
@PrefixGameTestTemplate(false)
public final class Beta311GameTests {
  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 80)
  public static void producersReceiveRealDebugLightAndTemperature(GameTestHelper h) {
    ProducerGameTests.canonicalDebugLightAndTemperatureReachProducers(h);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 40)
  public static void producerInspectorReadsRealPaidFlux(GameTestHelper h) {
    ProducerGameTests.actualInspectorReadsCachedFluxAndBleaching(h);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 40)
  public static void coralHabitatSupportStillUsesTheRealGrid(GameTestHelper h) {
    ProducerGameTests.coralEnrichesRealPhysicalSupport(h);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void jellyfishStrandingFallsFlattensPausesAndPersists(GameTestHelper h) {
    var a = arena(h, false);
    var l = h.getLevel();
    var e = ShoreContent.CNIDARIAN.get().create(l);
    e.genetics.set(Genome17.baseline());
    e.setPos(a.pos.getX() + .5, a.pos.getY() + 2, a.pos.getZ() + .5);
    e.initialize(a, CnidarianMorph.JELLYFISH, true);
    l.addFreshEntity(e);
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    a.clock.advance(l.getGameTime() + 1, true);
    Vec3 before = e.position();
    e.tick();
    h.assertTrue(
        e.getY() < before.y && e.stranding() > 0 && e.biologicalAction().equals("STRANDED"),
        "Real dry medusa falls and switches to side/squash presentation");
    double shallow = e.stranding();
    field(e, ModularBody.class, "dryExposure", 1190.);
    a.clock.advance(l.getGameTime() + 2, true);
    e.tick();
    h.assertTrue(
        e.stranding() > shallow && e.animationClip().equals("idle"),
        "Progressive compression cannot retain swimming animation");
    var copy = ShoreContent.CNIDARIAN.get().create(l);
    copy.load(e.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        copy.saveWithoutId(new CompoundTag()).getDouble("DryExposure") > 1190,
        "Dry exposure survives reload");
    a.simulationRate(0);
    double frozen = e.saveWithoutId(new CompoundTag()).getDouble("DryExposure");
    Vec3 stopped = e.position();
    e.tick();
    h.assertTrue(
        frozen == e.saveWithoutId(new CompoundTag()).getDouble("DryExposure")
            && stopped.equals(e.position()),
        "Pause stops drying and falling");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void localDisplaysFinishBeforeTheirCooldownCanCancelThem(GameTestHelper h) {
    var a = arena(h, false);
    var e = ShoreContent.GULL.get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(e);
    e.state("PREEN", "QA begun display");
    field(e, FlightBody.class, "intent", "PREEN");
    field(e, FlightBody.class, "age", 50L);
    e.decisionState().commitment =
        new com.taremon.anchorlib.ai.UtilityEngine.Commitment(
            "PREEN",
            com.taremon.anchorlib.ai.TargetKey.parse("block:" + e.blockPosition().asLong()),
            0,
            1);
    try {
      var f = FlightBody.class.getDeclaredField("actionCooldowns");
      f.setAccessible(true);
      ((Map<String, Long>) f.get(e)).put("PREEN", 1000L);
    } catch (Exception x) {
      throw new RuntimeException(x);
    }
    var choices =
        (List<com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate>)
            call(
                e,
                FlightBody.class,
                "senseGull",
                new Class[] {
                  net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class
                },
                h.getLevel(),
                a);
    h.assertTrue(
        choices.stream().anyMatch(c -> c.action().equals("PREEN") && c.allowed()),
        "Starting a cooldown cannot invalidate an ongoing preening display");
    h.assertTrue(!e.biologicalActionComplete(), "Display is incomplete at 50 local ticks");
    field(e, FlightBody.class, "age", 100L);
    h.assertTrue(e.biologicalActionComplete(), "Actual local presentation reaches its endpoint");
    done(h, a);
  }

  private static EcosystemData.Anchor arena(GameTestHelper h, boolean wet) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -4; x <= 4; x++)
      for (int z = -4; z <= 4; z++)
        for (int y = -1; y < 4; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z),
                  (y == -1 ? Blocks.SAND : wet ? Blocks.WATER : Blocks.AIR).defaultBlockState(),
                  2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    a.spatial(h.getLevel()).request(0);
    a.environment(h.getLevel()).cell(0);
    var c = a.biology.cell(0);
    c.oxygen = .8;
    c.phyto = c.zoo = c.detritus = c.abiotic = 100;
    return a;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var p : List.copyOf(a.participants.values()))
      if (p instanceof net.minecraft.world.entity.Entity e) e.discard();
    for (var e :
        h.getLevel()
            .getEntitiesOfClass(
                CarcassEntity.class, new net.minecraft.world.phys.AABB(a.pos).inflate(5)))
      e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  private static Object call(
      Object e, Class<?> cls, String name, Class<?>[] types, Object... args) {
    try {
      var m = cls.getDeclaredMethod(name, types);
      m.setAccessible(true);
      return m.invoke(e, args);
    } catch (Exception x) {
      throw new RuntimeException(x);
    }
  }

  private static void field(Object e, Class<?> cls, String name, Object v) {
    try {
      var f = cls.getDeclaredField(name);
      f.setAccessible(true);
      f.set(e, v);
    } catch (Exception x) {
      throw new RuntimeException(x);
    }
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void nullableJellyfishRouteCannotCrashInspectorOrDebugPages(GameTestHelper h) {
    var a = arena(h, true);
    var e = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    e.initialize(a, CnidarianMorph.JELLYFISH, true);
    h.getLevel().addFreshEntity(e);
    e.cycle.movementTarget = null;
    h.assertTrue(BroodInspection.supported(e), "Inspector target recognition is a type check");
    h.assertTrue(
        e.inspection().get("uuid").getAsString().equals(e.getUUID().toString()),
        "Real jellyfish inspector snapshot without server destination");
    h.assertTrue(
        e.movementDiagnostics().get("target").getAsString().isEmpty(),
        "Nullable routing target is safe");
    for (String section :
        List.of(
            "overview",
            "mind",
            "biology",
            "debug.ai",
            "debug.movement",
            "debug.biology",
            "debug.environment",
            "debug.actions"))
      ShoreWorkspace.section(
          h.getLevel(), a, e.getUUID(), false, section, 0, 0, "", "", 0, List.of());
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void landCrawlersMoveAndWaterOnlyHorseFallsWithoutWalking(GameTestHelper h) {
    var a = arena(h, false);
    for (var m : List.of(FaunaMorph.SHORE_CRAB, FaunaMorph.SEA_STAR, FaunaMorph.SEA_CUCUMBER))
      for (boolean baby : new boolean[] {false, true}) {
        var e = ShoreContent.FAUNA.get(m).get().create(h.getLevel());
        e.ecosystemId = a.id;
        e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
        h.getLevel().addFreshEntity(e);
        if (baby) e.born(Genome17.baseline(), null, null, .5);
        call(
            e,
            MetabolicBody.class,
            "setAction",
            new Class[] {String.class, String.class, String.class},
            "EXPLORE",
            "",
            "");
        field(e, MetabolicBody.class, "destination", e.position().add(1, 0, 0));
        Vec3 before = e.position();
        call(e, MetabolicBody.class, "steer", new Class[] {double.class}, 1);
        h.assertTrue(
            e.position().distanceToSqr(before) > 0 && !e.clip().equals("rest"),
            "Dry substrate locomotion and animation " + m + " baby=" + baby);
        e.discard();
      }
    for (var m :
        List.of(
            ShoreMorph.SEA_SLUG,
            ShoreMorph.TURBAN_SNAIL,
            ShoreMorph.CLAM,
            ShoreMorph.MUSSEL,
            ShoreMorph.OYSTER,
            ShoreMorph.URCHIN,
            ShoreMorph.RAZOR_LIMPET,
            ShoreMorph.MUREX,
            ShoreMorph.HERMIT_CRAB,
            ShoreMorph.CHONKY_SHRIMP)) {
      var e = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
      e.ecosystemId = a.id;
      e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
      h.getLevel().addFreshEntity(e);
      h.assertTrue(
          (boolean) call(e, ArticulatedBody.class, "canUseLand", new Class[] {}),
          "No species-specific water/air physical barrier " + m);
      e.setState(
          "EXPLORE_HABITAT",
          m.bivalve() ? "foot_walk" : m.guild == ShoreGuilds.GASTROPOD ? "crawl" : "walk",
          "QA");
      e.inspectionMove(e.position().add(.5, 0, 0));
      h.assertTrue(
          e.movementDiagnostics().get("routeActive").getAsBoolean(),
          "Real coastal land route " + m);
      e.getNavigation().tick();
      e.getMoveControl().tick();
      h.assertTrue(e.getSpeed() > 0, "Actual land controller moves " + m);
      e.discard();
    }
    var horse = ShoreContent.FAUNA.get(FaunaMorph.SEAHORSE).get().create(h.getLevel());
    horse.ecosystemId = a.id;
    horse.setPos(a.pos.getX() + .5, a.pos.getY() + 2, a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(horse);
    field(horse, MetabolicBody.class, "destination", horse.position().add(1, 0, 0));
    Vec3 before = horse.position();
    call(horse, MetabolicBody.class, "steer", new Class[] {double.class}, 1);
    h.assertTrue(
        horse.getX() == before.x && horse.getZ() == before.z, "Stranded horse cannot walk");
    call(horse, MetabolicBody.class, "physicalSupport", new Class[] {double.class}, 1);
    h.assertTrue(horse.getY() < before.y, "Horse falls under real gravity");
    horse.discard();
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void initiatedBurrowingFinishesAndShelllessClamRemainsBuried(GameTestHelper h) {
    var a = arena(h, true);
    var e = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(e);
    e.genetics.set(Genome17.baseline());
    e.energy = 900;
    e.hunger = 300;
    e.happiness = 800;
    e.setState("BURROWING", "burrow", "QA shellless refuge");
    e.runSharedDecision(a, e.simulationNow());
    h.assertTrue(
        e.state().equals("BURROWING"), "Shared controller cannot cancel an initiated burrow");
    var tag = e.saveWithoutId(new CompoundTag());
    tag.putFloat("Burial", 1);
    e.load(tag);
    call(e, ArticulatedBody.class, "tickTransitions", new Class[] {long.class}, e.simulationNow() + 24);
    h.assertTrue(e.state().equals("BURIED"), "Finite burrow reaches persistent hidden state");
    field(
        e,
        ArticulatedBody.class,
        "substrateValid",
        call(
            e,
            ArticulatedBody.class,
            "substrate",
            new Class[] {BlockPos.class},
            e.blockPosition()));
    call(
        e,
        ArticulatedBody.class,
        "bivalve",
        new Class[] {EcosystemData.Anchor.class, long.class},
        a,
        e.simulationNow() + 100);
    h.assertTrue(
        e.state().equals("BURIED_FILTERING"),
        "No premature emergence while shell is absent; state="
            + e.state()
            + " moisture="
            + e.environmentMoisture());
    h.assertTrue(
        ShoreActionPolicy.hiddenPrey(1, e.state()), "Buried clam invisible to practical predation");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void gullDrinksRealFreshwaterAndFoodAlsoHydratesThenReloads(GameTestHelper h) {
    var a = arena(h, false);
    var l = h.getLevel();
    var water = a.pos.east();
    l.setBlock(water, Blocks.WATER.defaultBlockState(), 2);
    var c = a.biology.cell(0);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.salinity = 0;
    var e = ShoreContent.GULL.get().create(l);
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    l.addFreshEntity(e);
    e.hydrationState().water = .1;
    field(e, FlightBody.class, "drinkingWater", water);
    field(e, FlightBody.class, "drinkingPerch", e.position());
    field(e, FlightBody.class, "intent", "DRINK");
    e.state("DRINK", "QA physical drinking");
    field(e, FlightBody.class, "delta", 20);
    call(
        e,
        FlightBody.class,
        "tickHydration",
        new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
        l,
        a);
    h.assertTrue(
        e.hydrationState().water > .17 && e.action().equals("DRINK") && e.getNavigation().isDone(),
        "Actual freshwater intake with stationary drinking action");
    c.salinity = .8;
    double before = e.hydrationState().water;
    call(
        e,
        FlightBody.class,
        "tickHydration",
        new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
        l,
        a);
    h.assertTrue(
        e.hydrationState().water <= before && e.action().equals("INSPECT"),
        "Salt water cannot satisfy drinking; failure releases action");
    double foodWater = e.hydrationState().water;
    call(e, FlightBody.class, "ingestOwn", new Class[] {double.class}, .1);
    h.assertTrue(e.hydrationState().water > foodWater, "Only real consumed food contributes water");
    var copy = ShoreContent.GULL.get().create(l);
    copy.load(e.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        copy.hydrationState().water == e.hydrationState().water, "Water reserve survives reload");
    h.assertTrue(e.inspection().has("hydration"), "Hydration inspection is available");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void healthyCachedHabitatDoesNotBecomeZeroInInspector(GameTestHelper h) {
    var a = arena(h, true);
    var e = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(e);
    var result = new HabitatProfiles.Result(.623, "food", "", Map.of("food", .623, "oxygen", 1.));
    field(e, ArticulatedBody.class, "habitat", result);
    var overview = ShoreWorkspace.overview(h.getLevel(), a, e.getUUID());
    h.assertTrue(
        overview.getAsJsonObject("fields").get("Habitat").getAsDouble() == .623,
        "Actual score passed to player unchanged");
    h.assertTrue(
        overview.getAsJsonObject("fields").get("Current").isJsonPrimitive(),
        "Flow presentation is human text, no telemetry object");
    field(
        e,
        ArticulatedBody.class,
        "habitat",
        new HabitatProfiles.Result(0, "unavailable", "awaiting local sample", Map.of()));
    overview = ShoreWorkspace.overview(h.getLevel(), a, e.getUUID());
    h.assertTrue(
        overview.getAsJsonObject("fields").get("Habitat").getAsString().startsWith("Unavailable"),
        "Unknown habitat must not appear as ecological zero");
    done(h, a);
  }
}
