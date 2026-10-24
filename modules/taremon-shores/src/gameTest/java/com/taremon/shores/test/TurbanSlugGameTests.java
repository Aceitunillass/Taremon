package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.world.level.block.Blocks;
import java.util.*;

@GameTestHolder("taremon_turban_qa")
@PrefixGameTestTemplate(false)
public final class TurbanSlugGameTests {
  private static void field(Object o, String n, Object v) {
    try {
      var f = o.getClass().getDeclaredField(n);
      f.setAccessible(true);
      f.set(o, v);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private static Object call(Object o, String n, Class<?>[] t, Object... v) {
    try {
      var m = o.getClass().getDeclaredMethod(n, t);
      m.setAccessible(true);
      return m.invoke(o, v);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    for (int x = -2; x <= 6; x++)
      for (int z = -2; z <= 6; z++) {
        h.getLevel().setBlock(p.offset(x, -1, z), Blocks.SAND.defaultBlockState(), 2);
        for (int y = 0; y <= 3; y++)
          h.getLevel().setBlock(p.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
      }
    TerrainFixture.ready(h.getLevel(), a);
    return a;
  }

  private static ArticulatedBody creature(GameTestHelper h, EcosystemData.Anchor a, ShoreMorph m) {
    var c = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
    c.ecosystemId = a.id;
    c.setPos(a.pos.getX() + .5, a.pos.getY() + .002, a.pos.getZ() + .5);
    c.setNoAi(true);
    c.genetics.set(Genome17.baseline());
    h.getLevel().addFreshEntity(c);
    a.participants.register(c);
    return c;
  }

  private static CellResources cell(GameTestHelper h, EcosystemData.Anchor a, ArticulatedBody c) {
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(c.getX(), c.getY(), c.getZ());
    var s = a.biology.cell(key);
    s.known = s.aquatic = s.oxygenKnown = true;
    s.oxygen = .8;
    s.abiotic = 100;
    s.salinity = .65;
    return s;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var o : List.copyOf(a.participants.values()))
      if (o instanceof net.minecraft.world.entity.Entity e) e.discard();
    for (var e :
        h.getLevel()
            .getEntitiesOfClass(
                ShellEntity.class, new net.minecraft.world.phys.AABB(a.pos).inflate(5)))
      e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 60)
  public static void aliasesEggsAndLegacyCorpse(GameTestHelper h) {
    var current = ShoreContent.CREATURES.get(ShoreMorph.TURBAN_SNAIL).get();
    h.assertTrue(
        BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("taremon_shores:mollusk"))
            == current,
        "Old entity id resolves to the same real turban entity type");
    h.assertTrue(
        BuiltInRegistries.ITEM.get(ResourceLocation.parse("taremon_shores:mollusk_spawn_egg"))
            == BuiltInRegistries.ITEM.get(
                ResourceLocation.parse("taremon_shores:turban_snail_spawn_egg")),
        "Old eggs alias the new egg");
    h.assertTrue(
        BuiltInRegistries.ITEM.get(ResourceLocation.parse("taremon_shores:sea_slug_spawn_egg"))
            instanceof net.minecraft.world.item.SpawnEggItem,
        "Slug has installable spawn egg");
    var a = arena(h);
    var corpse = ShoreContent.CARCASS.get().create(h.getLevel());
    corpse.initialize(a.id, UUID.randomUUID(), ShoreMorph.TURBAN_SNAIL, .5);
    var nbt = corpse.saveWithoutId(new CompoundTag());
    nbt.putString("Morph", "MOLLUSK");
    var copy = ShoreContent.CARCASS.get().create(h.getLevel());
    copy.load(nbt);
    h.assertTrue(
        copy.morph() == ShoreMorph.TURBAN_SNAIL && copy.mass() == .5,
        "Old MOLLUSK carcass reload preserves real finite matter");
    copy.discard();
    corpse.discard();
    var snail = creature(h, a, ShoreMorph.TURBAN_SNAIL);
    var oldShell = ShoreContent.SHELL.get().create(h.getLevel());
    oldShell.kind("mollusk_shell");
    oldShell.step(oldShell.total());
    oldShell.quality(777);
    h.getLevel().addFreshEntity(oldShell);
    oldShell.attach(snail);
    var shellId = oldShell.getUUID();
    int fragments = oldShell.mineralFragments();
    call(snail, "migrateLegacyTurbanShell", new Class[] {});
    h.assertTrue(
        snail.shellId == null
            && oldShell.owner == null
            && oldShell.getUUID().equals(shellId)
            && oldShell.mineralFragments() == fragments
            && oldShell.quality() == 777,
        "Legacy shell preserved as real empty shell; no shape rewrite or matter loss");
    snail.debugCreateShell();
    h.assertTrue(
        snail.shell().kind().equals("turban_snail_shell") && snail.shell().step() == 0,
        "Converted snail starts normal new shell from paid construction, no free material");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void paidTurbanShellHermitFitOwnershipAndReload(GameTestHelper h) {
    var a = arena(h);
    var snail = creature(h, a, ShoreMorph.TURBAN_SNAIL);
    var c = cell(h, a, snail);
    snail.debugCreateShell();
    var shell = snail.shell();
    h.assertTrue(
        shell != null && shell.kind().equals("turban_snail_shell"),
        "Normal ShellEntity attached to new turban");
    double before = c.abiotic;
    h.assertTrue(
        shell.growWithMinerals(snail, shell.total()),
        "Existing mineral transfer pays construction");
    h.assertTrue(
        Math.abs(before - c.abiotic - shell.mineralFragments() * .002) < 1e-9,
        "Every real mineral fragment paid once");
    h.assertTrue(shell.protectsHermit(), "Full native measured hollow shell fits adult hermit");
    shell.quality(813);
    var saved = shell.saveWithoutId(new CompoundTag());
    var copy = ShoreContent.SHELL.get().create(h.getLevel());
    copy.load(saved);
    h.assertTrue(
        copy.total() == shell.total()
            && copy.step() == shell.step()
            && copy.owner.equals(snail.getUUID())
            && copy.quality() == 813,
        "Shell growth, owner and quality survive NBT");
    copy.discard();
    shell.detach();
    var hermit = creature(h, a, ShoreMorph.HERMIT_CRAB);
    shell.attach(hermit);
    h.assertTrue(
        shell.owner.equals(hermit.getUUID())
            && hermit.shellId.equals(shell.getUUID())
            && snail.shellId == null,
        "Actual existing geometric hermit adoption without allowlists");
    shell.detach();
    hermit.born(Genome17.baseline(), null);
    var baby = ShoreContent.SHELL.get().create(h.getLevel());
    baby.kind("baby_turban_snail_shell");
    baby.step(baby.total());
    h.getLevel().addFreshEntity(baby);
    h.assertTrue(baby.protectsHermit(hermit), "Real juvenile cavity accepts juvenile abdomen");
    baby.attach(hermit);
    h.assertTrue(
        hermit.shellId.equals(baby.getUUID()),
        "Juvenile adopts small turban shell through same normal API");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void camouflageUtilityActualFoodCreditAndReload(GameTestHelper h) {
    var a = arena(h);
    var slug = creature(h, a, ShoreMorph.SEA_SLUG);
    var c = cell(h, a, slug);
    slug.metabolism.reserve = 0;
    slug.hunger = 800;
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a,h.getLevel());
    var key =
        a.grid(h.getLevel().dimension().location().toString())
            .cellAt(slug.getX(), slug.getY(), slug.getZ());
    var algae = a.biology.spawn(key, SessileOrganism.Kind.MACROALGAE);
    algae.biomass = 3;
    double before = c.mass() + algae.biomass + slug.metabolism.reserve;
    h.assertTrue(
        slug.consumeLocalBiomass(1) > 0, "Slug eats actual macroalgae through LocalFeeding");
    h.assertTrue(
        slug.slugPhysiology.algalCredit > 0
            && slug.slugPhysiology.algalCredit == slug.metabolism.reserve,
        "Only actual retained algae enables temporary photosynthesis");
    h.assertTrue(
        Math.abs(before - (c.mass() + algae.biomass + slug.metabolism.reserve)) < 1e-9,
        "Algal consumption preserves matter");
    var nbt = slug.saveWithoutId(new CompoundTag());
    var copy = ShoreContent.CREATURES.get(ShoreMorph.SEA_SLUG).get().create(h.getLevel());
    copy.load(nbt);
    h.assertTrue(
        copy.slugPhysiology.algalCredit == slug.slugPhysiology.algalCredit,
        "Effective algal reserve tag persists");
    copy.discard();
    var cn = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    cn.setPos(slug.position().add(.7, 0, 0));
    cn.initialize(a, CnidarianMorph.ANEMONE, true);
    cn.attachment().substrate(a.pos.below().asLong());
    h.getLevel().addFreshEntity(cn);
    field(slug, "threatLevel", .9);
    slug.hunger = 200;
    slug.energy = 800;
    call(slug, "utilityAct", new Class[] {EcosystemData.Anchor.class, long.class}, a, 0L);
    h.assertTrue(
        slug.biologicalDecision().evaluations().stream()
            .anyMatch(v -> v.candidate().action().equals("CAMOUFLAGE") && v.candidate().allowed()),
        "Camouflage uses real NormalizedUtility candidate");
    h.assertTrue(
        slug.state().equals("CAMOUFLAGE") && slug.seaSlugCamouflaged(),
        "Actual selected mimicry is stationary near real anemone");
    var predator = creature(h, a, ShoreMorph.CHONKY_SHRIMP);
    predator.setPos(slug.position().add(0, 0, -1));
    h.assertTrue(
        !AnimalPerception.sees(predator, slug, 8),
        "Predator cannot sense stationary anemone mimic");
    cn.setPos(cn.position().add(4, 0, 0));
    h.assertTrue(
        !slug.seaSlugCamouflaged(), "Leaving real one-block range immediately cancels concealment");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 60)
  public static void noShellSlugMaturationAndPreservedMurexVariant(GameTestHelper h) {
    var a = arena(h);
    var slug = creature(h, a, ShoreMorph.SEA_SLUG);
    slug.born(Genome17.baseline(), null);
    h.assertTrue(slug.debugSetAdult(), "Shellless slug matures using existing lifecycle");
    slug.debugCreateShell();
    h.assertTrue(slug.shell() == null, "No new or special slug shell architecture");
    var murex = creature(h, a, ShoreMorph.MUREX);
    murex.genetics.set(Genome17.baseline().with(Genome17.Locus.PHENOTYPIC_VARIANT, 4));
    murex.debugCreateShell();
    h.assertTrue(
        murex.shell().kind().equals("mollusk_shell"),
        "Old exact shell reused as Murex phenotype E");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void contactCnidarianDietPaysRealTissueWithoutAlgalCredit(GameTestHelper h) {
    var a = arena(h);
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a,h.getLevel());
    var slug = creature(h, a, ShoreMorph.SEA_SLUG);
    var c = cell(h, a, slug);
    slug.hunger = 1000;
    slug.energy = 900;
    slug.reproduction.fertilized = true;
    slug.metabolism.reserve = 0;
    var cn = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    cn.setPos(slug.position().add(.7, 0, 0));
    cn.initialize(a, CnidarianMorph.ANEMONE, true);
    cn.attachment().substrate(a.pos.below().asLong());
    h.getLevel().addFreshEntity(cn);
    double body = cn.cycle.body, initial = c.mass() + cn.cycle.mass() + slug.metabolism.reserve;
    call(slug, "utilityAct", new Class[] {EcosystemData.Anchor.class, long.class}, a, 100L);
    h.assertTrue(
        cn.cycle.body < body,
        "Selected real anemone bite on contact: " + slug.state() + " / " + slug.biologicalIntent());
    h.assertTrue(
        Math.abs(initial - (c.mass() + cn.cycle.mass() + slug.metabolism.reserve)) < 1e-9,
        "Anemone tissue transferred once, never fabricated");
    h.assertTrue(
        slug.slugPhysiology.algalCredit == 0,
        "Anemone food cannot grant algae-derived photosynthesis");
    cn.discard();
    long key =
        a.grid(h.getLevel().dimension().location().toString())
            .cellAt(slug.getX(), slug.getY(), slug.getZ());
    var coral = a.biology.spawn(key, SessileOrganism.Kind.CORAL);
    coral.x = .5;
    coral.y = .002;
    coral.z = 1;
    coral.biomass = 2;
    slug.hunger = 1000;
    double coralBefore = c.mass() + coral.biomass + slug.metabolism.reserve;
    call(slug, "utilityAct", new Class[] {EcosystemData.Anchor.class, long.class}, a, 200L);
    h.assertTrue(
        coral.biomass < 2,
        "Actual coral contact bite through same Utility execution: "
            + slug.state()
            + " / "
            + slug.biologicalIntent());
    h.assertTrue(
        Math.abs(coralBefore - (c.mass() + coral.biomass + slug.metabolism.reserve)) < 1e-9,
        "Real coral biomass conserved through digestion");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 100)
  public static void bothAdultsActuallyMoveAndShellFollows(GameTestHelper h) {
    var a = arena(h);
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a,h.getLevel());
    var snail = creature(h, a, ShoreMorph.TURBAN_SNAIL);
    var slug = creature(h, a, ShoreMorph.SEA_SLUG);
    slug.setPos(slug.position().add(0, 0, 3));
    snail.setNoAi(false);
    slug.setNoAi(false);
    cell(h, a, snail);
    cell(h, a, slug);
    snail.debugCreateShell();
    var shell = snail.shell();
    shell.step(shell.total());
    var startSnail = snail.position();
    var startSlug = slug.position();
    var goals = List.of(startSnail.add(2, 0, 0), startSlug.add(2, 0, 0));
    h.assertTrue(snail.mobile() && slug.mobile(), "Both are mobile GASTROPOD participants");
    boolean[] forward = {false};
    h.onEachTick(
        () -> {
          snail.inspectionMove(goals.get(0));
          slug.inspectionMove(goals.get(1));
          var motion = snail.getDeltaMovement().multiply(1, 0, 1);
          if (motion.lengthSqr() > .0001)
            forward[0] |=
                net.minecraft.world.phys.Vec3.directionFromRotation(0, snail.yBodyRot)
                        .dot(motion.normalize())
                    > .6;
        });
    h.runAfterDelay(
        70,
        () -> {
          h.assertTrue(
              snail.position().subtract(startSnail).horizontalDistanceSqr() > .04,
              "Turban motor actually displaces body: "
                  + snail.position()
                  + " state "
                  + snail.state());
          h.assertTrue(
              slug.position().subtract(startSlug).horizontalDistanceSqr() > .04,
              "Slug motor actually displaces body: " + slug.position() + " state " + slug.state());
          h.assertTrue(
              forward[0], "Native forward axis follows actual route, no sideways movement");
          h.assertTrue(
              shell.position().distanceToSqr(snail.position()) < .05
                  && shell.owner.equals(snail.getUUID()),
              "Normal anchored shell follows walking owner");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 60)
  public static void realHatchProducesVisibleShelllessBabySeaSlug(GameTestHelper h) {
    var a = arena(h);
    var mother = UUID.randomUUID();
    var brood =
        new BroodRecord(
            UUID.randomUUID(),
            mother,
            null,
            BroodRecord.Kind.GASTROPOD,
            Genome17.baseline(),
            Genome17.baseline(),
            1,
            .2,
            false);
    brood.development = 1;
    var birth = brood.next(Map.of(ShoreMorph.SEA_SLUG, 1.0)).orElseThrow();
    h.assertTrue(
        AnimalBirth.spawn(
            h.getLevel(),
            a,
            brood,
            birth,
            a.pos.getX() + .5,
            a.pos.getY() + .002,
            a.pos.getZ() + .5),
        "Real existing birth path accepts SEA_SLUG outcome");
    var child = (ArticulatedBody) h.getLevel().getEntity(birth.id());
    h.assertTrue(
        child != null
            && child.babyVisual()
            && child.morph() == ShoreMorph.SEA_SLUG
            && child.shellId == null,
        "Hatched baby has its own baby render stage, no shell");
    var doc = child.saveWithoutId(new CompoundTag());
    var copy = ShoreContent.CREATURES.get(ShoreMorph.SEA_SLUG).get().create(h.getLevel());
    copy.load(doc);
    h.assertTrue(
        copy.babyVisual() && copy.birthBroodId.equals(brood.id),
        "Baby stage and birth identity survive reload");
    copy.discard();
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void spongeZooAndEveryOpalFormPaysRealFood(GameTestHelper h) {
    var a = arena(h);
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a,h.getLevel());
    var slug = creature(h, a, ShoreMorph.SEA_SLUG);
    var c = cell(h, a, slug);
    slug.hunger = 1000;
    slug.energy = 900;
    slug.reproduction.fertilized = true;
    slug.metabolism.reserve = 0;
    c.zoo = 2;
    double total = c.mass() + slug.metabolism.reserve;
    h.assertTrue(
        slug.consumeLocalBiomass(1) > 0 && c.zoo < 2, "Actual zooplankton cell food consumed");
    h.assertTrue(Math.abs(total - c.mass() - slug.metabolism.reserve) < 1e-9, "Zoo matter balance");
    c.zoo = 0;
    var sp = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    sp.setPos(slug.position().add(0, 0, .5));
    sp.initializeManual(a);
    h.getLevel().addFreshEntity(sp);
    double body = sp.cycle.biomass;
    total = c.mass() + sp.cycle.mass() + slug.metabolism.reserve;
    call(slug, "utilityAct", new Class[] {EcosystemData.Anchor.class, long.class}, a, 100L);
    h.assertTrue(sp.cycle.biomass < body, "Real sponge tissue consumed: " + slug.state());
    h.assertTrue(
        Math.abs(total - c.mass() - sp.cycle.mass() - slug.metabolism.reserve) < 1e-9,
        "Sponge matter balance");
    sp.discard();
    long now = 200;
    for (var morph :
        List.of(
            com.taremon.shores.fauna.FaunaMorph.SHORE_CRAB,
            com.taremon.shores.fauna.FaunaMorph.SEAHORSE)) {
      var n = ShoreContent.FAUNA.get(morph).get().create(h.getLevel());
      n.ecosystemId = a.id;
      n.born(Genome17.baseline(), null, null, 1);
      n.setPos(slug.position().add(0, 0, .5));
      h.getLevel().addFreshEntity(n);
      h.assertTrue(OpalPrey.matches(n), "Actual opal juvenile phenotype eligible: " + morph);
      slug.hunger = 1000;
      field(slug, "entitySenseAt", 0L);
      total = c.mass() + n.bodyMass() + n.metabolism.reserve + slug.metabolism.reserve;
      body = n.bodyMass();
      call(slug, "utilityAct", new Class[] {EcosystemData.Anchor.class, long.class}, a, now);
      h.assertTrue(n.bodyMass() < body, "Paid juvenile bite: " + morph + " state " + slug.state());
      h.assertTrue(
          Math.abs(total - c.mass() - n.bodyMass() - n.metabolism.reserve - slug.metabolism.reserve)
              < 1e-9,
          "Juvenile finite matter balance " + morph);
      n.discard();
      now += 100;
    }
    var child = creature(h, a, ShoreMorph.SEA_SLUG);
    child.born(Genome17.baseline(), null);
    child.setPos(slug.position().add(0, 0, .5));
    h.assertTrue(OpalPrey.matches(child), "Baby slug is opalescent prey");
    slug.hunger = 1000;
    field(slug, "entitySenseAt", 0L);
    body = child.bodyMass();
    call(slug, "utilityAct", new Class[] {EcosystemData.Anchor.class, long.class}, a, now);
    h.assertTrue(child.bodyMass() < body, "Real baby slug tissue consumed");
    child.discard();
    now += 100;
    var cn = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    cn.setPos(slug.position().add(0, 0, .5));
    cn.initialize(a, CnidarianMorph.JELLYFISH, false);
    h.getLevel().addFreshEntity(cn);
    h.assertTrue(OpalPrey.matches(cn), "Jelly polyp opal appearance eligible");
    slug.hunger = 1000;
    field(slug, "entitySenseAt", 0L);
    body = cn.cycle.body;
    call(slug, "utilityAct", new Class[] {EcosystemData.Anchor.class, long.class}, a, now);
    h.assertTrue(cn.cycle.body < body, "Real jelly polyp tissue consumed");
    h.assertTrue(
        slug.slugPhysiology.algalCredit == 0, "No animal food grants retained algae credit");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 100)
  public static void seaSlugSwimsVerticallyWithHigherEnergyCost(GameTestHelper h) {
    var a = arena(h);
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a,h.getLevel());
    var slug = creature(h, a, ShoreMorph.SEA_SLUG);
    slug.setNoAi(false);
    slug.reproduction.fertilized = true;
    slug.setPos(slug.position().add(0, .8, 0));
    cell(h, a, slug);
    var start = slug.position();
    var goal = start.add(1, 1.4, 0);
    h.onEachTick(() -> slug.inspectionMove(goal));
    h.runAfterDelay(
        60,
        () -> {
          h.assertTrue(
              slug.getY() > start.y + .15, "Actual 3D motor swims upward " + slug.position());
          h.assertTrue(slug.energy < 900, "Swimming pays real energy");
          h.assertTrue(
              slug.locomotionEnergyCost() == 4,
              "Open-water stroke cost is twice the existing 2-point crawl cost");
          done(h, a);
        });
  }
}
