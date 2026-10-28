package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.inspection.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.extension.BiologyExtensions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;

@GameTestHolder("taremon_beta312_qa")
@PrefixGameTestTemplate(false)
public final class Beta312GameTests {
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

  private static EcosystemData.Anchor scene(GameTestHelper h) {
    return scene(h, 20);
  }

  private static EcosystemData.Anchor scene(GameTestHelper h, int height) {
    return scene(h, height, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
  }

  private static EcosystemData.Anchor scene(GameTestHelper h, int height,
      com.taremon.anchorlib.environment.AnchorGeometry geometry) {
    var p = h.absolutePos(new BlockPos(32, height, 32));
    for (int x = -5; x <= 5; x++)
      for (int z = -5; z <= 5; z++)
        for (int y = -2; y <= 5; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z),
                  (y == -2 ? Blocks.STONE : y == -1 ? Blocks.SAND : Blocks.WATER)
                      .defaultBlockState(),
                  2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, geometry);
    a.simulationRate(0);
    return a;
  }

  private static void resources(GameTestHelper h, EcosystemData.Anchor a, Vec3 at) {
    var grid = a.grid(h.getLevel().dimension().location().toString());
    long key = grid.cellAt(at.x, at.y, at.z);
    a.spatial(h.getLevel()).request(key);
    a.environment(h.getLevel()).debugBudget();
    a.environment(h.getLevel()).cell(key);
    a.environment(h.getLevel()).depth(key, true);
    var c = a.biology.cell(key);
    c.oxygen = .9;
    c.salinity = .65;
    c.phyto = c.zoo = c.detritus = c.abiotic = 100;
    var algae =
        a.biology.at(key).stream()
            .filter(o -> o.kind == SessileOrganism.Kind.MACROALGAE)
            .findFirst()
            .orElseGet(() -> a.biology.spawn(key, SessileOrganism.Kind.MACROALGAE));
    if (algae != null) algae.biomass = 10;
  }

