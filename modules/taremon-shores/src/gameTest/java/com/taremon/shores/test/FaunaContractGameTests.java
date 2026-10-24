package com.taremon.shores.test;

import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_fauna")
@PrefixGameTestTemplate(false)
public final class FaunaContractGameTests {
  private static Object call(MetabolicBody e, String n, Class<?>[] types, Object... args) {
    try {
      var m = MetabolicBody.class.getDeclaredMethod(n, types);
      m.setAccessible(true);
      return m.invoke(e, args);
    } catch (Exception x) {
      throw new RuntimeException(x);
    }
  }

  private static void field(MetabolicBody e, String n, Object value) {
    try {
      var f = MetabolicBody.class.getDeclaredField(n);
      f.setAccessible(true);
      f.set(e, value);
    } catch (Exception x) {
      throw new RuntimeException(x);
    }
  }

  private static Object field(MetabolicBody e, String n) {
    try {
      var f = MetabolicBody.class.getDeclaredField(n);
      f.setAccessible(true);
      return f.get(e);
    } catch (Exception x) {
      throw new RuntimeException(x);
    }
  }

  private static void action(
      MetabolicBody e, EcosystemData.Anchor a, String n, String t, double dt) {
    call(e, "setAction", new Class[] {String.class, String.class, String.class}, n, t, "");
    call(e, "execute", new Class[] {EcosystemData.Anchor.class, double.class}, a, dt);
  }

  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -8; x <= 8; x++)
      for (int z = -8; z <= 8; z++)
        for (int y = -2; y <= 3; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z),
                  (y == -2 ? Blocks.STONE : y == -1 ? Blocks.SAND : Blocks.WATER)
                      .defaultBlockState(),
                  2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    return a;
  }

  private static MetabolicBody spawn(
      GameTestHelper h, EcosystemData.Anchor a, FaunaMorph m, double x) {
    var e = ShoreContent.FAUNA.get(m).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.genetics.set(Genome17.baseline());
    e.setPos(a.pos.getX() + x, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    return e;
  }

  private static CellResources cell(GameTestHelper h, EcosystemData.Anchor a, MetabolicBody e) {
    long k =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    var c = a.biology.cell(k);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.oxygen = .8;
    c.detritus = c.zoo = c.phyto = c.abiotic = 100;
    field(e, "cell", c);
    field(e, "cellKey", k);
    field(e, "sediment", 1.);
    field(
        e,
        "habitat",
        FaunaHabitat.evaluate(
            e.morph(),
            HabitatProfiles.Context.ADULT,
            new HabitatProfiles.Inputs(
                true,
                .5,
                1,
                .4,
                .65,
                .8,
                com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.GRANULAR.bit,
                100,
                0,
                100,
                100,
                100,
                .5,
                0),
            e.genetics.profile()));
    return c;
  }

  private static void cleanup(GameTestHelper h, EcosystemData.Anchor a) {
    for (var participant : List.copyOf(a.participants.values()))
      if (participant instanceof net.minecraft.world.entity.Entity e) e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 100)
  public static void maximumHungerPreservesReserveAndDepletionProgressSurvivesReload(
      GameTestHelper h) {
    var a = arena(h);
    var horse = spawn(h, a, FaunaMorph.SEAHORSE, .5);
    horse.metabolism.reserve = 4;
    field(horse, "hunger", 1.);
    float health = horse.getHealth();
    call(
        horse,
        "advanceHunger",
        new Class[] {double.class},
        200 * horse.genetics.profile().resilience());
    h.assertTrue(
        horse.getHealth() == health, "Hunger alone cannot bypass retained organic reserve");
    horse.metabolism.reserve = 0;
    call(
        horse,
        "advanceHunger",
        new Class[] {double.class},
        AnimalPhysiology.day(a)
            * AnimalPhysiology.FISH.depletedDays()
            * horse.genetics.profile().resilience()
            * 1.1);
    h.assertTrue(horse.getHealth() < health, "Actual reserve depletion eventually damages");
    field(horse, "starvationTicks", 123.);
    var copy = ShoreContent.FAUNA.get(FaunaMorph.SEAHORSE).get().create(h.getLevel());
    copy.load(horse.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        (double) field(copy, "starvationTicks") == 123., "Starvation progress survives reload");
    h.assertTrue(!OpalPrey.matches(horse), "Adult seahorse is not blanket juvenile prey");
    cleanup(h, a);
  }

  @GameTest(
      batch = "food_web",
      template = "empty",
      templateNamespace = "taremon_fauna",
      timeoutTicks = 1300)
  public static void denseBivalveBedSuppression(GameTestHelper h) {
    var a = arena(h);
    var star = spawn(h, a, FaunaMorph.SEA_STAR, .5);
    cell(h, a, star);
    star.metabolism.reserve = 0;
    field(star, "hunger", 1.);
    var prey = new ArrayList<ArticulatedBody>();
    for (int i = 0; i < 4; i++) {
      var e = ShoreContent.CREATURES.get(ShoreMorph.MUSSEL).get().create(h.getLevel());
      e.ecosystemId = a.id;
      e.setPos(
          star.getX() + (i % 2 == 0 ? -.3 : .3), star.getY(), star.getZ() + (i < 2 ? -.3 : .3));
      h.getLevel().addFreshEntity(e);
      a.participants.register(e);
      prey.add(e);
    }
    double before = prey.stream().mapToDouble(ArticulatedBody::bodyMass).sum();
    h.runAfterDelay(
        5,
        () -> {
          field(star, "sensed", new ArrayList<net.minecraft.world.entity.Entity>(prey));
          call(star, "senseBody", new Class[] {EcosystemData.Anchor.class}, a);
          call(star, "choose", new Class[] {EcosystemData.Anchor.class}, a);
          h.assertTrue(
              star.biologicalAction().equals("HUNT"),
              "hungry star selects real bivalve through Utility pipeline");
        });
    for (int i = 1; i <= 60; i++)
      h.runAfterDelay(
          i * 20,
          () -> {
            var next = prey.stream().filter(ArticulatedBody::isAlive).findFirst();
            if (next.isPresent()) action(star, a, "HUNT", next.get().getUUID().toString(), 120);
          });
    h.runAfterDelay(
        1220,
        () -> {
          long living = prey.stream().filter(ArticulatedBody::isAlive).count();
          double after =
              prey.stream()
                  .filter(ArticulatedBody::isAlive)
                  .mapToDouble(ArticulatedBody::bodyMass)
                  .sum();
          h.assertTrue(
              living < 4 && after < before,
              "periodic handling suppresses dense bed: living="
                  + living
                  + " tissue="
                  + after
                  + " before="
                  + before);
          h.assertTrue(star.metabolism.reserve > 0, "real prey supports predator reserve");
          cleanup(h, a);
        });
  }

  @GameTest(
      batch = "mass",
      template = "empty",
      templateNamespace = "taremon_fauna",
      timeoutTicks = 150)
  public static void respirationDepletionAndFiniteDeath(GameTestHelper h) {
    var a = arena(h);
    var star = spawn(h, a, FaunaMorph.SEA_STAR, .5);
    var c = cell(h, a, star);
    star.metabolism.reserve = 2;
    double total = c.mass() + star.metabolism.reserve + star.bodyMass(), oxygen = c.oxygen;
    call(star, "advanceBiology", new Class[] {EcosystemData.Anchor.class, double.class}, a, 100.);
    h.assertTrue(
        c.oxygen < oxygen && star.metabolism.reserve < 2, "real paid oxygen/reserve respiration");
    h.assertTrue(
        Math.abs(total - c.mass() - star.metabolism.reserve - star.bodyMass()) < 1e-7,
        "respiration conserves organic-to-abiotic matter");
    c.oxygen = .001;
    call(star, "advanceBiology", new Class[] {EcosystemData.Anchor.class, double.class}, a, 300.);
    h.assertTrue(
        star.isAlive() && star.hypoxiaStress() > 0 && star.hypoxiaStress() <= 300,
        "hypoxia starts as progressive stress");
    field(
        star,
        "hypoxia",
        AnimalPhysiology.day(a)
                * AnimalPhysiology.ECHINODERM.anoxiaGraceDays()
                * star.genetics.profile().resilience()
            - 100);
    h.runAfterDelay(
        25,
        () -> {
          float health = star.getHealth();
          call(
              star,
              "advanceBiology",
              new Class[] {EcosystemData.Anchor.class, double.class},
              a,
              400.);
          h.assertTrue(
              star.getHealth() < health && star.isAlive(),
              "prolonged hypoxia causes progressive damage");
          c.oxygen = .8;
          star.metabolism.reserve = 0;
          field(star, "hypoxia", 0.);
          field(
              star,
              "starvationTicks",
              AnimalPhysiology.day(a)
                      * AnimalPhysiology.ECHINODERM.depletedDays()
                      * star.genetics.profile().resilience()
                  - 100);
          h.runAfterDelay(
              25,
              () -> {
                float before = star.getHealth();
                call(
                    star,
                    "advanceBiology",
                    new Class[] {EcosystemData.Anchor.class, double.class},
                    a,
                    300.);
                h.assertTrue(
                    star.getHealth() < before, "prey depletion eventually starves predator");
                double mass = c.mass() + star.bodyMass() + star.metabolism.reserve;
                star.discard();
                h.assertTrue(
                    Math.abs(mass - c.mass()) < 1e-7, "finite death return, no created mass");
                double returned = c.mass();
                star.discard();
                h.assertTrue(c.mass() == returned, "death is credited once");
                cleanup(h, a);
              });
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 500)
  public static void foodPregnancyReloadAndClock(GameTestHelper h) {
    var a = arena(h);
    var list = new ArrayList<MetabolicBody>();
    for (var m :
        List.of(
            FaunaMorph.SEA_STAR,
            FaunaMorph.SEA_CUCUMBER,
            FaunaMorph.SHORE_CRAB,
            FaunaMorph.SEAHORSE)) list.add(spawn(h, a, m, .5 + 1.5 * m.ordinal()));
    h.runAfterDelay(
        5,
        () -> {
          for (var e : list) {
            h.assertTrue(e.isAlive(), "network-registered spawn " + e.morph());
            var copy = ShoreContent.FAUNA.get(e.morph()).get().create(h.getLevel());
            copy.load(e.saveWithoutId(new CompoundTag()));
            h.assertTrue(
                copy.genetics.genome().equals(e.genetics.genome()) && a.id.equals(copy.anchorId()),
                "NBT identity/genome/anchor");
          }
          var cuke = list.get(1);
          var c = cell(h, a, cuke);
          double total = c.mass() + cuke.metabolism.reserve, det = c.detritus;
          action(cuke, a, "DEPOSIT_FEED", "DETRITUS", 80);
          h.assertTrue(c.detritus < det && c.abiotic > 100, "deposit paid detritus/mineral return");
          h.assertTrue(
              Math.abs(total - c.mass() - cuke.metabolism.reserve) < 1e-8,
              "deposit mass conservation");
          field(cuke, "sediment", .12);
          det = c.detritus;
          action(cuke, a, "DEPOSIT_FEED", "DETRITUS", 80);
          h.assertTrue(c.detritus == det, "hard substrate cannot deposit feed");
          var star = list.get(0);
          cell(h, a, star);
          var prey = ShoreContent.CREATURES.get(ShoreMorph.MUSSEL).get().create(h.getLevel());
          prey.ecosystemId = a.id;
          prey.setPos(star.position());
          h.getLevel().addFreshEntity(prey);
          a.participants.register(prey);
          double mass = prey.bodyMass(), reserve = star.metabolism.reserve;
          action(star, a, "HUNT", prey.getUUID().toString(), 140);
          h.assertTrue(
              prey.bodyMass() < mass && star.metabolism.reserve > reserve,
              "actual bivalve tissue transfer");
          var horse = list.get(3);
          c = cell(h, a, horse);
          field(horse, "structure", .85);
          field(
              horse,
              "supports",
              List.of(new net.minecraft.world.phys.Vec3(horse.getX(), horse.getY(), horse.getZ())));
          action(horse, a, "ANCHOR_TAIL", "", 20);
          h.assertTrue(
              horse.attachment().mode()
                  == com.taremon.anchorlib.attachment.AttachmentState.Mode.SUBSTRATE,
              "tail attaches to loaded physical support");
          field(horse, "destination", horse.position().add(1, 0, 0));
          call(horse, "steer", new Class[] {double.class}, 1);
          h.assertTrue(
              horse.attachment().mode()
                  == com.taremon.anchorlib.attachment.AttachmentState.Mode.DETACHED,
              "moving releases tail");
          field(horse, "destination", null);
          double zoo = c.zoo;
          action(horse, a, "SUCTION_FEED", "ZOOPLANKTON", 60);
          h.assertTrue(c.zoo < zoo, "real zoo suction fallback");
          var sex = new CompoundTag();
          sex.putString("Sex", "MALE");
          horse.lifeHistory.load(sex);
          horse.reproduction.reservedMass = 1;
          horse.reproduction.fertilize(Genome17.baseline(), UUID.randomUUID(), false);
          horse.reproduction.gestation = 6000;
          horse.load(horse.saveWithoutId(new CompoundTag()));
          h.assertTrue(
              horse.reproduction.fertilized
                  && horse.lifeHistory.sex() == AnimalLifeHistory.Sex.MALE
                  && horse.reproduction.reservedMass == 1,
              "male pregnancy persists");
          action(horse, a, "LAY_BROOD", "", 20);
          var pouch = (BroodRecord) field(horse, "internalBrood");
          h.assertTrue(
              pouch != null
                  && pouch.kind == BroodRecord.Kind.SYNGNATHID
                  && pouch.father.equals(horse.getUUID())
                  && pouch.mass > 0,
              "Male retains a paid, finite internal paternal cohort");
          var pouchId = pouch.id;
          double remainingMass = pouch.mass;
          int consumed = pouch.consumed;
          horse.load(horse.saveWithoutId(new CompoundTag()));
          var reloaded = (BroodRecord) field(horse, "internalBrood");
          h.assertTrue(
              reloaded != null && reloaded.id.equals(pouchId)
                  && reloaded.mass == remainingMass && reloaded.consumed == consumed,
              "Reload retains paternal pouch identity and finite birth ledger");

          var baby = spawn(h, a, FaunaMorph.SHORE_CRAB, -2);
          baby.born(Genome17.baseline(), null, null, .5);
          h.assertTrue(
              !(boolean) call(baby, "reproductiveReady", new Class[] {}),
              "juvenile reproduction gate");
          for (var e : list) {
            field(e, "destination", null);
            e.setInvulnerable(true);
          } // Clock assertions isolate simulation cadence from incidental physical damage.
        });
    // Change rates, then measure away from the LevelTick boundary. Exactly 40 loaded ticks per
    // interval.
    h.runAfterDelay(
        20,
        () -> {
          for (var e : list) h.assertTrue(e.ecologicalAge() == 0, "pause freezes biological age");
          a.simulationRate(2);
          StaticGeometry321GameTests.readyFixture(a, h.getLevel());
        });
    final long[][] before = {new long[4]};
    final long[] sensors = {0};
    h.runAfterDelay(
        25,
        () -> {
          for (int i = 0; i < 4; i++) before[0][i] = list.get(i).ecologicalAge();
          sensors[0] = list.get(0).sensorPasses;
        });
    h.runAfterDelay(
        65,
        () -> {
          for (int i = 0; i < 4; i++)
            h.assertTrue(
                list.get(i).ecologicalAge() - before[0][i] == 40,
                "1x loaded age delta: " + list.get(i).ecologicalAge() + " before=" + before[0][i]);
          h.assertTrue(list.get(0).sensorPasses - sensors[0] <= 2, "world sensor budget 1x");
          a.simulationRate(6);
          StaticGeometry321GameTests.readyFixture(a, h.getLevel());
        });
    h.runAfterDelay(
        70,
        () -> {
          for (int i = 0; i < 4; i++) before[0][i] = list.get(i).ecologicalAge();
          sensors[0] = list.get(0).sensorPasses;
        });
    h.runAfterDelay(
        110,
        () -> {
          for (int i = 0; i < 4; i++)
            h.assertTrue(
                list.get(i).ecologicalAge() - before[0][i] == 120,
                "3x biological delta morph="
                    + list.get(i).morph()
                    + " delta="
                    + (list.get(i).ecologicalAge() - before[0][i])
                    + " health="
                    + list.get(i).getHealth()
                    + " speed="
                    + list.get(i).speed()
                    + " anchor="
                    + list.get(i).anchorId()
                    + " expected="
                    + a.id
                    + " action="
                    + list.get(i).biologicalAction()
                    + " death="
                    + list.get(i).inspectFields().get("Death cause"));
          h.assertTrue(list.get(0).sensorPasses - sensors[0] <= 2, "3x does not multiply sensors");
          a.simulationRate(1);
          StaticGeometry321GameTests.readyFixture(a, h.getLevel());
        });
    h.runAfterDelay(
        115,
        () -> {
          for (int i = 0; i < 4; i++) before[0][i] = list.get(i).ecologicalAge();
        });
    h.runAfterDelay(
        155,
        () -> {
          for (int i = 0; i < 4; i++)
            h.assertTrue(list.get(i).ecologicalAge() - before[0][i] == 20, "0.5x fractional delta");
          a.simulationRate(4);
          StaticGeometry321GameTests.readyFixture(a, h.getLevel());
        });
    h.runAfterDelay(
        160,
        () -> {
          for (int i = 0; i < 4; i++) before[0][i] = list.get(i).ecologicalAge();
        });
    h.runAfterDelay(
        200,
        () -> {
          for (int i = 0; i < 4; i++)
            h.assertTrue(list.get(i).ecologicalAge() - before[0][i] == 80, "2x biological delta");
          cleanup(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 450)
  public static void committedRoutesEscapeTwoBlockOscillation(GameTestHelper h) {
    var a = arena(h);
    var animals = new ArrayList<MetabolicBody>();
    var starts = new ArrayList<net.minecraft.world.phys.Vec3>();
    double[] maximum = new double[4];
    for (var m :
        List.of(
            FaunaMorph.SEA_STAR,
            FaunaMorph.SEA_CUCUMBER,
            FaunaMorph.SHORE_CRAB,
            FaunaMorph.SEAHORSE)) {
      var e = spawn(h, a, m, -2 + m.ordinal());
      var c = cell(h, a, e);
      c.zoo = c.detritus = 0;
      e.metabolism.reserve = 2;
      field(e, "hunger", .1);
      field(e, "structure", .2);
      field(e, "energy", .9);
      starts.add(e.position());
      animals.add(e);
      var routePoints =
          List.of(
              e.position().add(5, 0, 0),
              e.position().add(0, 0, 5),
              e.position().add(-5, 0, 0),
              e.position().add(0, 0, -5));
      field(e, "supports", routePoints);
      if (m == FaunaMorph.SEAHORSE) field(e, "swimPoints", routePoints);
      h.assertTrue(e.orderedLifeGoals(), "New fauna uses legacy life-goal order");
    }
    for (int t = 1; t <= 360; t++) {
      final int age = t;
      h.runAfterDelay(
          t,
          () -> {
            for (int i = 0; i < animals.size(); i++) {
              var e = animals.get(i);
              field(e, "age", (long) age);
              call(e, "choose", new Class[] {EcosystemData.Anchor.class}, a);
              call(e, "execute", new Class[] {EcosystemData.Anchor.class, double.class}, a, 1.);
              call(e, "steer", new Class[] {double.class}, 1);
              maximum[i] = Math.max(maximum[i], e.position().distanceTo(starts.get(i)));
            }
          });
    }
    h.runAfterDelay(
        365,
        () -> {
          for (int i = 0; i < animals.size(); i++) {
            var e = animals.get(i);
            h.assertTrue(
                maximum[i] > 2.5,
                "Route must leave two-block range: "
                    + e.morph()
                    + " moved="
                    + maximum[i]
                    + " action="
                    + e.biologicalAction()
                    + " details="
                    + e.inspectFields());
            h.assertTrue(e.energyScore() < .9, "Actual movement/action consumes energy");
            h.assertTrue(
                e.clip().equals("crawl")
                    || e.clip().equals("sideways_walk")
                    || e.clip().equals("swim")
                    || e.clip().equals("idle"),
                "Locomotion is visibly animated");
          }
          cleanup(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 80)
  public static void faunaNaturalDeathProducesPaidReloadableCarcasses(GameTestHelper h) {
    var a = arena(h);
    for (var m :
        List.of(
            FaunaMorph.SEA_STAR,
            FaunaMorph.SEA_CUCUMBER,
            FaunaMorph.SHORE_CRAB,
            FaunaMorph.SEAHORSE)) {
      var e = spawn(h, a, m, -3 + m.ordinal() * 2);
      var c = cell(h, a, e);
      e.metabolism.reserve = 1.5;
      double paid = e.bodyMass() + e.metabolism.reserve;
      double environment = c.mass();
      e.hurt(e.damageSources().genericKill(), 100);
      var corpse =
          h
              .getLevel()
              .getEntitiesOfClass(CarcassEntity.class, e.getBoundingBox().inflate(1))
              .stream()
              .filter(x -> e.getUUID().equals(x.source))
              .findFirst()
              .orElseThrow();
      h.assertTrue(corpse.fauna().equals(m.key()), "Dedicated corpse identity " + m);
      h.assertTrue(
          Math.abs(paid - corpse.mass()) < 1e-8 && c.mass() == environment,
          "Death transfers matter once into finite carcass");
      var copy = ShoreContent.CARCASS.get().create(h.getLevel());
      copy.load(corpse.saveWithoutId(new CompoundTag()));
      h.assertTrue(
          copy.fauna().equals(m.key()) && Math.abs(copy.mass() - paid) < 1e-8,
          "Carcass visual/mass reload");
      double taken = corpse.consume(.2);
      h.assertTrue(
          Math.abs(taken + corpse.mass() - paid) < 1e-8, "Scavenging debits same paid matter");
      e.discard();
      h.assertTrue(c.mass() == environment, "Dead animal removal cannot credit corpse mass twice");
    }
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 80)
  public static void satietyIsNotReserveAndReproductionHasNoUniversalCooldown(GameTestHelper h) {
    var a = arena(h);
    var e = spawn(h, a, FaunaMorph.SHORE_CRAB, .5);
    cell(h, a, e);
    field(e, "hunger", .4);
    e.metabolism.reserve = 4;
    call(e, "advanceBiology", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(e.hungerScore() > .4, "Hunger remains independent from full organic reserve");
    field(e, "hunger", .99);
    field(e, "energy", .01);
    field(e, "lastHitUntil", 100L);
    field(e, "cooldownUntil", 999999L);
    var adult = new CompoundTag();
    adult.putString("AgeStage", "ADULT");
    adult.putString("Sex", "FEMALE");
    e.lifeHistory.load(adult);
    h.assertTrue(
        (boolean) call(e, "reproductiveReady", new Class[] {}),
        "Adult paid physiology remains eligible despite hunger/energy/threat and obsolete"
            + " cooldown");
    e.load(e.saveWithoutId(new CompoundTag()));
    h.assertTrue(e.hungerScore() > .98 && e.energyScore() < .02, "Independent stats persist");
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 80)
  public static void anemoneContactPredationAndJellyCarcassConserveMatter(GameTestHelper h) {
    var a = arena(h);
    var anemone = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    anemone.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    anemone.initialize(a, CnidarianMorph.ANEMONE, true);
    anemone.attachment().substrate(a.pos.below().asLong());
    h.getLevel().addFreshEntity(anemone);
    var shrimp = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
    shrimp.ecosystemId = a.id;
    shrimp.setPos(anemone.position().add(.15, 0, 0));
    shrimp.born(Genome17.baseline(), null, .4);
    h.getLevel().addFreshEntity(shrimp);
    a.participants.register(shrimp);
    var key =
        a.grid(h.getLevel().dimension().location().toString())
            .cellAt(anemone.getX(), anemone.getY(), anemone.getZ());
    var c = a.biology.cell(key);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.oxygen = .8;
    c.detritus = c.abiotic = 10;
    double mass = c.mass() + anemone.cycle.mass() + shrimp.bodyMass() + shrimp.metabolism.reserve,
        reserve = anemone.cycle.metabolism.reserve;
    h.assertTrue(anemone.senseContactPrey(a), "Tentacles perceive contacted juvenile crustacean");
    h.assertTrue(anemone.captureContactPrey(c, 20), "Real contact damage feeds anemone");
    h.assertTrue(
        anemone.cycle.metabolism.reserve > reserve, "Removed prey tissue funds organic reserve");
    h.assertTrue(
        Math.abs(
                mass
                    - c.mass()
                    - anemone.cycle.mass()
                    - shrimp.bodyMass()
                    - shrimp.metabolism.reserve)
            < 1e-7,
        "Contact predation conserves matter");
    anemone.cycle.retracted = true;
    h.assertTrue(!anemone.senseContactPrey(a), "Retracted tentacles cannot capture prey");
    var jelly = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    jelly.setPos(anemone.position().add(3, 0, 0));
    jelly.initialize(a, CnidarianMorph.JELLYFISH, true);
    h.getLevel().addFreshEntity(jelly);
    double paid = jelly.cycle.mass();
    jelly.hurt(jelly.damageSources().genericKill(), 100);
    var corpse =
        h
            .getLevel()
            .getEntitiesOfClass(CarcassEntity.class, jelly.getBoundingBox().inflate(1))
            .stream()
            .filter(x -> x.fauna().equals("cnidarian_jellyfish"))
            .findFirst()
            .orElseThrow();
    h.assertTrue(
        Math.abs(paid - corpse.mass()) < 1e-8 && jelly.isRemoved(),
        "Jelly biological death preserves finite corpse matter");
    cleanup(h, a);
  }

  private static void sex(
      com.taremon.anchorlib.biology.organism.BiologicalOrganism e, String value) {
    var tag = new CompoundTag();
    tag.putString("AgeStage", "ADULT");
    tag.putString("Sex", value);
    e.lifeHistoryState().load(tag);
  }

  private static java.util.List<com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate>
      offers(ArticulatedBody e, EcosystemData.Anchor a) {
    try {
      var m =
          ArticulatedBody.class.getDeclaredMethod(
              "senseOpportunities", EcosystemData.Anchor.class, long.class);
      m.setAccessible(true);
      return (java.util.List<com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate>)
          m.invoke(e, a, 100L);
    } catch (Exception ex) {
      throw new RuntimeException(ex);
    }
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 80)
  public static void crabHermitBothSexDirectionsAndMaternalClutch(GameTestHelper h) {
    var a = arena(h);
    for (boolean newFemale : new boolean[] {true, false}) {
      var crab = spawn(h, a, FaunaMorph.SHORE_CRAB, newFemale ? -3 : 3);
      cell(h, a, crab);
      crab.metabolism.reserve = 3;
      sex(crab, newFemale ? "FEMALE" : "MALE");
      field(crab, "age", 100L);
      var hermit = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
      hermit.ecosystemId = a.id;
      hermit.setPos(crab.position().add(0, 0, .1));
      h.getLevel().addFreshEntity(hermit);
      a.participants.register(hermit);
      hermit.metabolism.reserve = 3;
      hermit.age = 100;
      sex(hermit, newFemale ? "MALE" : "FEMALE");
      hermit.setYRot(180);
      hermit.setYHeadRot(180);
      hermit.yHeadRotO = 180;
      hermit.yBodyRot = 180;
      h.assertTrue(
          CarriedBroodCourtship.compatible(crab, hermit),
          "Same guild different morph opposite sex eligible");
      if (newFemale)
        h.assertTrue(
            offers(hermit, a).stream()
                .anyMatch(
                    c ->
                        c.action().equals("COURT")
                            && c.target().equals(crab.getUUID().toString())
                            && c.allowed()),
            "Hermit sensor offers visible new crab to existing Utility pipeline");
      else {
        CarriedBroodCourtship.step(crab, hermit);
        h.assertTrue(
            offers(hermit, a).stream()
                .anyMatch(
                    c ->
                        c.action().equals("RECEPTIVE")
                            && c.target().equals(crab.getUUID().toString())
                            && c.allowed()),
            "Hermit female evaluates visible new crab suitor");
      }
      var mother =
          newFemale ? (com.taremon.anchorlib.biology.organism.BiologicalOrganism) crab : hermit;
      var father =
          newFemale ? (com.taremon.anchorlib.biology.organism.BiologicalOrganism) hermit : crab;
      CarriedBroodCourtship.accept(mother, father);
      CarriedBroodCourtship.step(father, mother);
      field(crab, "age", 301L);
      hermit.age = 301;
      h.assertTrue(
          CarriedBroodCourtship.step(father, mother) && mother.reproductionState().fertilized,
          "Consenting contact completes after 200 ticks, in both directions");
      h.assertTrue(
          Math.abs(
                  crab.metabolism.reserve
                      + hermit.metabolism.reserve
                      + mother.reproductionState().reservedMass
                      - 6)
              < 1e-8,
          "Exactly one brood consumes .8 mother + .2 father, conserves matter");
      h.assertTrue(
          mother.reproductionState().mate.equals(father.ecologicalId())
              && mother.reproductionState().donor.equals(father.geneticState().genome()),
          "Paternity/genome retained across morphs");
      h.assertTrue(
          !CarriedBroodCourtship.step(father, mother),
          "Paid gestation cannot be repeatedly fertilized");
      if (newFemale) {
        crab.reproduction.gestation = 2400;
        action(crab, a, "RELEASE_LARVAE", "", 20);
        var clutch = h.getLevel().getEntity(crab.reproduction.brood);
        h.assertTrue(
            clutch instanceof EggClutchEntity e
                && e.carried()
                && !e.pelagic()
                && e.carrierId() == crab.getId(),
            "New crab carries real anchored HERMIT clutch");
        var egg = (EggClutchEntity) clutch;
        double mass = egg.brood.mass;
        var copy = ShoreContent.HERMIT_EGG_CLUTCH.get().create(h.getLevel());
        copy.load(egg.saveWithoutId(new CompoundTag()));
        h.assertTrue(
            copy.carried()
                && copy.attachment().mode()
                    == com.taremon.anchorlib.attachment.AttachmentState.Mode.ENTITY
                && copy.brood.mass == mass,
            "Carrier/attachment/paid mass survive NBT");
        h.assertTrue(
            !CarriedBroodCourtship.ready(crab), "Carrying brood is a physiological limitation");
        egg.setPos(crab.position());
        h.assertTrue(
            Math.abs(crab.metabolism.reserve + hermit.metabolism.reserve + egg.brood.mass - 6)
                < 1e-8,
            "Brood owns transferred matter once");
        var weights =
            Map.<com.taremon.anchorlib.identity.Morph, Double>of(
                FaunaMorph.SHORE_CRAB, 1., ShoreMorph.HERMIT_CRAB, 1.);
        egg.brood.development = 1;
        h.assertTrue(
            egg.brood.next(weights).isPresent(), "Mixed guild cohort has both morph outcomes");
      }
    }
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 80)
  public static void mixedCrabFemaleRetainsSelectedSuitor(GameTestHelper h) {
    var a = arena(h);
    var female = spawn(h, a, FaunaMorph.SHORE_CRAB, .5);
    sex(female, "FEMALE");
    female.metabolism.reserve = 3;
    var males = new ArrayList<ArticulatedBody>();
    for (int i = 0; i < 2; i++) {
      var c = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
      c.ecosystemId = a.id;
      c.setPos(female.position());
      sex(c, "MALE");
      c.metabolism.reserve = 3;
      h.getLevel().addFreshEntity(c);
      a.participants.register(c);
      males.add(c);
    }
    CarriedBroodCourtship.accept(males.get(0), female);
    CarriedBroodCourtship.accept(female, males.get(0));
    h.assertTrue(
        !CarriedBroodCourtship.accept(males.get(1), female)
            && female.reproduction.mate.equals(males.get(0).getUUID()),
        "Another suitor cannot overwrite a mutually selected recipient");
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 100)
  public static void seahorseOwnGuildCourtshipPaysOnePaternalBrood(GameTestHelper h) {
    var a = arena(h);
    var father = spawn(h, a, FaunaMorph.SEAHORSE, -3);
    var mother = spawn(h, a, FaunaMorph.SEAHORSE, -3);
    var crab = spawn(h, a, FaunaMorph.SHORE_CRAB, -3);
    for (var e : List.of(father, mother, crab)) {
      cell(h, a, e);
      e.metabolism.reserve = 3;
      field(e, "age", 100L);
    }
    sex(father, "MALE");
    sex(mother, "FEMALE");
    sex(crab, "FEMALE");
    Class<?>[] organism = {com.taremon.anchorlib.biology.organism.BiologicalOrganism.class};
    h.assertTrue(!(boolean) call(father, "compatible", organism, crab)
            && !(boolean) call(crab, "compatible", organism, father),
        "Reproductively independent guilds reject crab/seahorse pairs in both directions");
    h.assertTrue((boolean) call(father, "compatible", organism, mother),
        "Ready seahorse parents accept their own guild");
    action(father, a, "COURT", mother.getUUID().toString(), 200);
    h.assertTrue(father.reproduction.fertilized && !mother.reproduction.fertilized,
        "Seahorse courtship selects the paternal incubator");
    h.assertTrue(Math.abs(father.metabolism.reserve + mother.metabolism.reserve
            + father.reproduction.reservedMass - 6) < 1e-8,
        "Courtship conserves paid parental reserves");
    h.assertTrue(Math.abs(father.reproduction.reservedMass - 1) < 1e-8,
        "Courtship pays exactly one finite cohort");
    father.reproduction.gestation = 6000;
    action(father, a, "LAY_BROOD", "", 20);
    var pouch = (BroodRecord) field(father, "internalBrood");
    h.assertTrue(pouch != null && pouch.kind == BroodRecord.Kind.SYNGNATHID
            && pouch.mother.equals(mother.getUUID()) && pouch.father.equals(father.getUUID())
            && pouch.maternal.equals(mother.genetics.genome())
            && pouch.paternal.equals(father.genetics.genome()),
        "Internal pouch preserves biological parent roles and genomes");
    h.assertTrue(!(boolean) call(father, "reproductiveReady", new Class<?>[] {}),
        "An incubating male cannot start a duplicate cohort");
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 100)
  public static void legacyHorseInternalBroodStillLoadsAndBirths(GameTestHelper h) {
    var a = arena(h);
    var horse = spawn(h, a, FaunaMorph.SEAHORSE, .5);
    cell(h, a, horse);
    sex(horse, "MALE");
    var b =
        new BroodRecord(
            UUID.randomUUID(),
            UUID.randomUUID(),
            horse.getUUID(),
            BroodRecord.Kind.SYNGNATHID,
            Genome17.baseline(),
            Genome17.baseline(),
            4,
            1,
            true);
    b.development = 1;
    field(horse, "internalBrood", b);
    horse.load(horse.saveWithoutId(new CompoundTag()));
    action(horse, a, "GIVE_BIRTH", "", 20);
    var saved = (BroodRecord) field(horse, "internalBrood");
    h.assertTrue(
        saved.consumed == 1 && Math.abs(saved.mass - .75) < 1e-8,
        "Already-started legacy livebirth ledger remains finite across patch");
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 80)
  public static void sunCubeKeepsPersistentClockAnchorBoundaryAndDecorativeLight(GameTestHelper h) {
    LocalSunGameTests.visualSunRegistersPersistsAndDoesNotChangeTimeOrEcology(h);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 80)
  public static void sunCubeStillPlaceableWithoutAnchor(GameTestHelper h) {
    LocalSunGameTests.standaloneSunIsPlaceableWithoutAnchor(h);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 80)
  public static void cnidarianPhenotypeAndJuvenileOpalSurviveDeathAndReload(GameTestHelper h) {
    var a = arena(h);
    for (var morph : java.util.List.of(CnidarianMorph.ANEMONE, CnidarianMorph.JELLYFISH)) {
      var e = ShoreContent.CNIDARIAN.get().create(h.getLevel());
      e.setPos(
          a.pos.getX() + (morph == CnidarianMorph.ANEMONE ? -2 : 2), a.pos.getY(), a.pos.getZ());
      e.initialize(a, morph, morph == CnidarianMorph.ANEMONE);
      var v = Genome17.baseline().values();
      v[Genome17.Locus.PHENOTYPIC_VARIANT.ordinal()] = 25;
      e.genetics.set(new Genome17(v));
      e.load(e.saveWithoutId(new CompoundTag()));
      h.getLevel().addFreshEntity(e);
      h.assertTrue(e.visualVariant() == 25, "Raw phenotype reaches client selection and persists");
      boolean opal = morph == CnidarianMorph.JELLYFISH;
      h.assertTrue(
          e.inspection().get("juvenileOpal").getAsBoolean() == opal,
          "Inspector reflects juvenile stage palette");
      double paid = e.cycle.mass();
      var position = e.position();
      e.biologicalDeath();
      var c =
          h
              .getLevel()
              .getEntitiesOfClass(
                  CarcassEntity.class,
                  new net.minecraft.world.phys.AABB(position, position).inflate(1))
              .stream()
              .filter(x -> x.fauna().equals(opal ? "cnidarian_baby_polyp" : "cnidarian_anemone"))
              .findFirst()
              .orElseThrow();
      h.assertTrue(
          c.visualPhenotype() == (opal ? 57 : 25) && Math.abs(c.mass() - paid) < 1e-8,
          "Corpse retains appearance and paid matter");
      var copy = ShoreContent.CARCASS.get().create(h.getLevel());
      copy.load(c.saveWithoutId(new CompoundTag()));
      h.assertTrue(
          copy.visualPhenotype() == c.visualPhenotype(),
          "Corpse phenotype/juvenile flag persist in existing visual field");
    }
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 80)
  public static void fleeActuallyMovesFasterAndJellyBellIsPickable(GameTestHelper h) {
    var a = arena(h);
    for (var morph :
        new FaunaMorph[] {
          FaunaMorph.SEA_STAR, FaunaMorph.SEA_CUCUMBER, FaunaMorph.SHORE_CRAB, FaunaMorph.SEAHORSE
        }) {
      var e = spawn(h, a, morph, -3 + 2 * morph.ordinal());
      cell(h, a, e);
      var start = e.position();
      call(
          e,
          "setAction",
          new Class[] {String.class, String.class, String.class},
          "EXPLORE",
          "",
          "");
      field(e, "destination", start.add(3, 0, 0));
      call(e, "steer", new Class[] {double.class}, 1);
      double walk = e.position().distanceTo(start);
      e.setPos(start);
      call(e, "setAction", new Class[] {String.class, String.class, String.class}, "FLEE", "", "");
      field(e, "destination", start.add(3, 0, 0));
      call(e, "steer", new Class[] {double.class}, 1);
      h.assertTrue(
          walk > 0 && Math.abs(e.position().distanceTo(start) / walk - 2.5) < .001,
          "Actual flee distance 2.5 × normal " + morph);
    }
    var jelly = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    jelly.setPos(a.pos.getX(), a.pos.getY(), a.pos.getZ() + 3);
    jelly.initialize(a, CnidarianMorph.JELLYFISH, true);
    h.getLevel().addFreshEntity(jelly);
    h.assertTrue(
        jelly.isPickable() && jelly.getBoundingBox().contains(jelly.position().add(0, 1, 0)),
        "Bell at native y=16/16 lies inside hitbox");
    var start = jelly.position();
    double[] distances = new double[2];
    for (int k = 0; k < 2; k++) {
      jelly.setPos(start);
      try {
        var m = net.minecraft.network.syncher.SynchedEntityData.class;
        var f = com.taremon.shores.entity.ModularBody.class.getDeclaredField("SPEED");
        f.setAccessible(true);
        jelly
            .getEntityData()
            .set((net.minecraft.network.syncher.EntityDataAccessor<Float>) f.get(null), 1f);
        jelly.cycle.decisions.commitment =
            new com.taremon.anchorlib.ai.UtilityEngine.Commitment(
                k == 0 ? "FORAGE" : "FLEE", com.taremon.anchorlib.ai.TargetKey.parse(""), 0, k + 1);
        jelly.cycle.movementTarget = start.add(3, 0, 0);
        var steer =
            com.taremon.shores.entity.ModularBody.class.getDeclaredMethod(
                "steer", net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class);
        steer.setAccessible(true);
        steer.invoke(jelly, h.getLevel(), a);
      } catch (Exception x) {
        throw new RuntimeException(x);
      }
      distances[k] = jelly.position().distanceTo(start);
    }
    h.assertTrue(
        distances[0] > 0 && Math.abs(distances[1] / distances[0] - 2.5) < .001,
        "Jelly flee pulse 2.5 × forage without vertical origin drift");
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 80)
  public static void colonyNodesAndOffsetsStillReachTheRenderer(GameTestHelper h) {
    var a = arena(h);
    var e = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    e.setPos(a.pos.getX(), a.pos.getY(), a.pos.getZ());
    e.initialize(a, CnidarianMorph.ANEMONE, true);
    h.getLevel().addFreshEntity(e);
    e.cycle.colony.nodes.add(
        new com.taremon.shores.biology.CnidarianColonyShape.PolypNode(8, 8, 0, 1, .2));
    e.cycle.colony.nodes.add(
        new com.taremon.shores.biology.CnidarianColonyShape.PolypNode(-8, 0, 0, 2, .3));
    e.load(e.saveWithoutId(new CompoundTag()));
    try {
      var m = ModularBody.class.getDeclaredMethod("updateBounds");
      m.setAccessible(true);
      m.invoke(e);
    } catch (Exception x) {
      throw new RuntimeException(x);
    }
    h.assertTrue(
        e.getAnimatableInstanceCache().getManagerForId(1)
            != e.getAnimatableInstanceCache().getManagerForId(2),
        "Different colony modules retain independent live GeckoLib controllers/bone state");
    h.assertTrue(
        e.renderNodes().size() == 3 && e.cycle.colony.nodes.size() == 3,
        "Actual colony nodes survive NBT and all reach the client renderer, including babies");
    h.assertTrue(
        e.renderBounds().maxY >= e.getY() + 1.25, "Elevated node included in renderer's presentation bounds");
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 100)
  public static void waterRoutesReachDifferentHeightsAndEscapeWithoutFloorTargets(
      GameTestHelper h) {
    var a = arena(h);
    var horse = spawn(h, a, FaunaMorph.SEAHORSE, .5);
    horse.setPos(horse.position().add(0, 1.5, 0));
    cell(h, a, horse);
    var points =
        (List<net.minecraft.world.phys.Vec3>)
            call(
                horse,
                "waterRoutes",
                new Class[] {
                  net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class
                },
                h.getLevel(),
                a);
    h.assertTrue(
        points.stream().anyMatch(p -> p.y > horse.getY() + .5)
            && points.stream().anyMatch(p -> p.y < horse.getY() - .5),
        "Water route probes include upward and downward destinations");
    var start = horse.position();
    call(
        horse,
        "setAction",
        new Class[] {String.class, String.class, String.class},
        "EXPLORE",
        "",
        "");
    field(horse, "destination", start.add(1, 1, 1));
    for (int n = 0; n < 20; n++) call(horse, "steer", new Class[] {double.class}, 1);
    h.assertTrue(
        horse.getY() > start.y + .1, "Actual steering swims upward, not constrained to substrate");
    field(horse, "supports", List.of());
    field(horse, "swimPoints", List.of());
    field(horse, "lastHitUntil", 1000L);
    call(horse, "choose", new Class[] {EcosystemData.Anchor.class}, a);
    call(horse, "execute", new Class[] {EcosystemData.Anchor.class, double.class}, a, 0.);
    h.assertTrue(
        horse.biologicalAction().equals("FLEE") && field(horse, "destination") != null,
        "Threat interrupt has an escape route even without cached floor supports");
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 100)
  public static void crabHitInterruptAndLargeClawDamageTransfer(GameTestHelper h) {
    var a = arena(h);
    var crab = spawn(h, a, FaunaMorph.SHORE_CRAB, .5);
    cell(h, a, crab);
    crab.metabolism.reserve = 0;
    var prey = ShoreContent.CREATURES.get(ShoreMorph.MUSSEL).get().create(h.getLevel());
    prey.ecosystemId = a.id;
    prey.setPos(crab.position().add(.35, 0, 0));
    h.getLevel().addFreshEntity(prey);
    a.participants.register(prey);
    double tissue = prey.bodyMass();
    action(crab, a, "HUNT", prey.getUUID().toString(), 60);
    h.assertTrue(
        prey.bodyMass() < tissue
            && crab.metabolism.reserve > 0
            && crab.clip().equals("claw_strike"),
        "Large-claw strike is visible and transfers only removed prey tissue");
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    field(crab, "supports", List.of());
    h.assertTrue(
        crab.hurt(h.getLevel().damageSources().mobAttack(prey), .5f),
        "Crab accepts physical attack");
    h.assertTrue(
        crab.biologicalAction().equals("FLEE")
            && crab.clip().equals("hurt")
            && field(crab, "destination") != null,
        "Immediate hurt pose and safety interrupt despite absent support cache");
    var start = crab.position();
    call(crab, "steer", new Class[] {double.class}, 1);
    h.assertTrue(crab.position().distanceTo(start) > 0, "Threat response actually moves");
    cleanup(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna", timeoutTicks = 100)
  public static void medusaDimensionsSurvivePositionUpdatesAndSeparateSpawnOverlap(
      GameTestHelper h) {
    var a = arena(h);
    var list = new ArrayList<ModularBody>();
    for (int i = 0; i < 2; i++) {
      var e = ShoreContent.CNIDARIAN.get().create(h.getLevel());
      e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
      e.initialize(a, CnidarianMorph.JELLYFISH, true);
      h.getLevel().addFreshEntity(e);
      e.setPos(e.position());
      h.assertTrue(
          e.isPickable()
              && !e.canBeCollidedWith()
              && !e.isPushable()
              && e.getBoundingBox().contains(e.position().add(0, 1, 0)),
          "Native medusa bell remains pickable without hard mobile collision after setPos");
      try {
        var f = ModularBody.class.getDeclaredField("SPEED");
        f.setAccessible(true);
        e.getEntityData()
            .set((net.minecraft.network.syncher.EntityDataAccessor<Float>) f.get(null), 1f);
      } catch (Exception x) {
        throw new RuntimeException(x);
      }
      list.add(e);
    }
    try {
      var m =
          ModularBody.class.getDeclaredMethod(
              "steer", net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class);
      m.setAccessible(true);
      for (int n = 0; n < 40; n++) for (var e : list) m.invoke(e, h.getLevel(), a);
    } catch (Exception x) {
      throw new RuntimeException(x);
    }
    h.assertTrue(
        !list.get(0).getBoundingBox().intersects(list.get(1).getBoundingBox()),
        "Co-located medusae separate without deleting or rescaling either body");
    cleanup(h, a);
  }
}
