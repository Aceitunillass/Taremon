package com.taremon.shores.test;

import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.reef.*;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opt-in replay of the supplied world COPY, excluded from production JARs. */
@EventBusSubscriber(modid = "taremon_shores")
public final class Kariba078Replay {
  private static int tick, activeTicks;
  private static final Map<UUID, Vec3> initial = new HashMap<>(), last = new HashMap<>();
  private static final Map<UUID, Double> travel = new HashMap<>();

  @SubscribeEvent
  public static void start(ServerStartedEvent event) {
    if (!Boolean.getBoolean("taremon.kariba078")) return;
    var l = event.getServer().overworld();
    event.getServer().tickRateManager().setTickRate(1000);
    for (var a : EcosystemData.get(l).anchors.values()) {
      int radius = (a.geometry().sideBlocks() + 31) / 32 + 1;
      for (int x = -radius; x <= radius; x++)
        for (int z = -radius; z <= radius; z++)
          l.setChunkForced((a.pos.getX() >> 4) + x, (a.pos.getZ() >> 4) + z, true);
    }
    for (var a : EcosystemData.get(l).anchors.values()) a.simulationRate(2);
    System.out.println("KARIBA078_START original save copy, all saved organisms retained");
  }

  @SubscribeEvent
  public static void tick(ServerTickEvent.Post event) {
    if (!Boolean.getBoolean("taremon.kariba078")) return;
    tick++;
    if (tick == 20)
      for (var a : EcosystemData.get(event.getServer().overworld()).anchors.values()) {
        a.simulationRate(2);
        System.out.println("KARIBA078_RESUME requested=" + a.structure().savedRate());
      }
    var l = event.getServer().overworld();
    for (var e : l.getAllEntities())
      if (e instanceof BiologicalOrganism b) {
        initial.putIfAbsent(e.getUUID(), e.position());
        var old = last.put(e.getUUID(), e.position());
        if (old != null) travel.merge(e.getUUID(), old.distanceTo(e.position()), Double::sum);
        if (tick == 1 || tick % 200 == 0)
          System.out.println(
              "KARIBA078_ENTITY tick="
                  + tick
                  + " id="
                  + e.getUUID()
                  + " type="
                  + e.getType().toShortString()
                  + " pos="
                  + e.position()
                  + " initial="
                  + initial.get(e.getUUID())
                  + " action="
                  + b.biologicalAction()
                  + " travel="
                  + travel.getOrDefault(e.getUUID(), 0.)
                  + (e instanceof ReefEchinodermEntity reef ? " baby=" + reef.baby() : ""));
      }
    if (tick % 200 == 0)
      for (var a : EcosystemData.get(l).anchors.values())
        System.out.println(
            "KARIBA078_CLOCK tick="
                + tick
                + " delta="
                + a.clock.deltaUnits()
                + " paused="
                + a.paused()
                + " progress="
                + a.structure().preparationProgress()
                + " status="
                + a.structure().status());
    if (EcosystemData.get(l).anchors.values().stream().anyMatch(a -> a.clock.deltaUnits() > 0))
      activeTicks++;
    if (activeTicks >= 400 || tick >= 5000) {
      System.out.println(
          "KARIBA078_END activeTicks="
              + activeTicks
              + " observed="
              + initial.size()
              + " moved="
              + travel.values().stream().filter(v -> v > .2).count());
      event.getServer().halt(false);
    }
  }
}
