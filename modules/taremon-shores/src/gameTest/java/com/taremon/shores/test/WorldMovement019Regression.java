package com.taremon.shores.test;

import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.entity.*;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Opt-in functional replay on a disposable user-world copy. No client or benchmark. */
@EventBusSubscriber(modid = "taremon_shores")
public final class WorldMovement019Regression {
  private static int ticks;
  private static final Map<UUID, Vec3> initial = new HashMap<>();
  private static final Map<UUID, Double> travel = new HashMap<>();
  private static final Map<UUID, Vec3> last = new HashMap<>();

  @SubscribeEvent
  public static void started(ServerStartedEvent event) {
    if (!Boolean.getBoolean("taremon.movementReplay")) return;
    if (Boolean.getBoolean("taremon.replayFast"))
      event.getServer().tickRateManager().setTickRate(1000);
    var l = event.getServer().overworld();
    for (var a : EcosystemData.get(l).anchors.values())
      for (int x = -3; x <= 3; x++)
        for (int z = -3; z <= 3; z++)
          l.setChunkForced((a.pos.getX() >> 4) + x, (a.pos.getZ() >> 4) + z, true);
    System.out.println("REPLAY_START ordinary server ticks; unchanged saved animals");
  }

  @SubscribeEvent
  public static void post(ServerTickEvent.Post event) {
    if (!Boolean.getBoolean("taremon.movementReplay")) return;
    ticks++;
    var l = event.getServer().overworld();
    for (var e : l.getAllEntities())
      if (e instanceof BiologicalOrganism b && b.mobile()) {
        initial.putIfAbsent(e.getUUID(), e.position());
        var old = last.put(e.getUUID(), e.position());
        if (old != null) travel.merge(e.getUUID(), old.distanceTo(e.position()), Double::sum);
        if (ticks % 200 == 0) {
          var a = EcosystemData.get(l).anchors.get(b.anchorId());
          String field = "";
          if (a != null) {
            long k =
                a.grid(l.dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
            var c = a.biology.cached(k);
            var env = a.environment(l);
            var f = env.cached(k);
            field =
                " dt="
                    + a.clock.deltaUnits()
                    + " preparing="
                    + a.structure().preparing()
                    + " progress="
                    + a.structure().preparationProgress()
                    + " terrain="
                    + a.structure().status()
                    + " paused="
                    + a.paused()
                    + " cell="
                    + k
                    + " known="
                    + (c != null && c.known)
                    + " oxygen="
                    + (c != null && c.oxygenKnown)
                    + " temp="
                    + f.temperature()
                    + " moisture="
                    + f.moisture()
                    + " depth="
                    + env.depth(k, false)
                    + " metres="
                    + env.cachedWaterDepthMetres(k);
          }
          System.out.println(
              "REPLAY_ENTITY tick="
                  + ticks
                  + " type="
                  + e.getType().toShortString()
                  + " id="
                  + e.getUUID()
                  + " pos="
                  + e.position()
                  + " travel="
                  + travel.getOrDefault(e.getUUID(), 0.)
                  + " action="
                  + b.biologicalAction()
                  + field
                  + " details="
                  + (e instanceof MetabolicBody n
                      ? n.inspectFields()
                      : e instanceof ArticulatedBody c
                          ? c.movementDiagnostics()
                          : b.biologicalSuitability()));
        }
      }
    if (ticks >= 2400) {
      System.out.println(
          "REPLAY_END moved="
              + travel.values().stream().filter(d -> d > .2).count()
              + " mobile="
              + initial.size());
      event.getServer().halt(false);
    }
  }
}
