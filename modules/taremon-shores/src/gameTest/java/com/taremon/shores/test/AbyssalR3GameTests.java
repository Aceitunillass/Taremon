package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_movement019_qa")
@PrefixGameTestTemplate(false)
public final class AbyssalR3GameTests {
  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 100)
  public static void emergedAnimalsFallOntoDryGroundThroughOrdinaryTicks(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var l = h.getLevel();
    for (int x = -8; x <= 8; x++)
      for (int z = -8; z <= 8; z++)
        for (int y = 0; y <= 7; y++)
          l.setBlock(a.pos.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
    var animals = new ArrayList<net.minecraft.world.entity.Entity>();
    int i = 0;
    for (var m :
        new ShoreMorph[] {
          ShoreMorph.CHONKY_SHRIMP, ShoreMorph.MANTIS_SHRIMP, ShoreMorph.PRAWN, ShoreMorph.CRAYFISH
        }) {
      var e = ShoreContent.CREATURES.get(m).get().create(l);
      e.ecosystemId = a.id;
      e.setPos(Vec3.atBottomCenterOf(a.pos.offset(-6 + 4 * i++, 4, -4)));
      if (m == ShoreMorph.PRAWN) e.setNoGravity(true);
      l.addFreshEntity(e);
      animals.add(e);
    }
    i = 0;
    for (var m :
        new FaunaMorph[] {
          FaunaMorph.SEA_CUCUMBER,
          FaunaMorph.DEEP_SEA_CUCUMBER,
          FaunaMorph.HAGFISH,
          FaunaMorph.DEEP_HAGFISH
        }) {
      animals.add(
          Movement019GameTests.fauna(
              h, a, m, Vec3.atBottomCenterOf(a.pos.offset(-6 + 4 * i++, 4, 4))));
    }
    Movement019GameTests.resume(h, a);
    var publishedAt = new HashMap<net.minecraft.world.entity.Entity, Integer>();
    h.startSequence()
        .thenWaitUntil(() -> {
          for (var e : animals) h.assertTrue(e.tickCount > 0,
              "Every falling body receives actual entity updates before measuring gravity");
        })
        .thenExecute(() -> {
          for (var e : animals) publishedAt.put(e, e.tickCount);
        })
        .thenWaitUntil(() -> {
          for (var e : animals) h.assertTrue(e.tickCount - publishedAt.get(e) >= 60,
              "Measure the original sixty physical updates, within the original test deadline");
        })
        .thenExecute(() -> {
          for (var e : animals)
            h.assertTrue(
                e.isAlive() && e.getY() < a.pos.getY() + .15 && e.getY() >= a.pos.getY() - .02,
                "gravity in air must land "
                    + e.getType()
                    + " pos="
                    + e.position()
                    + " velocity="
                    + e.getDeltaMovement());
          Movement019GameTests.done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 100)
  public static void tailTouchingWaterCannotSuspendAnEmergedShrimp(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var l = h.getLevel();
    for (int x = -8; x <= 8; x++)
      for (int z = -8; z <= 8; z++)
        for (int y = 0; y <= 5; y++)
          l.setBlock(a.pos.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
    // A still contained side pool touches only the far end of a long horizontal box.
    for (int y = 0; y <= 4; y++) {
      l.setBlock(a.pos.offset(0, y, 1), Blocks.WATER.defaultBlockState(), 2);
      for (var p :
          new BlockPos[] {a.pos.offset(-1, y, 1), a.pos.offset(1, y, 1), a.pos.offset(0, y, 2)})
        l.setBlock(p, Blocks.BARRIER.defaultBlockState(), 2);
    }
    var e = ShoreContent.CREATURES.get(ShoreMorph.PRAWN).get().create(l);
    e.ecosystemId = a.id;
    e.setPos(Vec3.atBottomCenterOf(a.pos).add(0, 2, -.45));
    e.setYRot(0);
    l.addFreshEntity(e);
    Movement019GameTests.resume(h, a);
    h.runAfterDelay(
        2,
        () -> {
          h.assertTrue(
              !com.taremon.shores.biology.OrganismPhysics.coreInWater(e),
              "core is in air even if fluid touches the distant body end");
        });
    h.runAfterDelay(
        65,
        () -> {
          h.assertTrue(
              e.isAlive() && e.getY() < a.pos.getY() + .2,
              "a wet tail cannot turn off gravity: " + e.position());
          Movement019GameTests.done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 70)
  public static void gullRejectsLargeLiveShrimpButAcceptsSmallJuvenileAndCarcass(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var l = h.getLevel();
    var g = ShoreContent.GULL.get().create(l);
    g.setPos(Vec3.atBottomCenterOf(a.pos));
    var adult = ShoreContent.CREATURES.get(ShoreMorph.CHONKY_SHRIMP).get().create(l);
    adult.setPos(g.position());
    h.assertTrue(!g.manageablePrey(adult), "adult longer than gull is not a beak-sized prey");
    adult.born(com.taremon.anchorlib.biology.genetics.Genome17.baseline(), null, .03);
    h.assertTrue(g.manageablePrey(adult), "small paid juvenile remains edible");
    var corpse = Feeding019GameTests.corpse(h, a, g.position().add(0, 0, 2));
    h.assertTrue(g.manageablePrey(corpse), "large finite carcass can still be scavenged");
    g.discard();
    adult.discard();
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 360)
  public static void deepCucumberDefensiveLightCostsReservePersistsAndExpires(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var l = h.getLevel();
    var e =
        Movement019GameTests.fauna(
            h, a, FaunaMorph.DEEP_SEA_CUCUMBER, Vec3.atBottomCenterOf(a.pos));
    e.metabolism.reserve = .4;
    h.assertTrue(!e.defensiveGlow(), "quiet animal does not glow");
    Movement019GameTests.resume(h, a);
    var local =
        a.biology.cell(
            a.grid(l.dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ()));
    double abiotic = local.abiotic;
    var attacker = net.minecraft.world.entity.EntityType.ZOMBIE.create(l);
    attacker.setPos(e.position().add(1, 0, 0));
    h.assertTrue(e.hurt(l.damageSources().mobAttack(attacker), .1f), "real attack received");
    h.assertTrue(
        e.defensiveGlow()
            && e.metabolism.reserve <= .4 - com.taremon.shores.biology.AbyssalDefense.COST + 1e-8,
        "resource-paid visible defense");
    h.assertTrue(
        Math.abs(local.abiotic - abiotic - com.taremon.shores.biology.AbyssalDefense.COST) < 1e-8,
        "spent organic reserve returns to the existing abiotic circuit");
    var tag = new net.minecraft.nbt.CompoundTag();
    e.addAdditionalSaveData(tag);
    var copy = ShoreContent.FAUNA.get(FaunaMorph.DEEP_SEA_CUCUMBER).get().create(l);
    copy.readAdditionalSaveData(tag);
    h.assertTrue(
        copy.defensiveGlow(), "reload preserves remaining defense without creating a new display");
    copy.discard();
    h.succeedWhen(
        () -> {
          h.assertTrue(
              e.ecologicalTime() >= com.taremon.shores.biology.AbyssalDefense.DURATION,
              "wait for actual simulation time, including preparation pauses");
          h.assertTrue(
              !e.defensiveGlow(),
              "bounded display returns to transparent quiet animal: age=" + e.ecologicalTime());
          Movement019GameTests.done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 60)
  public static void deepHagfishLargerBodyChecksIntermediateTurnsAndPlacement(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var l = h.getLevel();
    var normal = ShoreContent.FAUNA.get(FaunaMorph.HAGFISH).get().create(l);
    var deep = ShoreContent.FAUNA.get(FaunaMorph.DEEP_HAGFISH).get().create(l);
    normal.setPos(Vec3.atBottomCenterOf(a.pos));
    deep.setPos(normal.position());
    h.assertTrue(
        deep.getBoundingBox().getZsize() > normal.getBoundingBox().getZsize() * 1.5,
        "longer native anatomy has larger physical envelope");
    for (int y = 0; y < 3; y++)
      for (int z = -3; z <= 3; z++)
        l.setBlock(a.pos.offset(1, y, z), Blocks.STONE.defaultBlockState(), 2);
    deep.ecosystemId = a.id;
    deep.tickCount = 1;
    for (int i = 0; i < 48; i++) {
      deep.setYRot(deep.getYRot() + 19);
      h.assertTrue(
          l.noCollision(deep, deep.getBoundingBox().deflate(1e-6)),
          "deep-hag turn cannot insert body in terrain");
    }
    normal.discard();
    deep.discard();
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 80)
  public static void unattachedCnidarianOutsideAnchorStillFallsInAir(GameTestHelper h) {
    // External body remains in the GameTest server's already ticking chunks.
    var center = h.absolutePos(new BlockPos(32, 20, 32));
    var a = EcosystemData.get(h.getLevel()).add(center,
        new com.taremon.anchorlib.environment.AnchorGeometry(
            com.taremon.anchorlib.environment.AnchorShape.CUBE, 3, 1));
    a.simulationRate(0);
    var l = h.getLevel();
    var p = a.pos.offset(12, 0, 0);
    for (int x = -1; x <= 1; x++)
      for (int z = -1; z <= 1; z++) {
        l.setBlock(p.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
        for (int y = 0; y < 5; y++)
          l.setBlock(p.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
      }
    int chunkX = net.minecraft.core.SectionPos.blockToSectionCoord(p.getX()),
        chunkZ = net.minecraft.core.SectionPos.blockToSectionCoord(p.getZ());
    boolean alreadyForced =
        l.getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ));
    l.setChunkForced(chunkX, chunkZ, true);
    var e = ShoreContent.CNIDARIAN.get().create(l);
    e.setPos(Vec3.atBottomCenterOf(p).add(0, 3, 0));
    l.addFreshEntity(e);
    h.assertTrue(!a.contains(e.getX(), e.getY(), e.getZ()), "fixture outside every Anchor");
    h.succeedWhen(
        () -> {
          h.assertTrue(e.tickCount >= 20, "Forced chunk has delivered real entity ticks");
          h.assertTrue(
              e.getY() < p.getY() + .15,
              "unanchored unattached animal falls instead of freezing in air: " + e.position());
          if (!alreadyForced) l.setChunkForced(chunkX, chunkZ, false);
          e.discard();
          Movement019GameTests.done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 560)
  public static void largerDeepHagfishApproachesAndEatsRealCorpseThroughOrdinaryTicks(
      GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    // A finite suspended test pond needs walls. Otherwise vanilla water pushes
    // the corpse off its floor and it falls below the Anchor before the hagfish
    // can reach it; that tests an unreachable target, not successful feeding.
    for (int i = -9; i <= 9; i++)
      for (int y = -1; y <= 3; y++)
        for (var p :
            new BlockPos[] {
              a.pos.offset(-9, y, i),
              a.pos.offset(9, y, i),
              a.pos.offset(i, y, -9),
              a.pos.offset(i, y, 9)
            }) h.getLevel().setBlock(p, Blocks.STONE.defaultBlockState(), 2);
    var e =
        Movement019GameTests.fauna(
            h, a, FaunaMorph.DEEP_HAGFISH, Vec3.atBottomCenterOf(a.pos).add(0, 2.05, 0));
    Reef327GameTests.field(e, "hunger", .95);
    var corpse = Feeding019GameTests.corpse(h, a, e.position().add(0, 0, 2));
    double mass = corpse.mass();
    var start = e.position();
    Movement019GameTests.resume(h, a);
    h.runAfterDelay(
        480,
        () -> {
          h.assertTrue(
              e.position().distanceTo(start) > .1
                  && e.inspectFields().get("Food consumed").getAsDouble() > 0
                  && (!corpse.isAlive() || corpse.mass() < mass),
              "production perception, decision, propulsion and finite feeding all run: "
                  + e.inspectFields()
                  + " position="
                  + e.position()
                  + " corpse="
                  + corpse.getBoundingBox());
          Movement019GameTests.done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 80)
  public static void unsupportedGullFloatRestReleasesNoGravity(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var l = h.getLevel();
    for (int x = -3; x <= 3; x++)
      for (int z = -3; z <= 3; z++)
        for (int y = 0; y < 6; y++)
          l.setBlock(a.pos.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
    var g = ShoreContent.GULL.get().create(l);
    g.ecosystemId = a.id;
    g.setPos(Vec3.atBottomCenterOf(a.pos).add(0, 3, 0));
    l.addFreshEntity(g);
    Movement019GameTests.resume(h, a);
    h.succeedWhen(
        () -> {
          h.assertTrue(
              !a.paused() && a.clock.deltaUnits() > 0, "wait for an active simulation tick");
          g.state("FLOAT_REST", "saved surface rest after the water disappeared");
          g.travel(Vec3.ZERO);
          h.assertTrue(
              !g.isNoGravity() && !g.action().equals("FLOAT_REST"),
              "stale float rest must restore gravity immediately");
          g.discard();
          Movement019GameTests.done(h, a);
        });
  }
}
