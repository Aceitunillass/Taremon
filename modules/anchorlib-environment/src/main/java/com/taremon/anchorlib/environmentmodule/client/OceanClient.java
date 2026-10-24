package com.taremon.anchorlib.environmentmodule.client;

import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environmentmodule.ocean.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.AABB;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import java.util.*;

/** At most 64 visible, world-anchored tracers, one batch. No particles/entities or simulated stocks. */
public final class OceanClient {
  private static final class Field {
    OceanNetwork.Frame frame;
    CellLayout3D layout;
    int[] tidal;
    long seen;
    final it.unimi.dsi.fastutil.ints.Int2ObjectMap<OceanNetwork.Sample> samples =
        new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();

    Field(OceanNetwork.Frame f) {
      layout = new CellLayout3D(3, f.anchor().getX(), f.anchor().getY(), f.anchor().getZ());
      tidal = new int[f.geometry().cellCount()];
    }

    OceanNetwork.Sample at(double x, double y, double z) {
      long k = layout.keyAt(x, y, z);
      int index = frame.geometry().index(k);
      if (index < 0) return null;
      var s = samples.get(index);
      if (s == null) return null;
      int X = (int) Math.floor(x) - (int) layout.minX(k),
          Y = (int) Math.floor(y) - (int) layout.minY(k),
          Z = (int) Math.floor(z) - (int) layout.minZ(k);
      return (s.water() & (1 << (Y * 9 + X * 3 + Z))) != 0 ? s : null;
    }
  }

  private static final class Trace {
    Field field;
    double x, y, z, px, py, pz;
    int age;

    Trace(Field f, double x, double y, double z) {
      field = f;
      this.x = px = x;
      this.y = py = y;
      this.z = pz = z;
    }
  }

  private static final Map<Long, Field> fields = new HashMap<>();
  private static final List<Trace> traces = new ArrayList<>(64);
  private static ByteBufferBuilder memory;
  private static VertexBuffer mesh;
  private static String dimension = "";
  private static long sequence;

  public static void receive(OceanNetwork.Frame p) {
    EnvironmentClient.prepareWorld();
    var mc = Minecraft.getInstance();
    if (mc.level == null || !mc.level.dimension().location().toString().equals(p.dimension()))
      return;
    if (!dimension.equals(p.dimension())) {
      clear();
      dimension = p.dimension();
    }
    long key = p.anchor().asLong();
    var f = fields.get(key);
    if (f == null || !f.frame.geometry().equals(p.geometry())) {
      f = new Field(p);
      fields.put(key, f);
    }
    boolean changed = f.frame == null || f.frame.topology() != p.topology();
    f.frame = p;
    f.seen = mc.level.getGameTime();
    f.samples.clear();
    for (var s : p.samples()) f.samples.put(s.index(), s);
    if (p.tidal().length > 0) {
      f.tidal = p.tidal().clone();
      if (changed) WaveRenderer.terrainRebuilt(mc.level, p.anchor());
    }
  }

  public static boolean tidal(long sun, int x, int y, int z) {
    for (var f : fields.values())
      if (f.frame.sun() == sun) {
        long k = f.layout.keyAt(x + .5, y + .5, z + .5);
        int index = f.frame.geometry().index(k);
        if (index < 0) return false;
        int bit =
            (y - (int) f.layout.minY(k)) * 9
                + (x - (int) f.layout.minX(k)) * 3
                + z
                - (int) f.layout.minZ(k);
        return (f.tidal[index] & (1 << bit)) != 0;
      }
    return false;
  }

  public static void clear() {
    // Serialize logical resets independently from GPU retirement during rendering.
    RenderResources.reset(OceanClient::clearNow);
  }

  private static void clearNow() {
    fields.clear();
    traces.clear();
    dimension = "";
    sequence = 0;
    releaseBuffers();
  }

  /** Resource reload retires graphics only; the server may send incremental tidal masks. */
  public static void resourcesReloaded() {
    RenderResources.reset(OceanClient::releaseBuffers);
  }

  private static void releaseBuffers() {
    if (mesh != null) {
      var retired = mesh;
      mesh = null;
      RenderResources.release(retired::close);
    }
    if (memory != null) {
      memory.close();
      memory = null;
    }
  }

