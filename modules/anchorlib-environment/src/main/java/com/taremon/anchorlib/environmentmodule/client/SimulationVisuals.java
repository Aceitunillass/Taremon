package com.taremon.anchorlib.environmentmodule.client;

import com.taremon.anchorlib.environment.CellKey3D;
import com.taremon.anchorlib.environmentmodule.structure.StructureNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import java.util.*;

/** Bounded presentation state. No terrain reads, entity updates or simulation work in HUD/fog callbacks. */
public final class SimulationVisuals {
  private static final WaterVision vision = new WaterVision();

  public static float waterVision(float vanilla) {
    return vision.value(vanilla);
  }

  private static Object world;
  private static final Map<Long, Entry> entries = new LinkedHashMap<>();
  private static float darkness, previousDarkness, far = 1024, previousFar = 1024;
  private static long uiStart;

  // Retain stale tables: bulk optics arrive once per epoch. A heartbeat restores them after
  // pause/lag.
  // Only their use expires, measured in world ticks rather than wall-clock time.
  private static final class Entry {
    StructureNetwork.Progress progress;
    StructureNetwork.Optics optics;
    long seen, completed;
  }

  private static int tipIndex = -1, tipWidth = -1;
  private static java.util.List<net.minecraft.util.FormattedCharSequence> wrappedTip =
      java.util.List.of();
  private static final String[] TIPS = {
    "Did you know? Shore crabs can ride whales. Yeah, so cute!",
    "Whales use sounds to communicate with nearby whales.",
    "A hermit crab carries a real shell it can leave behind.",
    "Different plankton morphs can share the same cell.",
    "Deep water becomes darker. Night Vision helps you explore."
  };

  private static void reset() {
    var mc = Minecraft.getInstance();
    if (world != mc.level) {
      entries.clear();
      vision.clear();
      darkness = previousDarkness = 0;
      far = previousFar = 1024;
      world = mc.level;
      uiStart = net.minecraft.Util.getMillis();
    }
  }

  public static void receive(StructureNetwork.Progress p) {
    reset();
    var mc = Minecraft.getInstance();
    if (mc.level == null || !p.dimension().equals(mc.level.dimension().location().toString()))
      return;
    if (!entries.containsKey(p.anchor().asLong()) && entries.size() >= 64)
      entries.remove(entries.keySet().iterator().next());
    var e = entries.computeIfAbsent(p.anchor().asLong(), k -> new Entry());
    boolean changed = e.progress == null || e.progress.epoch() != p.epoch();
    boolean finished = e.progress != null && e.progress.preparing() && !p.preparing();
    if (changed) {
      uiStart = net.minecraft.Util.getMillis();
      e.completed =
          p.preparing() || p.stage().equals("Simulation paused")
              ? 0
              : net.minecraft.Util.getMillis();
    } else if (finished)
      e.completed = p.stage().equals("Simulation paused") ? 0 : net.minecraft.Util.getMillis();
    e.progress = p;
    e.seen = mc.level.getGameTime();
  }

  public static void receive(StructureNetwork.Optics p) {
    reset();
    var mc = Minecraft.getInstance();
    if (mc.level == null || !p.dimension().equals(mc.level.dimension().location().toString()))
      return;
    var e = entries.get(p.anchor().asLong());
    if (e != null && e.progress.epoch() == p.epoch()) e.optics = p;
  }

  public static void tick(ClientTickEvent.Post ignored) {
    reset();
    var mc = Minecraft.getInstance();
    if (mc.level == null) return;
    if (mc.isPaused()) return;
    previousDarkness = darkness;
    previousFar = far;
    float targetDark = 0, targetFar = 1024;
    var mainCamera = mc.gameRenderer.getMainCamera();
    Vec3 camera = mainCamera.getPosition();
    boolean localWater = WaveRenderer.localWaterColumn(camera.x, camera.z);
    if (mc.player != null)
      vision.tick(
          localWater && mainCamera.getEntity() == mc.player,
          mainCamera.getFluidInCamera() == FogType.WATER,
          mc.player.getWaterVision(),
          mc.player.isSpectator());
    for (var e : entries.values())
      if (e.optics != null && mc.level.getGameTime() - e.seen <= 200) {
        var p = e.optics;
        var a = p.anchor();
        var g = p.geometry();
        if (!g.contains(a.getX(), a.getY(), a.getZ(), camera.x, camera.y, camera.z)) continue;
        long key =
            CellKey3D.pack(
                (int) Math.floor((camera.x - a.getX() + 1) / 3),
                (int) Math.floor((camera.y - a.getY() + 1) / 3),
                (int) Math.floor((camera.z - a.getZ() + 1) / 3));
        int i = g.index(key) * 2;
        if (i < 0) continue;
        if (!Float.isFinite(p.values()[i])
            && WaveRenderer.submerged(camera.x, camera.y, camera.z)) {
          int below = i - 2 * g.horizontalCount();
          if (below >= 0 && Float.isFinite(p.values()[below])) i = below;
          else if (below - 2 * g.horizontalCount() >= 0) i = below - 2 * g.horizontalCount();
        }
        if (!Float.isFinite(p.values()[i])) continue;
        double depth = Math.max(0, p.values()[i] - camera.y);
        targetDark = DepthOptics.darkness(depth, p.values()[i + 1]);
        targetFar = DepthOptics.far(depth);
        break;
      }
    darkness += (targetDark - darkness) * .2f;
    far += (targetFar - far) * .2f;
  }

