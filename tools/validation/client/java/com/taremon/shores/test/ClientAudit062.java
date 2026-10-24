package com.taremon.shores.test;

import net.minecraft.client.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.world.level.GameType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.opengl.GL11;

@EventBusSubscriber(modid = "taremon_shores", value = Dist.CLIENT)
public final class ClientAudit062 {
  private static int ticks, waiting, cardWait, individualWait;

  @SubscribeEvent
  public static void tick(ClientTickEvent.Post event) throws Exception {
    if (!Boolean.getBoolean("taremon.clientAudit062")) return;
    var m = Minecraft.getInstance();
    if (m.level == null || m.player == null) {
      if (++waiting > 2400) m.stop();
      return;
    }
    ticks++;
    if (ticks == 1080
        && (!com.taremon.shores.client.InspectorScreen.snapshot.has("cards")
            || com.taremon.shores.client.InspectorScreen.snapshot.get("total").getAsInt() > 1000)
        && ++cardWait < 240) {
      ticks--;
      return;
    }
    if (ticks == 1160
        && !(m.screen instanceof com.taremon.shores.client.CreatureInspectorScreen)
        && ++individualWait < 240) {
      ticks--;
      return;
    }

    if (ticks == 5) {
      m.options.pauseOnLostFocus = false;
      m.options.hideGui = false;
      m.setScreen(null);
    }
    if (ticks == 900 || ticks == 1110) open(m, ticks == 1110);
    if (ticks == 1000 && m.screen != null)
      for (var widget : m.screen.children())
        if (widget instanceof Button b && b.getMessage().getString().equals("Bar charts")) {
          b.onPress();
          System.out.println("INSPECTOR_QA mode=bars");
          break;
        }
    if (ticks == 1050 && m.screen != null)
      System.out.println("INSPECTOR_QA drilldown=" + m.screen.mouseClicked(40, 242, 0));
    if (ticks == 1190) {
      m.options.guiScale().set(3);
      m.resizeDisplay();
    }
    if (ticks == 1260) {
      m.options.guiScale().set(2);
      m.resizeDisplay();
    }
    if (ticks == 1280) {
      m.setScreen(null);
      var server = m.getSingleplayerServer();
      server.execute(
          () -> {
            var l = server.overworld();
            var a =
                com.taremon.shores.ecology.EcosystemData.get(l).anchors.values().iterator().next();
            var p = server.getPlayerList().getPlayer(m.player.getUUID());
            var stack =
                new net.minecraft.world.item.ItemStack(
                    com.taremon.shores.ShoreContent.FIELD_CLOCK.get());
            com.taremon.shores.inspection.FieldClockItem.bind(stack, l, a);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
            p.teleportTo(a.pos.getX() + 160, a.pos.getY() + 4, a.pos.getZ());
          });
    }
    if (ticks == 1300) {
      var input =
          new net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered(
              0, m.options.keyAttack, net.minecraft.world.InteractionHand.MAIN_HAND);
      net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(input);
      System.out.println("INSPECTOR_QA clockLeftCancelled=" + input.isCanceled());
    }
    if (ticks == 1370 && m.screen != null)
      for (var widget : m.screen.children())
        if (widget instanceof Button b
            && b.getY() == 52
            && b.getMessage().getString().equals("History")) {
          b.onPress();
          System.out.println("INSPECTOR_QA weatherHistory=true");
          break;
        }
    if (ticks == 1440) {
      var server = m.getSingleplayerServer();
      server.execute(
          () -> {
            var p = server.getPlayerList().getPlayer(m.player.getUUID());
            com.taremon.shores.ShoreContent.FIELD_CLOCK
                .get()
                .use(server.overworld(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
          });
    }
    if (ticks == 1510) {
      var stack = m.player.getMainHandItem();
      var provider =
          net.minecraft.client.renderer.item.ItemProperties.getProperty(
              stack, net.minecraft.resources.ResourceLocation.withDefaultNamespace("time"));
      System.out.println(
          "INSPECTOR_QA clockFrame="
              + (provider == null ? "missing" : provider.call(stack, m.level, m.player, 0)));
    }
    if (ticks == 950
        || ticks == 1030
        || ticks == 1080
        || ticks == 1160
        || ticks == 1230
        || ticks == 1340
        || ticks == 1410
        || ticks == 1480) {
      int error = GL11.glGetError();
      System.out.println(
          "INSPECTOR_QA tick="
              + ticks
              + " screen="
              + (m.screen == null ? "none" : m.screen.getClass().getSimpleName())
              + " width="
              + m.getWindow().getGuiScaledWidth()
              + " height="
              + m.getWindow().getGuiScaledHeight()
              + " glError="
              + error
              + " fps="
              + m.getFps());
      if (m.screen instanceof com.taremon.anchorlib.inspection.client.InspectorWorkspaceScreen) {
        var method =
            com.taremon.anchorlib.inspection.client.InspectorWorkspaceScreen.class
                .getDeclaredMethod("data");
        method.setAccessible(true);
        var data = (com.google.gson.JsonObject) method.invoke(m.screen);
        System.out.println("INSPECTOR_QA document=" + data);
      }
      Screenshot.grab(
          m.gameDirectory,
          "inspector-" + ticks + ".png",
          m.getMainRenderTarget(),
          t -> System.out.println("INSPECTOR_QA_CAPTURE " + t.getString()));
    }
    if (ticks == 1550) {
      System.out.println("INSPECTOR_QA_COMPLETE");
      m.stop();
    }
  }

  private static void open(Minecraft m, boolean individual) {
    var server = m.getSingleplayerServer();
    server.execute(
        () -> {
          var l = server.overworld();
          var a =
              com.taremon.shores.ecology.EcosystemData.get(l).anchors.values().iterator().next();
          var p = server.getPlayerList().getPlayer(m.player.getUUID());
          p.setGameMode(GameType.CREATIVE);
          p.setItemInHand(
              net.minecraft.world.InteractionHand.MAIN_HAND,
              new net.minecraft.world.item.ItemStack(
                  com.taremon.shores.ShoreContent.FAUNA_INSPECTOR.get()));
          p.teleportTo(a.pos.getX() + .5, a.pos.getY() + 1, a.pos.getZ() + .5);
          if (individual) {
            var e = com.taremon.shores.ShoreContent.BORING_SPONGE.get().create(l);
            e.setPos(a.pos.getX() + 1.5, a.pos.getY() + 1, a.pos.getZ() + .5);
            l.addFreshEntity(e);
            e.initializeManual(a);
            e.cycle.stress = 1200;
            e.cycleStats(750, 600, 400);
            com.taremon.shores.network.InspectorNetwork.openSponge(p, e);
          } else com.taremon.shores.network.InspectorNetwork.open(p, a.pos);
        });
  }
}
