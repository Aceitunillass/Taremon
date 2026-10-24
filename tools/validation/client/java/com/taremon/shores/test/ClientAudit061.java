package com.taremon.shores.test;

import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.tags.FluidTags;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import com.taremon.anchorlib.biology.organism.DecisionAgent;
import org.lwjgl.opengl.GL11;

@EventBusSubscriber(modid = "taremon_shores", value = Dist.CLIENT)
public final class ClientAudit061 {
  private static int ticks, waiting;
  private static net.minecraft.world.phys.Vec3 initial;
  private static volatile BlockPos deep, shallow;
  private static final java.util.Map<java.util.UUID, net.minecraft.world.phys.Vec3> previous =
      new java.util.HashMap<>();

  @SubscribeEvent
  public static void tick(ClientTickEvent.Post event) {
    if (!Boolean.getBoolean("taremon.clientAudit061")) return;
    var m = Minecraft.getInstance();
    if (m.level == null || m.player == null) {
      if (++waiting > 2400) {
        System.out.println("CLIENT_AUDIT_TIMEOUT " + m.screen);
        m.stop();
      }
      return;
    }
    ticks++;
    if (ticks == 5) initial = m.player.position();
    if (ticks == 5) {
      m.options.pauseOnLostFocus = false;
      m.options.renderDistance().set(5);
      m.options.simulationDistance().set(5);
      m.options.hideGui = true;
      m.setScreen(null);
    }
    if (ticks == 30) {
      var server = m.getSingleplayerServer();
      if (server != null)
        server.execute(
            () -> {
              var l = server.overworld();
              var a =
                  com.taremon.shores.ecology.EcosystemData.get(l).anchors.values().stream()
                      .findFirst()
                      .orElse(null);
              if (a == null) return;
              for (int x = -24; x <= 24; x += 2)
                for (int z = -24; z <= 24; z += 2)
                  for (int y = -34; y <= 32; y++) {
                    var p = a.pos.offset(x, y, z);
                    boolean wet = true;
                    for (var q :
                        java.util.List.of(
                            p, p.above(), p.above(2), p.north(), p.south(), p.east(), p.west()))
                      if (!l.getFluidState(q).is(FluidTags.WATER)) {
                        wet = false;
                        break;
                      }
                    if (wet) {
                      if (deep == null || p.getY() < deep.getY()) deep = p;
                      if (shallow == null || p.getY() > shallow.getY()) shallow = p;
                    }
                  }
              System.out.println("CLIENT_AUDIT_WATER deep=" + deep + " shallow=" + shallow);
            });
    }
    if (ticks == 250 || ticks == 500 || ticks == 750 || ticks == 1000) {
      int error = GL11.glGetError();
      Screenshot.grab(
          m.gameDirectory,
          "audit-" + ticks + ".png",
          m.getMainRenderTarget(),
          t -> System.out.println("CLIENT_AUDIT_SCREENSHOT " + t.getString()));
      System.out.println(
          "CLIENT_AUDIT tick="
              + ticks
              + " fps="
              + m.getFps()
              + " pos="
              + m.player.position()
              + " vanillaUnderwater="
              + m.player.isUnderWater()
              + " glError="
              + error);
      for (var v : com.taremon.shores.client.BiologyClient.VIEWS.values())
        System.out.println(
            "CLIENT_AUDIT_MESH rebuilt="
                + v.renderer.rebuiltPages
                + " reused="
                + v.renderer.reusedPages
                + " uploaded="
                + v.renderer.uploadedVertexBytes
                + " cells="
                + v.cells.size());
      var server = m.getSingleplayerServer();
      if (server != null)
        server.execute(
            () -> {
              var counts = new java.util.TreeMap<String, Integer>();
              int mobile = 0, moved = 0;
              double distance = 0;
              for (var entity : server.overworld().getAllEntities())
                if (entity instanceof DecisionAgent o) {
                  counts.merge(
                      o.morph().id() + ":" + o.decisionState().commitment.action(),
                      1,
                      Integer::sum);
                  if (o.mobile()) {
                    mobile++;
                    var old = previous.put(entity.getUUID(), entity.position());
                    if (old != null) {
                      double d = old.distanceTo(entity.position());
                      distance += d;
                      if (d > .05) moved++;
                    }
                  }
                }
              System.out.println("CLIENT_AUDIT_ACTIONS " + counts);
              System.out.println(
                  "CLIENT_AUDIT_MOTION mobile="
                      + mobile
                      + " moved="
                      + moved
                      + " sampledDistance="
                      + distance);
            });
    }
    if (ticks == 270 || ticks == 520) {
      var target = ticks == 270 ? deep : shallow;
      var server = m.getSingleplayerServer();
      if (target != null && server != null)
        server.execute(
            () -> {
              var p = server.getPlayerList().getPlayer(m.player.getUUID());
              if (p != null) {
                p.setGameMode(GameType.SPECTATOR);
                p.teleportTo(target.getX() + .5, target.getY() + .15, target.getZ() + .5);
                p.setYRot(0);
                p.setXRot(-5);
              }
            });
    }
    if (ticks == 770)
      m.reloadResourcePacks().thenRun(() -> System.out.println("CLIENT_AUDIT_RESOURCES_RELOADED"));
    if (ticks == 1050) {
      var server = m.getSingleplayerServer();
      server.execute(
          () -> {
            var p = server.getPlayerList().getPlayer(m.player.getUUID());
            var a =
                com.taremon.shores.ecology.EcosystemData.get(server.overworld())
                    .anchors
                    .values()
                    .iterator()
                    .next();
            p.setGameMode(GameType.CREATIVE);
            p.setItemInHand(
                net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.item.ItemStack(
                    com.taremon.shores.ShoreContent.FAUNA_INSPECTOR.get()));
            p.setItemInHand(
                net.minecraft.world.InteractionHand.OFF_HAND,
                net.minecraft.world.item.ItemStack.EMPTY);
            p.teleportTo(a.pos.getX() + .5, a.pos.getY() + 1, a.pos.getZ() + .5);
            com.taremon.shores.network.InspectorNetwork.open(p, a.pos);
          });
    }
    if (ticks == 1100) {
      m.setScreen(null);
      com.taremon.shores.client.ShoreOverlayClient.binding().select("temperature", "");
    }
    if (ticks == 1150) {
      var server = m.getSingleplayerServer();
      server.execute(
          () -> {
            var p = server.getPlayerList().getPlayer(m.player.getUUID());
            var a =
                com.taremon.shores.ecology.EcosystemData.get(server.overworld())
                    .anchors
                    .values()
                    .iterator()
                    .next();
            p.teleportTo(initial.x, initial.y, initial.z);
            var animal =
                com.taremon.shores.ShoreContent.CREATURES
                    .get(com.taremon.shores.ecology.ShoreMorph.CHONKY_SHRIMP)
                    .get()
                    .create(server.overworld());
            animal.ecosystemId = a.id;
            animal.setPos(initial.add(1, 0, 0));
            server.overworld().addFreshEntity(animal);
            a.participants.register(animal);
            com.taremon.shores.network.InspectorNetwork.openIndividual(p, animal);
          });
    }
    if (ticks == 1200) m.setScreen(null);
    if (ticks == 1350 || ticks == 1500 || ticks == 1600) {
      int phase = ticks;
      var server = m.getSingleplayerServer();
      server.execute(
          () -> {
            var p = server.getPlayerList().getPlayer(m.player.getUUID());
            p.setItemInHand(
                net.minecraft.world.InteractionHand.MAIN_HAND,
                phase == 1600
                    ? new net.minecraft.world.item.ItemStack(
                        com.taremon.shores.ShoreContent.FAUNA_INSPECTOR.get())
                    : net.minecraft.world.item.ItemStack.EMPTY);
            p.setItemInHand(
                net.minecraft.world.InteractionHand.OFF_HAND,
                phase == 1350
                    ? new net.minecraft.world.item.ItemStack(
                        com.taremon.shores.ShoreContent.FAUNA_INSPECTOR.get())
                    : net.minecraft.world.item.ItemStack.EMPTY);
          });
    }
    if (ticks == 1130 || ticks == 1300 || ticks == 1450 || ticks == 1550 || ticks == 1750) {
      var b = com.taremon.shores.client.ShoreOverlayClient.binding();
      System.out.println(
          "CLIENT_AUDIT_OVERLAY tick="
              + ticks
              + " active="
              + b.cache().selection().active()
              + " header="
              + (b.cache().header() != null)
              + " visible="
              + b.visible(m)
              + " faces="
              + b.renderer().stats.faces
              + " loaded="
              + b.cache().loadedPercent());
      Screenshot.grab(
          m.gameDirectory,
          "overlay-" + ticks + ".png",
          m.getMainRenderTarget(),
          t -> System.out.println("CLIENT_AUDIT_OVERLAY_CAPTURE " + t.getString()));
    }
    if (ticks == 1800) {
      var server = m.getSingleplayerServer();
      server.execute(
          () -> {
            var a =
                com.taremon.shores.ecology.EcosystemData.get(server.overworld())
                    .anchors
                    .values()
                    .iterator()
                    .next();
            int n = 0;
            double health = 0, minSalt = Double.POSITIVE_INFINITY, maxSalt = 0;
            for (var o : a.biology.organisms())
              if (o.kind == com.taremon.shores.biology.SessileOrganism.Kind.MACROALGAE) {
                n++;
                health += o.health;
                var c = a.biology.cached(o.cellKey);
                if (c != null) {
                  minSalt = Math.min(minSalt, c.salinity * 70);
                  maxSalt = Math.max(maxSalt, c.salinity * 70);
                }
              }
            System.out.println(
                "CLIENT_AUDIT_ALGAE count="
                    + n
                    + " healthSum="
                    + health
                    + " minPSU="
                    + minSalt
                    + " maxPSU="
                    + maxSalt);
          });
    }
    if (ticks == 1900) m.stop();
  }
}
