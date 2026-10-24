package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.environment.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_boundary323_qa")
@PrefixGameTestTemplate(false)
public final class Boundary323GameTests {
  @GameTest(template = "empty", templateNamespace = "taremon_boundary323_qa", timeoutTicks = 80)
  public static void savedLegacyGullPositionCanObserveWithoutInventingOutsideCells(
      GameTestHelper h) {
    var l = h.getLevel();
    var a = EcosystemData.get(l).add(new BlockPos(74000, 3, 74000), AnchorGeometry.LEGACY);
    a.simulationRate(0);
    var gull = ShoreContent.GULL.get().create(l);
    gull.ecosystemId = a.id;
    gull.setPos(a.pos.getX() + 11.0002626273, 3.976656891, a.pos.getZ() + 29.2971598202);
    var genome = gull.genetics.genome();
    int cells = a.biology.cells().size();
    h.assertTrue(
        !a.grid(l.dimension().location().toString())
            .containsWorld(gull.getX(), gull.getY(), gull.getZ()),
        "actual crash position lies outside legacy footprint");
    PsychologyAwareness.observe(gull, gull, List.of());
    h.assertTrue(
        gull.genetics.genome().equals(genome) && a.biology.cells().size() == cells,
        "outside observer does not reset genome or create a foreign cell");
    var saved = gull.saveWithoutId(new net.minecraft.nbt.CompoundTag());
    var copy = ShoreContent.GULL.get().create(l);
    copy.load(saved);
    PsychologyAwareness.observe(copy, copy, List.of());
    h.assertTrue(
        copy.getUUID().equals(gull.getUUID()) && copy.genetics.genome().equals(genome),
        "entity reload retains identity/genome and safe perception");
    EcosystemData.get(l).remove(l, a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_boundary323_qa", timeoutTicks = 80)
  public static void escapedFaunaDropsStaleLocalAnchorBeforeSensing(GameTestHelper h) {
    var l = h.getLevel();
    var a =
        EcosystemData.get(l)
            .add(new BlockPos(74100, 120, 74000), new AnchorGeometry(AnchorShape.CUBE, 3, 1));
    a.simulationRate(0);
    var crab = ShoreContent.FAUNA.get(FaunaMorph.SHORE_CRAB).get().create(l);
    crab.ecosystemId = a.id;
    crab.setPos(a.pos.getX() + 8.5, a.pos.getY(), a.pos.getZ() + .5);
    l.getChunkAt(crab.blockPosition());
    var genome = crab.geneticState().genome();
    l.tickNonPassenger(crab);
    h.assertTrue(
        crab.ecosystemId == null && crab.geneticState().genome().equals(genome),
        "outside creature never senses resources through stale Anchor reference");
    EcosystemData.get(l).remove(l, a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_save323_qa", timeoutTicks = 1000)
  public static void suppliedWorldPauseThenX3PreservesGullAndKeepsServerRunning(GameTestHelper h) {
    var l = h.getLevel();
    var a =
        EcosystemData.get(l).anchors.values().stream()
            .filter(v -> v.pos.equals(new BlockPos(13, 3, -4)))
            .findFirst()
            .orElseThrow();
    a.simulationRate(0);
    for (int x = -2; x <= 3; x++) for (int z = -3; z <= 2; z++) l.setChunkForced(x, z, true);
    h.runAfterDelay(
        60,
        () -> {
          var gulls =
              l.getEntitiesOfClass(
                  FlightBody.class, new net.minecraft.world.phys.AABB(a.pos).inflate(80));
          h.assertTrue(!gulls.isEmpty(), "supplied save's real gull loaded");
          var gull = gulls.getFirst();
          var id = gull.getUUID();
          var genome = gull.genetics.genome();
          long time = a.clock.units();
          a.simulationRate(6);
          h.runAfterDelay(
              400,
              () -> {
                h.assertTrue(
                    !a.paused() && a.clock.rate() == 6 && a.clock.units() > time,
                    "actual paused save resumes at x3 and progresses");
                var restored = l.getEntity(id);
                h.assertTrue(
                    restored instanceof FlightBody g && g.genetics.genome().equals(genome),
                    "saved gull remains with original UUID/genome");
                System.out.println(
                    "SAVE323_X3_OK: real supplied save, 400 world ticks, clock advanced="
                        + (a.clock.units() - time));
                a.simulationRate(0);
                h.succeed();
              });
        });
  }
}
