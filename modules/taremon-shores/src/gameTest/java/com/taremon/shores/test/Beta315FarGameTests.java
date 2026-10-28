package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.biology.extension.BiologyExtensions;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.nbt.CompoundTag;
import java.util.*;

@GameTestHolder("taremon_beta315_qa")
@PrefixGameTestTemplate(false)
public final class Beta315FarGameTests {
  private static Object call(Object e, Class<?> c, String name, Class<?>[] types, Object... args) {
    try {
      var m = c.getDeclaredMethod(name, types);
      m.setAccessible(true);
      return m.invoke(e, args);
    } catch (Exception x) {
      throw new RuntimeException(x);
    }
  }

  private static void field(Object e, String name, Object v) {
    try {
      var f = MetabolicBody.class.getDeclaredField(name);
      f.setAccessible(true);
      f.set(e, v);
    } catch (Exception x) {
      throw new RuntimeException(x);
    }
  }

  private static int sceneNumber;

  private static EcosystemData.Anchor scene(GameTestHelper h) {
    var anchorPos = new BlockPos(10000 + 128 * sceneNumber++, 120, 10000);
    var p = anchorPos.offset(42, 0, 42);
    for (int x = -6; x <= 6; x++)
      for (int z = -6; z <= 6; z++)
        for (int y = -1; y <= 3; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z),
                  (y == -1 ? Blocks.STONE : Blocks.WATER).defaultBlockState(),
                  2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(anchorPos, com.taremon.anchorlib.environment.AnchorGeometry.CUBE_93);
    h.assertTrue(a != null, "Separated cube fixture created");
    a.simulationRate(0);
    return a;
  }

  private static MetabolicBody crab(GameTestHelper h, EcosystemData.Anchor a, double z) {
    var e = ShoreContent.FAUNA.get(FaunaMorph.SHORE_CRAB).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.genetics.set(Genome17.baseline());
    e.setPos((a.pos.getX() + 42) + .5, a.pos.getY(), (a.pos.getZ() + 42) + z);
    e.setYRot(0);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    return e;
  }

  private static CellResources resources(
      GameTestHelper h, EcosystemData.Anchor a, MetabolicBody e) {
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    a.spatial(h.getLevel()).request(key);
    a.environment(h.getLevel()).debugBudget();
    a.environment(h.getLevel()).cell(key);
    a.environment(h.getLevel()).depth(key, false);
    var c = a.biology.cell(key);
    c.oxygen = .9;
    c.oxygenKnown = true;
    var niche = EnvironmentalNiche.of(FaunaMorph.SHORE_CRAB.name());
    c.salinity = (niche.salinity().preferredLow() + niche.salinity().preferredHigh())
        / (2 * com.taremon.anchorlib.environmentmodule.ocean.Seawater.SALINITY_SCALE);
    field(e, "cell", c);
    field(e, "cellKey", key);
    return c;
  }

