package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.client.InspectorScreen;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.network.InspectorNetwork;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.effect.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Opt-in development smoke harness. Excluded from the release JAR. */
@EventBusSubscriber(modid = "taremon_shores", value = Dist.CLIENT)
public final class ClientSmokeTest {
  private static int ticks, startupTicks;
  private static UUID selected;
  private static final BlockPos CENTER = new BlockPos(1, -59, 1);

  @SubscribeEvent
  public static void setup(FMLClientSetupEvent e) {
    if (Boolean.getBoolean("taremon.smoke")) NeoForge.EVENT_BUS.addListener(ClientSmokeTest::tick);
  }

  private static void capture(String name) {
    var m = Minecraft.getInstance();
    Screenshot.grab(
        m.gameDirectory,
        name + ".png",
        m.getMainRenderTarget(),
        text -> System.out.println("SMOKE_SCREENSHOT " + name + " " + text.getString()));
  }

  private static void tick(ClientTickEvent.Post e) {
    var m = Minecraft.getInstance();
    if (m.level == null || m.player == null || m.getSingleplayerServer() == null) {
      startupTicks++;
      if (startupTicks == 200) {
        System.out.println(
            "SMOKE_WAITING_SCREEN " + (m.screen == null ? "none" : m.screen.getClass().getName()));
        capture("pre1_startup");
      }
      if (startupTicks > 2400)
        throw new IllegalStateException("Client smoke test did not enter its disposable world");
      return;
    }
    ticks++;
    if (ticks == 20) {
      m.options.guiScale().set(2);
      m.options.renderDistance().set(5);
      m.options.simulationDistance().set(5);
      m.options.pauseOnLostFocus = false;
      m.resizeDisplay();
      m.getSingleplayerServer()
          .execute(
              () -> {
                var server = m.getSingleplayerServer();
                var level = server.overworld();
                var data = EcosystemData.get(level);
                data.anchors.clear();
                for (var ent : level.getAllEntities())
                  if (ent instanceof ArticulatedBody || ent instanceof ShellEntity) ent.discard();
                for (int x = -10; x <= 12; x++)
                  for (int z = -12; z <= 10; z++) {
                    level.setBlock(new BlockPos(x, -60, z), Blocks.STONE.defaultBlockState(), 3);
                    for (int y = -59; y <= -57; y++)
                      level.setBlock(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState(), 3);
                  }
                level.setBlock(
                    CENTER,
                    ShoreContent.ANCHOR
                        .get()
                        .defaultBlockState()
                        .setValue(EcosystemAnchorBlock.WATERLOGGED, true),
                    3);
                var a = data.add(CENTER, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
                a.simulationRate(0);
                level.setDayTime(6000);
                int i = 0;
                for (ShoreMorph morph : ShoreMorph.values()) {
                  var c = ShoreContent.CREATURES.get(morph).get().create(level);
                  c.setPos(-4 + (i % 6) * 2, -59, (i / 6) * 3);
                  level.addFreshEntity(c);
                  c.ecosystemId = a.id;
                  data.register(c);
                  c.debugCreateShell();
                  if (c.shell() != null) c.shell().step(c.shell().total());
                  if (morph == ShoreMorph.OYSTER) c.setPearl(8400);
                  if (morph == ShoreMorph.RAZOR_LIMPET)
                    c.setState("FILTERING", "filter_cirri", "Smoke test");
                  if (morph == ShoreMorph.CHONKY_SHRIMP) selected = c.getUUID();
                  i++;
                }
                var p = server.getPlayerList().getPlayers().getFirst();
                p.setGameMode(GameType.CREATIVE);
                p.connection.teleport(1, -58, -6, 0, 14);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20000, 0));
                p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 20000, 0));
                p.getInventory().setItem(0, ShoreContent.ANCHOR_ITEM.get().getDefaultInstance());
                System.out.println("SMOKE_WORLD_READY");
              });
    }
    if (ticks == 120) {
      m.setScreen(null);
      capture("pre1_entities");
    }
    if (ticks == 150)
      m.getSingleplayerServer()
          .execute(
              () -> {
                var p = m.getSingleplayerServer().getPlayerList().getPlayers().getFirst();
                InspectorNetwork.open(p, CENTER);
              });
    if (ticks == 200) {
      if (!(m.screen instanceof InspectorScreen))
        throw new IllegalStateException("Inspector did not open from its server payload");
      capture("pre1_inspector_overview");
      JsonObject req = new JsonObject();
      req.addProperty("action", "select");
      req.addProperty("selected", selected.toString());
      PacketDistributor.sendToServer(new InspectorNetwork.Request(req.toString()));
    }
    if (ticks == 240) {
      if (!InspectorScreen.snapshot.has("selected"))
        throw new IllegalStateException("Inspector selection not synchronized");
      try {
        var field = InspectorScreen.class.getDeclaredField("tab");
        field.setAccessible(true);
        field.set(m.screen, "Individuals");
        var method = Screen.class.getDeclaredMethod("rebuildWidgets");
        method.setAccessible(true);
        method.invoke(m.screen);
      } catch (Exception error) {
        throw new RuntimeException(error);
      }
    }
    if (ticks == 280) capture("pre1_inspector_individual");
    if (ticks == 300) {
      InspectorScreen.send("happiness");
      m.screen.onClose();
    }
    if (ticks == 340) {
      System.out.println("SMOKE_CLIENT_SUCCESS");
      m.stop();
    }
  }
}
