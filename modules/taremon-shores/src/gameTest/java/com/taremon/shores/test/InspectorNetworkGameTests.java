package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.network.*;
import com.taremon.anchorlib.inspection.protocol.*;
import com.taremon.anchorlib.biology.inspection.*;
import com.taremon.anchorlib.biology.extension.BiologyExtensions;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import com.google.gson.*;
import java.util.*;

@GameTestHolder("taremon_inspector")
@PrefixGameTestTemplate(false)
public final class InspectorNetworkGameTests {
  @GameTest(template = "empty", timeoutTicks = 20)
  public static void realAnimalLazyInspectorCannotMutateAiOrGenome(GameTestHelper h) {
    var c = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
    c.setPos(h.absolutePos(new BlockPos(2, 2, 2)).getCenter());
    h.getLevel().addFreshEntity(c);
    var genome = c.genetics.genome();
    long decisions = c.decisionPasses, paths = c.pathfindingPasses;
    var saved = new net.minecraft.nbt.CompoundTag();
    c.decisionState().save(saved);
    var provider = new BiologicalInspectorProvider();
    var summary = BiologicalInspectorProvider.overview(c);
    h.assertTrue(
        !summary.has("genome") && !summary.has("utilityCandidates") && !summary.has("Psychology"),
        "Base contains no lazy heavy details");
    int max = 0;
    for (String section : provider.sections(c)) {
      var d =
          InspectorProtocol.prepare(provider.section(c, section, 0, h.getLevel().getGameTime()));
      int bytes = InspectorProtocol.bytes(d);
      max = Math.max(max, bytes);
      h.assertTrue(bytes <= InspectorProtocol.SECTION_HARD, "Real section bounded: " + section);
    }
    var after = new net.minecraft.nbt.CompoundTag();
    c.decisionState().save(after);
    h.assertTrue(
        saved.equals(after)
            && genome.equals(c.genetics.genome())
            && decisions == c.decisionPasses
            && paths == c.pathfindingPasses,
        "UI does not execute decisions, change failures or trigger routes");
    System.out.println("INSPECTOR_QA realAnimal sectionMaxBytes=" + max);
    c.discard();
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void anchorPopulationNextPageIsReachableAndGenomesStayLazy(GameTestHelper h) {
    var pos = h.absolutePos(new BlockPos(32, 20, 32));
    var a =
        EcosystemData.get(h.getLevel())
            .add(pos, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    var creatures = new ArrayList<ArticulatedBody>();
    for (int i = 0; i < 24; i++) {
      var c = ShoreContent.CREATURES.get(ShoreMorph.MUSSEL).get().create(h.getLevel());
      c.ecosystemId = a.id;
      c.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
      h.getLevel().addFreshEntity(c);
      a.participants.register(c);
      creatures.add(c);
    }
    var first =
        ShoreInspectorSections.section(h.getLevel(), a.id, a.id, 0, -1, "individuals", 0, 0, true);
    var second =
        ShoreInspectorSections.section(h.getLevel(), a.id, a.id, 0, -1, "individuals", 1, 0, true);
    h.assertTrue(first.hasNext() && !second.hasNext(), "16 + 8 reachable rows");
    h.assertTrue(
        first.ui().getAsJsonArray("individuals").size() == 16
            && second.ui().getAsJsonArray("individuals").size() == 8,
        "Semantic next page does not silently clamp all rows");
    h.assertTrue(
        !first.ui().toString().contains("genome")
            && InspectorProtocol.bytes(first) < InspectorProtocol.SECTION_TARGET,
        "Population rows don't construct individual Genome prose");
    for (var c : creatures) c.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), pos);
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void disconnectedOrUnloadedTargetsRemainSmallAndOptionalPsIsSafe(GameTestHelper h) {
    var id = UUID.randomUUID();
    var d =
        ShoreInspectorSections.section(
            h.getLevel(), UUID.randomUUID(), id, 0, -1, "genome", 0, 0, true);
    h.assertTrue(
        d.error().equals("INVALID_TARGET") && InspectorProtocol.bytes(d) < 256,
        "Unknown target safe envelope");
    h.assertTrue(BiologyExtensions.inspectorSections(id, 0).isEmpty(), "No empty or absent PS tab");
    h.assertTrue(
        BiologyExtensions.inspectorPage(id, 0, "psychology", 0).isEmpty(),
        "Optional PS absence has no hard dependency");
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void worstLegacyInspectorWithAllSystemsCannotOverflowNewProtocol(GameTestHelper h) {
    var c = ShoreContent.CREATURES.get(ShoreMorph.CHONKY_SHRIMP).get().create(h.getLevel());
    c.setPos(h.absolutePos(new BlockPos(2, 2, 2)).getCenter());
    h.getLevel().addFreshEntity(c);
    var candidates = new ArrayList<com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate>();
    for (int i = 0; i < 24; i++)
      candidates.add(
          new com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate(
              "FEED",
              "cell:" + i,
              com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
              .8,
              .8,
              .1,
              .1,
              .1,
              .1,
              0,
              true,
              ""));
    var decision =
        com.taremon.anchorlib.biology.ai.NormalizedUtility.choose(
            candidates, c.genetics.profile(), "", "");
    try {
      var field = ArticulatedBody.class.getDeclaredField("intentDecision");
      field.setAccessible(true);
      field.set(c, decision);
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
    for (int i = 0; i < 32; i++)
      c.decisionState()
          .failures
          .fail(new com.taremon.anchorlib.ai.TargetKey.CellTarget(i), 0, "blocked cached route");
    var population = new com.taremon.anchorlib.biology.genetics.PopulationGenetics(1);
    var tag = new net.minecraft.nbt.CompoundTag();
    var cohorts = new net.minecraft.nbt.ListTag();
    for (int i = 0; i < 32; i++) {
      var t = new net.minecraft.nbt.CompoundTag();
      t.put("Genome17", com.taremon.anchorlib.biology.genetics.Genome17.legacy(i).save());
      t.putDouble("Fraction", 1. / 32);
      cohorts.add(t);
    }
    tag.put("Cohorts", cohorts);
    population.load(tag);
    var legacy = com.taremon.anchorlib.biology.inspection.InspectorSnapshot.individual(c);
    legacy.add("populationGenetics", population.inspect());
    legacy.add("movement", c.movementDiagnostics());
    var history = new JsonArray();
    for (int i = 0; i < 80; i++) history.add("Historical reason " + i + " " + "x".repeat(4096));
    legacy.add("history", history);
    var memories = new JsonArray();
    for (int i = 0; i < 32; i++) {
      var row = new JsonObject();
      row.addProperty("experience", "FEED");
      row.addProperty("subject", "cell:" + i);
      row.addProperty("reason", "x".repeat(1024));
      memories.add(row);
    }
    legacy.add("Psychology", memories);
    int oldLength = legacy.toString().length();
    h.assertTrue(
        oldLength > 262144,
        "Real Genome/cohort/utility/history composition recreates old monolithic overflow");
    JsonObject base;
    try {
      var m = InspectorNetwork.class.getDeclaredMethod("creatureDetails", ArticulatedBody.class);
      m.setAccessible(true);
      base = (JsonObject) m.invoke(null, c);
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
    h.assertTrue(
        !base.has("genome") && !base.has("utilityCandidates") && !base.has("Psychology"),
        "Actual server base no heavy sections");
    var baseDoc = InspectorProtocol.document(c.getUUID(), "base", 0, 1, false, base);
    h.assertTrue(
        InspectorProtocol.bytes(baseDoc) < InspectorProtocol.BASE_TARGET,
        "Actual base below 16 KiB target");
    var provider = new BiologicalInspectorProvider();
    var first = provider.section(c, "utility", 0, 0);
    var second = provider.section(c, "utility", 1, 0);
    h.assertTrue(
        first.hasNext()
            && first.ui().getAsJsonArray("utilityCandidates").size() == 16
            && second.ui().getAsJsonArray("utilityCandidates").size() == 8,
        "24 real cached proposals delivered as 16/8");
    var failed = provider.section(c, "failures", 0, 0);
    h.assertTrue(
        failed.hasNext() && failed.ui().getAsJsonArray("failedTargets").size() == 16,
        "Failed target page capped at 16");
    int max = 0;
    for (var d :
        List.of(
            baseDoc,
            first,
            second,
            failed,
            PopulationGeneticsInspectorProvider.genome(c.getUUID(), population, 0),
            PopulationGeneticsInspectorProvider.genome(c.getUUID(), population, 1))) {
      max = Math.max(max, InspectorProtocol.bytes(d));
      h.assertTrue(
          InspectorProtocol.bytes(d) <= InspectorProtocol.SECTION_HARD,
          "Every new payload <=64 KiB");
      var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
      try {
        InspectorProtocol.CODEC.encode(wire, d);
        var received = InspectorProtocol.CODEC.decode(wire);
        h.assertTrue(
            received.error().isEmpty(), "Integrated logical encode/decode has no EncoderException");
      } finally {
        wire.release();
      }
    }
    System.out.println(
        "INSPECTOR_QA legacyChars="
            + oldLength
            + " baseBytes="
            + InspectorProtocol.bytes(baseDoc)
            + " maxSectionBytes="
            + max);
    c.discard();
    h.succeed();
  }
}