  private static boolean active(FogType type) {
    var e = Minecraft.getInstance().gameRenderer.getMainCamera().getEntity();
    return type == FogType.WATER
        && !(e instanceof net.minecraft.world.entity.LivingEntity living
            && living.hasEffect(MobEffects.NIGHT_VISION));
  }

  public static void fog(ViewportEvent.RenderFog e) {
    if (!active(e.getType())) return;
    float partial = (float) e.getPartialTick();
    float limit = previousFar + (far - previousFar) * partial;
    if (limit < e.getFarPlaneDistance()) {
      e.setNearPlaneDistance(e.getNearPlaneDistance() * (limit / e.getFarPlaneDistance()));
      e.setFarPlaneDistance(limit);
      e.setCanceled(true);
    }
  }

  public static void color(ViewportEvent.ComputeFogColor e) {
    if (!active(e.getCamera().getFluidInCamera())) return;
    float t = (float) e.getPartialTick();
    float light = 1 - (previousDarkness + (darkness - previousDarkness) * t);
    e.setRed(e.getRed() * light);
    e.setGreen(e.getGreen() * light);
    e.setBlue(e.getBlue() * light);
  }

  public static void hud(RenderGuiEvent.Post event) {
    reset();
    var mc = Minecraft.getInstance();
    if (mc.player == null || mc.options.hideGui) return;
    long now = net.minecraft.Util.getMillis();
    double guideProgress=com.taremon.anchorlib.inspection.client.GuideAccess.preloadProgress.getAsDouble();
    boolean guidePreparing=guideProgress<1;
    Entry selected = null;
    double best = Double.POSITIVE_INFINITY;
    for (var e : entries.values()) {
      if (e.progress == null
          || mc.level.getGameTime() - e.seen > 200
          || !e.progress.preparing() && !guidePreparing && (e.completed == 0 || now - e.completed > 1400)) continue;
      double d = mc.player.distanceToSqr(Vec3.atCenterOf(e.progress.anchor()));
      if (d < best) {
        best = d;
        selected = e;
      }
    }
    if (selected == null) return;
    var p = selected.progress;
    var gui = event.getGuiGraphics();
    int width = Math.min(330, gui.guiWidth() - 24),
        x = (gui.guiWidth() - width) / 2,
        y = gui.guiHeight() / 2 + 28;
    float progress = Math.max(0, Math.min(1, Float.isFinite(p.fraction()) ? p.fraction() : 0));
    progress=(float)(.9*progress+.1*guideProgress);
    boolean preparing=p.preparing()||guidePreparing;
    int index = Math.floorMod((int) ((now - uiStart) / 5000), TIPS.length);
    if (index != tipIndex || width != tipWidth) {
      tipIndex = index;
      tipWidth = width;
      wrappedTip =
          mc.font.split(net.minecraft.network.chat.Component.literal(TIPS[index]), width - 16);
    }
    var tip = wrappedTip;
    int height = 64 + tip.size() * 10;
    gui.fill(x - 8, y - 8, x + width + 8, y + height, 0xdb101a26);
    gui.drawCenteredString(
        mc.font,
        preparing ? "Initializing simulation... please wait..." : "Simulation ready",
        gui.guiWidth() / 2,
        y,
        0xffe8f5ff);
    gui.fill(x, y + 18, x + width, y + 26, 0xff273c50);
    gui.fill(x + 1, y + 19, x + 1 + (int) ((width - 2) * progress), y + 25, 0xff4cd8ca);
    gui.drawCenteredString(
        mc.font,
        preparing ? (guidePreparing&&!p.preparing()?"Preparing field guide":p.stage())+" — "+(int)(progress*100)+"%" : "100%",
        gui.guiWidth() / 2,
        y + 32,
        0xffb9d3df);
    int line = 0;
    for (var text : tip)
      gui.drawString(mc.font, text, x + 8, y + 52 + 10 * line++, 0xffe6d4a2, false);
  }

  private SimulationVisuals() {}
}