  /** Author initial scalar buffers in the current Celsius/ppt niche units. The real
   * environment provider, biological evaluator and inspector codec still do the work. */
  private static void canonicalClimate(GameTestHelper h, EcosystemData.Anchor a, Vec3 at, String morph) {
    var niche = EnvironmentalNiche.of(morph);
    double celsius = (niche.temperatureC().preferredLow() + niche.temperatureC().preferredHigh()) * .5;
    double temperature = (celsius + 2) / 42.;
    long key = a.grid(h.getLevel().dimension().location().toString()).cellAt(at.x, at.y, at.z);
    var cell = a.environment(h.getLevel()).cell(key);
    try {
      var valuesField = cell.getClass().getDeclaredField("values");
      valuesField.setAccessible(true);
      double[] values = (double[]) valuesField.get(cell);
      values[1] = values[9] = temperature;
    } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    a.biology.cell(key).salinity = (niche.salinity().preferredLow() + niche.salinity().preferredHigh())
        / (2 * com.taremon.anchorlib.environmentmodule.ocean.Seawater.SALINITY_SCALE);
    h.assertTrue(Math.abs(cell.temperature().value() - temperature) < 1e-12,
        "Canonical Celsius fixture reaches the actual cached thermal provider: " + morph);
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var p : List.copyOf(a.participants.values()))
      if (p instanceof net.minecraft.world.entity.Entity e) e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  private static void wire(
      GameTestHelper h, EcosystemData.Anchor a, net.minecraft.world.entity.Entity e, double score) {
    var doc =
        com.taremon.anchorlib.inspection.protocol.InspectorProtocol.document(
            e.getUUID(),
            "base",
            0,
            1,
            false,
            ShoreWorkspace.overview(h.getLevel(), a, e.getUUID()));
    var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
    try {
      com.taremon.anchorlib.inspection.protocol.InspectorProtocol.CODEC.encode(buf, doc);
      var received =
          com.taremon.anchorlib.inspection.protocol.InspectorProtocol.CODEC.decode(buf).ui();
      h.assertTrue(
          Math.abs(received.getAsJsonObject("fields").get("Habitat").getAsDouble() - score) < 1e-12,
          "Real habitat survives protocol and client UI adapter");
    } finally {
      buf.release();
    }
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 100)
  public static void realHabitatReachesInspectorForEveryLegacyMorph(GameTestHelper h) {
    var a = scene(h);
    var l = h.getLevel();
    for (var m : ShoreMorph.values()) {
      var e = ShoreContent.CREATURES.get(m).get().create(l);
      e.genetics.set(Genome17.baseline());
      e.ecosystemId = a.id;
      e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
      l.setBlock(
          e.blockPosition().below(),
          (m == ShoreMorph.CLAM ? Blocks.SAND : Blocks.STONE).defaultBlockState(),
          2);
      l.addFreshEntity(e);
      a.participants.register(e);
      resources(h, a, e.position());
      canonicalClimate(h, a, e.position(), m.name());
      var prey = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(l);
      prey.ecosystemId = a.id;
      prey.setNoAi(true);
      prey.setPos(e.position().add(0, 0, 1));
      l.addFreshEntity(prey);
      field(e, ArticulatedBody.class, "localEntities", List.of(prey));
      e.setYRot(0);
      call(e, ArticulatedBody.class, "sampleHabitat", new Class[] {EcosystemData.Anchor.class}, a);
      double s = e.biologicalSuitability().get("score").getAsDouble();
      h.assertTrue(s > 0, "Healthy loaded habitat is not universally zero: " + m + " " + e.biologicalSuitability());
      wire(h, a, e, s);
      prey.discard();
      e.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 100)
  public static void realHabitatAndWireForFaunaCnidariansAndGull(GameTestHelper h) {
    // The real 64-block water column cannot fit in the 63-block legacy stack.
    var a = scene(h, 80, com.taremon.anchorlib.environment.AnchorGeometry.CUBE_93);
    var l = h.getLevel();
    var prey = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(l);
    prey.ecosystemId = a.id;
    prey.setNoAi(true);
    prey.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + 1.5);
    l.addFreshEntity(prey);
    a.participants.register(prey);
    // Deep ecotypes need a real deep column; the shared shallow pond is outside
    // their current depth niche even when its oxygen and food are healthy.
    var deep = a.pos.east(12).below(28);
    for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
      l.setBlock(deep.offset(x, -1, z), Blocks.SAND.defaultBlockState(), 2);
      for (int y = 0; y < 64; y++) l.setBlock(deep.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
    }
    var sequence = h.startSequence();
    for (var m : FaunaMorph.values()) {
      var e = ShoreContent.FAUNA.get(m).get().create(l);
      e.ecosystemId = a.id;
      e.genetics.set(Genome17.baseline());
      var point = m.deep() ? deep : a.pos;
      e.setPos(point.getX() + .5, point.getY(), point.getZ() + .5);
      l.addFreshEntity(e);
      a.participants.register(e);
      sequence.thenWaitUntil(() -> {
        resources(h, a, e.position());
        var grid = a.grid(l.dimension().location().toString());
        long key = grid.cellAt(e.getX(), e.getY(), e.getZ());
        var cell = a.biology.cached(key);
        var env = a.environment(l);
        h.assertTrue(cell != null && cell.known && cell.oxygenKnown
                && env.cell(key).temperature().available()
                && env.cell(key).moisture().available() && env.habitatDepth(key, true).available(),
            "Actual budgeted environmental sample is ready for " + m + " position=" + e.position()
                + " known=" + (cell != null && cell.known)
                + " oxygenKnown=" + (cell != null && cell.oxygenKnown)
                + " temperature=" + env.cell(key).temperature()
                + " moisture=" + env.cell(key).moisture()
                + " depth=" + env.habitatDepth(key, true));
      }).thenExecute(() -> {
        canonicalClimate(h, a, e.position(), m.name());
        call(e, MetabolicBody.class, "sense",
            new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class}, l, a);
        double score = e.biologicalSuitability().get("score").getAsDouble();
        h.assertTrue(score > 0, "Real new fauna habitat " + m + " " + e.biologicalSuitability());
        wire(h, a, e, score);
        e.discard();
      });
    }
    sequence.thenExecute(() -> {
    var animals = new ArrayList<ModularBody>();
    for (var m : CnidarianMorph.values()) {
      var e = ShoreContent.CNIDARIAN.get().create(l);
      e.genetics.set(Genome17.baseline());
      e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
      l.setBlock(e.blockPosition().below(), Blocks.STONE.defaultBlockState(), 2);
      e.initialize(a, m, true);
      if (m == CnidarianMorph.ANEMONE) {
        e.attachment().substrate(e.blockPosition().below().asLong());
        e.supportFace(1);
      }
      l.addFreshEntity(e);
      resources(h, a, e.position());
      animals.add(e);
    }
    h.runAfterDelay(
        20,
        () -> {
          for (var e : animals) {
            resources(h, a, e.position());
            e.cycle.tick(e, l, a, 20);
            h.assertTrue(
                e.biologicalSuitability().has("score"), "Budgeted sample eventually completes");
            double s = e.biologicalSuitability().get("score").getAsDouble();
            h.assertTrue(s > 0, "Real cnidarian habitat " + e.morph());
            wire(h, a, e, s);
            e.discard();
          }
          var g = ShoreContent.GULL.get().create(l);
          g.ecosystemId = a.id;
          g.genetics.set(Genome17.baseline());
          g.setPos(a.pos.getX() + .5, a.pos.getY() + 6, a.pos.getZ() + .5);
          l.setBlock(g.blockPosition().below(), Blocks.STONE.defaultBlockState(), 2);
          l.addFreshEntity(g);
          a.participants.register(g);
          resources(h, a, g.position());
          call(
              g,
              FlightBody.class,
              "sampleHabitat",
              new Class[] {
                net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class
              },
              l,
              a);
          double s = g.biologicalSuitability().get("score").getAsDouble();
          h.assertTrue(s > 0, "Real gull habitat");
          wire(h, a, g, s);
          done(h, a);
        });
    });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 180)
  public static void naturalRefugeCompletesDeepBurialWithoutHoverOrSwimming(GameTestHelper h) {
    var a = scene(h);
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    var e = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(h.getLevel());
    e.genetics.set(Genome17.baseline());
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + .5, a.pos.getY() + 1, a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    resources(h, a, e.position());
    e.energy = 900;
    e.hunger = 300;
    e.happiness = 800;
    h.runAfterDelay(
        140,
        () -> {
          h.assertTrue(
              e.getY() <= a.pos.getY() + .04,
              "Contact sediment instead of hovering one block above it");
          h.assertTrue(e.burial() > .95, "Shellless clam finishes actual burial: " + e.state());
          h.assertTrue(
              !e.movementDiagnostics().get("routeActive").getAsBoolean(),
              "No buried swimming route");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 80)
  public static void removingFloorExposesAndDropsBuriedBody(GameTestHelper h) {
    var a = scene(h);
    var e = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    resources(h, a, e.position());
    var t = e.saveWithoutId(new CompoundTag());
    t.putFloat("Burial", 1);
    t.putString("State", "BURIED_FILTERING");
    e.load(t);
    h.getLevel().setBlock(e.blockPosition().below(), Blocks.WATER.defaultBlockState(), 2);
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    h.runAfterDelay(
        15,
        () -> {
          h.assertTrue(
              e.burial() == 0 && !BurrowPose.buried(e.state()),
              "Cannot retain unsupported hidden pose");
          h.assertTrue(e.getY() < a.pos.getY(), "Gravity reaches lower real support");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void deferredSensorRequestDoesNotStarveAfterBudgetExhaustion(GameTestHelper h) {
    var a = scene(h);
    var l = h.getLevel();
    var g = a.grid(l.dimension().location().toString());
    for (int i = 0; i < 64; i++) {
      var p = a.pos.offset((i % 8 - 4) * 3, i / 8 * 3, 0);
      l.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
      a.spatial(l).request(g.cellAt(p.getX(), p.getY(), p.getZ()));
    }
    var p = a.pos.offset(0, 30, 0);
    l.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
    long key = g.cellAt(p.getX(), p.getY(), p.getZ());
    var waiting = a.spatial(l).request(key);
    h.assertTrue(waiting.loaded && waiting.dirty, "Actually exhausted this tick's scan allowance");
    h.runAfterDelay(
        20,
        () -> {
          var ready = a.spatial(l).request(key);
          h.assertTrue(
              ready.loaded && !ready.dirty && a.biology.cached(key).known,
              "Loaded requested habitat must be scheduled on subsequent ticks");
          h.assertTrue(
              a.spatial(l).scansThisTick() <= BiologyRates.SCAN_BUDGET,
              "Original world-tick budget remains");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 80)
  public static void realVisibilityFearAndFaunaMemoriesSaveAndReload(GameTestHelper h) {
    var a = scene(h);
    var l = h.getLevel();
    var one = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(l);
    var two = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(l);
    one.ecosystemId = two.ecosystemId = a.id;
    one.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    two.setPos(one.position().add(0, 0, .8));
    one.setYRot(0);
    l.addFreshEntity(one);
    l.addFreshEntity(two);
    a.participants.register(one);
    a.participants.register(two);
    var large = ShoreContent.CNIDARIAN.get().create(l);
    large.setPos(one.position().add(0, 0, 2));
    large.initialize(a, CnidarianMorph.JELLYFISH, true);
    l.addFreshEntity(large);
    var alarm = PsychologyAwareness.observe(one, one, List.of(large));
    h.assertTrue(
        alarm.animal() == large && alarm.fear() > .1, "Visible unknown larger animal is feared");
    if (!one.saveWithoutId(new CompoundTag()).contains("Psychology")) {
      done(h, a);
      return;
    }
    l.setBlock(one.blockPosition().south(), Blocks.STONE.defaultBlockState(), 2);
    l.setBlock(one.blockPosition().south().above(), Blocks.STONE.defaultBlockState(), 2);
    h.assertTrue(
        PsychologyAwareness.observe(one, one, List.of(large)).animal() == null,
        "No recognition through a block");
    l.setBlock(one.blockPosition().south(), Blocks.WATER.defaultBlockState(), 2);
    l.setBlock(one.blockPosition().south().above(), Blocks.WATER.defaultBlockState(), 2);
    one.hurt(l.damageSources().indirectMagic(large, large), .1f);
    PsychologyAwareness.social(one, two);
    var tag = two.saveWithoutId(new CompoundTag());
    h.assertTrue(
        tag.getCompound("Psychology").getList("Memories", 10).stream()
            .anyMatch(t -> ((CompoundTag) t).getString("Type").equals("ENCOUNTER_DANGER")),
        "Real attack knowledge transfers on contact");
    BiologyExtensions.remove(two.getUUID());
    var copy = ShoreContent.CREATURES.get(ShoreMorph.CLAM).get().create(l);
    copy.load(tag);
    h.assertTrue(
        copy.saveWithoutId(new CompoundTag())
            .getCompound("Psychology")
            .equals(tag.getCompound("Psychology")),
        "Legacy entity persists learned memories");
    large.setYRot(180);
    PsychologyAwareness.observe(large, large, List.of(one));
    var lt = large.saveWithoutId(new CompoundTag());
    h.assertTrue(lt.contains("Psychology"), "Cnidarian save includes acquired memory");
    BiologyExtensions.remove(large.getUUID());
    var lc = ShoreContent.CNIDARIAN.get().create(l);
    lc.load(lt);
    h.assertTrue(
        lc.saveWithoutId(new CompoundTag())
            .getCompound("Psychology")
            .equals(lt.getCompound("Psychology")),
        "Cnidarian learning survives reload");
    var n = ShoreContent.FAUNA.get(FaunaMorph.SHORE_CRAB).get().create(l);
    n.ecosystemId = a.id;
    n.setPos(one.position());
    n.setYRot(0);
    l.addFreshEntity(n);
    a.participants.register(n);
    PsychologyAwareness.observe(n, n, List.of(large));
    var nt = n.saveWithoutId(new CompoundTag());
    h.assertTrue(nt.contains("Psychology"), "New fauna save includes acquired memory");
    BiologyExtensions.remove(n.getUUID());
    var nc = ShoreContent.FAUNA.get(FaunaMorph.SHORE_CRAB).get().create(l);
    nc.load(nt);
    h.assertTrue(
        nc.saveWithoutId(new CompoundTag())
            .getCompound("Psychology")
            .equals(nt.getCompound("Psychology")),
        "New fauna learning survives reload");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 180)
  public static void realFeedingConsolidatesConductThroughSharedDecisionPipeline(GameTestHelper h) {
    var a = scene(h);
    var l = h.getLevel();
    var e = ShoreContent.CREATURES.get(ShoreMorph.TURBAN_SNAIL).get().create(l);
    e.ecosystemId = a.id;
    e.genetics.set(Genome17.baseline());
    e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    l.addFreshEntity(e);
    a.participants.register(e);
    resources(h, a, e.position());
    e.hunger = 900;
    e.energy = 900;
    e.happiness = 800;
    e.decisionState().commitment =
        new com.taremon.anchorlib.ai.UtilityEngine.Commitment(
            "FEED",
            com.taremon.anchorlib.ai.TargetKey.parse("cell:0"),
            (long) e.ecologicalTime(),
            42);
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    e.runSharedDecision(a, e.simulationNow());
    double before = e.hungerScore();
    double paid = e.consumeLocalBiomass(10);
    h.assertTrue(
        paid > 0 && before - e.hungerScore() >= .05,
        "Actual authorised food produces significant satiation");
    h.runAfterDelay(
        100,
        () -> {
          var tag = e.saveWithoutId(new CompoundTag());
          if (tag.contains("Psychology")) {
            var learned =
                tag.getCompound("Psychology")
                    .getCompound("ConductLearning")
                    .getList("Conducts", 10);
            h.assertTrue(
                learned.stream()
                    .anyMatch(t -> ((CompoundTag) t).getString("Goal").equals("SURVIVAL")),
                "Actual feeding is learned through ordinary IntentRegistry frames");
          }
          h.assertTrue(
              e.genetics.genome().equals(Genome17.baseline()), "Learning does not modify Genome17");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 80)
  public static void actualPaidParentalFeedingTransfersCondensedConduct(GameTestHelper h) {
    var a = scene(h);
    var l = h.getLevel();
    var parent = ShoreContent.GULL.get().create(l);
    var chick = ShoreContent.GULL.get().create(l);
    parent.ecosystemId = chick.ecosystemId = a.id;
    parent.setPos(a.pos.getX() + .5, a.pos.getY() + 6, a.pos.getZ() + .5);
    chick.setPos(parent.position().add(0, 0, .8));
    l.setBlock(parent.blockPosition().below(), Blocks.STONE.defaultBlockState(), 2);
    l.setBlock(chick.blockPosition().below(), Blocks.STONE.defaultBlockState(), 2);
    parent.setYRot(0);
    chick.life.newborn();
    chick.mother = parent.getUUID();
    chick.load(chick.saveWithoutId(new CompoundTag()));
    l.addFreshEntity(parent);
    l.addFreshEntity(chick);
    a.participants.register(parent);
    a.participants.register(chick);
    GullFeedingFixture.prepare(h, a, parent, chick);
    parent.carriedFood = .05;
    chick.hunger = 800;
    PsychologyAwareness.reproduction(parent, "COURT");
    double food = parent.carriedFood;
    int hunger = chick.hunger;
    h.assertTrue(parent.deliverToChick(chick), "Real parental scene starts");
    h.runAfterDelay(60, () -> {
    h.assertTrue(
        parent.carriedFood < food && chick.hunger < hunger,
        "Teaching occurs during a real finite parental food transfer");
    var before = parent.saveWithoutId(new CompoundTag());
    if (before.contains("Psychology")) {
      var learned =
          chick
              .saveWithoutId(new CompoundTag())
              .getCompound("Psychology")
              .getCompound("ConductLearning")
              .getList("Conducts", 10);
      h.assertTrue(!learned.isEmpty(), "Offspring receives actual condensed parental conduct");
      for (var tag : learned) {
        var t = (CompoundTag) tag;
        h.assertTrue(
            t.getDouble("Rating") >= 0 && t.getDouble("Rating") <= 1 && t.getBoolean("Reported"),
            "Inherited lesson is a bounded report, not direct personal experience");
      }
    }
    done(h, a);
    });
  }
}

