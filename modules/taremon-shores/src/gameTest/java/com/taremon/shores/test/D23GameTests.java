package com.taremon.shores.test;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.shores.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.environment.*;
import com.taremon.anchorlib.environmentmodule.field.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_shores")
@PrefixGameTestTemplate(false)
public final class D23GameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h) {
    BlockPos center = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -1; x <= 1; x++)
      for (int z = -1; z <= 1; z++) {
        h.getLevel().setBlock(center.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
        h.getLevel().setBlock(center.offset(x, 0, z), Blocks.WATER.defaultBlockState(), 2);
        h.getLevel().setBlock(center.offset(x, 1, z), Blocks.WATER.defaultBlockState(), 2);
      }
    var a =
        EcosystemData.get(h.getLevel())
            .add(center, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Anchor fixture");
    a.simulationRate(0);
    return a;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 100)
  public static void paidGastropodMaturationLeavesReusableRealBabyShellAndGenome(GameTestHelper h) {
    var a = arena(h);
    TerrainFixture.resume(h.getLevel(),a,2);
    var children = new java.util.ArrayList<ArticulatedBody>();
    var shells = new java.util.ArrayList<ShellEntity>();
    for (var m : java.util.List.of(ShoreMorph.TURBAN_SNAIL, ShoreMorph.MUREX)) {
      var c = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
      c.ecosystemId = a.id;
      c.born(com.taremon.anchorlib.biology.genetics.Genome17.baseline(), UUID.randomUUID(), .4);
      c.fatherId = UUID.randomUUID();
      c.birthBroodId = UUID.randomUUID();
      c.setPos(a.pos.getX() + .5, a.pos.getY() + .2, a.pos.getZ() + .5);
      c.setNoAi(true);
      c.setNoGravity(true);
      c.hunger = 0;
      c.energy = 1000;
      c.setHealth(c.getMaxHealth());
      var tag = c.saveWithoutId(new CompoundTag());
      tag.putDouble("Development", .999999999);
      tag.putDouble("DevelopmentNutrition", 8);
      c.load(tag);
      h.getLevel().addFreshEntity(c);
      c.debugCreateShell();
      var shell = c.shell();
      shell.step(shell.total());
      children.add(c);
      shells.add(shell);
    }
    h.runAfterDelay(
        30,
        () -> {
          for (int i = 0; i < children.size(); i++) {
            var c = children.get(i);
            var shell = shells.get(i);
            h.assertTrue(
                c.lifeHistory.stage() == AnimalLifeHistory.AgeStage.ADULT
                    && !c.babyVisual()
                    && c.shell() == null,
                "Actual paid maturity drops shell and changes native renderer stage");
            h.assertTrue(
                !shell.isRemoved() && shell.owner == null && shell.kind().startsWith("baby_"),
                "Juvenile shell remains a real empty persistent entity");
            h.assertTrue(
                c.genetics
                    .genome()
                    .equals(com.taremon.anchorlib.biology.genetics.Genome17.baseline()),
                "No genetic replacement at maturity");
            var hermit =
                ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
            hermit.ecosystemId = a.id;
            hermit.born(com.taremon.anchorlib.biology.genetics.Genome17.baseline(), null, .3);
            h.assertTrue(
                shell.protectsHermit(hermit),
                "Real empty baby cavity remains compatible with juvenile Hermit");
            var copy = ShoreContent.CREATURES.get(c.morph()).get().create(h.getLevel());
            copy.load(c.saveWithoutId(new CompoundTag()));
            h.assertTrue(
                copy.fatherId.equals(c.fatherId) && copy.birthBroodId.equals(c.birthBroodId),
                "Parent/birth brood identity survives maturity and actual reload");
            copy.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
            hermit.discard();
            shell.discard();
            c.discard();
          }
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void juvenileBivalveShellContinuesAsSameDamagedPhysicalShellAtMaturity(
      GameTestHelper h) {
    var a = arena(h);
    for (var m : ShoreMorph.values())
      if (m.bivalve()) {
        var c = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
        c.ecosystemId = a.id;
        c.born(com.taremon.anchorlib.biology.genetics.Genome17.baseline(), UUID.randomUUID(), .4);
        c.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
        h.getLevel().addFreshEntity(c);
        c.debugPause();
        h.assertTrue(c.pelagicBaby() && c.shell() == null, "Early baby is naked/pelagic");
        var stage = c.saveWithoutId(new CompoundTag());
        stage.putDouble("Development", .2);
        c.load(stage);
        h.assertTrue(!c.pelagicBaby(), "Paid development changes settlement context");
        c.debugCreateShell();
        var shell = c.shell();
        h.assertTrue(
            shell != null && shell.kind().equals("baby_" + m.shell),
            "Morph-specific juvenile shell: " + m);
        int cap = shell.constructionLimit();
        shell.step(cap);
        shell.removeFragment(1);
        h.assertTrue(
            shell.complete() && cap < shell.total(), "Juvenile completion stops at prefix");
        var id = shell.getUUID();
        var adult = c.saveWithoutId(new CompoundTag());
        adult.putString("AgeStage", "ADULT");
        adult.putDouble("Development", 1);
        c.load(adult);
        h.assertTrue(
            shell.getUUID().equals(id)
                && shell.constructionLimit() == shell.total()
                && !shell.complete()
                && !shell.fragmentPresent(1),
            "Adult extends same UUID/mask; does not repair damaged baby shell");
        int before = shell.step();
        shell.grow(c, 1);
        h.assertTrue(
            shell.step() > before && !shell.fragmentPresent(1),
            "Progress adds whole adult fragments while keeping old bore");
        shell.discard();
        c.discard();
      }
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void morphSpecificBabiesKeepStageHitboxGenomeAndShellAfterReload(GameTestHelper h) {
    var a = arena(h);
    for (var m : ShoreMorph.values()) {
      var c = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
      c.ecosystemId = a.id;
      c.born(com.taremon.anchorlib.biology.genetics.Genome17.baseline(), UUID.randomUUID(), .4);
      c.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
      h.getLevel().addFreshEntity(c);
      c.debugPause();
      var visual = com.taremon.shores.biology.BabyVisual.of(m);
      h.assertTrue(
          c.babyVisual()
              && Math.abs(c.getBbWidth() - visual.width()) < .00001
              && Math.abs(c.getBbHeight() - visual.height()) < .00001,
          "Baby collider matches actual Morph: " + m);
      if (m.guild == ShoreGuilds.GASTROPOD && m != ShoreMorph.SEA_SLUG) {
        c.debugCreateShell();
        var shell = c.shell();
        h.assertTrue(
            shell != null
                && shell
                    .kind()
                    .equals(m == ShoreMorph.MUREX ? "baby_murex_shell" : "baby_turban_snail_shell"),
            "Naked hatch constructs the appropriate juvenile physical shell");
        shell.step(shell.total());
        shell.removeFragment(3);
        var reload = ShoreContent.SHELL.get().create(h.getLevel());
        reload.load(shell.saveWithoutId(new CompoundTag()));
        h.assertTrue(
            reload.step() == shell.step()
                && !reload.fragmentPresent(3)
                && reload.owner.equals(c.getUUID()),
            "Baby shell ownership, growth and damage persist");
        reload.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
        shell.discard();
      }
      var copy = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
      copy.load(c.saveWithoutId(new CompoundTag()));
      h.assertTrue(
          copy.babyVisual()
              && copy.lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY
              && copy.genetics.genome().equals(c.genetics.genome())
              && copy.motherId.equals(c.motherId),
          "Real NBT preserves juvenile stage/genome/parent: " + m);
      h.assertTrue(
          Math.abs(copy.getBbWidth() - visual.width()) < .00001, "Reload updates baby hitbox");
      copy.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
      c.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 150)
  public static void mobileCrabAndShrimpExploreWithoutUtilityFoodCandidate(GameTestHelper h) {
    var a = arena(h);
    for (int x = -6; x <= 6; x++)
      for (int z = -6; z <= 6; z++)
        for (int y = -1; y <= 3; y++)
          h.getLevel()
              .setBlock(
                  a.pos.offset(x, y, z),
                  (y == -1 ? Blocks.STONE : Blocks.WATER).defaultBlockState(),
                  2);
    TerrainFixture.resume(h.getLevel(),a,2);
    var start = new java.util.HashMap<ArticulatedBody, net.minecraft.world.phys.Vec3>();
    for (var morph : List.of(ShoreMorph.HERMIT_CRAB, ShoreMorph.CHONKY_SHRIMP)) {
      var c = ShoreContent.CREATURES.get(morph).get().create(h.getLevel());
      c.ecosystemId = a.id;
      c.genetics.set(com.taremon.anchorlib.biology.genetics.Genome17.baseline());
      c.hunger = 100;
      c.energy = 1000;
      c.setPos(
          a.pos.getX() + (morph == ShoreMorph.HERMIT_CRAB ? -.5 : .5),
          a.pos.getY() + .2,
          a.pos.getZ() + .5);
      h.getLevel().addFreshEntity(c);
      start.put(c, c.position());
    }
    h.runAfterDelay(
        120,
        () -> {
          for (var entry : start.entrySet())
            h.assertTrue(
                entry.getKey().distanceToSqr(entry.getValue()) > .25,
                "No eligible discretionary Utility candidate must not freeze exploration: "
                    + entry.getKey().morph()
                    + " "
                    + entry.getKey().state()
                    + " "
                    + entry.getKey().inspectionHistory());
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void filteringSettlementOutsideAnchorCannotCrash(GameTestHelper h) {
    var a = arena(h);
    var c = ShoreContent.CREATURES.get(ShoreMorph.MUSSEL).get().create(h.getLevel());
    c.ecosystemId = a.id;
    c.setPos(a.pos.getX() + 100, a.pos.getY(), a.pos.getZ());
    c.foodDemand = 5;
    c.filterTicks = 100;
    a.members.add(c);
    EcosystemData.settleLocal(h.getLevel(), a);
    h.assertTrue(
        c.foodDemand == 0 && a.lastConsumption == 0,
        "Outside member resets demand without looking up an invalid cell or receiving free food");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 260)
  public static void livingShellReproductionPaysRealReserveAndSurvivesReload(GameTestHelper h) {
    var a = arena(h);
    a.spatial(h.getLevel()).request(0);
    var cell = a.biology.cell(0);
    cell.phyto = 1000;
    cell.oxygen = .9;
    var owner = ShoreContent.CREATURES.get(ShoreMorph.TURBAN_SNAIL).get().create(h.getLevel());
    owner.ecosystemId = a.id;
    owner.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    owner.setNoGravity(true);
    h.getLevel().addFreshEntity(owner);
    owner.debugPause();
    owner.debugCreateShell();
    var shell = owner.shell();
    shell.kind("baby_turban_snail_shell");
    shell.step(shell.total());
    shell.removeFragment(10);
    var sponge = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    sponge.setPos(shell.position());
    sponge.initializeManual(a);
    sponge.genetics.set(com.taremon.anchorlib.biology.genetics.Genome17.baseline());
    sponge.cycle.mode = PorousFilterFeeding.Mode.HOSTED;
    sponge.cycle.host = shell.getUUID();
    sponge.attachment().attach(shell.getUUID(), 0, 0, 0);
    shell.spongeId = sponge.getUUID();
    h.getLevel().addFreshEntity(sponge);
    sponge.debugPaused = true;
    // Feed actual cell material through the production cycle; high hunger is a controlled fixture
    // input.
    h.runAfterDelay(
        40,
        () -> {
          for (int i = 0; i < shell.total() * 2 && shell.mineralFragments() > 0; i++) {
            // Isolate conversion from the paid reproduction measurement below.
            sponge.cycle.matureTicks = 0;
            sponge.cycleStats(500, 900, 800);
            ExecutionFixture.advance(sponge, 20);
            sponge.cycle.tick(sponge, h.getLevel(), a, 20);
          }
          h.assertTrue(
              shell.mineralFragments() == 0
                  && shell.voxels.tissue(shell.step()) == shell.voxels.presentCount(shell.step()),
              "All surviving real fragments become living tissue; original hole remains");
          h.assertTrue(!shell.fragmentPresent(10), "Full conversion cannot repair drilled history");
          sponge.cycle.matureTicks = 2400;
          sponge.cycleStats(500, 900, 800);
          double before = sponge.cycle.mass() + cell.phyto + cell.detritus + cell.abiotic;
          ExecutionFixture.advance(sponge, 20);
          sponge.cycle.tick(sponge, h.getLevel(), a, 20);
          double offspring = 0;
          int children = 0;
          var offspringEntities = new java.util.ArrayList<PorousBody>();
          for (var id : a.spongeColonies)
            if (!id.equals(sponge.getUUID())
                && h.getLevel().getEntity(id) instanceof PorousBody child) {
              offspring += child.cycle.mass();
              children++;
              h.assertTrue(
                  child.cycle.mode == PorousFilterFeeding.Mode.PROPAGULE,
                  "Mature living shell emits a physical local propagule");
              offspringEntities.add(child);
            }
          h.assertTrue(children == 1 && offspring > .079, "Exactly one paid visible offspring");
          h.assertTrue(
              sponge.cycle.cooldown > 0
                  && !sponge.cycle.emitted
                  && sponge.cycle.mode == PorousFilterFeeding.Mode.HOSTED,
              "Healthy reproduction keeps parent alive with persisted anti-loop cooldown");
          h.assertTrue(
              sponge.cycle.mass() + cell.phyto + cell.detritus + cell.abiotic + offspring
                  <= before + 1e-8,
              "Reproduction and metabolism do not mint biomass");
          offspringEntities.forEach(PorousBody::discard);
          var saved = sponge.saveWithoutId(new CompoundTag());
          var copy = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
          copy.load(saved);
          h.assertTrue(
              copy.cycle.cooldown == sponge.cycle.cooldown
                  && copy.cycle.matureTicks == sponge.cycle.matureTicks,
              "Maturity/cooldown survive reload");
          h.assertTrue(
              sponge.inspection().get("shellConversion").getAsDouble() == 1
                  && com.taremon.shores.network.InspectorNetwork.shellBiology(shell) == sponge,
              "100% living shell remains the same inspectable BORING_SPONGE");
          copy.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
          sponge.discard();
          h.assertTrue(
              shell.voxels.tissue(shell.step()) == 0
                  && shell.voxels.presentCount(shell.step()) == 0,
              "Death removes living tissue and cannot restore mineral shell");
          owner.discard();
          shell.discard();
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void retiredDecorationsMigrateWithoutRegistryGhosts(GameTestHelper h) {
    for (String old :
        List.of(
            "oyster_shell",
            "razor_limpet_shell",
            "soft_gastropod_body",
            "hermit_crab_body",
            "bivalve_body")) {
      var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("taremon_shores", old);
      h.assertTrue(
          BuiltInRegistries.BLOCK.get(id) == Blocks.AIR
              && BuiltInRegistries.ITEM.get(id) == net.minecraft.world.item.Items.AIR,
          "Retired decoration resolves to AIR: " + old);
    }
    h.assertTrue(
        ShoreCreativeTab.items().stream()
            .noneMatch(i -> BuiltInRegistries.ITEM.getKey(i).getPath().equals("oyster_shell")),
        "No retired Oyster item in Creative");
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 800)
  public static void paidSpongePropaguleReplacesHostVoxelsPreservingIdentity(GameTestHelper h) {
    var a = arena(h);
    TerrainFixture.resume(h.getLevel(),a,2);
    a.spatial(h.getLevel()).request(0);
    var cell = a.biology.cell(0);
    cell.phyto = 1000;
    cell.oxygen = .8;
    cell.abiotic = 100;
    var owner = ShoreContent.CREATURES.get(ShoreMorph.TURBAN_SNAIL).get().create(h.getLevel());
    owner.ecosystemId = a.id;
    owner.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    owner.setNoGravity(true);
    h.getLevel().addFreshEntity(owner);
    EcosystemData.get(h.getLevel()).register(owner);
    owner.debugCreateShell();
    var shell = owner.shell();
    shell.step(shell.total());
    shell.removeFragment(10);
    owner.debugPause();
    var shellId = shell.getUUID();
    var creator = shell.creator;
    h.assertTrue(
        com.taremon.shores.network.InspectorNetwork.shellBiology(shell) == owner,
        "A shell ray resolves its living owner through the canonical Inspector");
    var child = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    child.setPos(shell.position());
    child.initializeManual(a);
    child.cycle.newborn(.1);
    child.syncLifeMode();
    child.genetics.set(com.taremon.anchorlib.biology.genetics.Genome17.baseline());
    h.getLevel().addFreshEntity(child);
    EcosystemData.get(h.getLevel()).register(child);
    h.runAfterDelay(
        600,
        () -> {
          h.assertTrue(
              child.cycle.mode == PorousFilterFeeding.Mode.HOSTED
                  && shellId.equals(child.cycle.host),
              "Propagule reaches physical contact with an occupied gastropod shell");
          h.assertTrue(
              shell.getUUID().equals(shellId)
                  && owner.getUUID().equals(shell.owner)
                  && java.util.Objects.equals(creator, shell.creator),
              "Shared shell identity, owner and creator survive conversion");
          h.assertTrue(
              !shell.fragmentPresent(10) && shell.voxels.tissue(shell.step()) > 0,
              "Pre-existing hole persists and real surface voxels become living tissue");
          h.assertTrue(
              com.taremon.shores.network.InspectorNetwork.shellBiology(shell) == child,
              "A converted shell ray opens the actual hosted sponge, not its carrier");
          var liveSpongeId = shell.spongeId;
          shell.spongeId = java.util.UUID.randomUUID();
          h.assertTrue(
              com.taremon.shores.network.InspectorNetwork.shellBiology(shell) == owner,
              "Unloaded or stale sponge references safely fall back to reciprocal owner");
          shell.spongeId = liveSpongeId;
          var saved = child.saveWithoutId(new CompoundTag());
          var copy = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
          copy.load(saved);
          h.assertTrue(
              copy.cycle.host.equals(shellId) && copy.morph() == ShoreGuilds.BORING_SPONGE,
              "Hosted stage still has BORING_SPONGE identity and persistent host/genome");
          copy.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
          child.discard();
          owner.discard();
          shell.discard();
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 1800)
  public static void prolongedSpongeHungerProducesPaidTerminalPropagules(GameTestHelper h) {
    var a = arena(h);
    TerrainFixture.resume(h.getLevel(),a,2);
    a.spatial(h.getLevel()).request(0);
    var parent = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    parent.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    parent.initializeManual(a);
    parent.genetics.set(Genome17.baseline());
    parent.cycleStats(950, 900, 600);
    // Test an already deprived colony approaching its real physiological boundary.
    // Initial-water detritus and a funded reserve would invalidate severe deprivation.
    a.biology.cell(0).phyto = 0;
    a.biology.cell(0).detritus = 0;
    a.biology.cell(0).abiotic = 0; // This specialized sponge can also assimilate real minerals.

    parent.cycle.metabolism.reserve = 0;
    parent.cycle.stress = Math.max(0, AnimalPhysiology.day(a)
        * AnimalPhysiology.SPONGE.anoxiaGraceDays()
        * parent.genetics.profile().resilience() - 400);
    double original = parent.cycle.mass();
    h.getLevel().addFreshEntity(parent);
    EcosystemData.get(h.getLevel()).register(parent);
    h.runAfterDelay(
        100,
        () -> {
          h.assertTrue(
              parent.cycle.mode == PorousFilterFeeding.Mode.COLONY && !parent.cycle.emitted,
              "Brief stress does not emit or teleport spores");
        });
    h.runAfterDelay(
        1550,
        () -> {
          h.assertTrue(
              parent.cycle.emitted && parent.isRemoved(),
              "Sustained severe hunger causes terminal parent collapse: removed=" + parent.isRemoved()
                  + " reason=" + parent.getRemovalReason() + " ticks=" + parent.tickCount
                  + " age=" + parent.ecologicalAge() + " mode=" + parent.cycle.mode
                  + " stress=" + parent.cycle.stress + " reserve=" + parent.cycle.metabolism.reserve
                  + " emitted=" + parent.cycle.emitted + " cell=" + a.biology.cell(0).save());
          var children = new java.util.ArrayList<PorousBody>();
          for (var id : a.spongeColonies)
            if (h.getLevel().getEntity(id) instanceof PorousBody child
                && !child.getUUID().equals(parent.getUUID())) children.add(child);
          h.assertTrue(
              !children.isEmpty() && children.size() <= 2, "Bounded visible local propagules");
          h.assertTrue(
              children.stream().mapToDouble(c -> c.cycle.mass()).sum() < original,
              "Children contain only material paid from collapsing parent");
          for (var c : children) c.discard();
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void creativeAndGeologicalRegistry(GameTestHelper h) {
    var items = ShoreCreativeTab.items();
    var expected = BuiltInRegistries.ITEM.stream()
        .filter(i -> !com.taremon.shores.compat.RetiredContent.isRetired(i))
        .filter(i -> BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("taremon_shores")
            || i == com.taremon.anchorlib.environmentmodule.EnvironmentContent.TIDAL_MOON.get())
        .collect(java.util.stream.Collectors.toSet());
    h.assertTrue(new java.util.HashSet<>(items).equals(expected) && items.size() == expected.size(),
        "All active Shores items and external Moon, with no duplicates or retired entries");
    h.assertTrue(GeologicalContent.MATERIALS.size() == 18 + com.taremon.shores.GeologicalReskins.SKINS.size()
        && GeologicalContent.MATERIALS.stream().map(m -> m.id()).distinct().count() == GeologicalContent.MATERIALS.size(),
        "All base geological materials and registered reskins have distinct IDs");
    for (var m : GeologicalContent.MATERIALS) {
      h.assertTrue(m.slab().get() instanceof SlabBlock, "Slab exists");
      h.assertTrue(
          SubstrateLookup.mask(m.block().get().defaultBlockState()) == m.traits(),
          "Exact block traits " + m.id());
      h.assertTrue(
          SubstrateLookup.mask(m.slab().get().defaultBlockState()) == m.traits(),
          "Identical slab traits " + m.id());
      h.assertTrue(
          ScalarSources.salinity(m.block().get().defaultBlockState())
              == ScalarSources.salinity(m.slab().get().defaultBlockState()),
          "Slab salt source");
      h.assertTrue(
          ScalarSources.heat(m.block().get().defaultBlockState())
              == ScalarSources.heat(m.slab().get().defaultBlockState()),
          "Slab heat source");
      h.assertTrue(
          ScalarSources.cold(m.block().get().defaultBlockState())
              == ScalarSources.cold(m.slab().get().defaultBlockState()),
          "Slab cold source");
    }
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void allManualItemsCreateRealResourcesWithoutFakeEntities(GameTestHelper h) {
    var a = arena(h);
    long entities =
        java.util.stream.StreamSupport.stream(h.getLevel().getAllEntities().spliterator(), false)
            .count();
    for (String id :
        List.of("phytoplankton", "zooplankton", "detritus", "abiotic", "macroalgae", "coral")) {
      var item =
          BuiltInRegistries.ITEM.get(
              net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                  "taremon_shores", id + "_spawn_egg"));
      h.assertTrue(item instanceof BiologySpawnItem, "Manual spawn item registered: " + id);
      h.assertTrue(
          BiologySpawnItem.introduce(h.getLevel(), a.pos, id), "Functional introduction: " + id);
    }
    h.assertTrue(
        a.biology.cell(0).phyto > 0
            && a.biology.cell(0).zoo > 0
            && a.biology.cell(0).detritus > 0
            && a.biology.cell(0).abiotic > 0,
        "Actual resource pools changed");
    h.assertTrue(a.biology.at(0).size() == 2, "Two independent sessile individuals");
    h.assertTrue(
        java.util.stream.StreamSupport.stream(h.getLevel().getAllEntities().spliterator(), false)
                .count()
            == entities,
        "No artificial entities for aggregate resources/sessile organisms");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void haliteGypsumAndSlabSourcesAffectRealSalinity(GameTestHelper h) {
    var a = arena(h);
    var halite =
        GeologicalContent.MATERIALS.stream()
            .filter(m -> m.id().equals("halite"))
            .findFirst()
            .orElseThrow();
    var gypsum =
        GeologicalContent.MATERIALS.stream()
            .filter(m -> m.id().equals("gypsum"))
            .findFirst()
            .orElseThrow();
    BlockPos source = a.pos.below();
    var layout = a.grid(h.getLevel().dimension().location().toString()).layout();
    java.util.function.DoubleSupplier expectedTarget = () -> {
      double salt = 0, fresh = 0;
      for (int x = 0; x < 3; x++)
        for (int y = 0; y < 3; y++)
          for (int z = 0; z < 3; z++) {
            var state = h.getLevel().getBlockState(new BlockPos(
                (int) layout.minX(0) + x, (int) layout.minY(0) + y, (int) layout.minZ(0) + z));
            salt += ScalarSources.salinity(state);
            fresh += ScalarSources.freshening(state);
          }
      return SalinityResponse.target(salt, fresh);
    };
    h.getLevel().setBlock(source, Blocks.STONE.defaultBlockState(), 2);
    a.spatial(h.getLevel()).invalidate(source);
    double baseline = a.spatial(h.getLevel()).request(0).saltTarget;
    var haliteState = halite.block().get().defaultBlockState();
    var gypsumState = gypsum.slab().get().defaultBlockState();
    h.assertTrue(ScalarSources.salinity(haliteState) > 0 && ScalarSources.salinity(gypsumState) > 0,
        "Both authored materials, including the slab, carry a real salinity-source intensity");
    h.getLevel().setBlock(source, haliteState, 2);
    a.spatial(h.getLevel()).invalidate(source);
    double strong = a.spatial(h.getLevel()).request(0).saltTarget;
    h.assertTrue(Math.abs(strong - expectedTarget.getAsDouble()) < 1e-12 && strong > baseline,
        "Real halite source updates the physical cell target according to its configured intensity");
    h.getLevel().setBlock(source, gypsumState, 2);
    a.spatial(h.getLevel()).invalidate(source);
    double weak = a.spatial(h.getLevel()).request(0).saltTarget;
    h.assertTrue(Math.abs(weak - expectedTarget.getAsDouble()) < 1e-12 && weak > baseline,
        "Real gypsum slab source updates the target without inventing a material ordering");
    a.biology.cell(0).advance(100, true, 0, strong);
    h.assertTrue(a.spatial(h.getLevel()).scalar(0, "salinity").value() > .5, "Real scalar changes");
    h.assertTrue(
        (SubstrateLookup.mask(halite.block().get().defaultBlockState())
                & SubstrateTraits.CALCAREOUS.bit)
            == 0,
        "Halite is not calcareous");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void supportsInvalidateOnRealBlockChangeWithoutContinuousScan(GameTestHelper h) {
    var a = arena(h);
    var spatial = a.spatial(h.getLevel());
    var first = spatial.spawn(0, SessileOrganism.Kind.MACROALGAE);
    var otherSupport = spatial.request(0).supports.stream().filter(v -> v.block() != first.support).findFirst().orElseThrow();
    var second = spatial.spawn(0, SessileOrganism.Kind.MACROALGAE, otherSupport);
    h.assertTrue(
        first != null && second != null && !first.id.equals(second.id),
        "Multiple independent organisms per cell");
    long scans = spatial.scans;
    for (int i = 0; i < 100; i++) spatial.request(0);
    h.assertTrue(spatial.scans == scans, "No idle support re-scan per organism/frame");
    h.getLevel().setBlock(BlockPos.of(first.support), Blocks.AIR.defaultBlockState(), 2);
    h.assertTrue(spatial.cached(0).dirty, "Actual setBlock hook invalidates support");
    spatial.request(0);
    h.assertTrue(
        !first.attachmentValid && second.attachmentValid,
        "Only removed support invalidates its organism");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void realBivalvesCompeteForCellPoolAndIgnoreRetiredFood(GameTestHelper h) {
    var a = arena(h);
    TerrainFixture.resume(h.getLevel(),a,2);
    a.food = 1000;
    var one = ShoreContent.CREATURES.get(ShoreMorph.MUSSEL).get().create(h.getLevel());
    var two = ShoreContent.CREATURES.get(ShoreMorph.MUSSEL).get().create(h.getLevel());
    for (var c : List.of(one, two)) {
      c.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
      c.ecosystemId = a.id;
      c.filterTicks = 100;
      c.foodDemand = 8;
      c.hunger = 900;
      c.metabolism.reserve = 0;
      a.members.add(c);
    }
    a.biology.cell(0).phyto = 10;
    a.biology.cell(0).known = true;
    a.biology.cell(0).aquatic = true;
    EcosystemData.settleLocal(h.getLevel(), a);
    h.assertTrue(
        a.biology.cell(0).phyto == 0
            && Math.abs(a.biology.cell(0).detritus - 1.8) < 1e-8
            && Math.abs(a.biology.cell(0).abiotic - .2) < 1e-8
            && Math.abs(one.metabolism.reserve + two.metabolism.reserve - 8) < 1e-8
            && a.lastConsumption == 10,
        "Shared phyto paid once; only bounded digestion waste returns");
    h.assertTrue(
        one.hunger == two.hunger && one.hunger < 900, "Scarce local food divided proportionally");
    a.biology.cell(0).detritus = 0;
    for (var c : List.of(one, two)) {
      c.filterTicks = 100;
      c.foodDemand = 8;
    }
    int hunger = one.hunger;
    EcosystemData.settleLocal(h.getLevel(), a);
    h.assertTrue(
        a.lastConsumption == 0 && one.hunger == hunger && a.food == 1000,
        "Retired Anchor food pays nothing");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void spongeManualDeathCreditsAbioticOnceAndLegacyColonizationStops(
      GameTestHelper h) {
    var a = arena(h);
    h.assertTrue(
        BiologySpawnItem.introduce(h.getLevel(), a.pos, "boring_sponge"), "Manual sponge spawn");
    var sponge = h.getLevel().getEntity(a.spongeColonies.iterator().next());
    h.assertTrue(sponge instanceof PorousBody, "Existing sponge Entity preserved");
    TerrainFixture.resume(h.getLevel(),a,2);
    long count =
        java.util.stream.StreamSupport.stream(h.getLevel().getAllEntities().spliterator(), false)
            .filter(e -> e instanceof PorousBody)
            .count();
    PorousBody.colonize(h.getLevel(), EcosystemData.get(h.getLevel()), a);
    h.assertTrue(
        java.util.stream.StreamSupport.stream(h.getLevel().getAllEntities().spliterator(), false)
                .filter(e -> e instanceof PorousBody)
                .count()
            == count,
        "No spontaneous legacy colony");
    sponge.discard();
    double mass = a.biology.cell(0).abiotic;
    sponge.discard();
    h.assertTrue(
        mass > 0 && a.biology.cell(0).abiotic == mass, "Sponge death adds mass exactly once");
    var saved = sponge.saveWithoutId(new CompoundTag());
    var copy = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    copy.load(saved);
    copy.discard();
    h.assertTrue(a.biology.cell(0).abiotic == mass, "Saved death guard prevents duplication");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void anchorSaveMigrationPreservesNewStoresWithoutConvertingLegacyFood(
      GameTestHelper h) {
    var a = arena(h);
    a.food = 999;
    var o = a.spatial(h.getLevel()).spawn(0, SessileOrganism.Kind.CORAL);
    a.biology.cell(0).detritus = 12;
    o.biomass = 5;
    o.health = .7;
    double phytoBefore = a.biology.cell(0).phyto, zooBefore = a.biology.cell(0).zoo;
    var root =
        EcosystemData.get(h.getLevel()).save(new CompoundTag(), h.getLevel().registryAccess());
    try {
      var method =
          EcosystemData.class.getDeclaredMethod(
              "load", CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
      method.setAccessible(true);
      var copy = (EcosystemData) method.invoke(null, root, h.getLevel().registryAccess());
      var b = copy.anchors.get(a.id);
      h.assertTrue(
          b.biology.cell(0).detritus == 12
              && b.biology.cell(0).phyto == phytoBefore
              && b.biology.cell(0).zoo == zooBefore,
          "Retired food does not mint resource biomass");
      h.assertTrue(
          b.biology.get(o.id).save().equals(o.save()), "Individual/seed/age/physiology round-trip");
      h.assertTrue(b.clock.units() == a.clock.units(), "Clock preserved");
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void newSamplingIsBudgetedAndNeverForcesDistantChunks(GameTestHelper h) {
    var a = arena(h);
    int before = h.getLevel().getChunkSource().getLoadedChunksCount();
    var spatial = a.spatial(h.getLevel());
    for (int i = 0; i < MarineCellGrid.cellCount(); i++)
      spatial.request(MarineCellGrid.keyAtIndex(i));
    h.assertTrue(
        spatial.scansThisTick() <= BiologyRates.SCAN_BUDGET, "Shared bounded 27-block surveys");
    h.assertTrue(
        h.getLevel().getChunkSource().getLoadedChunksCount() == before,
        "No chunk forcing during complete request traversal");
    done(h, a);
  }
}