  public static void tick() {
    var mc = Minecraft.getInstance();
    if (mc.level == null || mc.player == null) {
      clear();
      return;
    }
    if (!dimension.isEmpty() && !dimension.equals(mc.level.dimension().location().toString())) {
      clear();
      return;
    }
    long now = mc.level.getGameTime();
    fields.values().removeIf(f -> now - f.seen > 220);
    traces.removeIf(
        t -> {
          if (!fields.containsValue(t.field)) return true;
          var moon = LocalSkyController.environment(t.field.frame.sun());
          if (moon == null || !moon.moonInstalled()) return true;
          var s = t.field.at(t.x, t.y, t.z);
          if (s == null || mc.player.distanceToSqr(t.x, t.y, t.z) > 18 * 18) return true;
          t.px = t.x;
          t.py = t.y;
          t.pz = t.z;
          double speed = t.field.frame.speed();
          if (speed > 0) {
            t.x += s.x() * speed;
            t.y += s.y() * speed;
            t.z += s.z() * speed;
            t.age++;
          }
          return t.age > 100 || t.field.at(t.x, t.y, t.z) == null;
        });
    int budget = Minecraft.getInstance().getFps() < 30 ? 24 : 64;
    if (traces.size() > budget) traces.subList(budget, traces.size()).clear();
    for (var f : fields.values()) {
      var moon = LocalSkyController.environment(f.frame.sun());
      if (moon == null || !moon.moonInstalled() || f.frame.speed() <= 0) continue;
      for (var s : f.samples.values()) {
        if (traces.size() >= budget) return;
        if ((++sequence % 13) != 0) continue;
        double magnitude = Math.sqrt(s.x() * s.x() + s.y() * s.y() + s.z() * s.z());
        if (magnitude < .0002) continue;
        long seed =
            com.taremon.anchorlib.environmentmodule.sky.LocalLightning.mix(
                sequence ^ f.frame.anchor().asLong() ^ s.index());
        int bit = (int) Math.floorMod(seed, 27);
        if ((s.water() & (1 << bit)) == 0) continue;
        long k = f.frame.geometry().keyAtIndex(s.index());
        double x = f.layout.minX(k) + (bit / 3 % 3) + .25 + ((seed >>> 8) & 255) / 510.,
            y = f.layout.minY(k) + bit / 9 + .25 + ((seed >>> 16) & 255) / 510.,
            z = f.layout.minZ(k) + bit % 3 + .25 + ((seed >>> 24) & 255) / 510.;
        if (mc.player.distanceToSqr(x, y, z) > 14 * 14) continue;
        traces.add(new Trace(f, x, y, z));
      }
    }
  }

  private static final float[] quad = new float[12];

  public static void render(RenderLevelStageEvent e) {
    if (traces.isEmpty()) return;
    var mc = Minecraft.getInstance();
    if (mc.level == null) return;
    var eye = e.getCamera().getPosition();
    float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
    if (memory == null) memory = new ByteBufferBuilder(8192);
    if (mesh == null) mesh = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
    {
      var out =
          new BufferBuilder(memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
      int emitted = 0;
      for (var t : traces) {
        double x = t.px + (t.x - t.px) * partial,
            y = t.py + (t.y - t.py) * partial,
            z = t.pz + (t.z - t.pz) * partial;
        var s = t.field.at(x, y, z);
        if (s == null
            || !e.getFrustum().isVisible(new AABB(x - .4, y - .4, z - .4, x + .4, y + .4, z + .4)))
          continue;
        var pos = BlockPos.containing(x, y, z);
        if (!mc.level.hasChunkAt(pos)
            || !mc.level.getFluidState(pos).is(FluidTags.WATER)
            || !CurrentStreak.quad(
                quad, x - eye.x, y - eye.y, z - eye.z, s.x(), s.y(), s.z(), 0, 0, 0)) continue;
        int alpha =
            (int)
                (145 * Math.min(1, Math.max(0, (18 - Math.sqrt(eye.distanceToSqr(x, y, z))) / 4.)));
        for (int i = 0; i < 12; i += 3)
          out.addVertex(quad[i], quad[i + 1], quad[i + 2]).setColor(205, 231, 239, alpha);
        emitted++;
      }
      if (emitted == 0) {
        out.build();
        return;
      }
      RenderSystem.enableDepthTest();
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      RenderSystem.disableCull();
      RenderSystem.depthMask(false);
      RenderSystem.setShader(GameRenderer::getPositionColorShader);
      RenderSystem.setShaderColor(1, 1, 1, 1);
      try {
        mesh.bind();
        mesh.upload(out.buildOrThrow());
        mesh.drawWithShader(
            e.getModelViewMatrix(), e.getProjectionMatrix(), GameRenderer.getPositionColorShader());
      } finally {
        VertexBuffer.unbind();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
      }
    }
  }

  private OceanClient() {}
}
