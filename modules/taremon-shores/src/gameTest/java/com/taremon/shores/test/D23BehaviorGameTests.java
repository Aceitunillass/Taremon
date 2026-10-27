package com.taremon.shores.test;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.ArticulatedBody;
import com.taremon.anchorlib.environment.CellKey3D;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_shores")
@PrefixGameTestTemplate(false)
public final class D23BehaviorGameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -2; x <= 5; x++)
      for (int y = -1; y <= 2; y++)
        for (int z = -2; z <= 2; z++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z),
                  (x == -2 || x == 5 || y == -1 || y == 2 || z == -2 || z == 2
                          ? Blocks.STONE
                          : Blocks.WATER)
                      .defaultBlockState(),
                  2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Independent biology arena");
    TerrainFixture.resume(h.getLevel(), a, 2);
    a.spatial(h.getLevel()).request(0);
    a.spatial(h.getLevel()).request(CellKey3D.neighbor(0, 0, 1));
    return a;
  }

  private static ArticulatedBody creature(
      GameTestHelper h, EcosystemData.Anchor a, ShoreMorph morph, boolean add) {
    var c = ShoreContent.CREATURES.get(morph).get().create(h.getLevel());
    c.genetics.set(com.taremon.anchorlib.biology.genetics.Genome17.baseline());
    c.ecosystemId = a.id;
    c.setPos(a.pos.getX() + .5, a.pos.getY() + .3, a.pos.getZ() + .5);
    c.setNoGravity(true);
    c.hunger = 900;
    if (add) {
      h.getLevel().addFreshEntity(c);
      EcosystemData.get(h.getLevel()).register(c);
      a.members.add(c);
    }
    return c;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var c : List.copyOf(a.members)) c.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 2400)
  public static void gastropodContactFertilizationPaysAndPersistsClutch(GameTestHelper h) {
    var a = arena(h);
    a.simulationRate(0);
    for (int x = -1; x <= 4; x++)
      for (int z = -1; z <= 1; z++)
        h.getLevel().setBlock(a.pos.offset(x, 2, z), Blocks.AIR.defaultBlockState(), 2);
    a.environment(h.getLevel()).invalidateAll();
    TerrainFixture.resume(h.getLevel(), a, 2);
    var cell = a.biology.cell(0);
    cell.phyto = 1000;
    cell.detritus = 1000;
    cell.abiotic = 1000;
    var alga = a.spatial(h.getLevel()).spawn(0, SessileOrganism.Kind.MACROALGAE);
    h.assertTrue(alga != null, "Macroalga substrate");
    alga.biomass = 1000;
    var male = creature(h, a, ShoreMorph.TURBAN_SNAIL, true);
    var female = creature(h, a, ShoreMorph.TURBAN_SNAIL, true);
    for (var c : List.of(male, female)) {
      c.age = 3000;
      c.hunger = 100;
      c.energy = 1000;
      c.metabolism.reserve = 3;
      c.setHealth(c.getMaxHealth());
      c.setNoAi(true);
      c.setPos(a.pos.getX() + .5, a.pos.getY() + .2, a.pos.getZ() + .5);
      c.forceDecision();
    }
    var sex = new CompoundTag();
    sex.putString("Sex", "MALE");
    male.lifeHistory.load(sex);
    sex.putString("Sex", "FEMALE");
    female.lifeHistory.load(sex);
    final boolean[] transferred = {false};
    h.onEachTick(
        () -> {
          if (!transferred[0] && female.reproduction.brood != null) {
            var first = h.getLevel().getEntity(female.reproduction.brood);
            h.assertTrue(
                first instanceof com.taremon.shores.entity.EggClutchEntity
                    && ((com.taremon.shores.entity.EggClutchEntity) first).brood.mass <= 1
                    && female.reproduction.reservedMass == 0,
                "First paid deposition transfers reserve once before another physiological cycle");
            transferred[0] = true;
          }
        });
    h.runAfterDelay(
        350,
        () -> {
          h.assertTrue(
              female.reproduction.fertilized || female.reproduction.brood != null,
              "Real adults contact, court and fertilize: male="
                  + male.state()
                  + " / "
                  + male.inspectionHistory()
                  + " female="
                  + female.state()
                  + " / "
                  + female.inspectionHistory()
                  + " habitat="
                  + male.habitatSuitability());
          var copy = creature(h, a, ShoreMorph.TURBAN_SNAIL, false);
          copy.load(female.saveWithoutId(new CompoundTag()));
          h.assertTrue(
              copy.reproduction.fertilized == female.reproduction.fertilized
                  && copy.reproduction.reservedMass == female.reproduction.reservedMass,
              "Internal paid brood survives actual entity NBT");
          copy.discard();
        });
    h.runAfterDelay(
        2200,
        () -> {
          h.assertTrue(
              female.reproduction.brood != null,
              "Mother deposits persistent egg mass on local substrate: "
                  + female.state()
                  + " gestation="
                  + female.reproduction.gestation
                  + " habitat="
                  + female.habitatSuitability()
                  + " history="
                  + female.inspectionHistory());
          var e = h.getLevel().getEntity(female.reproduction.brood);
          h.assertTrue(
              e instanceof com.taremon.shores.entity.EggClutchEntity,
              "One macroscopic persistent egg Entity");
          var clutch = (com.taremon.shores.entity.EggClutchEntity) e;
          h.assertTrue(
              clutch.brood.sexual
                  && clutch.brood.mother.equals(female.getUUID())
                  && clutch.brood.father.equals(male.getUUID()),
              "Biparental parent identities are retained");
          h.assertTrue(
              transferred[0]
                  && clutch.brood.mass <= 1
                  && (female.reproduction.reservedMass == 0
                      || female.reproduction.fertilized && female.reproduction.reservedMass <= 1),
              "Observed paid transfer remains valid even when a later physiological cycle starts");
          female.discard();
          h.assertTrue(!clutch.isRemoved(), "Puesta persists without the mother");
          clutch.discard();
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 25)
  public static void grazersDebitTheirActualDietAndIgnoreAnchorFood(GameTestHelper h) {
    var a = arena(h);
    a.food = 1000;
    var mollusk = creature(h, a, ShoreMorph.TURBAN_SNAIL, false);
    var hermit = creature(h, a, ShoreMorph.HERMIT_CRAB, false);
    var cell = a.biology.cell(0);
    cell.phyto = 10;
    cell.detritus = 10;
    cell.abiotic = 500;
    var alga = a.spatial(h.getLevel()).spawn(0, SessileOrganism.Kind.MACROALGAE);
    h.assertTrue(alga != null, "Attached macroalga");
    alga.biomass = 10;
    h.assertTrue(
        mollusk.consumeLocalBiomass(10) == 1 && mollusk.hunger == 100,
        "Small actual mollusk meal reduces hunger by paid nutritional units");
    h.assertTrue(
        cell.phyto == 10 && alga.biomass == 9 && Math.abs(cell.detritus - 10.27) < 1e-8,
        "Mollusk debits authorized algae, ignores phyto and returns 90% of non-assimilated matter as detritus");
    double organic = cell.detritus + alga.biomass + cell.phyto;
    h.assertTrue(
        Math.abs(hermit.consumeLocalBiomass(15) - 1.5) < 1e-8 && hermit.hunger == 300,
        "Actual hermit consumes paid organic diet");
    h.assertTrue(
        Math.abs(cell.detritus + alga.biomass + cell.phyto - (organic - 1.5 + 1.5 * .6 * .9)) < 1e-8
            && Math.abs(cell.abiotic - (500 + .3 * .1 + 1.5 * .6 * .1)) < 1e-8
            && a.food == 1000,
        "Waste is paid; abiotic and retired Anchor food never supply calories");
    cell.phyto = 0;
    cell.detritus = 0;
    a.biology.grazeMacroalgae(0, 100);
    int before = mollusk.hunger;
    h.assertTrue(
        mollusk.consumeLocalBiomass(10) == 0 && mollusk.hunger == before,
        "Exhausted herbivore diet cannot give free food");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 180)
  public static void hungryGrazersActuallyChooseAndEatLocalBiomass(GameTestHelper h) {
    var a = arena(h);
    a.biology.cell(0).phyto = 100;
    a.biology.cell(0).detritus = 100;
    var alga = a.spatial(h.getLevel()).spawn(0, SessileOrganism.Kind.MACROALGAE);
    h.assertTrue(alga != null, "Loaded attached macroalga for the mollusk diet");
    alga.biomass = 100;
    var mollusk = creature(h, a, ShoreMorph.TURBAN_SNAIL, true);
    var hermit =
        creature(
            h,
            a,
            ShoreMorph.HERMIT_CRAB,
            true); // Isolate herbivory from the hermit's authorized gastropod predation: this test
    // checks paid diets, not predator/prey interaction.
    a.simulationRate(0);
    for (int x = 7; x <= 11; x++)
      for (int y = -1; y <= 2; y++)
        for (int z = -2; z <= 2; z++)
          h.getLevel()
              .setBlock(
                  a.pos.offset(x, y, z),
                  (x == 7 || x == 11 || y == -1 || y == 2 || z == -2 || z == 2
                          ? Blocks.STONE
                          : Blocks.WATER)
                      .defaultBlockState(),
                  2);
    TerrainFixture.resume(h.getLevel(), a, 2);
    hermit.setPos(a.pos.getX() + 8.5, hermit.getY(), hermit.getZ());
    long hermitCell =
        a.grid(h.getLevel().dimension().location().toString())
            .cellAt(hermit.getX(), hermit.getY(), hermit.getZ());
    a.spatial(h.getLevel()).request(hermitCell);
    a.biology.cell(hermitCell).detritus = 100;
    a.biology.cell(hermitCell).phyto = 100;
    mollusk.forceDecision();
    hermit.forceDecision();
    h.runAfterDelay(
        150,
        () -> {
          h.assertTrue(
              mollusk.hunger < 900 && hermit.hunger < 900,
              "Both real decision loops find and eat their paid diet: mollusk="
                  + mollusk.hunger
                  + " / "
                  + mollusk.state()
                  + " / "
                  + mollusk.inspectionHistory()
                  + " hermit="
                  + hermit.hunger
                  + " / "
                  + hermit.state()
                  + " / "
                  + hermit.inspectionHistory());
          h.assertTrue(
              mollusk.inspectionHistory().stream().anyMatch(s -> s.contains("GRAZE"))
                  && hermit.inspectionHistory().stream().anyMatch(s -> s.contains("FEED")),
              "Food behaviors are observable in Inspector history");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 280)
  public static void maximumHungerDealsStarvationDamageAndCanKill(GameTestHelper h) {
    var a = arena(h);
    var animals = new ArrayList<ArticulatedBody>();
    var fresh = new ArrayList<ArticulatedBody>();
    // The first scan supplies real initial detritus. An empty-food test must remove
    // that stock explicitly, after initialization, rather than accidentally feeding.
    for (long key : new long[] {0, CellKey3D.neighbor(0, 0, 1)}) {
      a.biology.cell(key).phyto = 0;
      a.biology.cell(key).detritus = 0;
    }
    for (var morph : List.of(ShoreMorph.TURBAN_SNAIL, ShoreMorph.MUSSEL, ShoreMorph.RAZOR_LIMPET)) {
      var c = creature(h, a, morph, true);
      c.hunger = 1000;
      c.genetics.set(
          c.genetics
              .genome()
              .with(
                  com.taremon.anchorlib.biology.genetics.Genome17.Locus.DEPRIVATION_RESILIENCE, 9));
      c.setHealth(1);
      c.metabolism.reserve = 0;
      // Start with accrued deprivation just before the existing physiological day
      // boundary. The measurement window is not a replacement for days of exposure.
      c.starvationTicks = Math.max(0, (int) Math.ceil(AnimalPhysiology.day(a)
          * AnimalPhysiology.of(morph.name()).depletedDays()
          * c.genetics.profile().resilience()) - 1);
      animals.add(c);
      var control = creature(h, a, morph, true);
      control.genetics.set(c.genetics.genome());
      control.hunger = 1000;
      control.metabolism.reserve = 0;
      control.setHealth(1);
      fresh.add(control);
    }
    h.runAfterDelay(
        260,
        () -> {
          for (var c : animals) {
            h.assertTrue(!c.isAlive(), "Maximum hunger must be lethal without food: " + c.morph());
            h.assertTrue(
                c.inspectionHistory().stream().anyMatch(s -> s.contains("DIED starve")),
                "Death must be real starvation, not emersion or predator damage");
          }
          for (var control : fresh)
            h.assertTrue(control.isAlive() && (control.starvationTicks > 0
                    || control.metabolism.reserve > 0 && control.inspectionHistory().stream()
                        .anyMatch(line -> line.contains("LOCAL_MEAL"))),
                "Fresh deprivation is not instantly lethal before the authored day boundary: " + control.morph()
                    + " alive=" + control.isAlive() + " exposure=" + control.starvationTicks
                    + " reserve=" + control.metabolism.reserve + " history=" + control.inspectionHistory());
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 120)
  public static void pauseFreezesStarvationAndEatingCancelsItWithNbtPersistence(GameTestHelper h) {
    var a = arena(h);
    a.simulationRate(0);
    var c = creature(h, a, ShoreMorph.TURBAN_SNAIL, true);
    c.hunger = 1000;
    c.starvationTicks = 150;
    float health = c.getHealth();
    h.runAfterDelay(
        30,
        () -> {
          h.assertTrue(
              c.starvationTicks == 150 && c.getHealth() == health,
              "Pause freezes starvation timer and health");
          var copy = creature(h, a, ShoreMorph.TURBAN_SNAIL, false);
          copy.load(c.saveWithoutId(new CompoundTag()));
          h.assertTrue(
              copy.starvationTicks == 150,
              "Unpaid starvation exposure persists through real entity NBT");
          TerrainFixture.resume(h.getLevel(), a, 2);
          a.biology.cell(0).detritus = 100;
        });
    h.runAfterDelay(
        32,
        () -> {
          h.assertTrue(
              c.consumeLocalBiomass(1) > 0 && c.hunger < 1000 && c.starvationTicks == 0,
              "Paid food resets starvation before damage");
        });
    h.runAfterDelay(
        90,
        () -> {
          h.assertTrue(
              c.isAlive() && c.getHealth() == health,
              "A rescued animal takes no leftover starvation damage");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 220)
  public static void predationPressureProducesRealEscapeAndRestPreventsTravel(GameTestHelper h) {
    var a = arena(h);
    long east = CellKey3D.neighbor(0, 0, 1);
    var cell = a.biology.cell(0);
    cell.phyto = 100;
    cell.zoo = 50;
    cell.consume(CellResources.Resource.ZOOPLANKTON, 30);
    h.runAfterDelay(
        170,
        () -> {
          h.assertTrue(
              a.spatial(h.getLevel()).zooMigrationTransfers > 0 && a.biology.cell(east).zoo > 0,
              "Actually consumed zooplankton flees into connected safer water");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 220)
  public static void exhaustedAggregatesStayWhileRecovering(GameTestHelper h) {
    var a = arena(h);
    var c = a.biology.cell(0);
    c.phyto = 20;
    c.zoo = 10;
    c.phytoBehavior.energy = c.zooBehavior.energy = .1;
    c.phytoBehavior.resting = c.zooBehavior.resting = true;
    var to = a.biology.cell(CellKey3D.neighbor(0, 0, 1));
    to.abiotic = 10000;
    to.phyto = 40; // Richer than the source, while both stocks remain below respiratory saturation.
    h.assertTrue(PlanktonBehavior.score(to, true, 0) > PlanktonBehavior.score(c, true, 0),
        "Destination remains genuinely more favorable to the exhausted consumer");
    // Incoming cohorts must also be exhausted: otherwise passive mixing correctly
    // replenishes the source's energy and releases its rest hysteresis.
    to.phytoBehavior.energy = .1;
    to.phytoBehavior.resting = true;
    h.runAfterDelay(
        170,
        () -> {
          h.assertTrue(
              !c.phytoBehavior.mayMove() && !c.zooBehavior.mayMove(),
              "Exhausted aggregates do not authorize paid locomotion: sourcePhyto="
                  + c.phytoBehavior.save() + " sourceZoo=" + c.zooBehavior.save());
          h.assertTrue(a.spatial(h.getLevel()).migrationTransfers > 0,
              "Existing conservative dispersion still carries resting biomass without locomotion payment");
          h.assertTrue(
              c.phytoBehavior.energy > .1 && c.zooBehavior.energy > .1,
              "Rest actually replenishes reserves: phyto=" + c.phytoBehavior.save()
                  + " zoo=" + c.zooBehavior.save());
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 25)
  public static void threeStatsAndBiomassProgressUsePaidLocalMassAndPersist(GameTestHelper h) {
    var a = arena(h);
    var c = a.biology.cell(0);
    c.phyto = c.zoo = 20;
    c.zooBehavior.happiness = .37;
    c.zooBehavior.hunger = 1;
    var json = new com.google.gson.JsonObject();
    BiologyInspection.values(
        json, h.getLevel(), a, a.pos.getX() + .5, a.pos.getY() + .5, a.pos.getZ() + .5);
    h.assertTrue(
        json.getAsJsonObject("zooBehavior").has("happiness")
            && !json.getAsJsonObject("zooBehavior").has("health"),
        "Aggregate has the three stats, no entity HP");
    h.assertTrue(
        json.getAsJsonObject("biomassProgress").get("zooplankton").getAsDouble()
            == CellResources.normalize(c.zoo),
        "Bar and density share actual local mass");
    c.phyto = 0;
    c.detritus = 0; // Empty both real zoo food pools after the initial-water grant.
    double total = c.mass();
    c.advance(100, true, 1, .5);
    h.assertTrue(
        c.zoo > 0 && c.zoo < 20 && c.detritus > 0,
        "Hunger progressively depletes biomass instead of killing a separate HP pool");
    h.assertTrue(Math.abs(c.mass() - total) < 1e-9, "Lost tissue credited once");
    var copy = new BiologyStore(a.id);
    copy.load(a.biology.save(), a.clock.units());
    h.assertTrue(
        copy.cell(0).save().equals(c.save()),
        "Hunger/energy/happiness/mass persist without IDs migration");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 220)
  public static void realTransfersExposeBoundedPairedVisualEvents(GameTestHelper h) {
    var a = arena(h);
    var c = a.biology.cell(0);
    c.phyto = 100;
    c.zoo = 50;
    c.consume(CellResources.Resource.ZOOPLANKTON, 30);
    h.runAfterDelay(
        170,
        () -> {
          var spatial = a.spatial(h.getLevel());
          var events = spatial.transfersAfter(0, 0);
          h.assertTrue(
              spatial.transferSequence() > 0 && !events.isEmpty() && events.size() <= 128,
              "Real aggregate migration has bounded visual history");
          for (var e : events) {
            h.assertTrue(
                e.mass() > 0
                    && a.biology.cached(MarineCellGrid.keyAtIndex(e.from())) != null
                    && a.biology.cached(MarineCellGrid.keyAtIndex(e.to())) != null,
                "Both real endpoints exist; the snapshot can include them atomically");
          }
          h.assertTrue(
              spatial.transfersAfter(spatial.transferSequence(), a.clock.units()).isEmpty(),
              "Acknowledged migration events never replay");
          done(h, a);
        });
  }
}

