package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.audio.*;
import com.taremon.shores.audio.whale.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.environment.AnchorGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_whale_language_qa")
@PrefixGameTestTemplate(false)
public final class WhaleLanguageGameTests {
  private static void check(GameTestHelper h, boolean ok, String message) {
    if (!ok) System.err.println("WHALE_LANGUAGE_ASSERTION: " + message);
    h.assertTrue(ok, message);
  }

  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var l = h.getLevel();
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    var a = EcosystemData.get(l).add(p, AnchorGeometry.CUBE_75);
    check(h, a != null, "Actual 75-cube Anchor");
    a.simulationRate(0);
    for (int x = -4; x <= 4; x++)
      for (int z = -4; z <= 4; z++)
        for (int y = -1; y <= 4; y++)
          l.setBlock(p.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
    return a;
  }

  private static ForagingBody whale(GameTestHelper h, EcosystemData.Anchor a, int phenotype) {
    var e = (ForagingBody) ShoreContent.FAUNA.get(FaunaMorph.BLUE_WHALE).get().create(h.getLevel());
    e.ecosystemId = a.id;
    var v = Genome17.baseline().values();
    v[Genome17.Locus.PHENOTYPIC_VARIANT.ordinal()] = phenotype;
    e.genetics.set(new Genome17(v));
    e.setInvulnerable(true);
    e.setPos(a.pos.getX() + .5, a.pos.getY() + 1, a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    return e;
  }

  private static void finish(GameTestHelper h, EcosystemData.Anchor a) {
    for (var p : List.copyOf(a.participants.values()))
      if (p instanceof net.minecraft.world.entity.Entity e) e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    WhaleCoordinator.tick(h.getLevel());
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_whale_language_qa", timeoutTicks = 30)
  public static void actualWhaleVoiceIdentitySurvivesNbtWithoutNewGenome(GameTestHelper h) {
    var a = arena(h);
    var e = whale(h, a, 4);
    var before =
        WhaleVoice.of(e.genetics.genome().phenotype(), e.getUUID(), e.lifeHistory.development());
    var copy =
        (ForagingBody) ShoreContent.FAUNA.get(FaunaMorph.BLUE_WHALE).get().create(h.getLevel());
    copy.load(e.saveWithoutId(new CompoundTag()));
    check(
        h,
        before.equals(
            WhaleVoice.of(
                copy.genetics.genome().phenotype(),
                copy.getUUID(),
                copy.lifeHistory.development())),
        "Real entity save/reload keeps vocal identity");
    check(h, !WhaleCoordinator.valid(h.getLevel(), a, copy), "Unloaded NBT copy is not a speaker");
    e.born(e.genetics.genome(), UUID.randomUUID(), UUID.randomUUID(), 1);
    check(
        h,
        WhaleVoice.of(e.genetics.genome().phenotype(), e.getUUID(), 0).pitch() > before.pitch(),
        "Juvenile register, same own genotype");
    finish(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_whale_language_qa", timeoutTicks = 30)
  public static void scopeAndUnloadedChunksAreCheckedWithoutForcing(GameTestHelper h) {
    var a = arena(h);
    var e = whale(h, a, 1);
    check(h, WhaleCoordinator.valid(h.getLevel(), a, e), "Real loaded whale valid");
    var otherLevel = h.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
    if (otherLevel != null)
      check(h, !WhaleCoordinator.valid(otherLevel, a, e), "Other dimension rejected");
    e.ecosystemId = UUID.randomUUID();
    check(h, !WhaleCoordinator.valid(h.getLevel(), a, e), "Different Anchor rejected");
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + a.geometry.sideBlocks() + 10, a.pos.getY(), a.pos.getZ());
    check(h, !WhaleCoordinator.valid(h.getLevel(), a, e), "Effective geometry rejected");
    var far = new BlockPos(1000000, 60, 1000000);
    check(h, !h.getLevel().hasChunkAt(far), "Far chunk initially unloaded");
    e.setPos(far.getX(), far.getY(), far.getZ());
    WhaleCoordinator.tick(h.getLevel());
    check(
        h,
        !WhaleCoordinator.request(e) && !h.getLevel().hasChunkAt(far),
        "No request or tick forces far chunk");
    e.discard();
    finish(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_whale_language_qa", timeoutTicks = 60)
  public static void boundedRealPlannerCancelsPauseDeathAndAnchorRemoval(GameTestHelper h) {
    var a = arena(h);
    var all = new ArrayList<ForagingBody>();
    for (int i = 0; i < 20; i++) all.add(whale(h, a, i));
    h.runAfterDelay(
        3,
        () -> {
          a.clock.rate(2);
          for (var e : all) WhaleCoordinator.request(e);
          for (int i = 0; i < 1600; i++) WhaleCoordinator.tick(h.getLevel());
          for (var e : all) WhaleCoordinator.request(e);
          WhaleCoordinator.tick(h.getLevel());
          var s = WhaleCoordinator.diagnostics(h.getLevel(), a.id);
          check(h, s.queuedPlans() > 0 && s.queuedPlans() <= 8, "Real planner has a bounded queue");
          check(
              h,
              s.soundingWords() > 0 && s.soundingWords() <= 2,
              "At most two actual word envelopes");
          a.simulationRate(0);
          WhaleCoordinator.tick(h.getLevel());
          check(h, WhaleCoordinator.diagnostics(h.getLevel(), a.id).queuedPlans() == 0,
              "Pause cancels every planned word");
          for (var e : all)
            check(h, !WhaleCoordinator.request(e), "Pause gates direct SOCIAL_CALL too");

          // Rebuild the planner before testing death. Killing an arbitrary half cannot assert a
          // lower total: on a roster-refresh tick the survivors may immediately fill the queue.
          a.clock.rate(2);
          for (var e : all) WhaleCoordinator.request(e);
          for (int i = 0; i < 1600; i++) WhaleCoordinator.tick(h.getLevel());
          for (var e : all) WhaleCoordinator.request(e);
          WhaleCoordinator.tick(h.getLevel());
          check(h, WhaleCoordinator.diagnostics(h.getLevel(), a.id).queuedPlans() > 0,
              "Death scenario starts with real queued speech");
          for (var e : all) e.setHealth(0);
          WhaleCoordinator.tick(h.getLevel());
          check(h, WhaleCoordinator.diagnostics(h.getLevel(), a.id).queuedPlans() == 0,
              "Death cancels plans before entity removal");
          for (var e : all) e.discard();
          WhaleCoordinator.tick(h.getLevel());
          check(h, WhaleCoordinator.diagnostics(h.getLevel(), a.id).indexedWhales() == 0,
              "Death/removal evicts the loaded index");
          finish(h, a);
        });
  }

  @GameTest(template = "empty", templateNamespace = "taremon_whale_language_qa", timeoutTicks = 30)
  public static void allTwelveSyllablesUseTheRealSoundRegistry(GameTestHelper h) {
    check(h, ShoreSounds.ids().size() == 50, "38 original events and 12 syllables");
    for (String s : WhaleLanguage.UNITS)
      check(
          h,
          ShoreSounds.event("whale.syllable." + s.toLowerCase(Locale.ROOT)).getRange(1) == 105,
          "Fixed registered acoustic range");
    h.succeed();
  }
}
