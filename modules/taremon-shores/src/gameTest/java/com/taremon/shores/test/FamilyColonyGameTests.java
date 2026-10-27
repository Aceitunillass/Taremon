package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.nbt.CompoundTag;
import java.util.*;

@GameTestHolder("taremon_family_qa")
@PrefixGameTestTemplate(false)
public final class FamilyColonyGameTests {
  private static void field(Object o, String name, Object value) {
    try {
      var f = o.getClass().getDeclaredField(name);
      f.setAccessible(true);
      f.set(o, value);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private static Object call(Object o, String name, Class<?>[] types, Object... args) {
    try {
      var m = o.getClass().getDeclaredMethod(name, types);
      m.setAccessible(true);
      return m.invoke(o, args);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -12; x <= 12; x++)
      for (int z = -12; z <= 12; z++)
        for (int y = -1; y <= 3; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z), (y == -1 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    return a;
  }

  private static FlightBody gull(GameTestHelper h, EcosystemData.Anchor a, double z) {
    var g = ShoreContent.GULL.get().create(h.getLevel());
    g.ecosystemId = a.id;
    g.genetics.set(Genome17.baseline());
    g.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + z);
    g.setNoAi(true);
    g.metabolism.reserve = 0;
    g.energy = 1000;
    g.hunger = 100;
    h.getLevel().addFreshEntity(g);
    a.participants.register(g);
    field(g, "habitat", new HabitatProfiles.Result(.7, "none", "test occupied habitat", Map.of()));
    return g;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var o : List.copyOf(a.participants.values()))
      if (o instanceof net.minecraft.world.entity.Entity e) e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void perceivedRelativesCreatePersistentSiteButDistantOrUnrelatedBirdsDoNot(
      GameTestHelper h) {
    var a = arena(h);
    var one = gull(h, a, .5);
    var two = gull(h, a, 2.5);
    var stranger = gull(h, a, 3.5);
    one.mother = two.mother = UUID.randomUUID();
    field(one, "localEntities", List.of(two, stranger));
    call(
        one,
        "updateFamilyColony",
        new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
        h.getLevel(),
        a);
    h.assertTrue(
        one.familyColony.site != null && one.familyColony.group.equals(two.familyColony.group),
        "Visible siblings establish shared meeting memory");
    h.assertTrue(stranger.familyColony.site == null, "Conspecific alone is not family");
    two.setPos(two.getX(), two.getY(), two.getZ() + 15);
    one.familyColony.contact(two.getUUID(), -1000);
    call(
        one,
        "updateFamilyColony",
        new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
        h.getLevel(),
        a);
    h.assertTrue(
        !one.familyColony.comfortable(one.position(), a.clock.now()),
        "Distant family grants no comfort through registry/UUID knowledge");
    var saved = one.saveWithoutId(new CompoundTag());
    var copy = ShoreContent.GULL.get().create(h.getLevel());
    copy.load(saved);
    h.assertTrue(
        copy.familyColony.group.equals(one.familyColony.group)
            && copy.familyColony.site.equals(one.familyColony.site),
        "Actual gull NBT preserves family memory");
    var doc =
        com.taremon.shores.inspection.ShoreWorkspace.section(
            h.getLevel(), a, one.getUUID(), false, "relations", 0, 0L, "", "", 1000L, List.of());
    h.assertTrue(
        doc.ui().toString().contains("Meeting site"),
        "Existing family inspector exposes meeting site and relationships");
    copy.discard();
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void reunionUsesUtilityAndPhysicalFlightWithoutCreatingMatter(GameTestHelper h) {
    var a = arena(h);
    var bird = gull(h, a, .5);
    var site = bird.position().add(6, 0, 0);
    bird.familyColony.found(bird.getUUID(), site, .7, 1, 0);
    double mass = bird.bodyMass + bird.metabolism.reserve;
    call(
        bird,
        "decide",
        new Class[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
        h.getLevel(),
        a);
    // Reproduce the scheduler boundary: acceptance is not physical execution.
    h.assertTrue(bird.decisionState().brain.pulses == 0,
        "Selecting a gull proposal does not run its body motor");
    field(bird, "nextDecision", 20L);
    a.clock.restore(2, 0);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    bird.tick();
    h.assertTrue(
        bird.biologicalDecision().evaluations().stream()
            .anyMatch(
                e -> e.candidate().action().equals("FAMILY_RETURN") && e.candidate().allowed()),
        "Family reunion participates in actual NormalizedUtility candidates");
    h.assertTrue(
        bird.biologicalIntent().equals("FAMILY_RETURN") && bird.flying(),
        "Selected reunion produces a real aerial destination, not teleport: " + bird.inspection());
    h.assertTrue(
        mass == bird.bodyMass + bird.metabolism.reserve,
        "Social decision creates no organic matter");
    h.assertTrue(bird.energy < 1000, "Starting travel/social activity pays energy");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void chonkySiblingsShareTerritoryAndSaveIndependently(GameTestHelper h) {
    var a = arena(h);
    var animals = new ArrayList<ArticulatedBody>();
    UUID mother = UUID.randomUUID();
    for (int i = 0; i < 2; i++) {
      var c = ShoreContent.CREATURES.get(ShoreMorph.CHONKY_SHRIMP).get().create(h.getLevel());
      c.ecosystemId = a.id;
      c.motherId = mother;
      c.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5 + i);
      c.setNoAi(true);
      h.getLevel().addFreshEntity(c);
      a.participants.register(c);
      field(
          c, "habitat", new HabitatProfiles.Result(.7, "none", "known occupied habitat", Map.of()));
      animals.add(c);
    }
    var first = animals.get(0);
    field(first, "localEntities", List.of(animals.get(1)));
    call(first, "updateFamilyColony", new Class[] {EcosystemData.Anchor.class, long.class}, a, 0L);
    h.assertTrue(
        first.relatedFamily(animals.get(1))
            && first.familyColony.group.equals(animals.get(1).familyColony.group)
            && first.familyColony.site != null,
        "Chonky family reuses territory center");
    var copy = ShoreContent.CREATURES.get(ShoreMorph.CHONKY_SHRIMP).get().create(h.getLevel());
    copy.load(first.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        copy.familyColony.group.equals(first.familyColony.group),
        "Chonky family survives entity NBT independently");
    copy.discard();
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 40)
  public static void gullPauseRegression(GameTestHelper h) {
    GullGameTests.gullPauseAndRespirationDoNotConsumeAquaticOxygen(h);
  }

  @GameTest(template = "empty", timeoutTicks = 2750)
  public static void dependentChicksAreNotAbandonedForFamilyMove(GameTestHelper h) {
    GullGameTests.survivingParentIncubatesTwoDistinctGroundBoundChicks(h);
  }
}