  private static void frame(MetabolicBody e, String action, long now) {
    var f = e.learningFrame();
    BiologyExtensions.sample(
        e.getUUID(),
        new BiologyExtensions.LearningFrame(
            action,
            f.hunger(),
            f.energy(),
            f.health(),
            f.happiness(),
            f.fear(),
            f.habitat(),
            false,
            "",
            now,
            false));
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    GullFeedingFixture.cleanup(h, a);
    for (var p : List.copyOf(a.participants.values()))
      if (p instanceof net.minecraft.world.entity.Entity e) e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    Ocean325GameTests.removeMoonFixture(h, a);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 100)
  public static void hungryJuvenileNaturallySelectsSocialInformationAndActuallyReceivesMemories(
      GameTestHelper h) {
    var a = scene(h);
    var l = h.getLevel();
    var learner = crab(h, a, .5);
    var mentor = crab(h, a, 1.3);
    learner.born(Genome17.baseline(), null, null, .5);
    var c = resources(h, a, mentor);
    c.detritus = 10;
    field(mentor, "hunger", .9);
    frame(mentor, "FEED", 0);
    h.assertTrue(mentor.feedLocal(a, .3) > 0, "Mentor learned through actual paid feeding");
    frame(mentor, "REST", 20);
    c.detritus = 0;
    field(learner, "hunger", .8);
    field(learner, "energy", .8);
    resources(h, a, learner);
    a.simulationRate(1);
    StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    call(
        learner,
        MetabolicBody.class,
        "sense",
        new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
        l,
        a);
    call(learner, MetabolicBody.class, "choose", new Class[] {EcosystemData.Anchor.class}, a);
    h.assertTrue(
        learner.biologicalAction().equals("SOCIAL"),
        "Ordinary candidates/Utility select information while hungry and without food: "
            + learner.biologicalDecision().debug());
    call(
        learner,
        MetabolicBody.class,
        "execute",
        new Class[] {EcosystemData.Anchor.class, double.class},
        a,
        20.);
    var learned =
        learner
            .saveWithoutId(new CompoundTag())
            .getCompound("Psychology")
            .getCompound("ConductLearning")
            .getList("Conducts", 10);
    h.assertTrue(
        learned.stream().anyMatch(t -> ((CompoundTag) t).getBoolean("Reported")),
        "The ordinary SOCIAL executor really transmits the mentor's conduct");
    System.out.println("AUDIT_SOCIAL_SELECTION=SOCIAL; hunger=" + learner.hungerScore());
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 100)
  public static void learnedAnemoneCueChangesRealWaypointChoicesAcrossIdenticalRandomSeeds(
      GameTestHelper h) {
    var a = scene(h);
    var l = h.getLevel();
    var trained = crab(h, a, .5);
    var control = crab(h, a, .5);
    var c = resources(h, a, trained);
    c.detritus = 10;
    var anemone = ShoreContent.CNIDARIAN.get().create(l);
    anemone.setPos(trained.position().add(-2, 0, 4));
    anemone.initialize(a, CnidarianMorph.ANEMONE, true);
    l.addFreshEntity(anemone);
    trained.setYRot(0);
    field(trained, "hunger", .9);
    PsychologyAwareness.observe(trained, trained, List.of(anemone));
    frame(trained, "EXPLORE", 0);
    frame(trained, "FEED", 10);
    h.assertTrue(trained.feedLocal(a, .6) > 0, "Paid feeding generates the cue-linked benefit");
    frame(trained, "REST", 20);
    field(trained, "hunger", .9);
    frame(trained, "REST", 21);
    h.assertTrue(
        PsychologyAwareness.routeBias(trained, trained.position().add(-2, 0, 3)) > 0,
        "Actual perceived cue and learned pattern must connect to routes: "
            + trained.saveWithoutId(new CompoundTag()).getCompound("Psychology"));
    Vec3 near = trained.position().add(-2, 0, 3), far = trained.position().add(2, 0, 3);
    int ordinary = 0, learned = 0;
    for (var e : List.of(control, trained)) {
      field(e, "supports", List.of(near, far));
      field(e, "action", "EXPLORE");
    }
    for (int i = 0; i < 64; i++) {
      for (var e : List.of(control, trained)) {
        field(e, "heading", new Vec3(0, 0, 1));
        e.getRandom().setSeed(i);
        var p =
            (Vec3)
                call(
                    e,
                    MetabolicBody.class,
                    "selectSupport",
                    new Class[] {EcosystemData.Anchor.class, boolean.class},
                    a,
                    false);
        if (p.equals(near)) {
          if (e == control) ordinary++;
          else learned++;
        }
      }
    }
    h.assertTrue(
        learned >= ordinary + 8,
        "Knowledge must change route choices, not just metadata: control="
            + ordinary
            + ", learned="
            + learned);
    h.assertTrue(
        trained.genetics.genome().equals(Genome17.baseline()),
        "Acquired knowledge does not mutate Genome17");
    System.out.println(
        "AUDIT_WAYPOINT_SEEDS=64; control_near=" + ordinary + "; learned_near=" + learned);
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 100)
  public static void realParentalFoodDeliveryUpgradesConfidenceAfterAnOrdinaryExchange(
      GameTestHelper h) {
    var a = scene(h);
    var l = h.getLevel();
    var parent = ShoreContent.GULL.get().create(l);
    var chick = ShoreContent.GULL.get().create(l);
    parent.ecosystemId = chick.ecosystemId = a.id;
    parent.setPos((a.pos.getX() + 42) + .5, a.pos.getY() + 4, (a.pos.getZ() + 42) + .5);
    chick.setPos(parent.position().add(0, 0, .8));
    parent.setYRot(0);
    chick.life.newborn();
    chick.mother = parent.getUUID();
    chick.load(chick.saveWithoutId(new CompoundTag()));
    l.addFreshEntity(parent);
    l.addFreshEntity(chick);
    a.participants.register(parent);
    a.participants.register(chick);
    GullFeedingFixture.prepare(h, a, parent, chick);
    PsychologyAwareness.reproduction(parent, "COURT");
    BiologyExtensions.social(
        parent.getUUID(),
        (long) parent.ecologicalTime(),
        chick.getUUID(),
        (long) chick.ecologicalTime(),
        false);
    double before =
        chick
            .saveWithoutId(new CompoundTag())
            .getCompound("Psychology")
            .getCompound("ConductLearning")
            .getList("Conducts", 10)
            .getCompound(0)
            .getDouble("Confidence");
    parent.carriedFood = .05;
    chick.hunger = 800;
    h.assertTrue(parent.deliverToChick(chick), "A real finite parental meal is delivered");
    h.startSequence().thenWaitUntil(() -> h.assertTrue(parent.carriedFood < .05,
        "The real scene must first deliver finite food: " + parent.inspectionHistory()))
        .thenExecute(() -> {
    double after =
        chick
            .saveWithoutId(new CompoundTag())
            .getCompound("Psychology")
            .getCompound("ConductLearning")
            .getList("Conducts", 10)
            .getCompound(0)
            .getDouble("Confidence");
    h.assertTrue(
        after > before,
        "Care has a practical confidence advantage and is not blocked by the previous social exchange");
    System.out.println("AUDIT_CARE_CONFIDENCE=" + before + " -> " + after);
    done(h, a);
    });
  }

