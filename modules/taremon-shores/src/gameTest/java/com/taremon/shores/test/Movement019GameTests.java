package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.entity.*;
import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.core.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_movement019_qa")
@PrefixGameTestTemplate(false)
public final class Movement019GameTests {
  private static int serial;

  static EcosystemData.Anchor arena(GameTestHelper h) {
    var l = h.getLevel();
    var p = new BlockPos(88000 + 64 * serial++, 100, 88000);
    var a = EcosystemData.get(l).add(p, new AnchorGeometry(AnchorShape.CUBE, 3, 3));
    h.assertTrue(a != null, "isolated real Anchor");
    a.simulationRate(0);
    for (int cx = (p.getX() - 10) >> 4; cx <= (p.getX() + 10) >> 4; cx++)
      for (int cz = (p.getZ() - 10) >> 4; cz <= (p.getZ() + 10) >> 4; cz++) {
        l.setChunkForced(cx, cz, true);
        l.getChunk(cx, cz);
      }
    for (int x = -8; x <= 8; x++)
      for (int z = -8; z <= 8; z++) {
        l.setBlock(p.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
        for (int y = 0; y <= 2; y++)
          l.setBlock(p.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
      }
    return a;
  }

  static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (int cx = (a.pos.getX() - 10) >> 4; cx <= (a.pos.getX() + 10) >> 4; cx++)
      for (int cz = (a.pos.getZ() - 10) >> 4; cz <= (a.pos.getZ() + 10) >> 4; cz++)
        h.getLevel().setChunkForced(cx, cz, false);
    Reef327GameTests.done(h, a);
  }

  static void resume(GameTestHelper h, EcosystemData.Anchor a) {
    a.simulationRate(2);
    StaticGeometry321GameTests.readyFixture(a, h.getLevel());
    h.assertTrue(!a.paused(), "loaded real terrain resumes the existing simulation clock");
  }

  static MetabolicBody fauna(GameTestHelper h, EcosystemData.Anchor a, FaunaMorph morph, Vec3 at) {
    var e = ShoreContent.FAUNA.get(morph).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.geneticState().set(Genome17.baseline());
    e.setPos(at);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    return e;
  }

  static void surfaceExplorer(GameTestHelper h, FaunaMorph morph) {
    var a = arena(h);
    var e = ShoreContent.FAUNA.get(morph).get().create(h.getLevel());
    e.setUUID(
        UUID.nameUUIDFromBytes(
            ("surface-explorer-019-" + morph.name())
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    e.getRandom().setSeed(190050L + morph.ordinal());
    e.ecosystemId = a.id;
    e.geneticState().set(Genome17.baseline());
    e.setPos(Vec3.atBottomCenterOf(a.pos).add(0, 2.05, 0));
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    Reef327GameTests.field(e, "hunger", .05);
    var initial = e.position();
    resume(h, a);
    final double[] observedTravel = {0}, lastRoute = {0};
    // routeTravel is per-goal and resets on completion; sum its positive increments across goals.
    for (int when = 1; when <= 200; when++)
      h.runAfterDelay(
          when,
          () -> {
            double current = e.inspectFields().get("Route travel").getAsDouble();
            observedTravel[0] += current >= lastRoute[0] ? current - lastRoute[0] : current;
            lastRoute[0] = current;
          });
    h.runAfterDelay(
        200,
        () -> {
          h.assertTrue(e.isAlive() && !e.isNoAi(), "real live AI enabled " + morph);
          h.assertTrue(
              e.inspectFields().get("Sensor passes").getAsLong() > 4, "ordinary maintenance runs");
          h.assertTrue(
              observedTravel[0] > .2,
              "ordinary decisions actually propel the animal at the mixed water/air cell: "
                  + morph
                  + " total="
                  + observedTravel[0]
                  + " "
                  + e.inspectFields());
          h.assertTrue(
              !e.biologicalSuitability().get("limitingFactor").getAsString().equals("unavailable"),
              "surface habitat is known");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 240)
  public static void whaleExploresAtSurfaceDuringOrdinaryServerTicks(GameTestHelper h) {
    surfaceExplorer(h, FaunaMorph.BLUE_WHALE);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 240)
  public static void fishExploresAtSurfaceDuringOrdinaryServerTicks(GameTestHelper h) {
    surfaceExplorer(h, FaunaMorph.FORAGER_FISH);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 240)
  public static void zooidExploresAtSurfaceDuringOrdinaryServerTicks(GameTestHelper h) {
    surfaceExplorer(h, FaunaMorph.ZOOID_COPEPOD);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 560)
  public static void hungryHagfishApproachesAndEatsRealCorpseThroughOrdinaryTicks(
      GameTestHelper h) {
    var a = arena(h);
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
    var e = fauna(h, a, FaunaMorph.HAGFISH, Vec3.atBottomCenterOf(a.pos).add(0, 2.05, 0));
    Reef327GameTests.field(e, "hunger", .95);
    var corpse = Feeding019GameTests.corpse(h, a, e.position().add(0, 0, 2));
    double mass = corpse.mass();
    resume(h, a);
    h.runAfterDelay(
        480,
        () -> {
          h.assertTrue(
              e.inspectFields().get("Route travel").getAsDouble() > .1
                  && e.inspectFields().get("Food consumed").getAsDouble() > 0
                  && (!corpse.isAlive() || corpse.mass() < mass),
              "production perception, decision, propulsion and finite feeding all run: "
                  + e.inspectFields()
                  + " position="
                  + e.position()
                  + " corpse="
                  + corpse.getBoundingBox());
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 120)
  public static void allFourShrimpCheckTerrainAtEveryIntermediateTurn(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    for (int y = 0; y < 3; y++)
      for (int z = -4; z <= 4; z++)
        l.setBlock(a.pos.offset(1, y, z), Blocks.STONE.defaultBlockState(), 2);
    for (var m :
        new ShoreMorph[] {
          ShoreMorph.CHONKY_SHRIMP, ShoreMorph.MANTIS_SHRIMP, ShoreMorph.PRAWN, ShoreMorph.CRAYFISH
        }) {
      var e = ShoreContent.CREATURES.get(m).get().create(l);
      e.ecosystemId = a.id;
      e.setPos(Vec3.atBottomCenterOf(a.pos));
      e.setYRot(0);
      // Position the final native envelope one small gap from the wall. Pincer
      // width is morph-specific; an old fixed half-block gap can start inside it.
      e.setPos(e.getX() + a.pos.getX() + 1 - .02 - e.getBoundingBox().maxX, e.getY(), e.getZ());
      h.assertTrue(l.noCollision(e, e.getBoundingBox()), "initial body fits beside wall " + m);
      e.tickCount = 1;
      boolean limited = false;
      for (int turn = 0; turn < 120; turn++) {
        float requested = e.getYRot() + 17;
        e.setYRot(requested);
        limited |= Math.abs(net.minecraft.util.Mth.wrapDegrees(e.getYRot() - requested)) > .01;
        h.assertTrue(
            l.noCollision(e, e.getBoundingBox().deflate(1e-6)),
            "turn cannot insert the body in stone " + m + " yaw=" + e.getYRot());
      }
      h.assertTrue(
          limited, "near-wall sweep must actually reject at least one requested rotation " + m);
      e.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 60)
  public static void coastalEggChecksWholeLongBodyAgainstTheClickedWall(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    l.setBlock(a.pos.offset(0, 0, 1), Blocks.STONE.defaultBlockState(), 2);
    for (var m :
        new ShoreMorph[] {
          ShoreMorph.CHONKY_SHRIMP, ShoreMorph.MANTIS_SHRIMP, ShoreMorph.PRAWN, ShoreMorph.CRAYFISH
        }) {
      var e = ShoreContent.CREATURES.get(m).get().create(l);
      h.assertTrue(
          !CoastalSpawnEgg.place(l, e, Vec3.atBottomCenterOf(a.pos), 0),
          "egg refuses body that intersects the adjacent block " + m);
      e.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 60)
  public static void legacyEmbeddedShrimpCanRecoverWithoutRemovingBlocks(GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    var block = a.pos.offset(1, 0, 0);
    l.setBlock(block, Blocks.STONE.defaultBlockState(), 2);
    var e = ShoreContent.CREATURES.get(ShoreMorph.CHONKY_SHRIMP).get().create(l);
    e.ecosystemId = a.id;
    e.setPos(Vec3.atBottomCenterOf(a.pos).add(.3, 0, 0));
    e.setYRot(90);
    h.assertTrue(!l.noCollision(e, e.getBoundingBox()), "legacy overlap fixture");
    h.assertTrue(
        BodyClearance.recover(
            e, b -> a.contains(b.minX, b.minY, b.minZ) && a.contains(b.maxX, b.maxY, b.maxZ)),
        "short loaded escape from old overlap");
    h.assertTrue(
        l.noCollision(e, e.getBoundingBox().deflate(1e-6))
            && l.getBlockState(block).is(Blocks.STONE),
        "body escapes; stone retained");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 240)
  public static void establishedHermitCanFleeWithVanillaNavigationDuringServerTicks(
      GameTestHelper h) {
    var a = arena(h);
    var e = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.genetics.set(Genome17.baseline());
    e.setPos(Vec3.atBottomCenterOf(a.pos));
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    resume(h, a);
    final Vec3[] initial = {e.position()};
    h.runAfterDelay(
        40,
        () -> {
          initial[0] = e.position();
          var predator = net.minecraft.world.entity.EntityType.ZOMBIE.create(h.getLevel());
          predator.setPos(e.position().add(1, 0, 0));
          e.hurt(h.getLevel().damageSources().mobAttack(predator), .1f);
        });
    h.runAfterDelay(
        180,
        () -> {
          h.assertTrue(
              !e.isNoAi() && e.position().distanceTo(initial[0]) > .2,
              "ordinary flee/navigation moves the old guild: "
                  + e.state()
                  + " "
                  + e.movementDiagnostics());
          h.assertTrue(
              h.getLevel().noCollision(e, e.getBoundingBox().deflate(1e-6)),
              "old body remains outside blocks");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 240)
  public static void criticalHungerCannotCancelAnOldAnimalWhileItIsActuallyEating(
      GameTestHelper h) {
    var a = arena(h);
    var l = h.getLevel();
    var e = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(l);
    e.ecosystemId = a.id;
    e.genetics.set(Genome17.baseline());
    e.hunger = 1000;
    e.setPos(Vec3.atBottomCenterOf(a.pos));
    l.addFreshEntity(e);
    a.participants.register(e);
    long key = a.grid(l.dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    a.spatial(l).request(key);
    var c = a.biology.cell(key);
    c.detritus = 10;
    c.salinity = .5;
    c.known = c.oxygenKnown = c.aquatic = true;
    c.oxygen = 1;
    double reserve = e.metabolism.reserve;
    resume(h, a);
    h.runAfterDelay(
        180,
        () -> {
          h.assertTrue(
              e.metabolism.reserve > reserve && e.hunger < 1000,
              "ordinary feeding survives its own starvation guard: hunger="
                  + e.hunger
                  + " reserve="
                  + e.metabolism.reserve
                  + " state="
                  + e.state()
                  + " reason="
                  + e.reason);
          done(h, a);
        });
  }

  static void coastalExplores(GameTestHelper h, ShoreMorph morph) {
    var a = arena(h);
    var l = h.getLevel();
    var e = ShoreContent.CREATURES.get(morph).get().create(l);
    e.ecosystemId = a.id;
    e.genetics.set(Genome17.baseline());
    e.hunger = 40;
    e.setPos(Vec3.atBottomCenterOf(a.pos));
    l.addFreshEntity(e);
    a.participants.register(e);
    var initial = e.position();
    resume(h, a);
    h.runAfterDelay(
        220,
        () -> {
          h.assertTrue(
              e.isAlive() && !e.isNoAi() && initial.distanceTo(e.position()) > .15,
              "ordinary shrimp locomotion actually advances: "
                  + morph
                  + " "
                  + e.state()
                  + " "
                  + e.movementDiagnostics());
          h.assertTrue(
              l.noCollision(e, e.getBoundingBox().deflate(1e-6)), "body remains clear of terrain");
          done(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 260)
  public static void chonkyExploresWithOrdinaryNavigation(GameTestHelper h) {
    coastalExplores(h, ShoreMorph.CHONKY_SHRIMP);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 260)
  public static void mantisExploresWithOrdinaryNavigation(GameTestHelper h) {
    coastalExplores(h, ShoreMorph.MANTIS_SHRIMP);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 260)
  public static void prawnExploresWithOrdinaryNavigation(GameTestHelper h) {
    coastalExplores(h, ShoreMorph.PRAWN);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_coordinated019_qa", timeoutTicks = 260)
  public static void crayfishExploresWithOrdinaryNavigation(GameTestHelper h) {
    coastalExplores(h, ShoreMorph.CRAYFISH);
  }
}
