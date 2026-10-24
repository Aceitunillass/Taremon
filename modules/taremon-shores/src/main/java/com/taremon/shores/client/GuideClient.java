package com.taremon.shores.client;

import com.google.gson.*;
import com.taremon.anchorlib.inspection.client.*;
import com.taremon.shores.guide.GuideCatalog;
import com.taremon.shores.guide.GuideNetwork;
import com.taremon.shores.network.InspectorNetwork;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

/** Lazy bounded article cache, cleared with the client world. */
public final class GuideClient {
  private static final Map<String, JsonObject> cache = new LinkedHashMap<>();
  private static final Map<String, Long> pending = new HashMap<>();
  public static boolean habitatEnabled;
  private static JsonObject habitat = new JsonObject();
  private static long habitatAt;
  private static JsonArray index = new JsonArray();
  private static Screen caller;
  private static final ArrayDeque<String> preload = new ArrayDeque<>();
  private static int preloadTotal, preloadDone;
  private static boolean preloadingStarted, texturesReady;

  public static double preloadProgress() {
    return preloadTotal == 0
        ? 0
        : Math.min(1, (preloadDone + (texturesReady ? 1 : 0)) / (double) (preloadTotal + 1));
  }

  public static void install() {
    GuideAccess.available = true;
    GuideAccess.open = GuideClient::open;
    GuideAccess.article = GuideClient::article;
    GuideAccess.preloadProgress = GuideClient::preloadProgress;
    GuideAccess.phenotypeAtlas =
        ResourceLocation.fromNamespaceAndPath(
            "taremon_shores", "textures/gui/guide/phenotypes.png");
    GuideAccess.atlas =
        ResourceLocation.fromNamespaceAndPath("taremon_shores", "textures/gui/guide/sprites.png");
    GuideNetwork.client = GuideClient::receive;
  }

  public static void open(String key) {
    var mc = Minecraft.getInstance();
    if (!(mc.screen instanceof FieldGuideScreen)) caller = mc.screen;
    mc.setScreen(
        new FieldGuideScreen(
            caller, () -> index, GuideClient::request, () -> InspectorScreen.send("ping"), key));
    var q = new JsonObject();
    q.addProperty("action", "guide_open");
    q.addProperty("key", key);
    PacketDistributor.sendToServer(new InspectorNetwork.Request(q.toString()));
  }

  private static void request(String key) {
    var q = new JsonObject();
    q.addProperty("key", key);
    q.addProperty("open", false);
    PacketDistributor.sendToServer(new GuideNetwork.Query(q.toString()));
  }

  private static JsonObject article(String key) {
    var value = cache.get(key);
    if (value != null) return value;
    var mc = Minecraft.getInstance();
    long now = mc.level == null ? 0 : mc.level.getGameTime();
    if (now - pending.getOrDefault(key, -100L) >= 40) {
      pending.put(key, now);
      request(key);
    }
    return new JsonObject();
  }

  private static void receive(JsonObject q) {
    if (q.has("habitat")) {
      habitat = q.getAsJsonObject("habitat");
      var mc = Minecraft.getInstance();
      habitatAt = mc.level == null ? 0 : mc.level.getGameTime();
      return;
    }
    if (q.has("index")) index = q.getAsJsonArray("index");
    if (!q.has("entry")) return;
    var a = q.getAsJsonObject("entry");
    String key = a.has("key") ? a.get("key").getAsString() : "";
    cache.put(key, a);
    pending.remove(key);
    while (cache.size() > 320) cache.remove(cache.keySet().iterator().next());
    if (q.has("open") && q.get("open").getAsBoolean()) {
      var mc = Minecraft.getInstance();
      if (mc.screen instanceof FieldGuideScreen) return;
      else
        mc.setScreen(
            new FieldGuideScreen(
                caller,
                () -> index,
                GuideClient::request,
                () -> InspectorScreen.send("ping"),
                key));
    }
  }