  private static void environment(
      GameTestHelper h, EcosystemData.Anchor a, Vec3 point, double temperature, double flowX) {
    long k =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(point.x, point.y, point.z);
    a.spatial(h.getLevel()).request(k);
    a.environment(h.getLevel()).debugBudget();
    var env = a.environment(h.getLevel());
    var c = env.cell(k);
    env.depth(k, false);
    var food = a.biology.cell(k);
    food.known = food.aquatic = food.oxygenKnown = true;
    food.oxygen = .9;
    var niche = EnvironmentalNiche.of(FaunaMorph.SHORE_CRAB.name());
    food.salinity = (niche.salinity().preferredLow() + niche.salinity().preferredHigh())
        / (2 * com.taremon.anchorlib.environmentmodule.ocean.Seawater.SALINITY_SCALE);
    try {
      var f = c.getClass().getDeclaredField("values");
      f.setAccessible(true);
      double[] v = (double[]) f.get(c);
      for (int offset : new int[] {0, 8}) {
        v[offset] = 1;
        v[offset + 1] = temperature;
        v[offset + 5] = flowX;
      }
    } catch (Exception ex) {
      throw new RuntimeException(ex);
    }
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 100)
  public static void realTemperatureFieldChangesExplorationDestinations(GameTestHelper h) {
    var a = scene(h);
    var e = crab(h, a, .5);
    var origin = e.position();
    Vec3 cold = origin.add(-3, 0, 3), warm = origin.add(3, 0, 3);
    environment(h, a, cold, .05, 0);
    environment(h, a, warm, FaunaMorph.SHORE_CRAB.temperature, 0);
    field(e, "supports", List.of(cold, warm));
    field(e, "action", "EXPLORE");
    double
        bad =
            (double)
                call(
                    e,
                    MetabolicBody.class,
                    "habitatAt",
                    new Class[] {EcosystemData.Anchor.class, Vec3.class},
                    a,
                    cold),
        good =
            (double)
                call(
                    e,
                    MetabolicBody.class,
                    "habitatAt",
                    new Class[] {EcosystemData.Anchor.class, Vec3.class},
                    a,
                    warm);
    h.assertTrue(
        good > bad, "Real scalar payload must reach route valuation: " + bad + " vs " + good);
    int preferred = 0;
    for (int i = 0; i < 64; i++) {
      field(e, "heading", new Vec3(0, 0, 1));
      e.getRandom().setSeed(i);
      if (warm.equals(
          call(
              e,
              MetabolicBody.class,
              "selectSupport",
              new Class[] {EcosystemData.Anchor.class, boolean.class},
              a,
              false))) preferred++;
    }
    h.assertTrue(
        preferred >= 48,
        "Measured temperature must change actual exploration, not just inspector: " + preferred);
    System.out.println("AUDIT_SCALAR_ROUTE_WARM=" + preferred + "/64; scores=" + bad + "," + good);
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 100)
  public static void spongePropaguleVelocityFlowAndSmallCarcassGravity(GameTestHelper h) {
    var a = scene(h);
    Ocean325GameTests.installMoon(h, a);
    var e = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    e.setPos((a.pos.getX() + 42) + .5, a.pos.getY() + 2, (a.pos.getZ() + 42) + .5);
    e.initializeManual(a);
    e.cycle.newborn(.08);
    e.syncLifeMode();
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    environment(h, a, e.position(), .55, .08);
    call(
        e.cycle,
        PorousFilterFeeding.class,
        "seekHost",
        new Class[] {
          PorousBody.class,
          net.minecraft.server.level.ServerLevel.class,
          EcosystemData.Anchor.class,
          int.class
        },
        e,
        h.getLevel(),
        a,
        20);
    h.assertTrue(e.getBoundingBox().getXsize() <= .251, "Propagule is not a one-block collider");
    double withFlow = e.getDeltaMovement().x;
    environment(h, a, e.position(), .55, 0);
    call(
        e.cycle,
        PorousFilterFeeding.class,
        "seekHost",
        new Class[] {
          PorousBody.class,
          net.minecraft.server.level.ServerLevel.class,
          EcosystemData.Anchor.class,
          int.class
        },
        e,
        h.getLevel(),
        a,
        20);
    h.assertTrue(
        withFlow - e.getDeltaMovement().x > .001,
        "Actual cached flow is applied without /20 velocity bug: " + e.getDeltaMovement());
    h.assertTrue(
        e.attachment().mode() == com.taremon.anchorlib.attachment.AttachmentState.Mode.DETACHED,
        "Propagule must detach its natal support");
    var origin = e.position();
    double mass = e.cycle.mass();
    e.discard();
    var corpse =
        h
            .getLevel()
            .getEntitiesOfClass(
                CarcassEntity.class, new net.minecraft.world.phys.AABB(origin, origin).inflate(1))
            .stream()
            .filter(c -> e.getUUID().equals(c.source))
            .findFirst()
            .orElseThrow();
    h.assertTrue(
        corpse.small() && Math.abs(corpse.mass() - mass) < 1e-8,
        "One small finite carcass preserves mass");
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    corpse.tick();
    h.assertTrue(corpse.getY() < origin.y, "Ordinary corpse falls after death");
    var tag = corpse.saveWithoutId(new CompoundTag());
    var restored = ShoreContent.CARCASS.get().create(h.getLevel());
    restored.load(tag);
    h.assertTrue(
        restored.small() && restored.getBoundingBox().getXsize() <= .251,
        "Small corpse persists after reload");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 100)
  public static void smallPlanulaDeathPreservesMatterAndFalls(GameTestHelper h) {
    var a = scene(h);
    var e = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    e.setPos((a.pos.getX() + 42) + .5, a.pos.getY() + 2, (a.pos.getZ() + 42) + .5);
    e.initialize(a, CnidarianMorph.ANEMONE, false);
    e.cycle.newborn(.08, CnidarianMorph.ANEMONE);
    e.attachment().detach();
    e.refreshVisualState();
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    double mass = e.cycle.mass();
    var origin = e.position();
    e.biologicalDeath();
    var corpses =
        h.getLevel()
            .getEntitiesOfClass(
                CarcassEntity.class, new net.minecraft.world.phys.AABB(origin, origin).inflate(1));
    h.assertTrue(
        corpses.size() == 1
            && corpses.getFirst().small()
            && Math.abs(corpses.getFirst().mass() - mass) < 1e-8,
        "Planula yields one tiny carcass without duplicate credit");
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    corpses.getFirst().tick();
    h.assertTrue(corpses.getFirst().getY() < origin.y, "Dead planula falls");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 100)
  public static void spongeActuallyApproachesAndAttachesToExistingShell(GameTestHelper h) {
    var a = scene(h);
    var l = h.getLevel();
    var shell = ShoreContent.SHELL.get().create(l);
    shell.kind("baby_murex_shell");
    shell.step(shell.total());
    shell.setPos((a.pos.getX() + 42) + .5, a.pos.getY() + 1, (a.pos.getZ() + 42) + .5);
    l.addFreshEntity(shell);
    var e = ShoreContent.BORING_SPONGE.get().create(l);
    e.setPos(shell.position().add(-.8, 0, 0));
    e.initializeManual(a);
    e.cycle.newborn(.08);
    e.syncLifeMode();
    l.addFreshEntity(e);
    a.participants.register(e);
    environment(h, a, e.position(), .55, 0);
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    for (int tick = 0; tick < 80 && e.cycle.mode == PorousFilterFeeding.Mode.PROPAGULE; tick++) {
      a.clock.advance(l.getGameTime() + tick + 1, true);
      call(
          e.cycle,
          PorousFilterFeeding.class,
          "seekHost",
          new Class[] {
            PorousBody.class,
            net.minecraft.server.level.ServerLevel.class,
            EcosystemData.Anchor.class,
            int.class
          },
          e,
          l,
          a,
          20);
      e.tick();
    }
    h.assertTrue(
        shell.getUUID().equals(e.cycle.host) && e.cycle.mode == PorousFilterFeeding.Mode.HOSTED,
        "A mobile paid propagule reaches physical shell contact, not only reports a target: "
            + e.position());
    var t = e.saveWithoutId(new CompoundTag());
    var reloaded = ShoreContent.BORING_SPONGE.get().create(l);
    reloaded.load(t);
    h.assertTrue(
        shell.getUUID().equals(reloaded.cycle.host)
            && shell.getUUID().equals(reloaded.attachment().target()),
        "Host UUID and attachment survive reload");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 100)
  public static void aggregatePropaguleExpiryUsesExistingFiniteCarcassWithoutDoubleCredit(
      GameTestHelper h) {
    var a = scene(h);
    var pos = new Vec3((a.pos.getX() + 42) + .5, a.pos.getY() + 2, (a.pos.getZ() + 42) + .5);
    long key = a.grid(h.getLevel().dimension().location().toString()).cellAt(pos.x, pos.y, pos.z);
    var parent = a.biology.spawn(key, SessileOrganism.Kind.MACROALGAE);
    parent.biomass = 6;
    parent.maturity = 1;
    parent.reproductionProgress = 6000;
    var p = a.biology.release(parent, key, 42.5, 2, 42.5, a.clock.units());
    h.assertTrue(p != null, "Paid source propagule");
    double mass = p.mass, detritus = a.biology.cell(key).detritus;
    call(
        new SessileReproduction(
            a,
            a.spatial(h.getLevel()),
            a.grid(h.getLevel().dimension().location().toString()),
            h.getLevel()),
        SessileReproduction.class,
        "expire",
        new Class[] {SessilePropagule.class},
        p);
    h.assertTrue(
        a.biology.propagules().isEmpty() && a.biology.cell(key).detritus == detritus,
        "Transferred corpse cannot also credit detritus");
    var c =
        h
            .getLevel()
            .getEntitiesOfClass(
                CarcassEntity.class, new net.minecraft.world.phys.AABB(pos, pos).inflate(1))
            .stream()
            .filter(e -> p.id.equals(e.source))
            .findFirst()
            .orElseThrow();
    h.assertTrue(
        c.small() && Math.abs(c.mass() - mass) < 1e-8,
        "Existing physical carcass retains paid aggregate mass");
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    c.tick();
    h.assertTrue(c.getY() < pos.y, "Aggregate remains fall normally");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 100)
  public static void realPaidCourtshipLayingAndBirthBeyondLegacyCylinder(GameTestHelper h) {
    var a = scene(h);
    var l = h.getLevel();
    var adults = new ArrayList<ArticulatedBody>();
    for (int i = 0; i < 2; i++) {
      var e = ShoreContent.CREATURES.get(ShoreMorph.MUSSEL).get().create(l);
      e.ecosystemId = a.id;
      e.genetics.set(Genome17.baseline());
      e.setPos(a.pos.getX() + 42.5, a.pos.getY(), a.pos.getZ() + 42.5 + i * .05);
      e.setNoAi(true);
      e.hunger = 0;
      e.energy = 1000;
      e.metabolism.reserve = 2;
      e.age = 201;
      l.addFreshEntity(e);
      a.participants.register(e);
      adults.add(e);
    }
    var first = adults.get(0);
    var second = adults.get(1);
    first.reproduction.mate = second.getUUID();
    second.reproduction.mate = first.getUUID();
    first.reproduction.courtshipStarted = 1;
    h.assertTrue(
        AnimalReproductionController.decide(first, a),
        "The ordinary 200-tick contact courtship completes");
    var mother = adults.stream().filter(e -> e.reproduction.fertilized).findFirst().orElseThrow();
    h.assertTrue(
        first.metabolism.reserve + second.metabolism.reserve == 3,
        "Brood withdraws exactly one unit of paid parental reserves");
    mother.reproduction.gestation = 600;
    h.assertTrue(
        AnimalReproductionController.decide(mother, a),
        "Ordinary substrate laying completes outside the cylinder");
    var egg = a.biology.bivalveBroods().iterator().next();
    h.assertTrue(
        egg.x > 32 && egg.z > 32 && egg.brood.mass == 1,
        "Aggregate brood keeps real Anchor-relative corner coordinates and paid mass");
    var restored = new BiologyStore(a.id, a.geometry);
    restored.load(a.biology.save(), a.clock.units());
    h.assertTrue(restored.bivalveBrood(egg.brood.id) != null, "Far brood survives native reload");
    egg.brood.development = 1;
    var birth = egg.brood.next(Map.of(ShoreMorph.MUSSEL, 1.)).orElseThrow();
    h.assertTrue(
        AnimalBirth.spawn(
            l,
            a,
            egg.brood,
            birth,
            a.pos.getX() + egg.x,
            a.pos.getY() + egg.y,
            a.pos.getZ() + egg.z),
        "Ordinary finite BirthBudget creates the hatchling");
    var baby = (ArticulatedBody) l.getEntity(birth.id());
    h.assertTrue(
        baby != null && baby.babyVisual() && a.contains(baby.getX(), baby.getY(), baby.getZ()),
        "Real juvenile remains mobile and inside the new Anchor");
    h.assertTrue(
        Math.abs(egg.brood.mass + birth.mass() - 1) < 1e-10,
        "Hatch transfers mass, never duplicates it");
    done(h, a);
  }
}
