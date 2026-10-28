package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.world.level.block.Blocks;
import java.util.*;

@GameTestHolder("taremon_fauna19_qa")
@PrefixGameTestTemplate(false)
public class Fauna19GameTests {
  static EcosystemData.Anchor arena(GameTestHelper h) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    for (int x = -4; x <= 4; x++)
      for (int z = -4; z <= 4; z++) {
        for (int y = -4; y <= 3; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z),
                  (y == -4 ? Blocks.STONE : y == -1 ? Blocks.SAND : Blocks.WATER)
                      .defaultBlockState(),
                  2);
      }
    return a;
  }

  static MetabolicBody create(GameTestHelper h, EcosystemData.Anchor a, FaunaMorph m) {
    var e = ShoreContent.FAUNA.get(m).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    return e;
  }

  static void field(MetabolicBody e, String key, Object value) {
    try {
      var f = MetabolicBody.class.getDeclaredField(key);
      f.setAccessible(true);
      f.set(e, value);
    } catch (Exception ex) {
      throw new RuntimeException(ex);
    }
  }

  static CellResources cell(GameTestHelper h, EcosystemData.Anchor a, MetabolicBody e) {
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    var c = a.biology.cell(key);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.zoo = c.phyto = c.detritus = 10;
    c.oxygen = .8;
    field(e, "cell", c);
    field(e, "cellKey", key);
    return c;
  }

  static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var o : List.copyOf(a.participants.values()))
      if (o instanceof net.minecraft.world.entity.Entity e) e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna19_qa", timeoutTicks = 40)
  public static void settledAndJuvenileMealsDebitRealResources(GameTestHelper h) {
    var a = arena(h);
    for (var m : List.of(FaunaMorph.SEAHORSE, FaunaMorph.SEA_CUCUMBER, FaunaMorph.SHORE_CRAB)) {
      var e = create(h, a, m);
      var c = cell(h, a, e);
      for (boolean baby : new boolean[] {false, true}) {
        if (baby)
          e.born(com.taremon.anchorlib.biology.genetics.Genome17.baseline(), null, null, .2);
        double before = c.mass() + e.metabolism.reserve, old = e.metabolism.reserve;
        e.metabolism.reserve = 0;
        before -= old;
        double paid = e.feedLocal(a, .2);
        h.assertTrue(
            paid > .19 && e.metabolism.reserve > 0,
            "Real authorized food/assimilation " + m + " baby=" + baby);
        h.assertTrue(
            Math.abs(before - c.mass() - e.metabolism.reserve) < 1e-9, "Exact mass balance " + m);
      }
      e.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna19_qa", timeoutTicks = 50)
  public static void unsupportedFaunaActuallyFalls(GameTestHelper h) {
    var a = arena(h);
    var e = create(h, a, FaunaMorph.SEA_CUCUMBER);
    h.getLevel().setBlock(a.pos.below(), Blocks.WATER.defaultBlockState(), 2);
    h.runAfterDelay(
        5,
        () -> {
          double start = e.getY();
          try {
            var method = MetabolicBody.class.getDeclaredMethod("physicalSupport", double.class);
            method.setAccessible(true);
            for (int i = 0; i < 35; i++) method.invoke(e, 1);
          } catch (Exception ex) {
            throw new RuntimeException(ex);
          }
          h.assertTrue(
              e.getY() < start - .2,
              "Removing floor causes actual body displacement, including resting organism");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna19_qa", timeoutTicks = 40)
  public static void jellyHermaphroditesSelectExactlyOneRecipientAndReload(GameTestHelper h) {
    var a = arena(h);
    var pair = new ArrayList<ModularBody>();
    for (int i = 0; i < 2; i++) {
      var e = ShoreContent.CNIDARIAN.get().create(h.getLevel());
      e.initialize(a, CnidarianMorph.JELLYFISH, true);
      e.setPos(a.pos.getX() + i, a.pos.getY(), a.pos.getZ());
      h.getLevel().addFreshEntity(e);
      pair.add(e);
      h.assertTrue(
          e.life.sex() == AnimalLifeHistory.Sex.HERMAPHRODITE, "Jelly role is hermaphrodite");
      var copy = ShoreContent.CNIDARIAN.get().create(h.getLevel());
      copy.load(e.saveWithoutId(new CompoundTag()));
      h.assertTrue(copy.life.sex() == AnimalLifeHistory.Sex.HERMAPHRODITE, "Sex persists");
    }
    h.assertTrue(
        ModularFeeding.gestatesWith(pair.get(0), pair.get(1))
            != ModularFeeding.gestatesWith(pair.get(1), pair.get(0)),
        "Exactly one gestating role, no mutual lock");
    for (var m : FaunaMorph.values()) {
      var e = create(h, a, m);
      h.assertTrue(
          e.lifeHistoryState().sex() != AnimalLifeHistory.Sex.HERMAPHRODITE,
          "Two biological sexes " + m);
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna19_qa", timeoutTicks = 40)
  public static void cnidarianPredationTransfersOnlyRemovedTissue(GameTestHelper h) {
    var a = arena(h);
    var star = create(h, a, FaunaMorph.SEA_STAR);
    var c = cell(h, a, star);
    var cn = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    cn.initialize(a, CnidarianMorph.ANEMONE, true);
    cn.setPos(star.position());
    cn.attachment().substrate(a.pos.below().asLong());
    h.getLevel().addFreshEntity(cn);
    field(star, "action", "HUNT");
    field(star, "target", cn.getUUID().toString());
    double before = c.mass() + star.metabolism.reserve + cn.cycle.mass(), body = cn.cycle.body;
    cn.hurt(h.getLevel().damageSources().mobAttack(star), .35f);
    h.assertTrue(cn.cycle.body < body, "Prey actually loses finite tissue");
    h.assertTrue(
        Math.abs(before - c.mass() - star.metabolism.reserve - cn.cycle.mass()) < 1e-9,
        "No duplicated tissue or matter creation");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna19_qa", timeoutTicks = 80)
  public static void retractedLegacyBodiesStillSinkWithoutFloor(GameTestHelper h) {
    var a = arena(h);
    TerrainFixture.resume(h.getLevel(), a, 1);
    var all = new ArrayList<ArticulatedBody>();
    for (var m :
        List.of(
            ShoreMorph.CLAM,
            ShoreMorph.MUSSEL,
            ShoreMorph.OYSTER,
            ShoreMorph.RAZOR_LIMPET,
            ShoreMorph.TURBAN_SNAIL,
            ShoreMorph.MUREX,
            ShoreMorph.HERMIT_CRAB)) {
      var e = ShoreContent.CREATURES.get(m).get().create(h.getLevel());
      e.ecosystemId = a.id;
      e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
      e.setNoAi(true);
      h.getLevel().addFreshEntity(e);
      a.participants.register(e);
      all.add(e);
    }
    h.startSequence().thenWaitUntil(() -> {
          for (var e : all) h.assertTrue(e.tickCount > 0,
              "Each retracted body is published before removing its floor");
        }).thenExecute(() -> {
          a.simulationRate(0);
          for (int x = -4; x <= 4; x++)
            for (int z = -4; z <= 4; z++)
              h.getLevel().setBlock(a.pos.offset(x, -1, z), Blocks.WATER.defaultBlockState(), 2);
          TerrainFixture.resumeWhenReady(h, a, 1, () -> {
            var heights = new java.util.HashMap<ArticulatedBody, Double>();
            var measuredAt = new java.util.HashMap<ArticulatedBody, Integer>();
            for (var e : all) {
              e.setState("RETRACTED", "retract", "QA supported resting shell loses floor");
              e.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
              heights.put(e, e.getY());
              measuredAt.put(e, e.tickCount);
            }
            h.startSequence().thenWaitUntil(() -> {
              for (var e : all) h.assertTrue(e.tickCount - measuredAt.get(e) >= 35,
                  "Measure thirty-five real sinking updates, within the original deadline");
            }).thenExecute(() -> {
              for (var e : all) h.assertTrue(e.getY() < heights.get(e) - .1,
                  "Retracted legacy body sinks by actual travel physics " + e.morph());
              done(h, a);
            });
          });
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_fauna19_qa", timeoutTicks = 100)
  public static void anemoneDetachesAndFallsWhenRealSupportRemoved(GameTestHelper h) {
    var a = arena(h);
    var e = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    e.initialize(a, CnidarianMorph.ANEMONE, true);
    e.setPos(a.pos.getX() + .5, a.pos.getY() + .002, a.pos.getZ() + .5);
    e.attachment().substrate(a.pos.below().asLong());
    h.getLevel().addFreshEntity(e);
    TerrainFixture.resume(h.getLevel(), a, 1);
    h.runAfterDelay(
        5,
        () -> {
          a.simulationRate(0);
          h.getLevel().setBlock(a.pos.below(), Blocks.WATER.defaultBlockState(), 2);
          TerrainFixture.resumeWhenReady(h, a, 1, () -> {
          double y = e.getY();
          h.runAfterDelay(
              35,
              () -> {
                h.assertTrue(
                    e.getY() < y - .05,
                    "Actual unsupported anemone: startY="
                        + y
                        + " position="
                        + e.position()
                        + " velocity="
                        + e.getDeltaMovement()
                        + " attachment="
                        + e.attachment().mode()
                        + " action="
                        + e.biologicalAction()
                        + " target="
                        + e.cycle.movementTarget
                        + " supported="
                        + OrganismPhysics.supported(e)
                        + " age="
                        + e.ecologicalAge()
                        + " speed="
                        + e.ecologicalRate());
                done(h, a);
              });
          });
        });
  }
}
