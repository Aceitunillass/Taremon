package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.reef.*;
import net.minecraft.core.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_pr01_qa")
@PrefixGameTestTemplate(false)
public final class Prerelease01GameTests {
  static Object call(Object o, String n, Class<?>[] t, Object... v) {
    return Reef327GameTests.call(o, n, t, v);
  }

  static void set(Object o, String n, Object v) {
    Reef327GameTests.field(o, n, v);
  }

  static Object get(Object o, String n) {
    for (var c = o.getClass(); c != null; c = c.getSuperclass())
      try {
        var f = c.getDeclaredField(n);
        f.setAccessible(true);
        return f.get(o);
      } catch (NoSuchFieldException ex) {
      } catch (Exception ex) {
        throw new RuntimeException(ex);
      }
    throw new IllegalArgumentException(n);
  }

  static ForagingBody whale(GameTestHelper h, EcosystemData.Anchor a) {
    var e = ShoreContent.FAUNA.get(FaunaMorph.BLUE_WHALE).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + .5, a.pos.getY() + .2, a.pos.getZ() + .5);
    e.setYRot(0);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    return (ForagingBody) e;
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void allNewCorpsesAndSkeletonsUseNativeFloorAlignedBounds(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    for (var m : FaunaMorph.values())
      for (boolean baby : List.of(false, true)) {
        var c = ShoreContent.CARCASS.get().create(h.getLevel());
        c.initializeFauna(a.id, UUID.randomUUID(), m.key(), 1);
        c.setBaby(baby);
        c.setPos(a.pos.getX() + .5, a.pos.getY() + 2, a.pos.getZ() + .5);
        var b = c.getBoundingBox();
        h.assertTrue(
            Math.abs(b.minY - c.getY()) < 1e-12 && b.getYsize() > 0 && b.getXsize() > 0,
            "Native corpse floor contact " + m + " baby=" + baby);
        if (m == FaunaMorph.BLUE_WHALE)
          h.assertTrue(
              Math.abs(b.getXsize() - (baby ? 3 : 6.5)) < 1e-9
                  && Math.abs(b.getZsize() - (baby ? 3.75 : 7)) < 1e-9,
              "Whale collision matches the native fin span and length, rather than a square registry box");
        c.consume(100);
        h.assertTrue(
            c.skeleton() && !c.edible() && c.getBoundingBox().getYsize() > 0,
            "Native procedural skeleton retains minimal collision");
        var copy = ShoreContent.CARCASS.get().create(h.getLevel());
        copy.load(c.saveWithoutId(new CompoundTag()));
        h.assertTrue(
            Math.abs(copy.getBoundingBox().getYsize() - c.getBoundingBox().getYsize()) < 1e-7,
            "Bounds and procedural parts survive reload " + m);
      }
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void actualRemainsFallWithoutHorizontalOriginDrift(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    TerrainFixture.ready(h.getLevel(), a);
    a.clock.restore(2, 100);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    var c = ShoreContent.CARCASS.get().create(h.getLevel());
    c.initializeFauna(a.id, UUID.randomUUID(), "blue_whale", 1);
    c.setPos(a.pos.getX() + .5, a.pos.getY() + 2, a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(c);
    var at = c.position();
    for (int i = 0; i < 25; i++) c.tick();
    h.assertTrue(c.getY() < at.y - .5, "Real corpse gravity translates the body");
    h.assertTrue(
        Math.abs(c.getX() - at.x) < 1e-8 && Math.abs(c.getZ() - at.z) < 1e-8,
        "Asymmetric body never moves sideways because the box center changed");
    h.assertTrue(
        c.getY() >= a.pos.getY() - .01 && c.getY() < a.pos.getY() + .1,
        "Floor-aligned native mesh actually rests at substrate height");
    c.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void coloniesTransferToCorpseAndDetachAtSkeletonWithoutLosingMatter(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var w = whale(h, a);
    var s = w.colonySockets().getFirst();
    var b = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    b.setPos(SkinColonies.point(w, s));
    b.initialize(a, CnidarianMorph.BARNACLE_COLONY, false);
    b.born(.08, CnidarianMorph.BARNACLE_COLONY);
    h.getLevel().addFreshEntity(b);
    h.assertTrue(SkinColonies.attach(b, w, s.id()), "Real live barnacle attachment");
    double mass = b.cycle.mass();
    h.assertTrue(
        SkinColonies.introduceAlgae(h.getLevel(), w), "Macroalgae uses another real body socket");
    var algae = a.biology.hosted(w.getUUID()).getFirst();
    double algaMass = algae.biomass;
    call(w, "createCarcass", new Class[] {});
    var corpse =
        h.getLevel()
            .getEntitiesOfClass(
                CarcassEntity.class,
                w.getBoundingBox().inflate(3),
                c -> w.getUUID().equals(c.source))
            .getFirst();
    h.assertTrue(
        corpse.getUUID().equals(b.cycle.skinHost) && corpse.getUUID().equals(algae.skinHost),
        "Living organisms follow the real corpse, not a dead missing UUID");
    var copy = ShoreContent.CARCASS.get().create(h.getLevel());
    copy.load(corpse.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        copy.colonySockets().equals(corpse.colonySockets()), "Corpse body sockets persist");
    corpse.consume(100);
    h.assertTrue(
        b.cycle.skinHost == null && algae.skinHost == null && algae.falling,
        "Skeleton releases attached organisms to gravity");
    h.assertTrue(
        Math.abs(b.cycle.mass() - mass) < 1e-12 && algae.biomass == algaMass,
        "Detachment does not duplicate or discard colony reserves");
    corpse.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void allRequestedEpibiontTypesCanUseWhaleSkin(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var w = whale(h, a);
    h.assertTrue(SkinColonies.introduceSponge(h.getLevel(), w), "Real sponge body colony");
    var sp =
        h.getLevel().getEntitiesOfClass(PorousBody.class, w.getBoundingBox().inflate(3)).getFirst();
    h.assertTrue(
        SkinColonies.followSponge(sp), "Sponge follows without shell-specific architecture");
    var reef =
        (ReefEchinodermEntity)
            ShoreContent.FAUNA.get(FaunaMorph.REEF_ECHINODERM).get().create(h.getLevel());
    reef.ecosystemId = a.id;
    boolean okay = false;
    for (var socket : w.colonySockets())
      if (reef.settleOnHost(h.getLevel(), w, socket.id())) {
        okay = true;
        break;
      }
    h.assertTrue(okay, "Real echinoderm can settle in remaining skin space");
    h.getLevel().addFreshEntity(reef);
    var p = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    p.initialize(a, CnidarianMorph.ANEMONE, false);
    p.born(.08, CnidarianMorph.ANEMONE);
    boolean attached = false;
    for (var socket : w.colonySockets())
      if (SkinColonies.attach(p, w, socket.id())) {
        attached = true;
        break;
      }
    h.assertTrue(attached, "Anemone polyp uses the existing guild attachment relation");
    h.getLevel().addFreshEntity(p);
    double body = reef.bodyMass() + reef.metabolism.reserve;
    w.setPos(w.position().add(.4, 0, .3));
    reef.tick();
    h.assertTrue(
        reef.settled() && Math.abs(body - reef.bodyMass() - reef.metabolism.reserve) < 1e-10,
        "Moving host changes contact position, not reserves");
    sp.discard();
    p.discard();
    reef.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void mantaEggPlacementRejectsSmallHolesAndFindsWholeBodyWater(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    h.getLevel().setBlock(a.pos, Blocks.STONE.defaultBlockState(), 2);
    var manta = ShoreContent.FAUNA.get(FaunaMorph.STINGRAY).get().create(h.getLevel());
    h.assertTrue(
        SafeFaunaSpawnEgg.place(
            h.getLevel(), manta, Vec3.atBottomCenterOf(a.pos).add(0, .015, 0), 0),
        "Native body placement searches above the actual obstruction");
    h.assertTrue(
        !manta.isInWall() && h.getLevel().noCollision(manta, manta.getBoundingBox()),
        "No automatic suffocation inside terrain");
    h.assertTrue(manta.getY() >= a.pos.getY() + 1, "A registry-sized false fit was rejected");
    manta.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void floatingGullUsesRealWaterSurfaceAndPassiveOceanDrift(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    TerrainFixture.ready(h.getLevel(), a);
    TerrainFixture.moon(h.getLevel(), a);
    var e = ShoreContent.GULL.get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + .5, a.pos.getY() + 3.77, a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(e);
    set(e, "delta", 1);
    set(e, "intent", "FLOAT_REST");
    e.state("FLOAT_REST", "QA selected real water rest");
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    var env = a.environment(h.getLevel());
    env.debugBudget();
    var c = env.cell(key);
    set(c, "known", true);
    set(c, "sourceDirty", false);
    var v = (double[]) get(c, "values");
    v[5] = v[13] = .015;
    double before = e.getX();
    h.assertTrue(
        (boolean) call(e, "floatTravel", new Class[] {}),
        "Actual floating controller accepts surface water");
    h.assertTrue(
        e.getX() > before && e.action().equals("FLOAT_REST"),
        "Ocean drift moves the folded-feet bird without a flight action");
    h.assertTrue(e.isNoGravity(), "Buoyancy prevents an unintentional dive");
    e.discard();
    Reef327GameTests.done(h, a);
  }

  static ForagingBody zooid(GameTestHelper h, EcosystemData.Anchor a, FaunaMorph m, Vec3 at) {
    var n = (ForagingBody) ShoreContent.FAUNA.get(m).get().create(h.getLevel());
    n.ecosystemId = a.id;
    n.setPos(at);
    h.getLevel().addFreshEntity(n);
    a.participants.register(n);
    return n;
  }

  static double held(Object n) {
    return ((Number) call(n, "heldMass", new Class[] {})).doubleValue();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void whaleInflowPullsRealZooidsOnlyWhenOpenAndConsumesActualTissue(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var w = whale(h, a);
    long k =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(w.getX(), w.getY(), w.getZ());
    var c = a.biology.cell(k);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.zoo = 0;
    set(w, "cell", c);
    set(w, "cellKey", k);
    set(w, "hunger", .9);
    set(w, "age", 40L);
    set(w, "action", "LUNGE_FEED");
    set(w, "actionSince", 20L);
    var n = zooid(h, a, FaunaMorph.ZOOID_KRILL, w.mouthPoint().add(0, 0, .8));
    var before = n.position();
    call(w, "oralInflow", new Class[] {double.class}, 1.);
    h.assertTrue(n.position().equals(before), "Anchor pause freezes local entrainment");
    a.clock.restore(2, 0);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    call(w, "oralInflow", new Class[] {double.class}, 1.);
    h.assertTrue(n.getZ() < before.z, "Actual prey is pulled toward the forward mouth");
    set(w, "age", 95L);
    before = n.position();
    call(w, "oralInflow", new Class[] {double.class}, 1.);
    h.assertTrue(n.position().equals(before), "Filtering/closing stops entrainment");
    set(w, "age", 120L);
    n.setPos(w.mouthPoint().add(0, -n.getBbHeight() / 2, .08));
    double all = held(w) + held(n) + c.mass(),
        reserve = w.metabolism.reserve,
        hunger = w.hungerScore();
    call(w, "oralInflow", new Class[] {double.class}, 1.);
    h.assertTrue(
        w.metabolism.reserve > reserve && w.hungerScore() < hunger,
        "Mouth contact really transfers prey tissue into whale reserve and satiety");
    h.assertTrue(
        Math.abs(all - held(w) - held(n) - c.mass()) < 1e-9,
        "Prey loss equals stored reserve plus episodic waste, without duplicated mass");
    n.discard();
    w.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void whaleConsumesJellyfishAndRejectsFlowThroughSolidTerrain(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var w = whale(h, a);
    long k =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(w.getX(), w.getY(), w.getZ());
    var c = a.biology.cell(k);
    c.known = c.aquatic = c.oxygenKnown = true;
    set(w, "cell", c);
    set(w, "hunger", .9);
    set(w, "age", 40L);
    set(w, "action", "LUNGE_FEED");
    set(w, "handling", 20.);
    a.clock.restore(2, 0);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    var jelly = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    jelly.initialize(a, CnidarianMorph.JELLYFISH, false);
    jelly.cycle.mode = ModularFeeding.LifeMode.MEDUSA;
    jelly.refreshVisualState();
    jelly.setPos(w.mouthPoint().add(0, 0, 1.6));
    h.getLevel().addFreshEntity(jelly);
    var barrier = BlockPos.containing(w.mouthPoint().lerp(jelly.getBoundingBox().getCenter(), .5));
    a.simulationRate(0);
    h.getLevel().setBlock(barrier, Blocks.STONE.defaultBlockState(), 2);
    h.assertTrue(
        h.getLevel().getBlockState(barrier).is(Blocks.STONE),
        "Actual wall fixture is present before restarting simulation");
    a.clock.restore(2, 0);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    var pos = jelly.position();
    call(w, "oralInflow", new Class[] {double.class}, 1.);
    h.assertTrue(
        jelly.position().equals(pos),
        "A solid block blocks local oral water entrainment at "
            + barrier
            + " state="
            + h.getLevel().getBlockState(barrier)
            + " mouth="
            + w.mouthPoint()
            + " prey="
            + jelly.getBoundingBox().getCenter()
            + " clip="
            + h.getLevel()
                .clip(
                    new net.minecraft.world.level.ClipContext(
                        w.mouthPoint(),
                        jelly.getBoundingBox().getCenter(),
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE,
                        w))
                .getType());
    a.simulationRate(0);
    h.getLevel().setBlock(barrier, Blocks.WATER.defaultBlockState(), 2);
    a.clock.restore(2, 0);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    jelly.setPos(w.mouthPoint().add(0, -jelly.getBbHeight() / 2, .08));
    double all = held(w) + jelly.cycle.mass() + c.mass(), reserve = w.metabolism.reserve;
    call(w, "oralInflow", new Class[] {double.class}, 1.);
    h.assertTrue(w.metabolism.reserve > reserve, "A real medusa is eligible oral prey");
    h.assertTrue(
        Math.abs(all - held(w) - jelly.cycle.mass() - c.mass()) < 1e-9,
        "Medusa tissue and whale waste retain a closed mass balance");
    jelly.discard();
    w.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void zooidSchoolingUsesSameMorphPerceptionRealRoutesAndContinuousWellbeing(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var at = Vec3.atCenterOf(a.pos).add(0, 1, 0);
    var one = zooid(h, a, FaunaMorph.ZOOID_COPEPOD, at);
    var two = zooid(h, a, FaunaMorph.ZOOID_COPEPOD, at.add(1, 0, 0));
    var other = zooid(h, a, FaunaMorph.ZOOID_KRILL, at.add(-1, 0, 0));
    long k = a.grid(h.getLevel().dimension().location().toString()).cellAt(at.x, at.y, at.z);
    var c = a.biology.cell(k);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.oxygen = .8;
    c.abiotic = 1;
    set(one, "cell", c);
    set(one, "sensed", List.of(two, other));
    call(one, "senseBody", new Class[] {EcosystemData.Anchor.class}, a);
    h.assertTrue(
        ((List<?>) get(one, "shoal")).equals(List.of(two)),
        "School membership is perceived same-morph, not the whole guild");
    set(one, "action", "SHOAL");
    h.assertTrue(
        (boolean)
            call(
                one, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.),
        "Real existing Utility executor establishes a safe swimming route");
    h.assertTrue(
        get(one, "destination") != null && !get(one, "destination").equals(two.position()),
        "Body-length spacing avoids stacking zooids");
    // Compare identical physiology with/without company; comfort can lower both baselines.
    var control = (ForagingBody) ShoreContent.FAUNA.get(FaunaMorph.ZOOID_COPEPOD).get().create(h.getLevel());
    control.load(one.saveWithoutId(new CompoundTag())); // Not added to the world: no duplicate live UUID.
    set(control, "cell", CellResources.load(c.save()));
    set(control, "shoal", List.of());
    set(control, "isolationFear", get(one, "isolationFear"));
    set(control, "habitat", get(one, "habitat"));
    call(control, "advanceBiology", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    call(one, "advanceBiology", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(one.happinessScore() > control.happinessScore(), "Company has a causal continuous wellbeing benefit at identical hunger, energy and habitat");
    double calm = one.threatScore();
    set(one, "sensed", List.of(other));
    call(one, "senseBody", new Class[] {EcosystemData.Anchor.class}, a);
    h.assertTrue(
        one.threatScore() > calm, "Isolation adds modest fear even with a different morph nearby");
    one.discard();
    two.discard();
    other.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void existingZooplanktonAndOpalConsumersAcceptAdultZooidsWithFiniteAssimilation(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    for (var morph :
        List.of(
            FaunaMorph.SEAHORSE,
            FaunaMorph.SEA_CUCUMBER,
            FaunaMorph.REEF_ECHINODERM,
            FaunaMorph.FORAGER_FISH,
            FaunaMorph.ZOOID_SEA_BUTTERFLY)) {
      var e = ShoreContent.FAUNA.get(morph).get().create(h.getLevel());
      e.ecosystemId = a.id;
      e.setPos(Vec3.atCenterOf(a.pos).add(0, 1, 0));
      h.getLevel().addFreshEntity(e);
      var n = zooid(h, a, FaunaMorph.ZOOID_COPEPOD, e.position().add(0, 0, .05));
      h.assertTrue(
          PlanktonPrey.matches(n) && !OpalPrey.matches(n),
          "Adult zooid is explicitly edible without pretending to be a baby");
      long k =
          a.grid(h.getLevel().dimension().location().toString())
              .cellAt(e.getX(), e.getY(), e.getZ());
      var c = a.biology.cell(k);
      c.known = c.aquatic = c.oxygenKnown = true;
      c.zoo = c.phyto = c.detritus = 0;
      set(e, "cell", c);
      set(e, "cellKey", k);
      set(e, "sensed", List.of(n));
      double all = held(e) + held(n) + c.mass();
      double paid = e.feedLocal(a, .05);
      h.assertTrue(paid > 0, "Actual finite zooid feeding for " + morph);
      h.assertTrue(
          Math.abs(all - held(e) - held(n) - c.mass()) < 1e-9,
          "Closed prey matter balance for " + morph);
      n.discard();
      e.discard();
    }
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void attackedHagfishChoosesRefugeAndCompletesBurialDuringRealEntityTicks(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    for (int x = -3; x <= 3; x++)
      for (int z = -3; z <= 3; z++)
        for (int y = -3; y <= -1; y++)
          h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.SAND.defaultBlockState(), 2);
    var e = (ForagingBody) ShoreContent.FAUNA.get(FaunaMorph.HAGFISH).get().create(h.getLevel());
    h.assertTrue(
        SafeFaunaSpawnEgg.place(h.getLevel(), e, Vec3.atBottomCenterOf(a.pos).add(0, .015, 0), 0),
        "Hagfish egg uses the full native narrow collision");
    h.assertTrue(!e.isInWall(), "No egg suffocation before burial");
    long k =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    var c = a.biology.cell(k);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.oxygen = .8;
    set(e, "cell", c);
    set(e, "cellKey", k);
    a.clock.restore(2, 0);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    var attacker = net.minecraft.world.entity.EntityType.ZOMBIE.create(h.getLevel());
    attacker.setPos(e.position().add(0, 0, 1));
    // This case measures burial, not a preceding paid slime emission. Slime hands
    // off to a new commitment which runs in the next scheduled motor period;
    // repeatedly calling tick() at one frozen world tick cannot supply that period.
    set(e, "slimeUntil", 1000L);
    e.hurt(e.damageSources().mobAttack(attacker), .5f);
    h.assertTrue(
        e.biologicalAction().equals("BURROW_ENTER"),
        "The real damage callback selects the feasible low-risk granular refuge via Utility AI; action="
            + e.biologicalAction()
            + " paused="
            + a.paused()
            + " site="
            + get(e, "burrowSite")
            + " candidates="
            + e.biologicalDecision().debug());
    var start = e.position();
    var transitions = new java.util.ArrayList<String>();
    transitions.add("after damage pos=" + e.position() + " phase=" + get(e, "burrow")
        + " goal=" + get(e, "undergroundGoal") + " lifecycle=" + e.decisionState().brain.execution());
    for (int n = 0; n < 60; n++) {
      e.tick();
      if (n < 4 || n % 10 == 9) transitions.add(n + " pos=" + e.position()
          + " phase=" + get(e, "burrow") + " goal=" + get(e, "undergroundGoal")
          + " action=" + e.biologicalAction() + " lifecycle=" + e.decisionState().brain.execution());
    }
    h.assertTrue(
        e.fullyBuried() && e.getY() < start.y - .4,
        "Real ticks finish descending into substrate rather than visually shrinking or rising: phase="
            + get(e, "burrow") + " goal=" + get(e, "undergroundGoal") + " action="
            + e.biologicalAction() + " transitions=" + transitions + " fields=" + e.inspectFields()
            + " lifecycle=" + e.decisionState().brain.execution()
            + " decision=" + e.biologicalDecision().debug());
    h.assertTrue(
        e.isAlive() && !e.isInWall() && e.clip().equals("buried_travel"),
        "Burrowing remains alive, animated and free from false granular suffocation alive="
            + e.isAlive()
            + " health="
            + e.getHealth()
            + " wall="
            + e.isInWall()
            + " clip="
            + e.clip()
            + " tunnel="
            + get(e, "tunnel")
            + " goal="
            + get(e, "undergroundGoal"));
    h.assertTrue(e.threatScore() <= .35, "Sediment shelter reduces perceived fear");
    var target = e.position().add(0, 0, .5);
    set(e, "undergroundGoal", target);
    double before = e.energyScore();
    call(e, "steer", new Class[] {double.class}, 1);
    h.assertTrue(
        before - e.energyScore() < .025 * .003,
        "Underground active movement costs less than the normal swimming movement baseline");
    var copy = (ForagingBody) ShoreContent.FAUNA.get(FaunaMorph.HAGFISH).get().create(h.getLevel());
    copy.load(e.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        copy.fullyBuried() && !copy.isInWall(),
        "Native collision and buried phase persist through reload");
    e.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void hagfishEmergencyRefugeDoesNotWaitForEnvironmentCache(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    for (int x = -2; x <= 2; x++)
      for (int z = -2; z <= 2; z++)
        h.getLevel().setBlock(a.pos.offset(x, -1, z), Blocks.SAND.defaultBlockState(), 2);
    var e = (ForagingBody) ShoreContent.FAUNA.get(FaunaMorph.HAGFISH).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(Vec3.atBottomCenterOf(a.pos).add(0, .015, 0));
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    set(e, "lastHitUntil", 200L);
    set(e, "cell", null);
    // The redundant uncachedBody motor was removed; localBehavior is the real shared entry.
    call(e, "localBehavior", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(
        e.biologicalAction().equals("BURROW_ENTER") && (Integer) get(e, "burrow") == 1,
        "Physical emergency burial starts even before the first scalar cache is ready");
    e.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void whaleBreathesAcrossMovingHighTideStormWavesAndOpposingCurrents(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    TerrainFixture.ready(h.getLevel(), a);
    TerrainFixture.moon(h.getLevel(), a);
    var data = com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(h.getLevel());
    var profile = data.forAnchor(h.getLevel(), a);
    data.orbital(profile.sunPosition()).basinOrigin = 1;
    a.debugEnvironment.tide =
        com.taremon.anchorlib.environmentmodule.sky.DebugEnvironment.TideOverride.HIGH;
    a.debugEnvironment.waves =
        com.taremon.anchorlib.environmentmodule.sky.DebugEnvironment.WaveOverride.STORM;
    var env = a.environment(h.getLevel());
    env.debugBudget();
    for (int x = -2; x <= 2; x++)
      for (int z = -2; z <= 2; z++) {
        var q = a.pos.offset(x, 3, z);
        long key =
            a.grid(h.getLevel().dimension().location().toString())
                .cellAt(q.getX() + .5, q.getY() + .5, q.getZ() + .5);
        a.spatial(h.getLevel()).request(key);
        env.cell(key);
      }
    for (int rate : new int[] {2, 6})
      for (int phase : new int[] {8000, 12000, 16000}) {
        var e = whale(h, a);
        set(e, "cell", Reef327GameTests.cell(h, a, e));
        set(e, "air", .08);
        set(e, "action", "SURFACE");
        int dt = rate / 2;
        boolean recovered = false;
        for (int n = 0; n < 360; n++) {
          a.clock.restore(rate, phase * 2L + (long) n * rate);
          a.clock.advance(h.getLevel().getGameTime() + n + 1, true);
          if (n % 20 == 0) {
            /* The manual loop advances simulated ticks without ticking ServerLevel. Renew only its spatial scan budget for this emulated maintenance pass. */
            set(a.spatial(h.getLevel()), "budgetTick", Long.MIN_VALUE);
            var at = (Vec3) call(e, "findSurface", new Class[] {EcosystemData.Anchor.class}, a);
            h.assertTrue(at != null, "High tide has an actual loaded surfacing waypoint; whale=" + e.position()
                + " blowhole=" + call(e, "blowhole", new Class[] {}) + " body=" + e.getBoundingBox()
                + " source=" + EcosystemWater.surface(h.getLevel(), a, a.pos.offset(0,3,0))
                + " clock=" + a.clock.units());
            set(e, "surface", at);
            long key =
                a.grid(h.getLevel().dimension().location().toString())
                    .cellAt(e.getX(), e.getY(), e.getZ());
            var cell = env.cell(key);
            set(cell, "known", true);
            set(cell, "sourceDirty", false);
            var v = (double[]) get(cell, "values");
            v[5] = v[13] = .2;
            v[6] = v[14] = -.8;
            call(e, "respire", new Class[] {double.class}, 20. * dt);
            call(e, "choose", new Class[] {EcosystemData.Anchor.class}, a);
            call(
                e,
                "executeBody",
                new Class[] {EcosystemData.Anchor.class, double.class},
                a,
                20. * dt);
          }
          call(e, "steer", new Class[] {double.class}, dt);
          call(e, "physicalSupport", new Class[] {double.class}, dt);
          if (e.inspectFields().get("Atmospheric air").getAsDouble() > .5) {
            recovered = true;
            break;
          }
        }
        h.assertTrue(
            recovered,
            "Dynamic high-tide breathing: rate="
                + rate
                + " phase="
                + phase
                + " hole="
                + call(e, "blowhole", new Class[] {})
                + " surface="
                + get(e, "surface")
                + " destination="
                + get(e, "destination")
                + " action="
                + e.biologicalAction()
                + " failure="
                + get(e, "failure")
                + " root="
                + e.position()
                + " wet="
                + OrganismPhysics.inWater(e)
                + " air="
                + e.inspectFields().get("Atmospheric air")
                + " airSample="
                + com.taremon.shores.biology.AtmosphericOxygen.sample(
                    h.getLevel(), a, (Vec3) call(e, "blowhole", new Class[] {}))
                + " spatialScans="
                + a.spatial(h.getLevel()).scansThisTick());
        e.discard();
      }
    Reef327GameTests.done(h, a);
  }
}

