package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.inspection.*;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_cnidarian_qa")
@PrefixGameTestTemplate(false)
public final class CnidarianGameTests {

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void stolonFragmentPreservesGenomeMemoryMatterAndReload(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    var e = create(h, a, CnidarianMorph.ANEMONE, true);
    e.cycle.body = 1;
    e.cycle.metabolism.reserve = .8;
    e.cycle.reproduction.reservedMass = .2;
    e.cycle.hunger = .4;
    e.cycle.energy = .7;
    e.cycle.happiness = .6;
    e.cycle.colony.nodes.add(new CnidarianColonyShape.PolypNode(16, 0, 0, 0, .2));
    e.cycle.buildRoots(e, l);
    e.record("REMEMBERED_SITE original history");
    double before = e.cycle.mass();
    var genome = e.genetics.genome();
    var clone = e.fragmentPolyp(l, a, 1);
    h.assertTrue(clone != null, "Real fragment added");
    h.assertTrue(clone.genetics.genome().equals(genome), "No mutation in physical clone");
    h.assertTrue(
        clone.inspectionHistory().stream().anyMatch(v -> v.contains("REMEMBERED_SITE")),
        "History inherited");
    h.assertTrue(
        Math.abs(before - e.cycle.mass() - clone.cycle.mass()) < 1e-10,
        "All body, organic and reproductive reserves conserved");
    h.assertTrue(
        clone.cycle.body < e.cycle.body / 50,
        "Small native polyp receives a proportionate solid-voxel share");
    h.assertTrue(
        clone.life.stage() == AnimalLifeHistory.AgeStage.BABY
            && clone.ecologicalAge() == e.ecologicalAge(),
        "Polyp form preserves inherited clock");
    h.assertTrue(
        clone.cycle.hunger == .4 && clone.cycle.energy == .7 && clone.cycle.happiness == .6,
        "Intensive physiological states inherited");
    var saved = clone.saveWithoutId(new CompoundTag());
    var copy = ShoreContent.CNIDARIAN.get().create(l);
    copy.load(saved);
    h.assertTrue(
        copy.genetics.genome().equals(genome)
            && Math.abs(copy.cycle.mass() - clone.cycle.mass()) < 1e-10
            && copy.inspectionHistory().equals(clone.inspectionHistory()),
        "Clone identity/genome/matter/memory survives NBT");
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void damagedMedusaActuallyEscapesWithoutNeighborHabitat(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    var e = create(h, a, CnidarianMorph.JELLYFISH, true);
    var attacker =
        net.neoforged.neoforge.common.util.FakePlayerFactory.get(
            l, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "JellyEscapeQA"));
    attacker.setPos(e.position().add(-1, 0, 0));
    e.hurt(l.damageSources().playerAttack(attacker), .1f);
    e.cycle.tick(e, l, a, 20);
    e.refreshVisualState();
    h.assertTrue(
        e.biologicalAction().equals("FLEE") && e.cycle.movementTarget != null,
        "Real Utility FLEE supplies a physical route without cached neighbor habitat");
    var origin = e.position();
    double energy = e.cycle.energy;
    try {
      var steer =
          ModularBody.class.getDeclaredMethod(
              "steer", net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class);
      steer.setAccessible(true);
      for (int i = 0; i < 10; i++) steer.invoke(e, l, a);
      h.assertTrue(
          e.getX() > origin.x + .08 && e.position().distanceTo(origin) > .08,
          "Actual Entity.move escapes away from the attacker");
      h.assertTrue(
          e.cycle.energy < energy && e.visualAction().equals("FLEE"),
          "Movement pays energy while keeping the flee animation");
      e.hurt(l.damageSources().playerAttack(attacker), .1f);
      var before = e.position();
      steer.invoke(e, l, a);
      h.assertTrue(
          e.position().distanceTo(before) > .005,
          "Another hit repairs the route before the next maintenance decision");
    } catch (ReflectiveOperationException ex) {
      throw new RuntimeException(ex);
    }
    var paused = e.position();
    for (int i = 0; i < 3; i++) e.tick();
    h.assertTrue(e.position().equals(paused), "Paused simulation still freezes escape");
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void medusaEscapeDeflectsAtPhysicalWall(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    var e = create(h, a, CnidarianMorph.JELLYFISH, true);
    e.setPos(a.pos.getX() + .65, e.getY(), e.getZ());
    for (int y = 0; y <= 2; y++)
      l.setBlock(a.pos.offset(1, y, 0), Blocks.STONE.defaultBlockState(), 2);
    var attacker =
        net.neoforged.neoforge.common.util.FakePlayerFactory.get(
            l, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "JellyWallQA"));
    attacker.setPos(e.position().add(-1, 0, 0));
    e.hurt(l.damageSources().playerAttack(attacker), .1f);
    e.cycle.tick(e, l, a, 20);
    e.refreshVisualState();
    var origin = e.position();
    try {
      var steer =
          ModularBody.class.getDeclaredMethod(
              "steer", net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class);
      steer.setAccessible(true);
      for (int i = 0; i < 12; i++) steer.invoke(e, l, a);
    } catch (ReflectiveOperationException ex) {
      throw new RuntimeException(ex);
    }
    h.assertTrue(
        e.position().distanceTo(origin) > .08,
        "Blocked first direction selects another local water route");
    h.assertTrue(
        l.noCollision(e, e.getBoundingBox())
            && l.getFluidState(e.blockPosition()).is(net.minecraft.tags.FluidTags.WATER),
        "Escape preserves solid collision and water bounds");
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void restingMedusaDriftsForFreeThenPaysToResist(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    TerrainFixture.moon(l, a);
    var e = create(h, a, CnidarianMorph.JELLYFISH, true);
    e.cycle.energy = .01;
    e.cycle.hunger = .1;
    e.cycle.tick(e, l, a, 20);
    e.refreshVisualState();
    h.assertTrue(
        e.biologicalAction().equals("REST") && e.cycle.movementTarget == null,
        "Real Utility REST has no artificial swimming target");
    long key = a.grid(l.dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    var cell = a.environment(l).cell(key);
    try {
      var values = cell.getClass().getDeclaredField("values");
      values.setAccessible(true);
      var channels = (double[]) values.get(cell);
      channels[5] = channels[13] = .6;
      channels[6] = channels[14] = .1;
      var steer =
          ModularBody.class.getDeclaredMethod(
              "steer", net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class);
      steer.setAccessible(true);
      var before = e.position();
      double energy = e.cycle.energy, hunger = e.cycle.hunger;
      for (int i = 0; i < 10; i++) steer.invoke(e, l, a);
      h.assertTrue(
          e.getX() > before.x + .10 && e.getY() > before.y,
          "Actual REST displacement follows the real cached XYZ current");
      h.assertTrue(
          e.cycle.energy == energy && e.cycle.hunger == hunger,
          "Passive current displacement is not charged as swimming");
      var attacker =
          net.neoforged.neoforge.common.util.FakePlayerFactory.get(
              l, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "JellyFlowQA"));
      attacker.setPos(e.position().add(1, 0, 0));
      e.hurt(l.damageSources().playerAttack(attacker), .1f);
      e.cycle.tick(e, l, a, 20);
      e.refreshVisualState();
      h.assertTrue(e.biologicalAction().equals("FLEE"), "Damage still interrupts resting drift");
      energy = e.cycle.energy;
      steer.invoke(e, l, a);
      h.assertTrue(
          e.cycle.energy < energy
              && e.flowTraits(com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC)
                      .compensation()
                  > 0,
          "Active escape pays physical current compensation");
    } catch (ReflectiveOperationException ex) {
      throw new RuntimeException(ex);
    }
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void gastropodsAndCoastalBabiesRideTheSameCurrent(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    TerrainFixture.moon(l, a);
    long key =
        a.grid(l.dimension().location().toString())
            .cellAt(a.pos.getX() + .5, a.pos.getY() + .75, a.pos.getZ() + .5);
    var cell = a.environment(l).cell(key);
    try {
      var values = cell.getClass().getDeclaredField("values");
      values.setAccessible(true);
      var channels = (double[]) values.get(cell);
      channels[5] = channels[13] = 1;
      var water =
          net.minecraft.world.entity.Entity.class.getDeclaredMethod(
              "updateInWaterStateAndDoFluidPushing");
      water.setAccessible(true);
      for (var morph :
          java.util.List.of(
              ShoreMorph.TURBAN_SNAIL,
              ShoreMorph.MUREX,
              ShoreMorph.SEA_SLUG,
              ShoreMorph.CLAM,
              ShoreMorph.MUSSEL,
              ShoreMorph.OYSTER,
              ShoreMorph.RAZOR_LIMPET,
              ShoreMorph.HERMIT_CRAB))
        for (boolean baby : new boolean[] {false, true}) {
          if (!baby && morph.guild != ShoreGuilds.GASTROPOD) continue;
          var e = ShoreContent.CREATURES.get(morph).get().create(l);
          e.ecosystemId = a.id;
          if (baby) e.born(com.taremon.anchorlib.biology.genetics.Genome17.baseline(), null, .5);
          e.setPos(a.pos.getX() + .5, a.pos.getY() + .75, a.pos.getZ() + .5);
          e.setNoAi(true);
          l.addFreshEntity(e);
          water.invoke(e);
          e.setState("REST", "idle", "Current QA");
          h.assertTrue(
              e.currentDriftEnabled(), "Free-water drift enabled for " + morph + " baby=" + baby);
          var origin = e.position();
          int energy = e.energy, hunger = e.hunger;
          double matter = e.bodyMass() + e.metabolism.reserve;
          for (int i = 0; i < 8; i++) e.travel(net.minecraft.world.phys.Vec3.ZERO);
          h.assertTrue(
              e.getX() > origin.x + .15, "Actual passive travel for " + morph + " baby=" + baby);
          h.assertTrue(
              e.energy == energy
                  && e.hunger == hunger
                  && e.bodyMass() + e.metabolism.reserve == matter,
              "Passive travel does not burn propulsion or alter tissue for " + morph);
          e.setPos(origin.add(0, .5, 0));
          e.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
          water.invoke(e);
          e.setState(
              "EXPLORE",
              "swim",
              "Current QA active compensation after completed rest in open water");
          e.getMoveControl().setWantedPosition(e.getX() + .5, e.getY(), e.getZ(), .5);
          energy = e.energy;
          for (int i = 0; i < 25; i++) e.travel(new net.minecraft.world.phys.Vec3(0, 0, .05));
          h.assertTrue(
              e.energy < energy,
              "Active current compensation accumulates real energy cost for "
                  + morph
                  + " baby="
                  + baby);
          e.debugPause();
          var paused = e.position();
          e.travel(net.minecraft.world.phys.Vec3.ZERO);
          h.assertTrue(e.position().equals(paused), "Pause freezes drift");
          e.discard();
        }
    } catch (ReflectiveOperationException ex) {
      throw new RuntimeException(ex);
    }
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void freePolypsDriftWhileAttachedPolypsStayAnchored(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    TerrainFixture.moon(l, a);
    long key =
        a.grid(l.dimension().location().toString())
            .cellAt(a.pos.getX() + .5, a.pos.getY() + .75, a.pos.getZ() + .5);
    var cell = a.environment(l).cell(key);
    try {
      var values = cell.getClass().getDeclaredField("values");
      values.setAccessible(true);
      var channels = (double[]) values.get(cell);
      channels[5] = channels[13] = .8;
      var steer =
          ModularBody.class.getDeclaredMethod(
              "steer", net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class);
      steer.setAccessible(true);
      for (var morph : java.util.List.of(CnidarianMorph.ANEMONE, CnidarianMorph.JELLYFISH)) {
        var e = create(h, a, morph, false);
        e.attachment().detach();
        e.setPos(a.pos.getX() + .5, a.pos.getY() + .75, a.pos.getZ() + .5);
        var before = e.position();
        double energy = e.cycle.energy;
        for (int i = 0; i < 6; i++) steer.invoke(e, l, a);
        h.assertTrue(
            e.getX() > before.x + .08 && e.getY() < before.y,
            "Detached " + morph + " polyp drifts and retains gravity");
        h.assertTrue(e.cycle.energy == energy, "No passive polyp propulsion cost");
        e.discard();
        var fixed = create(h, a, morph, false);
        fixed.attachment().substrate(a.pos.below().asLong());
        before = fixed.position();
        for (int i = 0; i < 6; i++) steer.invoke(fixed, l, a);
        h.assertTrue(
            fixed.position().equals(before),
            "Attached " + morph + " polyp stays on its physical substrate");
        fixed.discard();
      }
    } catch (ReflectiveOperationException ex) {
      throw new RuntimeException(ex);
    }
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void newbornCrabsAndSeahorsesKeepFreeDriftWithoutPropulsion(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    TerrainFixture.moon(l, a);
    long key =
        a.grid(l.dimension().location().toString())
            .cellAt(a.pos.getX() + .5, a.pos.getY() + .75, a.pos.getZ() + .5);
    var cell = a.environment(l).cell(key);
    try {
      var values = cell.getClass().getDeclaredField("values");
      values.setAccessible(true);
      var channels = (double[]) values.get(cell);
      channels[5] = channels[13] = .8;
      var water =
          net.minecraft.world.entity.Entity.class.getDeclaredMethod(
              "updateInWaterStateAndDoFluidPushing");
      water.setAccessible(true);
      var support =
          com.taremon.shores.fauna.MetabolicBody.class.getDeclaredMethod(
              "physicalSupport", double.class);
      support.setAccessible(true);
      for (var morph :
          java.util.List.of(
              com.taremon.shores.fauna.FaunaMorph.SHORE_CRAB,
              com.taremon.shores.fauna.FaunaMorph.SEAHORSE)) {
        var e = ShoreContent.FAUNA.get(morph).get().create(l);
        e.ecosystemId = a.id;
        e.born(com.taremon.anchorlib.biology.genetics.Genome17.baseline(), null, null, .4);
        e.setPos(a.pos.getX() + .5, a.pos.getY() + .75, a.pos.getZ() + .5);
        l.addFreshEntity(e);
        water.invoke(e);
        var before = e.position();
        double energy = e.energyScore(), hunger = e.hungerScore();
        for (int i = 0; i < 6; i++) support.invoke(e, 1.);
        h.assertTrue(
            e.getX() > before.x + .08, "Free crab-guild baby follows the current: " + morph);
        h.assertTrue(
            e.energyScore() == energy && e.hungerScore() == hunger,
            "No passive propulsion expense: " + morph);
        e.discard();
      }
    } catch (ReflectiveOperationException ex) {
      throw new RuntimeException(ex);
    }
    done(h, a);
  }

  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var l = h.getLevel();
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    var a = EcosystemData.get(l).add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Independent Anchor");
    a.simulationRate(0);
    for (int x = -1; x <= 3; x++)
      for (int z = -1; z <= 3; z++) {
        l.setBlock(p.offset(x, -1, z), Blocks.SAND.defaultBlockState(), 2);
        for (int y = 0; y <= 3; y++)
          l.setBlock(p.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
      }
    long key =
        a.grid(l.dimension().location().toString())
            .cellAt(p.getX() + .5, p.getY() + .002, p.getZ() + .5);
    a.spatial(l).request(key);
    a.environment(l).cell(key);
    a.environment(l).depth(key, true);
    var c = a.biology.cell(key);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.zoo = 100;
    c.oxygen = .8;
    c.salinity = .65;
    return a;
  }

  private static ModularBody create(
      GameTestHelper h, EcosystemData.Anchor a, CnidarianMorph m, boolean adult) {
    var e = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    e.setPos(a.pos.getX() + .5, a.pos.getY() + .002, a.pos.getZ() + .5);
    e.initialize(a, m, adult);
    if (m == CnidarianMorph.ANEMONE) e.attachment().substrate(a.pos.below().asLong());
    h.getLevel().addFreshEntity(e);
    return e;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var p : java.util.List.copyOf(a.participants.values()))
      if (p instanceof net.minecraft.world.entity.Entity e) e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void registryGenomeCycleReload(GameTestHelper h) {
    var a = arena(h);
    var e = create(h, a, CnidarianMorph.JELLYFISH, false);
    h.assertTrue(
        e.life.stage() == AnimalLifeHistory.AgeStage.BABY
            && e.cycle.mode == ModularFeeding.LifeMode.POLYP,
        "Baby jelly is polyp");
    e.cycle.mother = java.util.UUID.randomUUID();
    e.cycle.spawnUntil = 18000;
    var copy = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    copy.load(e.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        e.getUUID().equals(copy.getUUID()) && e.genetics.genome().equals(copy.genetics.genome()),
        "Identity/genome reload");
    h.assertTrue(
        copy.cycle.mother.equals(e.cycle.mother) && copy.cycle.spawnUntil == 18000,
        "Parents and physiological cycle reload");
    h.assertTrue(
        !java.util.Arrays.asList(ShoreGuilds.values()).contains(e.morph().guild()),
        "No artificial decline");
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void realPauseFreezesEverything(GameTestHelper h) {
    var a = arena(h);
    var e = create(h, a, CnidarianMorph.JELLYFISH, false);
    e.cycle.mode = ModularFeeding.LifeMode.STROBILATING;
    e.cycle.strobilation = 50;
    e.cycle.movementTarget = e.position().add(2, 0, 0);
    var state = e.saveWithoutId(new CompoundTag());
    var at = e.position();
    for (int i = 0; i < 40; i++) e.tick();
    h.assertTrue(
        e.ecologicalAge() == 0 && e.cycle.strobilation == 50 && e.cycle.decisions.decisions == 0,
        "Clock, progress and decisions freeze");
    h.assertTrue(
        e.position().equals(at) && e.getDeltaMovement().lengthSqr() == 0, "Pause halts motion");
    h.assertTrue(e.cycle.metabolism.reserve == .25, "No paused respiration");
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void metamorphosisKeepsIndividual(GameTestHelper h) {
    var a = arena(h);
    var e = create(h, a, CnidarianMorph.JELLYFISH, false);
    e.cycle.mode = ModularFeeding.LifeMode.STROBILATING;
    e.cycle.strobilation = 580;
    var id = e.getUUID();
    var genome = e.genetics.genome();
    e.cycle.tick(e, h.getLevel(), a, 20);
    h.assertTrue(
        e.cycle.mode == ModularFeeding.LifeMode.MEDUSA
            && e.life.stage() == AnimalLifeHistory.AgeStage.ADULT,
        "Persistent strobilation finishes medusa");
    h.assertTrue(
        e.getUUID().equals(id)
            && e.genetics.genome().equals(genome)
            && a.participants.values().size() == 1,
        "Same UUID/genome and exactly one entity");
    h.assertTrue(
        e.attachment().mode() == com.taremon.anchorlib.attachment.AttachmentState.Mode.DETACHED,
        "Medusa detached");
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void realInspectorIsReadOnly(GameTestHelper h) {
    var a = arena(h);
    var e = create(h, a, CnidarianMorph.ANEMONE, true);
    ShoreObservations.observe(h.getLevel(), a, e);
    var before = e.saveWithoutId(new CompoundTag());
    var stocks = a.biology.save();
    var doc =
        ShoreWorkspace.section(
                h.getLevel(),
                a,
                e.getUUID(),
                false,
                "debug.biology",
                0,
                0,
                "",
                "",
                0,
                java.util.List.of())
            .ui();
    h.assertTrue(
        doc.get("guild").getAsString().equals("CNIDARIAN")
            && doc.has("polypNodes")
            && doc.has("stolonNodes"),
        "Actual inspector exposes guild/cycle");
    h.assertTrue(
        before.equals(e.saveWithoutId(new CompoundTag())) && stocks.equals(a.biology.save()),
        "Inspection changes no organism or stocks");
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void deathCreditsFiniteMassExactlyOnce(GameTestHelper h) {
    var a = arena(h);
    var e = create(h, a, CnidarianMorph.JELLYFISH, true);
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    var c = a.biology.cell(key);
    double total = c.mass(), detritus = c.detritus, mass = e.cycle.mass();
    e.discard();
    e.discard();
    h.assertTrue(
        Math.abs(c.mass() - total - mass) < 1e-9
            && Math.abs(c.detritus - detritus - mass * .8) < 1e-9,
        "Finite death credit once");
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void supportRemovalAccumulatesStress(GameTestHelper h) {
    var a = arena(h);
    var e = create(h, a, CnidarianMorph.ANEMONE, true);
    e.cycle.hunger = .4;
    h.getLevel().setBlock(a.pos.below(), Blocks.WATER.defaultBlockState(), 2);
    e.cycle.tick(e, h.getLevel(), a, 20);
    h.assertTrue(
        e.cycle.stress > 0 && !e.isRemoved() && !e.cycle.supportValid,
        "Support loss accumulates stress, no instant arbitrary population kill");
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void paidBudIsOneColonyNotAnotherEntity(GameTestHelper h) {
    var a = arena(h);
    var e = create(h, a, CnidarianMorph.ANEMONE, true);
    e.cycle.attachmentMode = ModularFeeding.AttachmentMode.SEDIMENT_STOLON;
    e.cycle.hunger = .1;
    e.cycle.energy = .98;
    e.cycle.happiness = 1;
    double reserve = e.cycle.metabolism.reserve, mass = e.cycle.mass();
    e.cycle.tick(e, h.getLevel(), a, 20);
    h.assertTrue(
        e.cycle.colony.nodes.size() == 2,
        "Real normalized decision performs budding: " + e.biologicalAction());
    h.assertTrue(
        a.participants.values().size() == 1 && e.cycle.metabolism.reserve < reserve - .079,
        "Bud pays reserve and adds no entity");
    h.assertTrue(
        Math.abs(e.cycle.mass() - mass) < .001, "Internal growth transfers finite reserve to body");
    h.assertTrue(e.cycle.colony.stolons.size() > 0, "Sediment colony has hidden connected nodes");
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void sexualSpawnUsesPaidCommonPlanula(GameTestHelper h) {
    var a = arena(h);
    var mother = create(h, a, CnidarianMorph.JELLYFISH, true);
    var donor = create(h, a, CnidarianMorph.JELLYFISH, true);
    var sex = new CompoundTag();
    mother.life.save(sex);
    sex.putString("Sex", "FEMALE");
    mother.life.load(sex);
    donor.life.save(sex);
    sex.putString("Sex", "MALE");
    donor.life.load(sex);
    h.startSequence()
        .thenWaitUntil(
            () ->
                h.assertTrue(
                    h.getLevel().getEntity(mother.getUUID()) != null
                        && h.getLevel().getEntity(donor.getUUID()) != null,
                    "Both authored parents are visible in loaded entity sections"))
        .thenExecute(
            () -> {
              // This is a paid-reproduction fixture, not a tolerance-to-hypersalinity test.
              // The shared arena's .65 is 45.5 PSU and can rightly select habitat recovery.
              long key =
                  a.grid(h.getLevel().dimension().location().toString())
                      .cellAt(mother.getX(), mother.getY(), mother.getZ());
              a.biology.cell(key).salinity = .5;
              mother.cycle.hunger = .1;
              mother.cycle.energy = .98;
              mother.cycle.happiness = 1;
              double before = mother.cycle.mass();
              mother.cycle.tick(mother, h.getLevel(), a, 20);
              var child = h.getLevel().getEntity(mother.reproductionState().brood);
              h.assertTrue(
                  child instanceof ModularBody,
                  "Paid sexual broadcast creates offspring: "
                      + mother.biologicalAction()
                      + " "
                      + mother.biologicalDecision().debug()
                      + " "
                      + mother.biologicalSuitability());
              var baby = (ModularBody) child;
              h.assertTrue(
                  baby.cycle.mode == ModularFeeding.LifeMode.PLANULA
                      && !baby.cycle.committed
                      && baby.life.stage() == AnimalLifeHistory.AgeStage.BABY,
                  "Common uncommitted planula");
              h.assertTrue(
                  baby.cycle.mother.equals(mother.getUUID())
                      && baby.cycle.father.equals(donor.getUUID()),
                  "Parents preserved");
              h.assertTrue(
                  Math.abs(before - mother.cycle.mass() - baby.cycle.mass()) < .001,
                  "No free offspring mass");
              done(h, a);
            })
        .thenSucceed();
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void expiredPlanulaReturnsAllRemainingMass(GameTestHelper h) {
    var a = arena(h);
    var e = create(h, a, CnidarianMorph.JELLYFISH, false);
    e.born(.08, CnidarianMorph.JELLYFISH);
    var tag = e.saveWithoutId(new CompoundTag());
    tag.putLong("SimulationUnits", 11200);
    e.load(tag);
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    var c = a.biology.cell(key);
    double before = c.detritus;
    e.cycle.tick(e, h.getLevel(), a, 1);
    h.assertTrue(e.isRemoved() && e.planulaExpired, "Age-out is persistent simulated time");
    h.assertTrue(c.detritus > before + .079, "Paid residual larva returned entirely to detritus");
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void shellAttachmentPreservesHostAndReload(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    var shell = ShoreContent.SHELL.get().create(l);
    shell.kind("mollusk_shell");
    shell.step(shell.total());
    shell.quality(650);
    shell.spongeId = java.util.UUID.randomUUID();
    shell.setPos(a.pos.getX() + .5, a.pos.getY() + .1, a.pos.getZ() + .5);
    shell.setNoGravity(true);
    l.addFreshEntity(shell);
    int mineral = shell.mineralFragments();
    var sponge = shell.spongeId;
    var item = (CnidarianSpawnItem) ShoreContent.ANEMONE_EGG.get();
    h.assertTrue(item.attachToShell(l, shell), "Introduction uses real canonical shell socket");
    var e = (ModularBody) a.participants.values().iterator().next();
    h.assertTrue(
        e.hosted() && e.attachment().target().equals(shell.getUUID()),
        "Physical relation synchronized at spawn");
    var saved = e.saveWithoutId(new CompoundTag());
    var copy = ShoreContent.CNIDARIAN.get().create(l);
    copy.load(saved);
    h.assertTrue(copy.attachment().target().equals(shell.getUUID()), "Host UUID survives reload");
    shell.setPos(shell.getX() + .25, shell.getY(), shell.getZ());
    TerrainFixture.ready(l, a);
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a, l);
    h.assertTrue(
        !a.paused(),
        "Authored attachment fixture finishes terrain and optical initialization before movement");
    a.clock.advance(l.getGameTime() + 1, true);
    e.tick();
    h.assertTrue(
        Math.abs(e.getX() - shell.getX() - e.attachment().dx()) < 1e-9,
        "Real entity adapter follows moving shell");
    h.assertTrue(
        shell.spongeId.equals(sponge)
            && shell.mineralFragments() == mineral
            && shell.quality() == 650
            && shell.owner == null,
        "Never steals sponge/owner or converts shell material/quality");
    shell.discard();
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 25)
  public static void duplicatePlacementAndLegacyOverlapKeepMatter(GameTestHelper h) {
    var a = arena(h);
    var first = create(h, a, CnidarianMorph.ANEMONE, true);
    h.assertTrue(
        !CnidarianSpawnItem.spawn(
            h.getLevel(), a.pos.below(), Direction.UP, CnidarianMorph.ANEMONE),
        "Spawn item rejects occupied placement, not just block collision");
    h.assertTrue(
        a.participants.values().size() == 1, "Rejected spawn unregisters provisional participant");
    var second = create(h, a, CnidarianMorph.ANEMONE, true);
    double mass = second.cycle.mass();
    var id = second.getUUID();
    h.assertTrue(
        !CnidarianSpace.freeEntity(h.getLevel(), second), "Existing exact overlap detected");
    var beforeRepair = second.position();
    CnidarianSpace.repair(h.getLevel(), second, a);
    h.assertTrue(
        second.mobile() && second.position().equals(beforeRepair)
            && second.cycle.movementTarget != null
            && second.getUUID().equals(id) && second.cycle.mass() == mass,
        "Overlap recovery starts a physical route without teleporting or changing identity/mass");
    first.cycle.colony.nodes.add(new CnidarianColonyShape.PolypNode(1, 0, 0, 0, .2));
    double originalMass = first.cycle.mass();
    CnidarianSpace.repair(h.getLevel(), first, a);
    h.assertTrue(
        first.cycle.colony.nodes.size() == 2
            && first.cycle.mass() == originalMass
            && !CnidarianSpace.bounds(
                    first.position(), first.supportFace(), first.cycle.colony.nodes.get(0))
                .intersects(
                    CnidarianSpace.bounds(
                        first.position(), first.supportFace(), first.cycle.colony.nodes.get(1))),
        "Old internal overlap is separated without deleting buds or matter");
    var pos = a.pos.offset(2, 2, 2);
    h.getLevel().setBlock(pos, ShoreContent.LOCAL_SUN.get().defaultBlockState(), 3);
    h.assertTrue(
        h.getLevel().getBlockState(pos).getLightEmission(h.getLevel(), pos) == 14,
        "Local Sun emits torch-strength physical block light");
    h.getLevel().removeBlock(pos, false);
    done(h, a);
  }

  @GameTest(
      batch = "cnidarian",
      template = "empty",
      templateNamespace = "taremon_cnidarian_qa",
      timeoutTicks = 30)
  public static void naturalCarriedShellSettlementGrowthAndHabitat(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    var shell = ShoreContent.SHELL.get().create(l);
    shell.kind("mollusk_shell");
    shell.step(shell.total());
    shell.setPos(a.pos.getX() + 1.5, a.pos.getY() + .1, a.pos.getZ() + 1.5);
    shell.setNoGravity(true);
    shell.creator = java.util.UUID.randomUUID();
    shell.quality(700);
    l.addFreshEntity(shell);
    var carrier = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(l);
    carrier.ecosystemId = a.id;
    carrier.setPos(shell.position());
    l.addFreshEntity(carrier);
    shell.attach(carrier);
    shell.spongeId = java.util.UUID.randomUUID();
    var owner = shell.owner;
    h.assertTrue(
        owner != null && owner.equals(carrier.getUUID()),
        "Host shell is really owned and carried by a live hermit");
    var creator = shell.creator;
    var sponge = shell.spongeId;
    int fragments = shell.mineralFragments();
    var socket =
        ShellCnidarianSurface.exposed(shell).stream()
            .filter(v -> v.normal().y > .7)
            .findFirst()
            .orElseThrow();
    var e = create(h, a, CnidarianMorph.ANEMONE, false);
    e.born(.4, CnidarianMorph.ANEMONE);
    e.setPos(shell.position().add(socket.point()).add(0, .04, 0));
    long contactKey =
        a.grid(l.dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    a.spatial(l).request(contactKey);
    a.environment(l).cell(contactKey);
    a.environment(l).depth(contactKey, true);
    var contactCell = a.biology.cell(contactKey);
    contactCell.known = contactCell.aquatic = contactCell.oxygenKnown = true;
    contactCell.oxygen = .8;
    contactCell.zoo = 100;
    contactCell.salinity = .5;
    e.cycle.tick(e, l, a, 20);
    e.refreshVisualState();
    h.assertTrue(
        e.cycle.mode == ModularFeeding.LifeMode.POLYP
            && shell.getUUID().equals(e.attachment().target()),
        "Real Utility SETTLEMENT selects local physical shell contact: "
            + e.biologicalAction()
            + " / "
            + e.cycle.siteReason
            + " / "
            + e.cycle.habitat.value());
    e.makeAdult();
    e.cycle.metabolism.reserve = 10;
    double mass = e.cycle.mass();
    int work = 0;
    while (work++ < 90) {
      var growth = CnidarianShellGrowth.next(e, l);
      if (growth == null) break;
      h.assertTrue(
          CnidarianShellGrowth.grow(e, l, growth),
          "Every shell growth step pays available reserve");
    }
    h.assertTrue(
        e.cycle.colony.nodes.size() <= 4
            && e.cycle.colony.nodes.size() > 1
            && e.cycle.colony.shellTentacles.size() > 0,
        "Space/cap leads from polyps to real shell-surface tentacles");
    h.assertTrue(
        Math.abs(e.cycle.mass() - mass) < 1e-8, "Reserve to body transfer conserves total matter");
    h.assertTrue(
        shell.owner.equals(owner)
            && shell.creator.equals(creator)
            && shell.spongeId.equals(sponge)
            && shell.quality() == 700
            && shell.mineralFragments() == fragments,
        "Never rewrites carrier/sponge ownership or shell material");
    var copy = ShoreContent.CNIDARIAN.get().create(l);
    copy.load(e.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        copy.cycle.colony.shellPolyps.equals(e.cycle.colony.shellPolyps)
            && copy.cycle.colony.shellTentacles.equals(e.cycle.colony.shellTentacles)
            && copy.attachment().target().equals(shell.getUUID()),
        "Sockets/growth/host survive NBT");
    carrier.setPos(carrier.getX() + .25, carrier.getY(), carrier.getZ());
    shell.tick();
    com.taremon.anchorlib.attachment.AttachmentSync.follow(e, e.attachment());
    h.assertTrue(
        Math.abs(e.getX() - shell.getX() - e.attachment().dx()) < 1e-9,
        "Moving carried shell keeps attachment");
    a.livingHabitat.invalidate();
    long key = a.grid(l.dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    h.assertTrue(
        a.livingHabitat.at(l, a, key) > 0,
        "Healthy live anemone contributes real derived habitat cover");
    try {
      var dir = java.nio.file.Path.of("build/validation");
      java.nio.file.Files.createDirectories(dir);
      var fixture = new com.google.gson.JsonObject();
      fixture.addProperty("kind", shell.kind());
      fixture.addProperty("variant", e.visualVariant());
      fixture.add("polyps", new com.google.gson.Gson().toJsonTree(e.cycle.colony.shellPolyps));
      fixture.add(
          "tentacles", new com.google.gson.Gson().toJsonTree(e.cycle.colony.shellTentacles));
      java.nio.file.Files.writeString(
          dir.resolve("shell-cnidarian-fixture.json"), fixture.toString());
    } catch (java.io.IOException ex) {
      throw new RuntimeException(ex);
    }
    e.cycle.condition = 0;
    a.livingHabitat.invalidate();
    h.assertTrue(
        a.livingHabitat.at(l, a, key) == 0, "Dead/unhealthy tissue contributes no habitat cover");
    shell.discard();
    carrier.discard();
    done(h, a);
  }
}
