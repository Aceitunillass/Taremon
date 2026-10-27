package com.taremon.shores.test;

import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.genetics.*;
import com.taremon.anchorlib.biology.genetics.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_shores")
@PrefixGameTestTemplate(false)
public final class D23PendingGameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h, boolean wet) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -4; x <= 4; x++)
      for (int z = -4; z <= 4; z++)
        for (int y = -3; y <= 3; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z),
                  (y < 0 ? Blocks.STONE : wet ? Blocks.WATER : Blocks.AIR).defaultBlockState(),
                  2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Own cumulative validation arena");
    TerrainFixture.resume(h.getLevel(), a, 2);
    return a;
  }

  private static ArticulatedBody animal(GameTestHelper h, EcosystemData.Anchor a, ShoreMorph m) {
    var c = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
    c.ecosystemId = a.id;
    c.genetics.set(Genome17.baseline());
    c.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(c);
    EcosystemData.get(h.getLevel()).register(c);
    return c;
  }

  private static FlightBody gull(GameTestHelper h, EcosystemData.Anchor a) {
    var g = ShoreContent.GULL.get().create(h.getLevel());
    g.ecosystemId = a.id;
    g.genetics.set(Genome17.baseline());
    g.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    g.hunger = 100;
    g.energy = 1000;
    g.age = 3000;
    g.setNoAi(true);
    h.getLevel().addFreshEntity(g);
    a.participants.register(g);
    return g;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var v : List.copyOf(a.participants.values()))
      if (v instanceof net.minecraft.world.entity.Entity e) e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void oldBabyShellRecoveryPreservesPhysicalUuidHolesAndTissue(GameTestHelper h) {
    var a = arena(h, true);
    a.simulationRate(0);
    for (var m :
        List.of(
            ShoreMorph.CLAM,
            ShoreMorph.MUSSEL,
            ShoreMorph.OYSTER,
            ShoreMorph.URCHIN,
            ShoreMorph.RAZOR_LIMPET,
            ShoreMorph.TURBAN_SNAIL,
            ShoreMorph.MUREX)) {
      var c = animal(h, a, m);
      c.born(Genome17.baseline(), null, .5);
      var sh = ShoreContent.SHELL.get().create(h.getLevel());
      sh.kind(m.shell);
      sh.step(sh.total());
      sh.removeFragment(3);
      sh.replaceFragment(5);
      sh.quality(612);
      sh.setPos(c.position());
      h.getLevel().addFreshEntity(sh);
      sh.attach(c);
      String mask = sh.voxels.synchronizedMask();
      UUID id = sh.getUUID();
      int fragments = sh.voxels.presentCount(sh.step());
      sh.tick();
      h.assertTrue(
          c.shellId == null && sh.owner == null && !sh.isRemoved(),
          "Old wrongly sized baby shell physically abandoned, never deleted");
      h.assertTrue(
          sh.getUUID().equals(id)
              && sh.voxels.synchronizedMask().equals(mask)
              && sh.voxels.presentCount(sh.step()) == fragments
              && sh.quality() == 612,
          "Every original mineral/tissue/hole and UUID/quality retained");
      var restored = ShoreContent.SHELL.get().create(h.getLevel());
      restored.load(sh.saveWithoutId(new CompoundTag()));
      h.assertTrue(
          restored.voxels.synchronizedMask().equals(mask) && restored.kind().equals(m.shell),
          "Migration preserves the actual shell geometry across reload");
      restored.discard();
      sh.discard();
      c.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 180)
  public static void bothGullParentsTransferFiniteFoodToOneChick(GameTestHelper h) {
    var a = arena(h, false);
    var mother = gull(h, a);
    var father = gull(h, a);
    var brood =
        new GullBrood(
            UUID.randomUUID(),
            mother.getUUID(),
            father.getUUID(),
            mother.genetics.genome(),
            father.genetics.genome(),
            1,
            1);
    brood.incubation = 1;
    UUID child = brood.nextId();
    double paid = brood.consume();
    var nest = ShoreContent.GULL_NEST.get().create(h.getLevel());
    nest.initialize(a, brood);
    nest.setPos(mother.position());
    h.getLevel().addFreshEntity(nest);
    var chick = ShoreContent.GULL.get().create(h.getLevel());
    chick.setUUID(child);
    chick.setPos(mother.getX() + .3, mother.getY(), mother.getZ());
    chick.newborn(
        a.id, nest.getUUID(), mother.getUUID(), father.getUUID(), Genome17.baseline(), paid);
    chick.hunger = 950;
    h.getLevel().addFreshEntity(chick);
    a.participants.register(chick);
    mother.nestId = father.nestId = nest.getUUID();
    mother.carriedFood = father.carriedFood = .1;
    // The chick serializes two full physical feeding scenes and its authored
    // cooldown. Exercise that complete timeline at the supported x3 Anchor rate,
    // within the unchanged framework timeout, rather than requiring concurrent meals.
    a.simulationRate(6);
    h.runAfterDelay(
        140,
        () -> {
          h.assertTrue(
              mother.carriedFood < .1 && father.carriedFood < .1,
              "Both physically present parents pay finite parcels; mother="
                  + mother.carriedFood
                  + " father="
                  + father.carriedFood
                  + " chick hunger="
                  + chick.hunger
                  + " mother history="
                  + mother.inspectionHistory()
                  + " father history="
                  + father.inspectionHistory());
          h.assertTrue(
              chick.hunger < 950
                  && chick.inspectionHistory().stream().anyMatch(v -> v.contains("CHICK_RECEIVE")),
              "Real chick receives real food and animates receiving");
          h.assertTrue(
              mother.carriedFood >= 0 && father.carriedFood >= 0,
              "No negative or duplicated food parcel");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 160)
  public static void nestSupportLossFallsPausesIncubationAndRetainsEggs(GameTestHelper h) {
    var a = arena(h, false);
    var parent = gull(h, a);
    var brood =
        new GullBrood(
            UUID.randomUUID(),
            parent.getUUID(),
            parent.getUUID(),
            Genome17.baseline(),
            Genome17.baseline(),
            2,
            1);
    var nest = ShoreContent.GULL_NEST.get().create(h.getLevel());
    nest.initialize(a, brood);
    nest.setPos(parent.position());
    h.getLevel().addFreshEntity(nest);
    parent.nestId = nest.getUUID();
    parent.cooldown = 999999;
    h.runAfterDelay(
        30,
        () -> {
          parent.discard();
          a.simulationRate(0);
          for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++)
              for (int y = -2; y <= -1; y++)
                h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
          TerrainFixture.resumeWhenReady(h, a, 2, () -> {});
        });
    h.runAfterDelay(
        120,
        () -> {
          h.assertTrue(
              nest.getY() < a.pos.getY() - .5 && !nest.isRemoved(),
              "Support loss uses ordinary collision/gravity without deleting eggs");
          h.assertTrue(
              brood.hatched == 0 && brood.mass == 1, "No orphan hatch or extra resource credited");
          var restored = ShoreContent.GULL_NEST.get().create(h.getLevel());
          restored.load(nest.saveWithoutId(new CompoundTag()));
          h.assertTrue(
              restored.brood.id.equals(brood.id) && restored.brood.mass == 1,
              "Fallen orphan nest persists exact egg identity/material");
          restored.discard();
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void conflictingSpongeReloadCannotStealBiologicalShellOwnership(GameTestHelper h) {
    var a = arena(h, true);
    var c = animal(h, a, ShoreMorph.TURBAN_SNAIL);
    var sh = ShoreContent.SHELL.get().create(h.getLevel());
    sh.kind("turban_snail_shell");
    sh.step(sh.total());
    sh.setPos(c.position());
    h.getLevel().addFreshEntity(sh);
    sh.attach(c);
    var first = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    first.setPos(c.position());
    first.initializeManual(a);
    first.cycle.mode = PorousFilterFeeding.Mode.HOSTED;
    first.cycle.host = sh.getUUID();
    sh.spongeId = first.getUUID();
    h.getLevel().addFreshEntity(first);
    var duplicate = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    duplicate.setPos(c.position());
    duplicate.initializeManual(a);
    duplicate.cycle.mode = PorousFilterFeeding.Mode.HOSTED;
    duplicate.cycle.host = sh.getUUID();
    duplicate.attachment().attach(sh.getUUID(), 0, 0, 0);
    h.getLevel().addFreshEntity(duplicate);
    h.runAfterDelay(
        50,
        () -> {
          h.assertTrue(
              sh.spongeId.equals(first.getUUID())
                  && duplicate.cycle.host == null
                  && duplicate.cycle.mode == PorousFilterFeeding.Mode.COLONY,
              "Conflicting persisted host reference cannot create two biological owners");
          h.assertTrue(
              c.shellId.equals(sh.getUUID()),
              "Physical animal shell owner remains separate and intact");
          duplicate.discard();
          first.discard();
          sh.discard();
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void chonkyOrphanKeepsJuvenileRangeAndNoAdultTerritory(GameTestHelper h) {
    var a = arena(h, true);
    var mother = animal(h, a, ShoreMorph.CHONKY_SHRIMP);
    var child = animal(h, a, ShoreMorph.CHONKY_SHRIMP);
    child.born(Genome17.baseline(), mother.getUUID(), .5);
    child.hunger = 100;
    child.energy = 1000;
    mother.discard();
    var before = child.position();
    h.assertTrue(
        ChonkyFamily.decide(child, a, 0), "Orphan still selects a juvenile physical action");
    h.assertTrue(
        child.territory.strength == 0
            && child.state().startsWith("BABY_")
            && child.position().equals(before),
        "No adult conflict or teleport when mother disappears");
    var restored = ShoreContent.CREATURES.get(ShoreMorph.CHONKY_SHRIMP).get().create(h.getLevel());
    restored.load(child.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        restored.motherId.equals(mother.getUUID()) && restored.babyVisual(),
        "Dead-parent genealogy persists without requiring loaded parent");
    restored.discard();
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 1500)
  public static void juvenileHermitPhysicallyRunsEveryInspectionPhaseBeforeOwnership(
      GameTestHelper h) {
    var a = arena(h, true);
    var c = animal(h, a, ShoreMorph.HERMIT_CRAB);
    c.born(Genome17.baseline(), null, .5);
    c.setHealth(c.getMaxHealth());
    c.happiness = 800;
    c.hunger = 100;
    c.energy = 1000;
    var sh = ShoreContent.SHELL.get().create(h.getLevel());
    sh.kind("baby_mollusk_shell");
    sh.step(sh.total());
    sh.setPos(c.getX() + 1, c.getY() + .2, c.getZ());
    sh.setNoGravity(true);
    h.getLevel().addFreshEntity(sh);
    var visited = EnumSet.noneOf(ShellInspection.Phase.class);
    final double[] travelled = {0};
    final net.minecraft.world.phys.Vec3[] last = {c.position()};
    h.onEachTick(
        () -> {
          if (c.shell() != null) return;
          visited.add(c.shellInspection.phase);
          double d = c.position().distanceTo(last[0]);
          h.assertTrue(d < .5, "Inspection cannot teleport the baby");
          travelled[0] += d;
          last[0] = c.position();
          if (c.shellInspection.phase != ShellInspection.Phase.ENTER)
            h.assertTrue(sh.owner == null, "No early ownership transfer");
        });
    h.succeedWhen(
        () -> {
          h.assertTrue(
              c.shell() == sh,
              "Physical full entry must complete: "
                  + c.shellInspection.phase
                  + " candidate="
                  + c.shellInspection.candidate
                  + " started="
                  + c.shellInspection.started
                  + " position="
                  + c.position()
                  + " shell="
                  + sh.position()
                  + " state="
                  + c.state()
                  + " trace="
                  + com.taremon.anchorlib.biology.inspection.InspectorSnapshot.individual(c));
          h.assertTrue(
              visited.size() == ShellInspection.Phase.values().length && travelled[0] > .5,
              "Every approach/touch/manipulate/circle/partial/exit/evaluate/enter phase physically runs");
          sh.discard();
          c.discard();
          EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void unloadedChickRemainsDependentAcrossNestSaveLoad(GameTestHelper h) {
    var a = arena(h, false);
    var m = gull(h, a);
    var brood =
        new GullBrood(
            UUID.randomUUID(),
            m.getUUID(),
            m.getUUID(),
            Genome17.baseline(),
            Genome17.baseline(),
            1,
            1);
    brood.incubation = 1;
    brood.consume();
    var nest = ShoreContent.GULL_NEST.get().create(h.getLevel());
    nest.initialize(a, brood);
    nest.setPos(m.position());
    h.getLevel().addFreshEntity(nest);
    h.assertTrue(nest.dependent(), "Temporarily absent child must not terminate care");
    var copy = ShoreContent.GULL_NEST.get().create(h.getLevel());
    copy.load(nest.saveWithoutId(new CompoundTag()));
    h.assertTrue(copy.dependent(), "Unload/reload cannot erase dependent child identity");
    copy.discard();
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void bivalveConstructionDebitsExactMineralsAndCannotGrowForFree(GameTestHelper h) {
    var a = arena(h, true);
    var c = animal(h, a, ShoreMorph.MUSSEL);
    c.hunger = 100;
    c.energy = 1000;
    var cell = a.biology.cell(0);
    cell.known = true;
    cell.aquatic = true;
    cell.abiotic = 0;
    cell.phyto = 100;
    c.filterTicks = 100;
    c.shellGrowthTicks = 80;
    c.receiveNutrition(cell.consume(CellResources.Resource.PHYTOPLANKTON, .0001), 1);
    h.assertTrue(
        c.shell() != null && c.shell().step() == 0,
        "Paid organic filtering cannot invent missing mineral material");
    cell.abiotic = 100;
    int before = c.shell().step();
    c.receiveNutrition(cell.consume(CellResources.Resource.PHYTOPLANKTON, .0001), 1);
    int added = c.shell().step() - before;
    h.assertTrue(
        added > 0 && Math.abs(cell.abiotic - (100 + .0001 * .45 - added * .002)) < 1e-9,
        "Exact whole-shell voxels debit .002 mineral units each");
    c.shell().discard();
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 100)
  public static void hostedSpongeTransfersAnchorWithoutDuplicatingColonyOrShell(GameTestHelper h) {
    var a = arena(h, true);
    var second =
        EcosystemData.get(h.getLevel())
            .add(a.pos.above(64), com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(second != null, "Second nonoverlapping Anchor above the fixture");
    second.simulationRate(2);
    var c = animal(h, a, ShoreMorph.TURBAN_SNAIL);
    c.setNoAi(true);
    c.setNoGravity(true);
    c.debugPause();
    c.debugCreateShell();
    var sh = c.shell();
    sh.step(sh.total());
    sh.removeFragment(4);
    sh.replaceFragment(6);
    String mask = sh.voxels.synchronizedMask();
    var sponge = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    sponge.setPos(c.position());
    sponge.initializeManual(a);
    sponge.cycle.mode = PorousFilterFeeding.Mode.HOSTED;
    sponge.cycle.host = sh.getUUID();
    sponge.attachment().attach(sh.getUUID(), 0, 0, 0);
    sponge.debugPaused = true;
    sh.spongeId = sponge.getUUID();
    h.getLevel().addFreshEntity(sponge);
    EcosystemData.get(h.getLevel()).register(sponge);
    c.ecosystemId = second.id;
    c.setPos(second.pos.getX() + .5, second.pos.getY(), second.pos.getZ() + .5);
    sh.setPos(c.position());
    h.runAfterDelay(
        60,
        () -> {
          h.assertTrue(
              second.id.equals(sponge.anchorId())
                  && !a.spongeColonies.contains(sponge.getUUID())
                  && second.spongeColonies.contains(sponge.getUUID()),
              "Moving host reassigns the one biological participant to its actual Anchor");
          h.assertTrue(
              a.participants.get(sponge.getUUID()) == null
                  && second.participants.get(sponge.getUUID()) == sponge,
              "No duplicate old/new participant registration");
          h.assertTrue(
              sh.spongeId.equals(sponge.getUUID())
                  && sponge.cycle.host.equals(sh.getUUID())
                  && c.shellId.equals(sh.getUUID())
                  && sh.voxels.synchronizedMask().equals(mask),
              "Same shell UUID, physical owner, drilling and tissue survive transfer");
          sponge.discard();
          sh.discard();
          c.discard();
          EcosystemData.get(h.getLevel()).remove(h.getLevel(), second.pos);
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void actualSexualAndClonalChonkyHatchesRetainParentsAndPaidMass(GameTestHelper h) {
    var a = arena(h, true);
    for (boolean sexual : new boolean[] {true, false}) {
      UUID mother = UUID.randomUUID(), father = sexual ? UUID.randomUUID() : null;
      BroodRecord brood = null;
      BroodRecord.Birth birth = null;
      for (int seed = 1; seed < 100; seed++) {
        var trial =
            new BroodRecord(
                new UUID(sexual ? 10 : 11, seed * 0x9e3779b97f4a7c15L),
                mother,
                father,
                BroodRecord.Kind.CHONKY,
                Genome17.baseline(),
                Genome17.baseline(),
                sexual ? 4 : 1,
                sexual ? 1 : .5,
                sexual);
        trial.advance(6000, 1);
        var candidate = trial.next(Map.of(ShoreMorph.CHONKY_SHRIMP, 1.)).orElseThrow();
        if (candidate.viable()) {
          brood = trial;
          birth = candidate;
          break;
        }
      }
      h.assertTrue(birth != null, "Deterministic viable paid hatch fixture");
      double before = brood.mass;
      h.assertTrue(
          AnimalBirth.spawn(
              h.getLevel(),
              a,
              brood,
              birth,
              a.pos.getX() + .5,
              a.pos.getY() + .4,
              a.pos.getZ() + .5),
          "Real birth creates the physical juvenile");
      var child = (ArticulatedBody) h.getLevel().getEntity(birth.id());
      h.assertTrue(
          child != null
              && child.babyVisual()
              && mother.equals(child.motherId)
              && Objects.equals(father, child.fatherId)
              && brood.id.equals(child.birthBroodId),
          "Sexual genealogy or clonal mother-only identity is correct");
      h.assertTrue(
          Math.abs(before - brood.mass - birth.mass()) < 1e-9
              && Math.abs(child.bodyMass() + child.metabolism.reserve - birth.mass()) < 1e-9,
          "One egg funds exactly one newborn body/reserve");
      h.assertTrue(
          child.genetics.genome().equals(birth.genome())
              && !child.lifeHistory.reproductive(0, 1, 1, 0, true),
          "Inherited genome survives actual birth; juvenile cannot reproduce");
      var copy = ShoreContent.CREATURES.get(ShoreMorph.CHONKY_SHRIMP).get().create(h.getLevel());
      copy.load(child.saveWithoutId(new CompoundTag()));
      h.assertTrue(
          copy.genetics.genome().equals(child.genetics.genome())
              && Objects.equals(copy.fatherId, child.fatherId),
          "Actual baby NBT retains heredity and correct parent metadata");
      copy.discard();
      child.discard();
    }
    done(h, a);
  }
}

