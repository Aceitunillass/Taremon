package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.fauna.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_expansion326_qa")
@PrefixGameTestTemplate(false)
public final class Expansion326GameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var l = h.getLevel();
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    var a = EcosystemData.get(l).add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Independent Anchor");
    a.simulationRate(0);
    for (int x = -5; x <= 5; x++)
      for (int z = -5; z <= 5; z++) {
        l.setBlock(p.offset(x, -1, z), Blocks.SAND.defaultBlockState(), 2);
        for (int y = 0; y <= 4; y++)
          l.setBlock(p.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
      }
    return a;
  }

  private static ForagingBody animal(GameTestHelper h, EcosystemData.Anchor a, FaunaMorph m) {
    var e = (ForagingBody) ShoreContent.FAUNA.get(m).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.genetics.set(Genome17.baseline());
    e.setPos(a.pos.getX() + .5, a.pos.getY() + .25, a.pos.getZ() + .5);
    e.refreshDimensions();
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    long k =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    var c = a.biology.cell(k);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.oxygen = .8;
    c.detritus = c.zoo = c.phyto = 100;
    c.abiotic = 0;
    field(e, "cell", c);
    field(e, "cellKey", k);
    field(e, "moisture", 1.);
    field(e, "hunger", .8);
    field(e, "energy", 1.);
    field(
        e,
        "habitat",
        FaunaHabitat.evaluate(
            m,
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
                0,
                100,
                .5,
                0),
            e.genetics.profile()));
    return e;
  }

  private static Object call(Object e, String name, Class<?>[] types, Object... values) {
    for (var c = e.getClass(); c != null; c = c.getSuperclass())
      try {
        var m = c.getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(e, values);
      } catch (NoSuchMethodException ignored) {
      } catch (ReflectiveOperationException ex) {
        throw new RuntimeException(ex);
      }
    throw new IllegalArgumentException(name);
  }

  private static void field(Object e, String name, Object value) {
    for (var c = e.getClass(); c != null; c = c.getSuperclass())
      try {
        var f = c.getDeclaredField(name);
        f.setAccessible(true);
        f.set(e, value);
        return;
      } catch (NoSuchFieldException ignored) {
      } catch (ReflectiveOperationException ex) {
        throw new RuntimeException(ex);
      }
    throw new IllegalArgumentException(name);
  }

  private static CellResources cell(GameTestHelper h, EcosystemData.Anchor a, Entity e) {
    long k =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    var c = a.biology.cell(k);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.oxygen = .8;
    c.detritus = c.phyto = c.zoo = 100;
    c.abiotic = 0;
    return c;
  }

  private static void fertilize(ForagingBody e, double mass, long ticks) {
    e.lifeHistory.sex(AnimalLifeHistory.Sex.FEMALE);
    e.reproduction.fertilize(Genome17.baseline(), UUID.randomUUID(), false);
    e.reproduction.reservedMass = mass;
    e.reproduction.gestation = ticks;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var p : List.copyOf(a.participants.values())) if (p instanceof Entity e) e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void everyNewFormAndBabyRoundTripsIdentityGenomeMatter(GameTestHelper h) {
    var a = arena(h);
    for (var m : FaunaMorph.values())
      if (m.pelagicForaging()) {
        var e = animal(h, a, m);
        var mother = UUID.randomUUID();
        e.born(Genome17.baseline(), mother, UUID.randomUUID(), .6);
        var copy = (ForagingBody) ShoreContent.FAUNA.get(m).get().create(h.getLevel());
        copy.load(e.saveWithoutId(new CompoundTag()));
        h.assertTrue(
            copy.getUUID().equals(e.getUUID())
                && copy.genetics.genome().equals(e.genetics.genome())
                && copy.motherId.equals(mother),
            "Identity, genes and parents persist: " + m);
        h.assertTrue(
            copy.baby() && copy.lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY,
            "BABY survives load");
        h.assertTrue(
            Math.abs(copy.bodyMass() + copy.metabolism.reserve - .6) < 1e-12,
            "No duplicated birth matter");
        h.assertTrue(copy.inspectFields() != null, "Inspector uses real organism");
        e.discard();
      }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void zooidMetamorphosisRetainsIdentityAndBlocksEarlyReproduction(GameTestHelper h) {
    var a = arena(h);
    var e = animal(h, a, FaunaMorph.ZOOID_COPEPOD);
    e.born(Genome17.baseline(), UUID.randomUUID(), UUID.randomUUID(), 1);
    field(e, "hunger", 0.);
    var t = new CompoundTag();
    e.lifeHistory.save(t);
    t.putDouble("Development", .99999);
    t.putDouble("DevelopmentNutrition", 8);
    e.lifeHistory.load(t);
    var id = e.getUUID();
    call(e, "advanceBiology", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(
        e.lifeHistory.stage() == AnimalLifeHistory.AgeStage.ADULT
            && e.baby()
            && e.metamorphosis() == 0,
        "Native 80-tick transition starts without replacing entity");
    h.assertTrue(
        !(boolean) call(e, "reproductiveReady", new Class[] {}),
        "No reproduction during transition");
    var copy = (ForagingBody) ShoreContent.FAUNA.get(e.morph()).get().create(h.getLevel());
    copy.load(e.saveWithoutId(new CompoundTag()));
    h.assertTrue(copy.getUUID().equals(id) && copy.metamorphosis() == 0, "Transition persists");
    field(e, "age", 80L);
    call(e, "advanceBiology", new Class[] {EcosystemData.Anchor.class, double.class}, a, 1.);
    h.assertTrue(
        !e.baby() && e.metamorphosis() == 1 && e.getUUID().equals(id),
        "Same identity completes adult morphology");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void whaleUsesFiniteAtmosphericAirAndExactNativeDimensions(GameTestHelper h) {
    var a = arena(h);
    var e = animal(h, a, FaunaMorph.BLUE_WHALE);
    e.setYRot(0);
    var c = cell(h, a, e);
    e.metabolism.reserve = 2;
    double oxygen = c.oxygen;
    call(e, "respire", new Class[] {double.class}, 1000.);
    h.assertTrue(
        c.oxygen == oxygen && e.metabolism.reserve < 2,
        "Respiration uses finite air, not aquatic oxygen");
    double air = e.inspectFields().get("Atmospheric air").getAsDouble();
    h.assertTrue(
        air < 1 && e.getBoundingBox().getZsize() == 6.25 && e.getBbWidth() == 32 / 16f,
        "Adult dimensions and submersion budget air="
            + air
            + " width="
            + e.getBbWidth()
            + " box="
            + e.getBoundingBox()
            + " yaw="
            + e.getYRot());
    e.born(Genome17.baseline(), UUID.randomUUID(), UUID.randomUUID(), 1);
    h.assertTrue(
        e.getBoundingBox().getZsize() == 3.125 && e.getBbWidth() == 16 / 16f,
        "Native juvenile head and matching collision");
    e.setPos(a.pos.getX() + .5, a.pos.getY() + 4.5, a.pos.getZ() + .5);
    field(e, "action", "BREATHE");
    call(e, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(
        e.inspectFields().get("Atmospheric air").getAsDouble() > air,
        "Only exposed blowhole replenishes air");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void milkIsPaidMaternalNutritionAndNewbornCannotFilter(GameTestHelper h) {
    var a = arena(h);
    var mom = animal(h, a, FaunaMorph.BLUE_WHALE);
    var child = animal(h, a, FaunaMorph.BLUE_WHALE);
    mom.lifeHistory.sex(AnimalLifeHistory.Sex.FEMALE);
    child.born(Genome17.baseline(), mom.getUUID(), UUID.randomUUID(), 1);
    field(child, "hunger", .8);
    mom.metabolism.reserve = 1;
    child.setPos(mom.mammaryPoint().subtract(child.mouthPoint().subtract(child.position())));
    double before = mom.metabolism.reserve + child.metabolism.reserve;
    double paid = mom.nurse(child, 20);
    h.assertTrue(
        paid > 0 && child.nursingDependent() && child.feedLocal(a, .5) == 0,
        "Real milk dependency");
    h.assertTrue(
        Math.abs(
                before
                    - mom.metabolism.reserve
                    - child.metabolism.reserve
                    - child.inspectFields().get("Pending deposition").getAsDouble())
            < 1e-12,
        "Milk and rejected fraction preserve maternal matter");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void liveBirthsTransferFiniteFetalMassWithoutExternalEggs(GameTestHelper h) {
    var a = arena(h);
    for (var m : List.of(FaunaMorph.BLUE_WHALE, FaunaMorph.STINGRAY)) {
      var mom = animal(h, a, m);
      fertilize(
          mom, m == FaunaMorph.BLUE_WHALE ? 2 : 1.6, m == FaunaMorph.BLUE_WHALE ? 28000 : 8000);
      call(mom, "release", new Class[] {EcosystemData.Anchor.class}, a);
      var children =
          h.getLevel()
              .getEntitiesOfClass(
                  ForagingBody.class,
                  mom.getBoundingBox().inflate(9),
                  v -> v != mom && v.morph() == m && v.baby() && mom.getUUID().equals(v.motherId));
      h.assertTrue(!children.isEmpty(), "Actual living offspring, no decorative birth: " + m);
      h.assertTrue(mom.reproduction.reservedMass == 0, "Fetal stock moves once");
      h.assertTrue(
          children.getFirst().nursingDependent() == (m == FaunaMorph.BLUE_WHALE),
          "Only whale newborn requires lactation");
      for (var c : children) c.discard();
      mom.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void whaleLungeAndEpisodicDepositionConserveRealFood(GameTestHelper h) {
    var a = arena(h);
    var e = animal(h, a, FaunaMorph.BLUE_WHALE);
    var c = cell(h, a, e);
    var mouth = e.mouthPoint();
    c =
        a.biology.cell(
            a.grid(h.getLevel().dimension().location().toString())
                .cellAt(mouth.x, mouth.y, mouth.z));
    c.known = c.aquatic = c.oxygenKnown = true;
    c.zoo = 5;
    e.metabolism.reserve = 0;
    double stock = c.zoo;
    field(e, "action", "LUNGE_FEED");
    field(e, "handling", 80.);
    call(e, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    double paid = stock - c.zoo, waste = e.inspectFields().get("Pending deposition").getAsDouble();
    h.assertTrue(
        paid > 0 && Math.abs(paid - e.metabolism.reserve - waste) < 1e-12,
        "Actual zooplankton debit, assimilation and held waste");
    double before = a.biology.cells().values().stream().mapToDouble(CellResources::mass).sum();
    call(e, "deposit", new Class[] {EcosystemData.Anchor.class}, a);
    double after = a.biology.cells().values().stream().mapToDouble(CellResources::mass).sum();
    h.assertTrue(
        Math.abs(after - before - waste) < 1e-9,
        "No Moon: mineral fraction returns to Abiotic without disappearing");
    h.assertTrue(
        e.inspectFields().get("Pending deposition").getAsDouble() == 0,
        "No repeated free deposition");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void zooidMorphsUseExistingCarriedAndReleasedClutches(GameTestHelper h) {
    var a = arena(h);
    for (var m : FaunaMorph.values())
      if (m.zooid()) {
        var e = animal(h, a, m);
        fertilize(e, 1, 800);
        call(e, "release", new Class[] {EcosystemData.Anchor.class}, a);
        h.assertTrue(e.reproduction.brood != null, "Actual finite eggs for " + m);
        var clutch = (EggClutchEntity) h.getLevel().getEntity(e.reproduction.brood);
        h.assertTrue(
            clutch != null && clutch.brood.kind == BroodRecord.Kind.ZOOID && clutch.brood.mass == 1,
            "Existing cohort, no particle-to-entity conversion");
        h.assertTrue(
            clutch.carried() == (m == FaunaMorph.ZOOID_COPEPOD || m == FaunaMorph.ZOOID_KRILL),
            "Carrying differs by morph");
        clutch.discard();
        e.discard();
      }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void foragerLaysAttachedEggsAndActualFatherFans(GameTestHelper h) {
    var a = arena(h);
    var mom = animal(h, a, FaunaMorph.FORAGER_FISH);
    var dad = animal(h, a, FaunaMorph.FORAGER_FISH);
    dad.lifeHistory.sex(AnimalLifeHistory.Sex.MALE);
    h.getLevel().setBlock(a.pos.below(), Blocks.STONE.defaultBlockState(), 2);
    field(dad, "nest", new Vec3(a.pos.getX() + .5, a.pos.getY() + .015, a.pos.getZ() + .5));
    fertilize(mom, 1, 60);
    mom.reproduction.mate = dad.getUUID();
    call(mom, "release", new Class[] {EcosystemData.Anchor.class}, a);
    var eggs = (EggClutchEntity) call(dad, "clutch", new Class[] {});
    h.assertTrue(
        eggs != null && !eggs.pelagic() && !eggs.carried(), "Attached clutch on real rock");
    field(dad, "action", "FAN_EGGS");
    call(dad, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(
        eggs.saveWithoutId(new CompoundTag()).getLong("LastPaternalFan") == 0,
        "Physical paternal fanning reaches actual incubation record");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void hagfishBurrowsThroughGranularButNotNewRock(GameTestHelper h) {
    var a = arena(h);
    var e = animal(h, a, FaunaMorph.HAGFISH);
    e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    field(e, "action", "BURROW_ENTER");
    call(e, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    for (int i = 0; i < 35; i++) call(e, "steer", new Class[] {double.class}, 1);
    h.assertTrue(e.fullyBuried() && e.getY() < a.pos.getY() - .3, "Actual body enters sediment");
    var copy = (ForagingBody) ShoreContent.FAUNA.get(e.morph()).get().create(h.getLevel());
    copy.load(e.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        copy.fullyBuried() && copy.position().equals(e.position()),
        "Underground position and state persist");
    var start = e.position();
    h.getLevel().setBlock(BlockPos.containing(start).east(), Blocks.STONE.defaultBlockState(), 2);
    field(e, "undergroundGoal", start.add(1, 0, 0));
    for (int i = 0; i < 70; i++) call(e, "steer", new Class[] {double.class}, 1);
    h.assertTrue(e.getX() < Math.floor(start.x) + 1, "Swept full body cannot cross rock");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void barnaclesReallySettleOnWhalesAndRaysAndPersist(GameTestHelper h) {
    var a = arena(h);
    for (var m : List.of(FaunaMorph.BLUE_WHALE, FaunaMorph.STINGRAY)) {
      var host = animal(h, a, m);
      var socket = host.colonySockets().getFirst();
      var point =
          ColonialHost.toWorld(host.colonyLocalPoint(socket), host.position(), host.getYRot());
      var e = ShoreContent.CNIDARIAN.get().create(h.getLevel());
      e.setPos(point);
      e.initialize(a, CnidarianMorph.BARNACLE_COLONY, false);
      e.born(.1, CnidarianMorph.BARNACLE_COLONY);
      h.getLevel().addFreshEntity(e);
      cell(h, a, e);
      var settle = SettlementFilterFeeding.settlement(e, h.getLevel(), a);
      h.assertTrue(settle != null, "Larval physical contact finds living " + m + " skin");
      settle.run();
      h.assertTrue(host.getUUID().equals(e.cycle.skinHost), "One persistent living colony");
      var copy = ShoreContent.CNIDARIAN.get().create(h.getLevel());
      copy.load(e.saveWithoutId(new CompoundTag()));
      h.assertTrue(
          copy.cycle.skinHost.equals(host.getUUID())
              && copy.cycle.skinSockets.equals(e.cycle.skinSockets),
          "Host and sockets survive reload");
      host.setYRot(90);
      host.setPos(host.position().add(1, 0, 0));
      SettlementFilterFeeding.follow(e, h.getLevel());
      h.assertTrue(
          e.position()
                  .distanceTo(
                      ColonialHost.toWorld(host.colonyLocalPoint(socket), host.position(), 90))
              < 1e-8,
          "Relative attachment follows translation/rotation");
      e.discard();
      host.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void rayPartialBurialNeverBecomesUndergroundTravel(GameTestHelper h) {
    var a = arena(h);
    var e = animal(h, a, FaunaMorph.STINGRAY);
    e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    field(e, "action", "BURROW_ENTER");
    call(e, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 80.);
    h.assertTrue(
        e.burial() == 1 && !e.noPhysics && !e.colonyExposed(e.colonySockets().getFirst()),
        "Covered host colonies stop feeding; no noclip");
    var before = e.position();
    field(e, "destination", before.add(1, 0, 0));
    call(e, "steer", new Class[] {double.class}, 1);
    h.assertTrue(
        e.position().equals(before) && e.burial() < 1,
        "Must emerge before moving along solid-world route");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void actualIndividualPredationTransfersZooidTissue(GameTestHelper h) {
    var a = arena(h);
    var fish = animal(h, a, FaunaMorph.FORAGER_FISH);
    var zoo = animal(h, a, FaunaMorph.ZOOID_KRILL);
    fish.metabolism.reserve = 0;
    field(fish, "action", "HUNT");
    field(fish, "foodTarget", zoo);
    double before = zoo.bodyMass();
    zoo.hurt(h.getLevel().damageSources().mobAttack(fish), .5f);
    h.assertTrue(
        zoo.bodyMass() < before && fish.metabolism.reserve > 0,
        "Real tissue enters existing predator reserve");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void coincidentZooidsSeparateThroughRealCollisionMovement(GameTestHelper h) {
    var a = arena(h);
    var one = animal(h, a, FaunaMorph.ZOOID_KRILL);
    var two = animal(h, a, FaunaMorph.ZOOID_KRILL);
    for (int i = 0; i < 50; i++) {
      call(one, "physicalSupport", new Class[] {double.class}, 1);
      call(two, "physicalSupport", new Class[] {double.class}, 1);
    }
    h.assertTrue(
        !one.getBoundingBox().intersects(two.getBoundingBox()),
        "Persistent organisms occupy separate physical space, unlike aggregate particles");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void hagfishProtectedEggsHaveFilamentsAndCanHatchInsideSediment(GameTestHelper h) {
    var a = arena(h);
    var mom = animal(h, a, FaunaMorph.HAGFISH);
    mom.setPos(a.pos.getX() + .5, a.pos.getY() - .6, a.pos.getZ() + .5);
    h.assertTrue(mom.prepareBuriedBirth(), "Full body fits actual connected granular volume");
    fertilize(mom, 1, 4000);
    call(mom, "release", new Class[] {EcosystemData.Anchor.class}, a);
    var eggs = (EggClutchEntity) h.getLevel().getEntity(mom.reproduction.brood);
    h.assertTrue(
        eggs != null && eggs.brood.kind == BroodRecord.Kind.HAGFISH && eggs.brood.eggs == 2,
        "Few large protected eggs reuse the original clutch");
    h.assertTrue(
        !ReproductionVisual.eggFilaments(eggs.kind(), 2).isEmpty(),
        "Native flat anchoring filaments");
    eggs.brood.development = 1;
    var b = eggs.brood.next(Map.of(FaunaMorph.HAGFISH, 1.)).orElseThrow();
    h.assertTrue(
        FaunaBirth.spawn(h.getLevel(), a, eggs.brood, b, eggs.getX(), eggs.getY(), eggs.getZ()),
        "Only paid matter hatches into a valid free granular volume");
    var child = (ForagingBody) h.getLevel().getEntity(b.id());
    h.assertTrue(
        child != null && child.baby() && child.fullyBuried(),
        "Actual buried baby, not a noclip animation");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void barnacleCommonIncubationReleasesOnlyTheExistingPlanulaMode(GameTestHelper h) {
    var a = arena(h);
    var e = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    e.setPos(a.pos.getX() + .5, a.pos.getY() + .25, a.pos.getZ() + .5);
    e.initialize(a, CnidarianMorph.BARNACLE_COLONY, true);
    h.getLevel().addFreshEntity(e);
    cell(h, a, e);
    e.cycle.metabolism.reserve = .92;
    e.cycle.reproduction.fertilize(Genome17.baseline(), UUID.randomUUID(), false);
    e.cycle.reproduction.reservedMass = .08;
    e.cycle.reproduction.gestation = 1600;
    double before = e.cycle.mass();
    try {
      var m =
          SettlementFilterFeeding.class.getDeclaredMethod(
              "release",
              ModularBody.class,
              net.minecraft.server.level.ServerLevel.class,
              EcosystemData.Anchor.class);
      m.setAccessible(true);
      m.invoke(null, e, h.getLevel(), a);
    } catch (ReflectiveOperationException ex) {
      throw new RuntimeException(ex);
    }
    var larvae =
        h.getLevel()
            .getEntitiesOfClass(
                ModularBody.class,
                e.getBoundingBox().inflate(2),
                v -> v != e && v.morph() == CnidarianMorph.BARNACLE_COLONY);
    h.assertTrue(
        larvae.size() == 1
            && larvae.getFirst().lifeMode() == ModularFeeding.LifeMode.PLANULA
            && larvae.getFirst().baby(),
        "PLANULA -> existing BABY/ADULT; no redundant nauplius/cypris subsystem");
    h.assertTrue(
        e.life.sex() == AnimalLifeHistory.Sex.HERMAPHRODITE
            && Math.abs(before - e.cycle.mass() - larvae.getFirst().cycle.mass()) < 1e-12,
        "Common gestation preserves finite mass and hermaphroditism");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void whaleRemainsRetainNativeBodyBoundsAcrossReload(GameTestHelper h) {
    var a = arena(h);
    for (boolean baby : new boolean[] {false, true}) {
      var c = ShoreContent.CARCASS.get().create(h.getLevel());
      c.initializeFauna(a.id, UUID.randomUUID(), "blue_whale", 2);
      c.setBaby(baby);
      c.setPos(a.pos.getX() + .5, a.pos.getY() + 1, a.pos.getZ() + .5);
      double expected = baby ? 3 : 6.5, length = baby ? 3.75 : 7;
      h.assertTrue(
          Math.abs(c.getBoundingBox().getXsize() - expected) < 1e-8
              && Math.abs(c.getBoundingBox().getZsize() - length) < 1e-8,
          "Remains retain the native fin span AND native longitudinal length, rather than using length on both axes");
      var copy = ShoreContent.CARCASS.get().create(h.getLevel());
      copy.load(c.saveWithoutId(new CompoundTag()));
      h.assertTrue(
          Math.abs(copy.getBoundingBox().getXsize() - expected) < 1e-8,
          "Native remains bounds survive NBT reload");
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void barnacleUsesRealRockAndExistingShellSockets(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    l.setBlock(a.pos.below(), Blocks.STONE.defaultBlockState(), 2);
    h.assertTrue(
        SettlementFilterFeeding.introduce(l, a.pos.below(), Direction.UP),
        "Real stone surface placement");
    var colony =
        l.getEntitiesOfClass(ModularBody.class, new net.minecraft.world.phys.AABB(a.pos).inflate(2))
            .getFirst();
    h.assertTrue(
        colony.morph() == CnidarianMorph.BARNACLE_COLONY
            && colony.attachment().substrate() == a.pos.below().asLong(),
        "Existing substrate attachment");
    colony.discard();
    var shell = ShoreContent.SHELL.get().create(l);
    shell.kind("mollusk_shell");
    shell.step(shell.total());
    shell.quality(650);
    shell.setPos(a.pos.getX() + .5, a.pos.getY() + .15, a.pos.getZ() + .5);
    shell.setNoGravity(true);
    l.addFreshEntity(shell);
    var surface =
        ShellCnidarianSurface.exposed(shell).stream()
            .filter(v -> v.normal().y > .7)
            .max(java.util.Comparator.comparingDouble(v -> v.point().y))
            .orElseThrow();
    var larva = ShoreContent.CNIDARIAN.get().create(l);
    larva.setPos(shell.position().add(surface.point()));
    larva.initialize(a, CnidarianMorph.BARNACLE_COLONY, false);
    larva.born(.08, CnidarianMorph.BARNACLE_COLONY);
    l.addFreshEntity(larva);
    var settle = SettlementFilterFeeding.settlement(larva, l, a);
    h.assertTrue(settle != null, "Physical larval contact with actual exposed shell geometry");
    settle.run();
    h.assertTrue(
        shell.getUUID().equals(larva.attachment().target()) && larva.hosted(),
        "Same ShellEntity relation, no new shell architecture");
    int minerals = shell.mineralFragments();
    shell.setPos(shell.position().add(.25, 0, 0));
    com.taremon.anchorlib.attachment.AttachmentSync.follow(larva, larva.attachment());
    h.assertTrue(
        Math.abs(larva.getX() - shell.getX() - larva.attachment().dx()) < 1e-9
            && shell.quality() == 650
            && shell.mineralFragments() == minerals,
        "Colony follows moving shell without converting its matter");
    shell.discard();
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void phenotype3263CorpsesPreserveEveryAlleleAcrossReload(GameTestHelper h) {
    var a = arena(h);
    for (String fauna : List.of("shore_crab", "cnidarian_jellyfish"))
      for (int allele = 0; allele < 26; allele++) {
        var c = ShoreContent.CARCASS.get().create(h.getLevel());
        c.initializeFauna(a.id, UUID.randomUUID(), fauna, 1);
        c.visualPhenotype(allele);
        var copy = ShoreContent.CARCASS.get().create(h.getLevel());
        copy.load(c.saveWithoutId(new CompoundTag()));
        h.assertTrue(
            copy.visualPhenotype() == allele,
            "Corpse allele must not be truncated to the former four-color palette: "
                + fauna
                + " / "
                + allele);
        h.assertTrue(
            copy.saveWithoutId(new CompoundTag()).getDouble("Mass")
                == c.saveWithoutId(new CompoundTag()).getDouble("Mass"),
            "Presentation cannot alter stored tissue");
      }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void visual3263ActionSurvivesReloadWithoutDrivingDecisions(GameTestHelper h) {
    var a = arena(h);
    var e = animal(h, a, FaunaMorph.FORAGER_FISH);
    call(
        e,
        "setAction",
        new Class[] {String.class, String.class, String.class},
        "FORAGE",
        "local",
        "presentation regression");
    h.assertTrue(
        e.visualAction().equals("FORAGE"),
        "Tracked visual action follows the actual controller action");
    var copy = ShoreContent.FAUNA.get(FaunaMorph.FORAGER_FISH).get().create(h.getLevel());
    copy.load(e.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        copy.visualAction().equals("FORAGE"),
        "Visual action restores from the existing Action field");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void normalWhaleBiologyUsesItsRespirationOverride(GameTestHelper h) {
    var a = arena(h);
    var e = animal(h, a, FaunaMorph.BLUE_WHALE);
    e.metabolism.reserve = 2;
    var c = cell(h, a, e);
    double oxygen = c.oxygen, air = e.inspectFields().get("Atmospheric air").getAsDouble();
    call(e, "advanceBiology", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(
        c.oxygen == oxygen && e.inspectFields().get("Atmospheric air").getAsDouble() < air,
        "Normal maintenance dispatches atmospheric respiration, not aquatic respiration");
    h.assertTrue(e.metabolism.reserve < 2, "Actual organic metabolic cost");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void barnacleSpawnEggAttachesToLiveSkinAndRejectsDuplicateSockets(
      GameTestHelper h) {
    var a = arena(h);
    var item = (CnidarianSpawnItem) ShoreContent.BARNACLE_EGG.get();
    for (var m : List.of(FaunaMorph.BLUE_WHALE, FaunaMorph.STINGRAY)) {
      var host = animal(h, a, m);
      h.assertTrue(
          item.attachToHost(h.getLevel(), host),
          "Actual spawn item connects to existing living host settlement: " + m);
      var colonies =
          h.getLevel()
              .getEntitiesOfClass(
                  ModularBody.class,
                  host.getBoundingBox().inflate(2),
                  v -> host.getUUID().equals(v.cycle.skinHost));
      h.assertTrue(
          colonies.size() == 1 && colonies.getFirst().hosted() && !colonies.getFirst().mobile(),
          "Attachment synchronized immediately");
      int limit = host.colonySockets().size();
      for (int j = 1; j < limit; j++)
        h.assertTrue(item.attachToHost(h.getLevel(), host), "Next distinct exposed socket");
      h.assertTrue(
          !item.attachToHost(h.getLevel(), host), "No duplicate colony on an occupied socket");
      for (var e :
          h.getLevel().getEntitiesOfClass(ModularBody.class, host.getBoundingBox().inflate(2)))
        if (host.getUUID().equals(e.cycle.skinHost)) e.discard();
      host.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void shellSurfaceTargetMatchesRotationAndAttachmentReload(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    var shell = ShoreContent.SHELL.get().create(l);
    shell.kind("mollusk_shell");
    shell.step(shell.total());
    shell.setNoGravity(true);
    shell.setPos(a.pos.getX() + .5, a.pos.getY() + .2, a.pos.getZ() + .5);
    l.addFreshEntity(shell);
    var socket =
        ShellCnidarianSurface.exposed(shell).stream()
            .filter(v -> v.normal().y > .7)
            .findFirst()
            .orElseThrow();
    var larva = ShoreContent.CNIDARIAN.get().create(l);
    larva.setPos(ShellCnidarianSurface.worldPoint(shell, socket));
    larva.initialize(a, CnidarianMorph.BARNACLE_COLONY, false);
    larva.born(.08, CnidarianMorph.BARNACLE_COLONY);
    l.addFreshEntity(larva);
    h.assertTrue(
        CnidarianShellGrowth.attach(larva, l, shell, socket), "Canonical original shell socket");
    for (int yaw : new int[] {0, 90, 180, 270}) {
      shell.setYRot(yaw);
      shell.setPos(shell.position().add(.05, 0, 0));
      h.assertTrue(CnidarianShellGrowth.follow(larva, l), "Host follows while rotating");
      h.assertTrue(
          larva.position().distanceTo(ShellCnidarianSurface.worldPoint(shell, socket)) < 1e-10,
          "Physical colony matches render-side native shell orientation");
    }
    var copy = ShoreContent.CNIDARIAN.get().create(l);
    copy.load(larva.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        CnidarianShellGrowth.follow(copy, l)
            && copy.position().distanceTo(larva.position()) < 1e-10,
        "Canonical socket survives reload");
    shell.discard();
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void barnacleAllSixRockFacesRemainAttachedAcrossReload(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    var rock = a.pos.above(2);
    l.setBlock(rock, Blocks.STONE.defaultBlockState(), 2);
    for (var face : Direction.values()) {
      h.assertTrue(
          SettlementFilterFeeding.introduce(l, rock, face),
          "Physical placement on rock face " + face);
      var e =
          l.getEntitiesOfClass(
                  ModularBody.class, new net.minecraft.world.phys.AABB(rock).inflate(2))
              .getFirst();
      h.assertTrue(
          e.supportFace() == face.ordinal() && !e.mobile() && !e.hosted(),
          "Real surface mode synchronized for " + face);
      var copy = ShoreContent.CNIDARIAN.get().create(l);
      copy.load(e.saveWithoutId(new CompoundTag()));
      h.assertTrue(
          copy.supportFace() == face.ordinal()
              && !copy.mobile()
              && copy.attachment().substrate() == rock.asLong(),
          "Face/attachment survives reload");
      e.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void nonExpansionBabiesUseTheirOwnNativePhysicalBounds(GameTestHelper h) {
    var a = arena(h);
    for (var m :
        List.of(
            FaunaMorph.SEAHORSE,
            FaunaMorph.SHORE_CRAB,
            FaunaMorph.SEA_STAR,
            FaunaMorph.SEA_CUCUMBER)) {
      var e = ShoreContent.FAUNA.get(m).get().create(h.getLevel());
      e.ecosystemId = a.id;
      e.born(Genome17.baseline(), UUID.randomUUID(), UUID.randomUUID(), .4);
      h.assertTrue(
          e.getBbWidth() <= .5 && e.getBbHeight() <= .5,
          "Baby no longer inherits the adult .9-block body: " + m);
      var copy = ShoreContent.FAUNA.get(m).get().create(h.getLevel());
      copy.load(e.saveWithoutId(new CompoundTag()));
      h.assertTrue(
          copy.getBbWidth() == e.getBbWidth() && copy.getBbHeight() == e.getBbHeight(),
          "Native juvenile collision survives reload: " + m);
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void hungryMedusaEatsKnownFoodRatherThanBlindSurvivalExploration(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    var e = ShoreContent.CNIDARIAN.get().create(l);
    e.setPos(a.pos.getX() + .5, a.pos.getY() + .75, a.pos.getZ() + .5);
    e.initialize(a, CnidarianMorph.JELLYFISH, true);
    l.addFreshEntity(e);
    var food = cell(h, a, e);
    e.cycle.hunger = 1;
    e.cycle.energy = .9;
    e.cycle.happiness = .8;
    double zoo = food.zoo;
    e.cycle.tick(e, l, a, 20);
    h.assertTrue(
        e.biologicalAction().equals("FEED") && food.zoo < zoo,
        "Available real zooplankton wins over a blind escape from hunger: " + e.biologicalAction());
    e.cycle.hunger = 0;
    e.refreshVisualState();
    h.assertTrue(
        e.biologicalActionComplete(),
        "Full satiety completes feeding instead of an endless idle FEED");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void whaleNavigatesNativeThreeBlockChannelAndCannotTurnThroughWalls(
      GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    for (int z = -4; z <= 4; z++)
      for (int y = 0; y < 3; y++)
        for (int x : new int[] {-2, 2})
          l.setBlock(a.pos.offset(x, y, z), Blocks.STONE.defaultBlockState(), 2);
    var e = animal(h, a, FaunaMorph.BLUE_WHALE);
    e.setPos(a.pos.getX() + .5, a.pos.getY() + .25, a.pos.getZ() + .5);
    h.assertTrue(
        l.noCollision(e, e.getBoundingBox()),
        "Actual 32-pixel body fits a loaded three-block channel; length is not its transverse width");
    var start = e.position();
    field(e, "action", "FLEE");
    field(e, "destination", start.add(0, .5, 2));
    for (int n = 0; n < 10; n++) call(e, "steer", new Class[] {double.class}, 1);
    h.assertTrue(
        e.getZ() > start.z + .3 && e.getY() > start.y + .05 && l.noCollision(e, e.getBoundingBox()),
        "Actual 3D motor translates full body within solid walls");
    e.setYRot(90);
    h.assertTrue(
        Math.abs(e.getYRot()) < 1e-5 && l.noCollision(e, e.getBoundingBox()),
        "Blocked rotation cannot put the long body through the side walls");
    for (int z = -4; z <= 4; z++)
      for (int y = 0; y < 3; y++)
        for (int x : new int[] {-2, 2})
          l.setBlock(a.pos.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
    e.setYRot(90);
    h.assertTrue(
        Math.abs(e.getBoundingBox().getXsize() - 6.25) < 1e-8,
        "Clear turn updates the real physical envelope");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void whaleMaturationWaitsForItsWholeAdultBodyToFit(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    var e = animal(h, a, FaunaMorph.BLUE_WHALE);
    e.born(Genome17.baseline(), UUID.randomUUID(), UUID.randomUUID(), 2);
    for (int y = 0; y < 3; y++)
      for (int x = -1; x <= 1; x++)
        l.setBlock(a.pos.offset(x, y, 3), Blocks.STONE.defaultBlockState(), 2);
    h.assertTrue(l.noCollision(e, e.getBoundingBox()), "The current native baby still fits");
    var state = new CompoundTag();
    e.lifeHistory.save(state);
    state.putDouble("Development", .99999);
    state.putDouble("DevelopmentNutrition", 8);
    e.lifeHistory.load(state);
    field(e, "hunger", .1);
    e.metabolism.reserve = 2;
    call(e, "advanceBiology", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(
        e.lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY,
        "No full-grown body is materialized inside the front wall");
    for (int y = 0; y < 3; y++)
      for (int x = -1; x <= 1; x++)
        l.setBlock(a.pos.offset(x, y, 3), Blocks.WATER.defaultBlockState(), 2);
    call(e, "advanceBiology", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(
        e.lifeHistory.stage() == AnimalLifeHistory.AgeStage.ADULT
            && l.noCollision(e, e.getBoundingBox()),
        "Nutrition-funded development completes once the real adult envelope is clear");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void barnacleProceduralBudPaysAndPersistsItsRealRoots(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    for (int x = -3; x <= 3; x++)
      for (int z = -3; z <= 3; z++)
        l.setBlock(a.pos.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
    h.assertTrue(
        SettlementFilterFeeding.introduce(l, a.pos.below(), Direction.UP),
        "Native starter on hard support");
    var e =
        l.getEntitiesOfClass(ModularBody.class, new net.minecraft.world.phys.AABB(a.pos).inflate(2))
            .getFirst();
    e.cycle.hunger = 0;
    e.cycle.energy = 1;
    e.cycle.happiness = 1;
    e.cycle.metabolism.reserve = 2;
    cell(h, a, e);
    double reserve = e.cycle.metabolism.reserve;
    SettlementFilterFeeding.tick(e.cycle, e, l, a, 20);
    h.assertTrue(
        e.cycle.colony.nodes.size() == 2 && e.cycle.metabolism.reserve < reserve - .029,
        "Real Utility BUD transfers paid tissue: "
            + e.biologicalAction()
            + " nodes="
            + e.cycle.colony.nodes.size());
    h.assertTrue(!e.cycle.colony.stolons.isEmpty(), "Same rooted colony graph as anemones");
    var node = e.cycle.colony.nodes.getLast();
    h.assertTrue(
        node.maturity() == 0
            && e.cycle.colony.stolons.contains(
                new CnidarianColonyShape.Voxel(node.dx16(), -2, node.dz16())),
        "New native bud and vertical linkage, not instantly grown geometry");
    var copy = ShoreContent.CNIDARIAN.get().create(l);
    copy.load(e.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        copy.cycle.colony.nodes.equals(e.cycle.colony.nodes)
            && copy.cycle.colony.stolons.equals(e.cycle.colony.stolons)
            && copy.getUUID().equals(e.getUUID()),
        "Procedural positions/roots/maturity and identity survive actual NBT");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void barnacleFragmentReusesCloneLifecycleAndConservesEveryStock(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    for (var face : Direction.values()) {
      var e = ShoreContent.CNIDARIAN.get().create(l);
      e.setPos(a.pos.getX() + .5, a.pos.getY() + 2, a.pos.getZ() + .5);
      e.initialize(a, CnidarianMorph.BARNACLE_COLONY, true);
      e.supportFace(face.ordinal());
      e.genetics.set(Genome17.baseline());
      e.cycle.colony.nodes.add(new CnidarianColonyShape.PolypNode(11, 0, -7, 2, .2));
      e.cycle.body = .7;
      e.cycle.metabolism.reserve = .4;
      e.cycle.reproduction.reservedMass = .08;
      e.cycle.buildRoots(e, l);
      l.addFreshEntity(e);
      var expected = e.localPoint(11 / 16., 0, -7 / 16.).add(e.position());
      double mass = e.cycle.mass(),
          body = e.cycle.body,
          reserve = e.cycle.metabolism.reserve,
          brood = e.cycle.reproduction.reservedMass;
      var child = e.fragmentPolyp(l, a, 1);
      h.assertTrue(
          child != null
              && child.morph() == CnidarianMorph.BARNACLE_COLONY
              && child.position().distanceTo(expected) < 1e-10,
          "Actual cloned module on oriented face " + face);
      h.assertTrue(
          !child.getUUID().equals(e.getUUID())
              && child.genetics.genome().equals(e.genetics.genome())
              && child.baby(),
          "New individual, exact inherited genotype, small bud stays BABY");
      h.assertTrue(
          Math.abs(mass - e.cycle.mass() - child.cycle.mass()) < 1e-12
              && Math.abs(body - e.cycle.body - child.cycle.body) < 1e-12
              && Math.abs(reserve - e.cycle.metabolism.reserve - child.cycle.metabolism.reserve)
                  < 1e-12
              && Math.abs(
                      brood
                          - e.cycle.reproduction.reservedMass
                          - child.cycle.reproduction.reservedMass)
                  < 1e-12,
          "Tissue, reserve and gestational matter split once");
      var copy = ShoreContent.CNIDARIAN.get().create(l);
      copy.load(child.saveWithoutId(new CompoundTag()));
      h.assertTrue(
          copy.cycle.colony.nodes.equals(child.cycle.colony.nodes)
              && copy.genetics.genome().equals(child.genetics.genome()),
          "Fragment reload retains actual colony data");
      child.discard();
      e.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void removedBarnacleSupportCanTearActualConnectingStolons(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    l.setBlock(a.pos.below(), Blocks.STONE.defaultBlockState(), 2);
    h.assertTrue(
        SettlementFilterFeeding.introduce(l, a.pos.below(), Direction.UP), "Supported colony");
    var e =
        l.getEntitiesOfClass(ModularBody.class, new net.minecraft.world.phys.AABB(a.pos).inflate(2))
            .getFirst();
    e.cycle.colony.nodes.add(new CnidarianColonyShape.PolypNode(10, 0, 0, 0, .3));
    e.cycle.buildRoots(e, l);
    double mass = e.cycle.mass();
    l.setBlock(a.pos.below(), Blocks.WATER.defaultBlockState(), 2);
    e.getRandom().setSeed(0);
    for (int n = 0; n < 100 && e.cycle.colony.nodes.size() > 1; n++)
      call(
          e,
          "checkStolonBreak",
          new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
          l,
          a);
    var fragments =
        l.getEntitiesOfClass(
            ModularBody.class, new net.minecraft.world.phys.AABB(a.pos).inflate(3));
    h.assertTrue(
        e.cycle.colony.nodes.size() == 1 && fragments.size() == 2,
        "Exposed physical root connection tears through the common anemone mechanism");
    h.assertTrue(
        Math.abs(fragments.stream().mapToDouble(v -> v.cycle.mass()).sum() - mass) < 1e-12,
        "No biomass is minted by destruction of support");
    done(h, a);
  }
}