  public static void tick() {
    var mc = Minecraft.getInstance();
    warmReferences();
    if (!habitatEnabled
        || mc.level == null
        || mc.player == null
        || mc.screen != null
        || mc.level.getGameTime() % 20 != 0
        || !held()) return;
    var target = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(3));
    if (mc.hitResult != null
        && mc.hitResult.getLocation().distanceToSqr(mc.player.getEyePosition()) <= 36)
      target = mc.hitResult.getLocation().add(mc.player.getLookAngle().scale(.15));
    var q = new JsonObject();
    q.addProperty("kind", "habitat");
    q.addProperty("x", target.x);
    q.addProperty("y", target.y);
    q.addProperty("z", target.z);
    PacketDistributor.sendToServer(new GuideNetwork.Query(q.toString()));
  }

  private static void warmReferences() {
    var mc = Minecraft.getInstance();
    if (mc.level == null || mc.player == null) return;
    if (!preloadingStarted) {
      preloadingStarted = true;
      index = GuideCatalog.index();
      preload.addAll(GuideCatalog.ENTRIES.keySet());
      preload.addAll(GuideCatalog.TERMS.keySet());
      preloadTotal = preload.size();
    }
    long budget = System.nanoTime() + 1_500_000;
    for (int i = 0; i < 4 && !preload.isEmpty() && System.nanoTime() < budget; i++) {
      String key = preload.removeFirst();
      cache.putIfAbsent(key, GuideCatalog.article(key, Set.of()));
      preloadDone++;
    }
    if (preload.isEmpty() && !texturesReady) {
      mc.getTextureManager().getTexture(GuideAccess.atlas);
      mc.getTextureManager().getTexture(GuideAccess.phenotypeAtlas);
      texturesReady = true;
    }
  }

  private static boolean held() {
    var p = Minecraft.getInstance().player;
    return p != null
        && (p.getMainHandItem().is(com.taremon.shores.ShoreContent.FAUNA_INSPECTOR.get())
            || p.getOffhandItem().is(com.taremon.shores.ShoreContent.FAUNA_INSPECTOR.get()));
  }

  public static void hud(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) {
    var mc = Minecraft.getInstance();
    if (!habitatEnabled
        || mc.options.hideGui
        || mc.level == null
        || mc.screen != null
        || !held()
        || mc.level.getGameTime() - habitatAt > 50
        || !habitat.has("matches")) return;
    var g = event.getGuiGraphics();
    int w = Math.min(320, mc.getWindow().getGuiScaledWidth() - 16),
        x = (mc.getWindow().getGuiScaledWidth() - w) / 2,
        y = mc.getWindow().getGuiScaledHeight() / 2 + 20;
    g.fill(x, y, x + w, y + 72, 0xb8102c32);
    g.drawString(
        mc.font, habitat.get("status").getAsString(), x + 5, y + 5, InspectionTheme.GOLD, false);
    int i = 0;
    var visible = new java.util.ArrayList<JsonObject>();
    for (var row : habitat.getAsJsonArray("matches")) {
      if (visible.size() >= 12) break;
      visible.add(row.getAsJsonObject());
    }
    if (habitat.has("unassessed"))
      for (var row : habitat.getAsJsonArray("unassessed")) {
        if (visible.size() >= 12) break;
        visible.add(row.getAsJsonObject());
      }
    for (var r : visible) {
      int size = Math.min(25, (w - 12) / 12), px = x + 5 + i * (size + 1);
      GuideAccess.sprite(g, r.get("sprite").getAsInt(), px, y + 18, size, true);
      String label =
          r.has("score")
              ? Integer.toString((int) Math.round(r.get("score").getAsDouble() * 100))
              : "?";
      g.drawString(mc.font, label, px, y + 44, InspectionTheme.MUTED, false);
      i++;
    }
    g.drawString(
        mc.font,
        mc.font.plainSubstrByWidth(
            habitat.has("note")
                ? habitat.get("note").getAsString()
                : "Adult baseline · ? incomplete · routes not assessed",
            w - 10),
        x + 5,
        y + 60,
        InspectionTheme.MUTED,
        false);
  }

  public static void clear() {
    habitatEnabled = false;
    habitat = new JsonObject();
    cache.clear();
    pending.clear();
    index = new JsonArray();
    caller = null;
    preload.clear();
    preloadTotal = preloadDone = 0;
    preloadingStarted = texturesReady = false;
  }
}
