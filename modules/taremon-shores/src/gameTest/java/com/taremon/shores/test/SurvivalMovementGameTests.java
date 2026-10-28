package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.fauna.*;
import com.taremon.shores.ecology.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_survival_qa")
@PrefixGameTestTemplate(false)
public final class SurvivalMovementGameTests {
  static void attack(GameTestHelper h, MetabolicBody e) {
    var attacker = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
    attacker.setPos(e.position().add(1, 0, 0));
    float before = e.getHealth();
    attacker.attack(e);
    h.assertTrue(e.getHealth() < before, "actual player attack damages the animal");
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 100)
  public static void actualAttackStartsEscapeBeforeEnvironmentalSampleExists(GameTestHelper h) {
    // Exercise every staggered maintenance phase; a random UUID concealed intermittent failures.
    var cases = new java.util.LinkedHashMap<MetabolicBody, Vec3>();
    var arenas = new java.util.ArrayList<EcosystemData.Anchor>();
    for (int phase = 0; phase < 20; phase++) {
      var a = Movement019GameTests.arena(h);
      arenas.add(a);
      var e = ShoreContent.FAUNA.get(FaunaMorph.SEA_CUCUMBER).get().create(h.getLevel());
      e.setUUID(new java.util.UUID(0x0750750000000000L, 0x07507500L ^ phase));
      e.getRandom().setSeed(75000L + phase);
      e.ecosystemId = a.id;
      e.geneticState().set(com.taremon.anchorlib.biology.genetics.Genome17.baseline());
      e.setPos(Vec3.atBottomCenterOf(a.pos));
      h.getLevel().addFreshEntity(e);
      a.participants.register(e);
      Movement019GameTests.resume(h, a);
      cases.put(e, e.position());
      attack(h, e);
      h.assertTrue(e.biologicalAction().equals("FLEE")
              && e.inspectFields().get("Sensor passes").getAsLong() == 0,
          "Attack selects escape immediately, before any environmental sample");
    }
    var checked = new java.util.HashSet<MetabolicBody>();
    // Forced chunks become entity-ticking asynchronously. Eight framework ticks may mean zero
    // entity ticks; measure the response after eight actual updates of each attacked animal.
    h.onEachTick(() -> {
      for (var entry : cases.entrySet()) {
        var e = entry.getKey();
        if (checked.contains(e) || e.tickCount < 8) continue;
        h.assertTrue(e.position().distanceTo(entry.getValue()) > .06,
            "Unsampled escape: phase=" + com.taremon.anchorlib.time.SimulationClock.phase(e.getUUID(), 20)
                + " entityTicks=" + e.tickCount + " age=" + e.ecologicalAge()
                + " displacement=" + e.position().subtract(entry.getValue())
                + " action=" + e.biologicalAction() + " " + e.inspectFields());
        checked.add(e);
      }
      if (checked.size() == cases.size()) {
        System.out.println("AUDIT075_ESCAPE_PHASES verified=" + checked.size()
            + " immediateUnsampledReaction=true entityTickBudget=8");
        for (var a : arenas) Movement019GameTests.done(h, a);
      }
    });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 100)
  public static void manualSpawnOutsideAnchorCanReactToRealDamage(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var l = h.getLevel();
    var p = a.pos.above(a.geometry.maxBlockExclusive() + 4);
    for (int x = -5; x <= 5; x++)
      for (int z = -5; z <= 5; z++) {
        l.setBlock(p.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
        for (int y = 0; y < 4; y++)
          l.setBlock(p.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
      }
    var e = ShoreContent.FAUNA.get(FaunaMorph.HAGFISH).get().create(l);
    e.setPos(Vec3.atBottomCenterOf(p).add(0, 1, 0));
    l.addFreshEntity(e);
    var before = new Vec3[] {e.position()};
    int[] attackedAt = {0};
    h.startSequence()
        .thenWaitUntil(() -> h.assertTrue(e.tickCount > 0 && l.getEntity(e.getUUID()) == e,
            "Outside body is published and receives real entity ticks before measuring escape: removed="
                + e.isRemoved() + " reason=" + e.getRemovalReason() + " ticks=" + e.tickCount
                + " loaded=" + l.hasChunkAt(e.blockPosition()) + " players=" + l.players().size()))
        .thenExecute(() -> {
          before[0] = e.position();
          attackedAt[0] = e.tickCount;
          attack(h, e);
        })
        .thenWaitUntil(() -> h.assertTrue(e.tickCount - attackedAt[0] >= 10,
            "Measure ten actual body updates after damage, rather than asynchronous chunk preparation"))
        .thenExecute(() -> {
          h.assertTrue(
              e.position().distanceTo(before[0]) > .1,
              "manual aquatic spawn outside simulation reacts without invented cell resources: "
                  + e.inspectFields());
          e.discard();
          Movement019GameTests.done(h, a);
        });
  }

  static void allMorphsEscape(GameTestHelper h, boolean assigned) {
    var starts = new java.util.LinkedHashMap<MetabolicBody, Vec3>();
    var arenas = new java.util.ArrayList<EcosystemData.Anchor>();
    for (var morph : FaunaMorph.values()) {
      var a = Movement019GameTests.arena(h);
      arenas.add(a);
      var l = h.getLevel();
      var p = assigned ? a.pos : a.pos.above(a.geometry.maxBlockExclusive() + 4);
      for (int x = -6; x <= 6; x++)
        for (int z = -6; z <= 6; z++) {
          l.setBlock(p.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
          for (int y = 0; y < 5; y++)
            l.setBlock(p.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
        }
      var e = ShoreContent.FAUNA.get(morph).get().create(l);
      if (assigned) e.ecosystemId = a.id;
      e.setPos(Vec3.atBottomCenterOf(p).add(0, morph.freeSwimming() ? 1 : 0, 0));
      l.addFreshEntity(e);
      if (assigned) {
        a.participants.register(e);
        Movement019GameTests.resume(h, a);
      }
      starts.put(e, e.position());
    }
    var attackedAt = new java.util.HashMap<MetabolicBody, Integer>();
    h.startSequence()
        .thenWaitUntil(() -> {
          for (var e : starts.keySet())
            h.assertTrue(e.tickCount > 0 && h.getLevel().getEntity(e.getUUID()) == e,
                "Every actual animal is published before measuring attack travel: " + e.morph());
          if (assigned) for (var a : arenas)
            h.assertTrue(!a.paused(), "Assigned animals have finished structural preparation");
        })
        .thenExecute(() -> {
          for (var e : starts.keySet()) {
            if (e.morph() == FaunaMorph.SEAHORSE) {
              var support =
                  com.taremon.shores.biology.OrganismPhysics.floorPoint(e, e.position(), 4);
              h.assertTrue(support.isPresent(), "Loaded tail support");
              e.setPos(support.get().add(0, .1, 0));
              e.attachment().substrate(BlockPos.containing(support.get().add(0, -.05, 0)).asLong());
            }
            starts.put(e, e.position());
            attackedAt.put(e, e.tickCount);
            attack(h, e);
          }
        })
        .thenWaitUntil(() -> {
          for (var e : starts.keySet()) h.assertTrue(e.tickCount - attackedAt.get(e) >= 4,
              "Measure four actual physical updates after damage: " + e.morph());
        })
        .thenExecute(() -> {
          for (var e : starts.keySet())
            h.assertTrue(
                e.clip().equals("hurt") || e.getX() < starts.get(e).x - .035,
                "Attack has a visible physical response: " + e.morph() + " " + e.clip());
        })
        .thenWaitUntil(() -> {
          for (var e : starts.keySet()) h.assertTrue(e.tickCount - attackedAt.get(e) >= 8,
              "Measure eight actual physical updates after damage: " + e.morph());
        })
        .thenExecute(() -> {
          for (var entry : starts.entrySet()) {
            var e = entry.getKey();
            h.assertTrue(
                e.morph() == FaunaMorph.REEF_ECHINODERM
                        && e.attachment().mode()
                            != com.taremon.anchorlib.attachment.AttachmentState.Mode.DETACHED
                    || e.getX() < entry.getValue().x - .035,
                "Actual attack must propel away from the attacker, not merely fall: "
                    + e.morph()
                    + " assigned="
                    + assigned
                    + " age="
                    + e.ecologicalAge()
                    + " entityTicks="
                    + e.tickCount
                    + " anchor="
                    + e.anchorId()
                    + " delta="
                    + e.position().subtract(entry.getValue())
                    + " "
                    + e.inspectFields());
            e.discard();
          }
          for (var a : arenas) Movement019GameTests.done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 100)
  public static void everyNewAnimalEscapesARealAttackInsideAnchor(GameTestHelper h) {
    allMorphsEscape(h, true);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 100)
  public static void everyNewAnimalEscapesARealAttackWithoutAnchor(GameTestHelper h) {
    allMorphsEscape(h, false);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 60)
  public static void starvationAndHypoxiaDamageHaveVisibleFeedbackWithoutAnAttacker(
      GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    Movement019GameTests.resume(h, a);
    for (var morph : FaunaMorph.values())
      for (boolean oxygen : new boolean[] {false, true}) {
        var e =
            Movement019GameTests.fauna(
                h, a, morph, Vec3.atBottomCenterOf(a.pos).add(0, morph.freeSwimming() ? 1 : 0, 0));
        h.assertTrue(
            e.hurt(oxygen ? e.damageSources().drown() : e.damageSources().starve(), .1f),
            "physiological damage accepted");
        h.assertTrue(
            e.clip().equals("hurt"),
            "physiological damage must reach the same visible hurt response: "
                + morph
                + " oxygen="
                + oxygen);
        e.discard();
      }
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 80)
  public static void overlappingCorpsesDoNotPropelThemselvesApart(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    Movement019GameTests.resume(h, a);
    var at = Vec3.atBottomCenterOf(a.pos);
    var one = Feeding019GameTests.corpse(h, a, at);
    var two = Feeding019GameTests.corpse(h, a, at);
    h.runAfterDelay(
        25,
        () -> {
          for (var e : java.util.List.of(one, two))
            h.assertTrue(
                e.position().subtract(at).horizontalDistanceSqr() < 1e-10,
                "no artificial horizontal self-propulsion at death: " + e.position());
          Movement019GameTests.done(h, a);
        });
  }

  @GameTest(
      template = "empty",
      templateNamespace = "taremon_coordinated019_qa",
      timeoutTicks = 1200)
  public static void skeletonsPassThroughAnimalsButSeparateFromOtherBones(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    Movement019GameTests.resume(h, a);
    var at = Vec3.atBottomCenterOf(a.pos);
    var one = Feeding019GameTests.corpse(h, a, at);
    var two = Feeding019GameTests.corpse(h, a, at);
    one.consume(1000);
    two.consume(1000);
    h.assertTrue(one.skeleton() && two.skeleton(), "consumed corpses become skeletons");
    var animal = Movement019GameTests.fauna(h, a, FaunaMorph.SEA_CUCUMBER, at);
    var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
    h.assertTrue(
        !one.canBeCollidedWith()
            && !one.isPushable()
            && !one.canCollideWith(animal)
            && !one.canCollideWith(player),
        "bones do not obstruct living bodies");
    h.assertTrue(one.canCollideWith(two), "bones retain mutual contact");
    animal.discard();
    // GameTest time is accelerated; wait for actual physical separation, not 40 framework ticks.
    h.succeedWhen(
        () -> {
          h.assertTrue(
              !one.getBoundingBox().intersects(two.getBoundingBox()),
              "coincident skeletons separate one="
                  + one.position()
                  + " two="
                  + two.position()
                  + " boxes="
                  + one.getBoundingBox()
                  + " / "
                  + two.getBoundingBox()
                  + " ticks="
                  + one.tickCount
                  + " paused="
                  + a.paused());
          Movement019GameTests.done(h, a);
        });
  }

  static void actualPhysiologicalDamage(GameTestHelper h, boolean oxygen) {
    var a = Movement019GameTests.arena(h);
    var e = Movement019GameTests.fauna(h, a, FaunaMorph.SEA_CUCUMBER, Vec3.atBottomCenterOf(a.pos));
    var saved = e.saveWithoutId(new net.minecraft.nbt.CompoundTag());
    var profile = com.taremon.shores.biology.AnimalPhysiology.of(e.morph().name());
    double day = com.taremon.shores.biology.AnimalPhysiology.day(a),
        resilience = e.geneticState().profile().resilience();
    saved.putDouble("Hunger", oxygen ? .5 : 1);
    saved.putDouble("OrganicReserve", oxygen ? .25 : 0);
    if (oxygen) saved.putDouble("Hypoxia", day * profile.anoxiaGraceDays() * resilience + 1000);
    else saved.putDouble("StarvationTicks", day * profile.depletedDays() * resilience - 1);
    e.load(saved);
    float before = e.getHealth();
    Movement019GameTests.resume(h, a);
    h.succeedWhen(
        () -> {
          h.assertTrue(
              e.getHealth() < before && e.clip().equals("hurt"),
              "ordinary physiology causes visible damage without an attacker: "
                  + e.inspectFields());
          h.assertTrue(
              e.inspectFields()
                  .get("Death cause")
                  .getAsString()
                  .equals(oxygen ? "HYPOXIA" : "STARVATION"),
              "actual biological damage source recorded");
          Movement019GameTests.done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 80)
  public static void actualStarvationTickInterruptsTheFaunaVisibly(GameTestHelper h) {
    actualPhysiologicalDamage(h, false);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 80)
  public static void actualHypoxiaTickInterruptsTheFaunaVisibly(GameTestHelper h) {
    actualPhysiologicalDamage(h, true);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 40)
  public static void carcassesWhalesAndShrimpsDoNotBecomeBlockLikeObstacles(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var at = Vec3.atBottomCenterOf(a.pos);
    var corpse = Feeding019GameTests.corpse(h, a, at);
    var whale = Coordinated019GameTests.whale(h, a, at.add(0, 1, 0));
    var shrimp =
        ShoreContent.CREATURES
            .get(com.taremon.shores.ecology.ShoreMorph.CHONKY_SHRIMP)
            .get()
            .create(h.getLevel());
    shrimp.ecosystemId = a.id;
    shrimp.setPos(at);
    h.getLevel().addFreshEntity(shrimp);
    var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
    for (var e : java.util.List.<net.minecraft.world.entity.Entity>of(corpse, whale, shrimp))
      h.assertTrue(
          !e.canBeCollidedWith() && !e.canCollideWith(player),
          "ordinary soft entity contact: " + e.getType());
    h.assertTrue(
        h.getLevel().getEntityCollisions(player, corpse.getBoundingBox().inflate(.01)).isEmpty(),
        "corpse is not a solid collision shape");
    Movement019GameTests.done(h, a);
  }
}

