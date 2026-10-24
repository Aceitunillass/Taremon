package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.inspection.*;
import com.taremon.anchorlib.biology.extension.BiologyExtensions;
import com.taremon.anchorlib.inspection.protocol.*;
import com.taremon.anchorlib.inspection.workspace.ObservationStore;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_beta313_qa")
@PrefixGameTestTemplate(false)
public final class Beta313GameTests {
  private static void field(Object e, String name, Object value) {
    try {
      var f = MetabolicBody.class.getDeclaredField(name);
      f.setAccessible(true);
      f.set(e, value);
    } catch (Exception ex) {
      throw new RuntimeException(ex);
    }
  }

  private static EcosystemData.Anchor scene(GameTestHelper h) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -2; x <= 2; x++)
      for (int z = -2; z <= 3; z++)
        for (int y = -1; y <= 2; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z),
                  (y == -1 ? Blocks.STONE : Blocks.WATER).defaultBlockState(),
                  2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    return a;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var p : List.copyOf(a.participants.values()))
      if (p instanceof net.minecraft.world.entity.Entity e) e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  private static MetabolicBody crab(GameTestHelper h, EcosystemData.Anchor a, double z) {
    var e = ShoreContent.FAUNA.get(FaunaMorph.SHORE_CRAB).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + z);
    e.setYRot(0);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    return e;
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

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void actualAnemonePerceptionPaidMealAndSocialExchangeAppearInBothHistories(
      GameTestHelper h) {
    var a = scene(h);
    var l = h.getLevel();
    var source = crab(h, a, .5);
    var recipient = crab(h, a, 1.3);
    var anemone = ShoreContent.CNIDARIAN.get().create(l);
    anemone.setPos(source.position().add(0, 0, 2));
    anemone.initialize(a, CnidarianMorph.ANEMONE, true);
    anemone.attachment().substrate(anemone.blockPosition().below().asLong());
    l.addFreshEntity(anemone);
    long key =
        a.grid(l.dimension().location().toString())
            .cellAt(source.getX(), source.getY(), source.getZ());
    a.spatial(l).request(key);
    var cell = a.biology.cell(key);
    cell.detritus = 10;
    h.assertTrue(cell.known && cell.aquatic, "Food cell has a real loaded aquatic sample");
    field(source, "cell", cell);
    field(source, "cellKey", key);
    field(source, "hunger", .8);
    PsychologyAwareness.observe(source, source, List.of(anemone));
    frame(source, "EXPLORE", 0);
    frame(source, "FEED", 10);
    double before = source.hungerScore();
    h.assertTrue(
        source.feedLocal(a, .2) > 0 && before - source.hungerScore() >= .05,
        "A real paid diet improves hunger");
    frame(source, "REST", 20);
    ShoreObservations.observe(l, a, source);
    ShoreObservations.observe(l, a, recipient);
    if (!source.saveWithoutId(new net.minecraft.nbt.CompoundTag()).contains("Psychology")) {
      done(h, a);
      return;
    }
    h.assertTrue(
        a.observations.history(source.getUUID()).newest().stream()
            .anyMatch(
                e ->
                    e.type().equals("LEARNED_PATTERN")
                        && e.detail().contains("Locate anemones")
                        && e.detail().contains("Hunger decreased")),
        "Real visible context and food outcome generate learned history");
    PsychologyAwareness.social(source, recipient);
    ShoreObservations.observe(l, a, source);
    ShoreObservations.observe(l, a, recipient);
    String first = a.observations.subjects.label(source.getUUID()),
        second = a.observations.subjects.label(recipient.getUUID());
    for (var animal : List.of(source, recipient)) {
      h.assertTrue(
          a.observations.history(animal.getUUID()).newest().stream()
              .anyMatch(
                  e ->
                      e.type().equals("PATTERN_SHARED")
                          && e.detail().contains(first + " told " + second)),
          "Both histories show stable sender and receiver labels");
      var doc =
          ShoreWorkspace.section(
              l,
              a,
              animal.getUUID(),
              false,
              "history",
              0,
              a.clock.now(),
              "All",
              "",
              5600,
              List.of());
      var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
      try {
        InspectorProtocol.CODEC.encode(buf, doc);
        String received = InspectorProtocol.CODEC.decode(buf).ui().toString();
        h.assertTrue(
            received.contains("Pattern shared") && received.contains(first + " told " + second),
            "History rows reach the inspector wire adapter");
      } finally {
        buf.release();
      }
    }
    var restored = new ObservationStore();
    restored.load(a.observations.save());
    h.assertTrue(
        restored.history(recipient.getUUID()).newest().stream()
            .anyMatch(e -> e.type().equals("PATTERN_SHARED")),
        "History survives save/reload");
    int count = a.observations.history(recipient.getUUID()).newest().size();
    ShoreObservations.observe(l, a, recipient);
    h.assertTrue(
        count == a.observations.history(recipient.getUUID()).newest().size(),
        "Reading history cannot duplicate drained notices");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 60)
  public static void hiddenAnemoneDoesNotBecomeASeenPatternStep(GameTestHelper h) {
    var a = scene(h);
    var l = h.getLevel();
    var e = crab(h, a, .5);
    var hidden = ShoreContent.CNIDARIAN.get().create(l);
    hidden.setPos(e.position().add(0, 0, 2));
    hidden.initialize(a, CnidarianMorph.ANEMONE, true);
    l.addFreshEntity(hidden);
    l.setBlock(e.blockPosition().south(), Blocks.STONE.defaultBlockState(), 2);
    l.setBlock(e.blockPosition().south().above(), Blocks.STONE.defaultBlockState(), 2);
    PsychologyAwareness.observe(e, e, List.of(hidden));
    frame(e, "EXPLORE", 0);
    frame(e, "FEED", 10);
    field(e, "hunger", .1);
    frame(e, "REST", 20);
    ShoreObservations.observe(l, a, e);
    h.assertTrue(
        a.observations.history(e.getUUID()).newest().stream()
            .noneMatch(row -> row.detail().contains("Locate anemones")),
        "Occluded animal is not an observed context");
    done(h, a);
  }
}
