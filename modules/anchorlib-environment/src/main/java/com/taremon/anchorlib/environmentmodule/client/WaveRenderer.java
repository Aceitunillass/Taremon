package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.resources.ResourceLocation;
import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environmentmodule.sky.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import java.util.*;
import static com.taremon.anchorlib.environmentmodule.client.WaveGeometryEmitter.*;

/** One globally ordered VBO per Sun. Exact block byte caches and frame-local queries; no chunk forcing. */
public final class WaveRenderer {
  private static final class Surface {
    final int tiles;
    final int[] x, y, z, mask, waterY, color, light;
    final BlockPos[] positions;
    final long[] borders;
    final com.taremon.anchorlib.environment.AnchorGeometry geometry;
    final double originX, originY, originZ;
    final WaveGeometryEmitter.Origin origin;
    double viewX, viewY, viewZ, drawDistance = Double.POSITIVE_INFINITY;
    int cursor;
    final BitSet pendingSurvey = new BitSet();
    WaveAnchorBounds bounds;
    boolean visible = true;
    double lastTime, lastAmp, lastFade, lastTide;
    boolean haveInputs;
    final WaveGeometryCache cache = new WaveGeometryCache();
    final StreamedWaveMesh sparseMesh = new StreamedWaveMesh();
    boolean sparseReady;
    final CoastTopologyCache coast = new CoastTopologyCache();
    final it.unimi.dsi.fastutil.longs.Long2ObjectMap<BlockPos> columns =
        new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    WaveVisibilityBounds.Wet wet, envelope;
    double retainedTop = Double.NEGATIVE_INFINITY;
    final WaveQuadOrder quads = new WaveQuadOrder();
    final WavePhaseCache waves;
    final double[] phases;
    final double[] heights;
    final double[] edges;
    final double[] bases, joins;
    final int[] joinMasks;
    final long[] joinSignatures;
    final BitSet joinReady = new BitSet();
    boolean heightsReady;
    Map<BlockPos, Wash> lastDesired = Map.of();
    final Map<BlockPos, Wash> wash = new HashMap<>();
    double lastWashTime = Double.NaN;
    VertexBuffer mesh;
    long meshSignature = Long.MIN_VALUE;
    com.mojang.blaze3d.vertex.MeshData.SortState sort;
    final com.taremon.anchorlib.overlay.client.StableQuadOrder order =
        new com.taremon.anchorlib.overlay.client.StableQuadOrder();

    Surface(LocalSkyProfile p) {
      waves = new WavePhaseCache(p.sunPosition());
      geometry = p.geometry();
      tiles = geometry.horizontalCount();
      x = new int[tiles];
      y = new int[tiles];
      z = new int[tiles];
      mask = new int[tiles];
      waterY = new int[tiles * 9];
      positions = new BlockPos[tiles * 9];
      color = new int[tiles * 9];
      light = new int[tiles * 9];
      borders = new long[tiles];
      phases = new double[tiles * 9 * 3];
      heights = new double[tiles * 9];
      edges = new double[tiles * 9];
      bases = new double[tiles * 9];
      joins = new double[tiles * 9 * 4];
      joinMasks = new int[tiles * 9];
      joinSignatures = new long[tiles * 9];
      pendingSurvey.set(0, tiles);
      originX = p.centerX();
      originY = BlockPos.of(p.sunPosition()).getY();
      originZ = p.centerZ();
      origin = new WaveGeometryEmitter.Origin(originX, originY, originZ);
    }

    void close() {
      if (mesh != null) {
        var retired = mesh;
        mesh = null;
        RenderResources.release(retired::close);
      }
      sparseMesh.close();
      coast.clear();
      cache.close();
      quads.clear();
      order.clear();
    }
  }

  private static final FrameWaveQueries queries = new FrameWaveQueries();
  private static net.minecraft.client.renderer.culling.Frustum frustum;
  private static final Map<Long, Surface> surfaces = new HashMap<>();

  private record Volume(double floor, double top, double x0, double x1, double z0, double z1) {
    Volume(double floor, double top) {
      this(
          floor,
          top,
          Double.NEGATIVE_INFINITY,
          Double.POSITIVE_INFINITY,
          Double.NEGATIVE_INFINITY,
          Double.POSITIVE_INFINITY);
    }
  }

  /** Per-frame draw, finalized in place after neighbours are known; no second foam record allocation. */
  private static final class WashDraw {
    final double floor, top;
    final int tint, light, wallMask, sourceIndex;
    boolean foam;
    long clipSignature;

    private WashDraw(double floor, double top, int tint, int light, int wallMask) {
      this(floor, top, tint, light, wallMask, -1);
    }

    private WashDraw(double floor, double top, int tint, int light, int wallMask, int sourceIndex) {
      this.floor = floor;
      this.top = top;
      this.tint = tint;
      this.light = light;
      this.wallMask = wallMask;
      this.sourceIndex = sourceIndex;
    }
  }

  private record Wash(
      double base, double height, double target, int tint, int light, int nx, int nz) {}

  private static final WaveMeshReadiness readiness = new WaveMeshReadiness();
  private static final it.unimi.dsi.fastutil.longs.LongSet activeWater =
      new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
  private static volatile it.unimi.dsi.fastutil.longs.LongSet replaced =
      it.unimi.dsi.fastutil.longs.LongSets.EMPTY_SET;
  private static it.unimi.dsi.fastutil.longs.Long2ObjectMap<Volume> volumes =
      it.unimi.dsi.fastutil.longs.Long2ObjectMaps.emptyMap();

  public static boolean replacesTop(BlockPos p) {
    return replaced.contains(p.asLong());
  }

  public static boolean localWaterColumn(double x, double z) {
    return volumes.containsKey(BlockPos.asLong((int) Math.floor(x), 0, (int) Math.floor(z)));
  }

  public static boolean submerged(double x, double y, double z) {
    var v = volumes.get(BlockPos.asLong((int) Math.floor(x), 0, (int) Math.floor(z)));
    return v != null && y >= v.floor && y < v.top && x >= v.x0 && x < v.x1 && z >= v.z0 && z < v.z1;
  }

  public static void tick() {
    long start = System.nanoTime();
    update(0, true);
    if (WaveDiagnostics.recording()) WaveDiagnostics.scanNs += System.nanoTime() - start;
  }

  private static void update(float partial, boolean probe) {
    var mc = Minecraft.getInstance();
    if (mc.level == null) {
      clear();
      return;
    }
    surfaces
        .entrySet()
        .removeIf(
            entry -> {
              if (LocalSkyController.environment(entry.getKey()) != null) return false;
              entry.getValue().close();
              queries.clear();
              return true;
            });
    var nextReplaced = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
    var nextVolumes = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<Volume>();
    if (!probe) queries.begin(mc.level, WaveDiagnostics.optimized);
    long fieldStart = System.nanoTime();
    for (var p : LocalSkyController.profiles()) {
      var e = LocalSkyController.environment(p.sunPosition());
      var bounds = WaveAnchorBounds.of(p, LocalSkyController.climateFor(p));
      if (bounds == null
          || e == null
          || e.fade(LocalSkyController.elapsed(partial)) < .001
          || mc.player == null
          || Math.hypot(p.centerX() - mc.player.getX(), p.centerZ() - mc.player.getZ())
              > Math.max(96, p.geometry().sideBlocks() * 1.2)) continue;
      var s = surfaces.get(p.sunPosition());
      if (s == null || !s.geometry.equals(p.geometry())) {
        if (s != null) s.close();
        s = new Surface(p);
        surfaces.put(p.sunPosition(), s);
      }
      s.bounds = bounds;
      boolean geometryPending = probe && !s.pendingSurvey.isEmpty();
      int probes = s.cursor == 0 ? s.tiles : 16;
      if (probe)
        for (int n = 0; n < probes; n++) {
          int i = s.pendingSurvey.nextSetBit(0);
          if (i < 0) break;
          s.pendingSurvey.clear(i);
          s.cursor++;
          long key = p.geometry().keyAtIndex(i);
          int x = (int) Math.floor(p.centerX() + 3 * CellKey3D.x(key)),
              z = (int) Math.floor(p.centerZ() + 3 * CellKey3D.z(key));
          int mask = 0;
          for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
              int bx = x + dx, bz = z + dz, bit = (dx + 1) * 3 + dz + 1, index = i * 9 + bit;
              var chunk =
                  mc.level
                      .getChunkSource()
                      .getChunkNow(Math.floorDiv(bx, 16), Math.floorDiv(bz, 16));
              if (chunk == null) continue;
              int y = WaveSurfaceLocator.find(chunk, s.bounds, bx, bz);
              if (y != WaveSurfaceLocator.NONE && OceanClient.tidal(p.sunPosition(), bx, y, bz)) {
                mask |= 1 << bit;
                s.waterY[index] = y;
                s.positions[index] = new BlockPos(bx, y, bz);
                s.edges[index] = WaveVisualShape.edgeWeight(s.bounds, bx, bz);
              }
            }
          s.mask[i] = mask;
          s.x[i] = x;
          s.z[i] = z;
          for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
              s.waves.phase(
                  x + dx + .5, z + dz + .5, s.phases, (i * 9 + (dx + 1) * 3 + dz + 1) * 3);
        }
      if (probe) {
        if (geometryPending) s.wet = WaveVisibilityBounds.wet(s.x, s.z, s.mask, s.waterY);
        continue;
      }
      double elapsed = LocalSkyController.elapsed(partial), time = e.clock(elapsed);
      var cameraForMesh = mc.gameRenderer.getMainCamera().getPosition();
      s.viewX = cameraForMesh.x;
      s.viewY = cameraForMesh.y;
      s.viewZ = cameraForMesh.z;
      s.drawDistance =
          mc.gameRenderer.getMainCamera().getFluidInCamera()
                  == net.minecraft.world.level.material.FogType.WATER
              ? RenderSystem.getShaderFogEnd()
              : Double.POSITIVE_INFINITY;
      var atlas = mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
      var still =
          WaveSprite.of(atlas.apply(ResourceLocation.withDefaultNamespace("block/water_still")));
      var flow =
          WaveSprite.of(atlas.apply(ResourceLocation.withDefaultNamespace("block/water_flow")));
      Map<BlockPos, Wash> desired =
          WaveDiagnostics.mode == WaveDiagnostics.Mode.PHYSICS_OFF && s.heightsReady
              ? s.lastDesired
              : new HashMap<>();
      var rendered = new HashMap<BlockPos, WashDraw>();
      s.columns.clear();
      double amp = e.waveAmplitude(elapsed), fade = e.fade(elapsed), tide = e.tide(elapsed);
      if (WaveDiagnostics.mode == WaveDiagnostics.Mode.PHYSICS_OFF && s.haveInputs) {
        time = s.lastTime;
        amp = s.lastAmp;
        fade = s.lastFade;
        tide = s.lastTide;
      } else {
        s.lastTime = time;
        s.lastAmp = amp;
        s.lastFade = fade;
        s.lastTide = tide;
        s.haveInputs = true;
      }
      s.coast.begin(queries.invalidations, s.bounds);
      s.envelope = s.wash.isEmpty() ? s.wet : WaveVisibilityBounds.union(s.envelope, s.wet);
      var swept = WaveVisibilityBounds.of(s.bounds, s.envelope, tide, amp, fade, s.retainedTop);
      boolean graphicsVisible =
          !WaveDiagnostics.optimized
              || frustum == null
              || swept != null && frustum.isVisible(swept);
      double retainedTop = Double.NEGATIVE_INFINITY;
      for (int i = 0; i < s.tiles; i++) {
        if (s.mask[i] == 0) continue;
        for (int dx = -1; dx <= 1; dx++)
          for (int dz = -1; dz <= 1; dz++) {
            int bit = (dx + 1) * 3 + dz + 1;
            if ((s.mask[i] & (1 << bit)) == 0) continue;
            int index = i * 9 + bit;
            var waterPos = s.positions[index];
            if (!s.bounds.contains(waterPos)) continue;
            if (!queries.loaded(waterPos) || !queries.fluid(waterPos).is(FluidTags.WATER)) continue;
            if (queries.fluid(waterPos.above()).is(FluidTags.WATER)) continue;
            var fluid = queries.fluid(waterPos);
            boolean draw =
                graphicsVisible
                    && WaveDrawBounds.visible(
                        s.viewX,
                        s.viewY,
                        s.viewZ,
                        waterPos.getX(),
                        waterPos.getZ(),
                        waterPos.getY() + 1,
                        waterPos.getY() + 3,
                        s.drawDistance);
            boolean tintReady = draw;
            if (draw) {
              s.color[index] =
                  net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions.of(
                          fluid)
                      .getTintColor(fluid, mc.level, waterPos);
              s.light[index] =
                  WaterVisualMaterial.light(
                      queries.light(waterPos), queries.light(waterPos.above()));
            }
            double x = s.x[i] + dx, z = s.z[i] + dz;
            if (!s.joinReady.get(index)) waterSurface(s, index, waterPos, fluid);
            double base = s.bases[index];
            if (!queries.lightReady(waterPos)) continue;
            long mathStart = WaveDiagnostics.recording() ? System.nanoTime() : 0;
            double height =
                WaveDiagnostics.mode == WaveDiagnostics.Mode.PHYSICS_OFF && s.heightsReady
                    ? s.heights[index]
                    : WaveDiagnostics.optimized
                        ? s.waves.height(s.phases, index * 3, time, amp)
                        : WaveModel.height(p.sunPosition(), x + .5, z + .5, time, amp);
            s.heights[index] = height;
            double crest = BlockyWaveGeometry.layer((tide + height) * fade * s.edges[index]),
                top =
                    Math.max(
                        base,
                        Math.min(
                            s.bounds.clipTop(base + crest),
                            queries.ceiling(waterPos.above(), base + crest)));
            if (mathStart != 0) WaveDiagnostics.mathNs += System.nanoTime() - mathStart;
            nextReplaced.add(waterPos.asLong());
            if (!replacementReady(mc, waterPos)) continue;
            column(
                nextVolumes,
                rendered,
                s.columns,
                waterPos,
                new Volume(waterPos.getY(), top),
                draw ? new WashDraw(base, top, s.color[index], s.light[index], 15, index) : null);
            retainedTop = Math.max(retainedTop, top);
            for (int side = 0; side < 4; side++) {
              int nx = side == 2 ? -1 : side == 3 ? 1 : 0, nz = side == 0 ? -1 : side == 1 ? 1 : 0;
              var adjacent = waterPos.offset(nx, 0, nz);
              if (WaveDiagnostics.mode != WaveDiagnostics.Mode.PHYSICS_OFF || !s.heightsReady)
                if (edge(mc, adjacent)) {
                  if (!tintReady) {
                    s.color[index] =
                        net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions
                            .of(fluid)
                            .getTintColor(fluid, mc.level, waterPos);
                    tintReady = true;
                  }
                  runup(
                      mc,
                      s.coast,
                      s.bounds,
                      desired,
                      waterPos,
                      side,
                      base,
                      crest,
                      s.color[index],
                      time,
                      tide,
                      amp,
                      fade * s.edges[index]);
                }
            }
          }
      }
      s.heightsReady = true;
      s.lastDesired = desired;
      double delta =
          Double.isNaN(s.lastWashTime) ? 0 : Math.max(0, Math.min(40, time - s.lastWashTime));
      s.lastWashTime = time;
      var keys = new HashSet<BlockPos>(s.wash.keySet());
      keys.addAll(desired.keySet());
      for (var front : keys) {
        var wanted = desired.get(front);
        var old = s.wash.get(front);
        double target = wanted == null ? 0 : wanted.target, current = old == null ? 0 : old.height;
        var style = wanted == null ? old : wanted;
        if (style == null) continue;
        double h = WaveWashMotion.relax(current, target, delta);
        if (h < .001 && target == 0) {
          s.wash.remove(front);
          continue;
        }
        s.wash.put(
            front, new Wash(style.base, h, target, style.tint, style.light, style.nx, style.nz));
        double shown = WaveWashMotion.pixel(h);
        if (shown <= 0
            || !s.bounds.contains(front)
            || !queries.loaded(front)
            || !queries.shape(front.above()).isEmpty()) continue;
        double x = front.getX(),
            z = front.getZ(),
            floor =
                WaveVisualShape.washFloor(
                    style.base, front.getY(), !queries.shape(front).isEmpty()),
            top = s.bounds.clipTop(WaveVisualShape.washTop(style.base, shown, floor));
        top = floor + WaveWashMotion.pixel(top - floor);
        if (top <= floor) continue;
        if (!queries.openColumn(BlockPos.containing(x, floor, z), top)) continue;
        boolean draw =
            graphicsVisible
                && WaveDrawBounds.visible(
                    s.viewX,
                    s.viewY,
                    s.viewZ,
                    front.getX(),
                    front.getZ(),
                    floor,
                    top,
                    s.drawDistance);
        int tint = style.tint,
            light =
                draw
                    ? WaterVisualMaterial.light(queries.light(front), queries.light(front.above()))
                    : 0;
        double x0 = x, x1 = x + 1, z0 = z, z1 = z + 1;
        column(
            nextVolumes,
            rendered,
            s.columns,
            front,
            new Volume(floor, top, x0, x1, z0, z1),
            draw ? new WashDraw(floor, top, tint, light, wallMask(mc, front)) : null);
        retainedTop = Math.max(retainedTop, top);
      }
      s.retainedTop = retainedTop;
      long signature = EnvironmentShaders.waves == null ? Double.doubleToLongBits(time) : 0;
      for (var entry : rendered.entrySet()) {
        var key = entry.getKey();
        var value = entry.getValue();
        boolean foam = foam(nextVolumes, s.wash, key, value);
        value.foam = foam;
        long joinSignature = value.sourceIndex < 0 ? 0 : s.joinSignatures[value.sourceIndex];
        long h =
            key.asLong()
                ^ Double.doubleToLongBits(value.floor)
                ^ Long.rotateLeft(Double.doubleToLongBits(value.top), 17)
                ^ ((long) value.tint << 24)
                ^ value.light
                ^ ((long) value.wallMask << 8)
                ^ (foam ? 0x27bc39486d5a7e91L : 0);
        for (int face = 0; face < 4; face++)
          if ((value.wallMask & (1 << face)) != 0) {
            int nx = face == 2 ? -1 : face == 3 ? 1 : 0, nz = face == 0 ? -1 : face == 1 ? 1 : 0;
            var neighbor = nextVolumes.get(BlockPos.asLong(key.getX() + nx, 0, key.getZ() + nz));
            if (neighbor != null) {
              h ^= Long.rotateLeft(Double.doubleToLongBits(neighbor.top), face * 9 + 3);
              joinSignature ^=
                  Long.rotateLeft(Double.doubleToLongBits(neighbor.floor), face * 13 + 7);
            } else joinSignature ^= Long.rotateLeft(0x53f9b18ce76a024dL, face * 13 + 7);
          }
        value.clipSignature = joinSignature;
        signature += (h ^ joinSignature) * 0x9e3779b97f4a7c15L;
      }
      signature ^=
          System.identityHashCode(still.identity())
              + (long) System.identityHashCode(flow.identity()) * 31
              + Float.floatToIntBits(mc.level.getShade(net.minecraft.core.Direction.UP, true));
      WaveDiagnostics.blocks += rendered.size();
      s.visible = !WaveDiagnostics.optimized || visible(rendered, s);
      WaveDiagnostics.fieldNs += System.nanoTime() - fieldStart;
      if (!s.visible) {
        WaveDiagnostics.culled++;
        fieldStart = System.nanoTime();
        continue;
      }
      if (WaveDiagnostics.mode == WaveDiagnostics.Mode.RENDER_OFF
          || WaveDiagnostics.mode == WaveDiagnostics.Mode.GEOMETRY_OFF
          || signature == s.meshSignature) {
        fieldStart = System.nanoTime();
        continue;
      }
      s.meshSignature = signature;
      WaveDiagnostics.rebuilds++;
      long geometryStart = System.nanoTime(),
          oldSortNs = WaveDiagnostics.sortNs,
          oldUploadNs = WaveDiagnostics.uploadNs;
      BufferBuilder original =
          WaveDiagnostics.optimized
              ? null
              : Tesselator.getInstance()
                  .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
      if (WaveDiagnostics.optimized) s.cache.begin();
      for (var entry : rendered.entrySet()) {
        var front = entry.getKey();
        var d = entry.getValue();
        double x = front.getX(), z = front.getZ();
        float red = WaterVisualMaterial.red(d.tint),
            green = WaterVisualMaterial.green(d.tint),
            blue = WaterVisualMaterial.blue(d.tint),
            alpha = WaterVisualMaterial.alpha(d.tint);
        boolean foam = d.foam;
        long joinSignature = d.clipSignature ^ queries.invalidations;
        float up = mc.level.getShade(net.minecraft.core.Direction.UP, true);
        double l0 = low(nextVolumes, front, d, 0),
            l1 = low(nextVolumes, front, d, 1),
            l2 = low(nextVolumes, front, d, 2),
            l3 = low(nextVolumes, front, d, 3);
        WaveGeometryCache.Slot slot =
            WaveDiagnostics.optimized
                ? s.cache.plan(
                    front,
                    d.floor,
                    d.top,
                    l0,
                    l1,
                    l2,
                    l3,
                    d.tint,
                    d.light,
                    d.wallMask,
                    foam,
                    up,
                    still,
                    flow,
                    time,
                    EnvironmentShaders.waves != null,
                    joinSignature)
                : null;
        if (slot != null && !slot.changed) continue;
        VertexConsumer b = slot == null ? original : slot;
        if (foam)
          foamTop(
              b,
              s.origin,
              still,
              x,
              d.top,
              z,
              red * up,
              green * up,
              blue * up,
              alpha,
              d.light,
              time,
              EnvironmentShaders.waves != null);
        else
          quad(
              b,
              s.origin,
              still,
              x,
              d.top,
              z,
              x + 1,
              d.top,
              z,
              x + 1,
              d.top,
              z + 1,
              x,
              d.top,
              z + 1,
              red * up,
              green * up,
              blue * up,
              alpha,
              d.light);
        // A single wall spans the former vanilla/wave join. Clip against physical neighbours
        // only when no rendered water column supplies their exact (possibly raised) height.
        for (int face = 0; face < 4; face++) {
          if ((d.wallMask & (1 << face)) == 0) continue;
          int nx = face == 2 ? -1 : face == 3 ? 1 : 0, nz = face == 0 ? -1 : face == 1 ? 1 : 0;
          var neighbor = nextVolumes.get(BlockPos.asLong(front.getX() + nx, 0, front.getZ() + nz));
          if (neighbor == null) {
            double floor = d.floor;
            var side = front.offset(nx, 0, nz);
            if (d.sourceIndex >= 0
                && queries.loaded(side)
                && queries.fluid(side).is(FluidTags.WATER)
                && !replaced.contains(side.asLong())) floor = front.getY();
            lowerWall(
                b,
                s.origin,
                still,
                flow,
                front,
                face,
                floor,
                d.top,
                d.top,
                red * up,
                green * up,
                blue * up,
                alpha,
                d.light,
                foam,
                time,
                EnvironmentShaders.waves != null);
          } else {
            if (neighbor.floor > d.floor + 1e-7)
              lowerWall(
                  b,
                  s.origin,
                  still,
                  flow,
                  front,
                  face,
                  d.floor,
                  Math.min(d.top, neighbor.floor),
                  d.top,
                  red * up,
                  green * up,
                  blue * up,
                  alpha,
                  d.light,
                  foam,
                  time,
                  EnvironmentShaders.waves != null);
            lowerWall(
                b,
                s.origin,
                still,
                flow,
                front,
                face,
                Math.max(d.floor, neighbor.top),
                d.top,
                d.top,
                red * up,
                green * up,
                blue * up,
                alpha,
                d.light,
                foam,
                time,
                EnvironmentShaders.waves != null);
          }
        }
      }
      var eye = mc.gameRenderer.getMainCamera().getPosition();
      MeshData data;
      if (WaveDiagnostics.optimized) {
        long sortStart = System.nanoTime();
        {
          var indices =
              s.cache.sparseIndices(
                  s.quads,
                  (float) (eye.x - s.originX),
                  (float) (eye.y - s.originY),
                  (float) (eye.z - s.originZ));
          WaveDiagnostics.sortNs += System.nanoTime() - sortStart;
          s.sparseReady = indices != null;
          if (indices != null) {
            long upload = System.nanoTime();
            s.sparseMesh.update(
                s.cache.sparseArena(),
                indices,
                s.cache.sparseType(),
                s.quads.count() * 6,
                s.cache.sparseIndexVersion());
            WaveDiagnostics.vertexBytes += s.sparseMesh.vertexBytes;
            WaveDiagnostics.indexBytes += s.sparseMesh.indexBytes;
            WaveDiagnostics.uploadNs += System.nanoTime() - upload;
          }
        }
        s.sort = null;
        WaveDiagnostics.regenerated += s.cache.regenerated;
        WaveDiagnostics.reused += s.cache.reused;
        WaveDiagnostics.geometryNs +=
            System.nanoTime()
                - geometryStart
                - (WaveDiagnostics.sortNs - oldSortNs)
                - (WaveDiagnostics.uploadNs - oldUploadNs);
        fieldStart = System.nanoTime();
        continue;
      } else data = original.build();
      WaveDiagnostics.geometryNs +=
          System.nanoTime() - geometryStart - (WaveDiagnostics.sortNs - oldSortNs);
      if (data == null) {
        if (s.mesh != null) {
          s.mesh.close();
          s.mesh = null;
        }
        fieldStart = System.nanoTime();
        continue;
      }

      if (s.mesh == null) s.mesh = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
      if (WaveDiagnostics.optimized) {
        WaveDiagnostics.vertexBytes += s.cache.vertexBytes;
        WaveDiagnostics.indexBytes += s.cache.indexBytes;
        long upload = System.nanoTime();
        s.mesh.bind();
        s.mesh.upload(data);
        VertexBuffer.unbind();
        WaveDiagnostics.uploadNs += System.nanoTime() - upload;
      } else
        try (var indices = new ByteBufferBuilder(65536)) {
          long sortStart = System.nanoTime();
          s.order.camera(
              (float) (eye.x - s.originX),
              (float) (eye.y - s.originY),
              (float) (eye.z - s.originZ));
          s.sort = data.sortQuads(indices, s.order);
          WaveDiagnostics.sortNs += System.nanoTime() - sortStart;
          WaveDiagnostics.vertexBytes += data.vertexBuffer().remaining();
          WaveDiagnostics.indexBytes +=
              data.indexBuffer() == null ? 0 : data.indexBuffer().remaining();
          long upload = System.nanoTime();
          s.mesh.bind();
          s.mesh.upload(data);
          VertexBuffer.unbind();
          WaveDiagnostics.uploadNs += System.nanoTime() - upload;
        }
      fieldStart = System.nanoTime();
    }
    if (probe) return;
    volumes = nextVolumes;
    if (!replaced.equals(nextReplaced)) {
      var oldReplaced = replaced;
      replaced = it.unimi.dsi.fastutil.longs.LongSets.unmodifiable(nextReplaced);
      var changed = new HashSet<Long>(oldReplaced);
      for (long block : nextReplaced) if (!changed.add(block)) changed.remove(block);
      activeWater.retainAll(nextReplaced);
      var sections = new HashSet<net.minecraft.core.SectionPos>();
      for (long block : changed) sections.add(net.minecraft.core.SectionPos.of(BlockPos.of(block)));
      for (var section : sections) {
        var render = section(mc, section.origin());
        if (render != null) readiness.request(section.asLong(), render.compiled.get());
        mc.levelRenderer.setSectionDirty(section.x(), section.y(), section.z());
      }
    }
    WaveDiagnostics.fieldNs += System.nanoTime() - fieldStart;
  }

  public static void terrainRebuilt(net.minecraft.world.level.Level world, BlockPos anchor) {
    if (Minecraft.getInstance().level != world) return;
    queries.clear();
    for (var surface : surfaces.values()) surface.coast.clear();
    for (var s : surfaces.values())
      if ((int) Math.floor(s.originX) == anchor.getX()
          && (int) Math.floor(s.originZ) == anchor.getZ()) {
        s.pendingSurvey.set(0, s.tiles);
        s.joinReady.clear();
        s.cursor = 0;
      }
    invalidateGeometry();
  }

  public static void terrainChanged(net.minecraft.world.level.Level world, BlockPos pos) {
    if (Minecraft.getInstance().level != world) return;
    queries.invalidate(pos);
    for (var s : surfaces.values())
      for (int i = 0; i < s.tiles; i++) {
        long key = s.geometry.keyAtIndex(i);
        int x = (int) Math.floor(s.originX + 3 * CellKey3D.x(key)),
            z = (int) Math.floor(s.originZ + 3 * CellKey3D.z(key));
        if (Math.abs(pos.getX() - x) <= 2 && Math.abs(pos.getZ() - z) <= 2) {
          s.pendingSurvey.set(i);
          s.joinReady.clear(i * 9, i * 9 + 9);
        }
      }
    invalidateGeometry();
  }

  public static void terrainChunk(net.minecraft.world.level.Level world, int cx, int cz) {
    if (Minecraft.getInstance().level != world) return;
    queries.chunk(cx, cz);
    for (var s : surfaces.values())
      for (int i = 0; i < s.tiles; i++) {
        long key = s.geometry.keyAtIndex(i);
        int x = (int) Math.floor(s.originX + 3 * CellKey3D.x(key)),
            z = (int) Math.floor(s.originZ + 3 * CellKey3D.z(key));
        if ((x - 2 >> 4) <= cx && (x + 2 >> 4) >= cx && (z - 2 >> 4) <= cz && (z + 2 >> 4) >= cz) {
          s.pendingSurvey.set(i);
          s.joinReady.clear(i * 9, i * 9 + 9);
        }
      }
    invalidateGeometry();
  }

  public static String structuralStatus() {
    long pending = 0;
    for (var s : surfaces.values()) pending += s.pendingSurvey.cardinality();
    return "cached states="
        + queries.cachedPositions()
        + ", structural reads="
        + queries.structuralReads
        + ", invalidations="
        + queries.invalidations
        + ", pending columns="
        + pending;
  }

  public static void invalidateGeometry() {
    for (var s : surfaces.values()) {
      s.meshSignature = Long.MIN_VALUE;
    }
  }

  private static boolean visible(Map<BlockPos, WashDraw> rendered, Surface surface) {
    if (frustum == null) return true;
    if (rendered.isEmpty()) return false;
    double x = Double.POSITIVE_INFINITY, y = x, z = x, X = Double.NEGATIVE_INFINITY, Y = X, Z = X;
    for (var entry : rendered.entrySet()) {
      var p = entry.getKey();
      var d = entry.getValue();
      x = Math.min(x, p.getX());
      y = Math.min(y, d.sourceIndex < 0 ? d.floor : surface.waterY[d.sourceIndex]);
      z = Math.min(z, p.getZ());
      X = Math.max(X, p.getX() + 1);
      Y = Math.max(Y, d.top);
      Z = Math.max(Z, p.getZ() + 1);
    }
    return frustum.isVisible(
        new net.minecraft.world.phys.AABB(
            x - 1e-4, y - 1e-4, z - 1e-4, X + 1e-4, Y + 1e-4, Z + 1e-4));
  }

  /** Compose overlapping visual contributions before sorting/upload: one surface and one consistent neighbour height per X/Z. */
  private static void column(
      it.unimi.dsi.fastutil.longs.Long2ObjectMap<Volume> volumes,
      Map<BlockPos, WashDraw> rendered,
      it.unimi.dsi.fastutil.longs.Long2ObjectMap<BlockPos> columns,
      BlockPos pos,
      Volume volume,
      WashDraw draw) {
    long key = BlockPos.asLong(pos.getX(), 0, pos.getZ());
    var previous = volumes.get(key);
    if (previous != null)
      volume =
          new Volume(
              Math.min(previous.floor, volume.floor),
              Math.max(previous.top, volume.top),
              Math.min(previous.x0, volume.x0),
              Math.max(previous.x1, volume.x1),
              Math.min(previous.z0, volume.z0),
              Math.max(previous.z1, volume.z1));
    volumes.put(key, volume);
    if (draw == null) return;
    var oldKey = columns.get(key);
    if (oldKey == null) {
      columns.put(key, pos);
      rendered.put(pos, draw);
      return;
    }
    var old = rendered.get(oldKey);
    boolean wins = draw.top > old.top || draw.top == old.top && pos.getY() > oldKey.getY();
    var winner = wins ? draw : old;
    var at = wins ? pos : oldKey;
    rendered.remove(oldKey);
    rendered.put(
        at,
        new WashDraw(
            Math.min(old.floor, draw.floor),
            winner.top,
            winner.tint,
            winner.light,
            winner.wallMask,
            old.sourceIndex >= 0 ? old.sourceIndex : draw.sourceIndex));
    columns.put(key, at);
  }

  private static boolean foam(
      it.unimi.dsi.fastutil.longs.Long2ObjectMap<Volume> volumes,
      Map<BlockPos, Wash> wash,
      BlockPos p,
      WashDraw d) {
    var film = wash.get(p);
    if (film == null) return false;
    double floor = WaveVisualShape.washFloor(film.base, p.getY(), !queries.shape(p).isEmpty());
    if (!WaveVisualShape.foamStep(floor, d.top, d.wallMask)) return false;
    for (int face = 0; face < 4; face++)
      if ((d.wallMask & (1 << face)) != 0) {
        int nx = face == 2 ? -1 : face == 3 ? 1 : 0, nz = face == 0 ? -1 : face == 1 ? 1 : 0;
        var v = volumes.get(BlockPos.asLong(p.getX() + nx, 0, p.getZ() + nz));
        if (v == null || v.top <= floor + 1e-6) return true;
      }
    return false;
  }

  private static float fluidHeight(BlockPos p, net.minecraft.world.level.material.Fluid type) {
    if (!queries.loaded(p)) return 0;
    var state = queries.state(p);
    var fluid = state.getFluidState();
    if (type.isSame(fluid.getType()))
      return type.isSame(queries.fluid(p.above()).getType()) ? 1 : fluid.getOwnHeight();
    return state.isSolid() ? -1 : 0;
  }

  private static void waterSurface(
      Surface s, int index, BlockPos p, net.minecraft.world.level.material.FluidState fluid) {
    var type = fluid.getType();
    float c = fluid.getOwnHeight(),
        n = fluidHeight(p.north(), type),
        S = fluidHeight(p.south(), type),
        w = fluidHeight(p.west(), type),
        e = fluidHeight(p.east(), type);
    int at = index * 4;
    s.joins[at] = WaveWaterSurface.corner(c, n, e, fluidHeight(p.north().east(), type));
    s.joins[at + 1] = WaveWaterSurface.corner(c, n, w, fluidHeight(p.north().west(), type));
    s.joins[at + 2] = WaveWaterSurface.corner(c, S, w, fluidHeight(p.south().west(), type));
    s.joins[at + 3] = WaveWaterSurface.corner(c, S, e, fluidHeight(p.south().east(), type));
    int joinMask = 0;
    for (int face = 0; face < 4; face++) {
      int nx = face == 2 ? -1 : face == 3 ? 1 : 0, nz = face == 0 ? -1 : face == 1 ? 1 : 0;
      var side = p.offset(nx, 0, nz);
      if (!queries.loaded(side)
          || !queries.state(side).isSolidRender(Minecraft.getInstance().level, side))
        joinMask |= 1 << face;
    }
    double base = c;
    for (int i = 0; i < 4; i++) base = Math.max(base, s.joins[at + i]);
    for (int face = 0; face < 4; face++)
      if (base
              - Math.min(
                  s.joins[at + WaveWaterSurface.first(face)],
                  s.joins[at + WaveWaterSurface.second(face)])
          < 1e-7) joinMask &= ~(1 << face);
    s.joinMasks[index] = joinMask;
    long signature = joinMask;
    for (int i = 0; i < 4; i++) {
      s.joins[at + i] += p.getY() - .001;
      signature ^= Long.rotateLeft(Double.doubleToLongBits(s.joins[at + i]), i * 13);
    }
    s.bases[index] = p.getY() + 1;
    s.joinSignatures[index] = signature;
    s.joinReady.set(index);
  }

  /** Emit only the uncovered lower interval; a hanging neighbouring film is not a solid column. */
  private static void lowerWall(
      VertexConsumer out,
      WaveGeometryEmitter.Origin origin,
      WaveSprite still,
      WaveSprite flow,
      BlockPos p,
      int face,
      double floor,
      double end,
      double surfaceTop,
      float r,
      float g,
      float b,
      float alpha,
      int light,
      boolean foam,
      double time,
      boolean shader) {
    int nx = face == 2 ? -1 : face == 3 ? 1 : 0, nz = face == 0 ? -1 : face == 1 ? 1 : 0;
    for (double low = floor; low < end - 1e-7; ) {
      double high = Math.min(end, Math.floor(low + 1e-7) + 1);
      var side = new BlockPos(p.getX() + nx, (int) Math.floor(low + 1e-7), p.getZ() + nz);
      double visible = low;
      if (queries.loaded(side)) {
        var state = queries.state(side);
        if (state.getRenderShape() != net.minecraft.world.level.block.RenderShape.INVISIBLE
            && state.isSolidRender(Minecraft.getInstance().level, side)) visible = high;
        else {
          var fluid = queries.fluid(side);
          if (fluid.is(FluidTags.WATER))
            visible =
                Math.max(
                    visible, side.getY() + fluid.getHeight(Minecraft.getInstance().level, side));
          else if (!queries.visualOcclusion(side).isEmpty())
            for (var box : queries.visualOcclusion(side).toAabbs()) {
              boolean spans =
                  face < 2 ? box.minX <= 0 && box.maxX >= 1 : box.minZ <= 0 && box.maxZ >= 1;
              boolean touches =
                  switch (face) {
                    case 0 -> box.maxZ >= 1;
                    case 1 -> box.minZ <= 0;
                    case 2 -> box.maxX >= 1;
                    default -> box.minX <= 0;
                  };
              if (spans && touches && side.getY() + box.minY <= visible + 1e-7)
                visible = Math.max(visible, side.getY() + box.maxY);
            }
        }
      }
      if (visible < high)
        waterWallRange(
            out,
            origin,
            still,
            flow,
            p.getX(),
            p.getZ(),
            face,
            visible,
            high,
            surfaceTop,
            r,
            g,
            b,
            alpha,
            light,
            foam,
            time,
            shader);
      low = high;
    }
  }

  private static double low(
      it.unimi.dsi.fastutil.longs.Long2ObjectMap<Volume> volumes,
      BlockPos front,
      WashDraw d,
      int face) {
    int nx = face == 2 ? -1 : face == 3 ? 1 : 0, nz = face == 0 ? -1 : face == 1 ? 1 : 0;
    var neighbor = volumes.get(BlockPos.asLong(front.getX() + nx, 0, front.getZ() + nz));
    return neighbor == null ? d.floor : Math.max(d.floor, neighbor.top);
  }

  /** Height-resolved clipping in lowerWall owns occlusion; a neighbour at one height cannot hide a whole wave flank. */
  private static int wallMask(Minecraft mc, BlockPos front) {
    return 15;
  }

  private static final CoastTopologyCache.Access COAST_ACCESS =
      new CoastTopologyCache.Access() {
        public boolean open(BlockPos p) {
          return WaveRenderer.open(Minecraft.getInstance(), p);
        }

        public boolean dynamic(BlockPos p) {
          return !queries.loaded(p)
              || !queries.loaded(p.above())
              || queries.state(p.above()).getBlock().hasDynamicShape()
              || queries.state(p).getBlock().hasDynamicShape();
        }
      };

  private static void runup(
      Minecraft mc,
      CoastTopologyCache topology,
      WaveAnchorBounds bounds,
      Map<BlockPos, Wash> desired,
      BlockPos water,
      int side,
      double base,
      double crest,
      int tint,
      double time,
      double tide,
      double amp,
      double fade) {
    int nx = side == 2 ? -1 : side == 3 ? 1 : 0, nz = side == 0 ? -1 : side == 1 ? 1 : 0;
    var motion = topology.motion.at(time, tide, amp, fade);
    int reach = motion.reach;
    if (reach == 0) return;
    var path = topology.path(water, side, reach, COAST_ACCESS);
    double[] rises = motion.heights;
    for (int i = 0; i < path.positions().length; i++) {
      int distance = path.distances()[i];
      if (distance > reach) break;
      double rise = rises[distance];
      if (rise > 0) offer(desired, path.positions()[i], base, rise, tint, nx, nz);
    }
  }

  private static boolean open(Minecraft mc, BlockPos p) {
    return queries.loaded(p)
        && queries.fluid(p).isEmpty()
        && queries.fluid(p.above()).isEmpty()
        && queries.shape(p.above()).isEmpty();
  }

  private static void offer(
      Map<BlockPos, Wash> desired, BlockPos p, double base, double h, int tint, int nx, int nz) {
    if (h <= 0) return;
    var old = desired.get(p);
    if (old == null || h > old.target) desired.put(p, new Wash(base, 0, h, tint, 0, nx, nz));
  }

  private static boolean edge(Minecraft mc, BlockPos at) {
    return queries.loaded(at) && !queries.fluid(at).is(FluidTags.WATER);
  }

  public static void render(RenderLevelStageEvent event) {
    var mc = Minecraft.getInstance();
    if (mc.level == null) return;
    float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
    WaveDiagnostics.beginFrame();
    frustum = event.getFrustum();
    update(partial, false);
    WaveDiagnostics.worldRequests = queries.requested;
    WaveDiagnostics.worldReads = queries.reads;
    if (WaveDiagnostics.mode == WaveDiagnostics.Mode.RENDER_OFF) {
      WaveDiagnostics.endFrame();
      return;
    }
    RenderSystem.enableDepthTest();
    RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
    RenderStateShard.TRANSLUCENT_TRANSPARENCY.setupRenderState();
    RenderSystem.disableCull();
    RenderSystem.depthMask(true);
    mc.gameRenderer.lightTexture().turnOnLightLayer();
    var shader =
        EnvironmentShaders.waves == null
            ? GameRenderer.getParticleShader()
            : EnvironmentShaders.waves;
    RenderSystem.setShader(() -> shader);
    RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
    var eye = event.getCamera().getPosition();
    try {
      for (var entry : surfaces.entrySet()) {
        var e = LocalSkyController.environment(entry.getKey());
        var s = entry.getValue();
        if (e == null
            || e.fade(LocalSkyController.elapsed(partial)) < .001
            || (WaveDiagnostics.optimized ? !s.sparseReady : s.mesh == null)
            || !s.visible) continue;
        var profile = LocalSkyController.profile(entry.getKey());
        if (profile == null
            || Math.hypot(profile.centerX() - eye.x, profile.centerZ() - eye.z)
                > Math.max(96, profile.geometry().sideBlocks() * 1.2)) continue;
        RenderSystem.setShaderColor(1, 1, 1, 1);
        if (EnvironmentShaders.waves != null) {
          shader
              .getUniform("CameraRelative")
              .set(
                  (float) (eye.x - s.originX),
                  (float) (eye.y - s.originY),
                  (float) (eye.z - s.originZ));
          shader
              .getUniform("AnchorFraction")
              .set(
                  (float) (s.originX - Math.floor(s.originX)),
                  (float) (s.originY - Math.floor(s.originY)),
                  (float) (s.originZ - Math.floor(s.originZ)));
          shader
              .getUniform("AnchorBlock")
              .set(
                  (int) Math.floor(s.originX),
                  (int) Math.floor(s.originY),
                  (int) Math.floor(s.originZ));
          shader
              .getUniform("FoamTime")
              .set((float) (e.clock(LocalSkyController.elapsed(partial)) % (Math.PI * 2 / .045)));
        }
        WaveDiagnostics.quads +=
            WaveDiagnostics.optimized
                ? s.quads.count()
                : s.sort == null ? 0 : s.sort.centroids().length;
        if (!WaveDiagnostics.optimized) s.mesh.bind();
        long sortStart = System.nanoTime();
        boolean changed =
            WaveDiagnostics.optimized
                ? s.quads.camera(
                    (float) (eye.x - s.originX),
                    (float) (eye.y - s.originY),
                    (float) (eye.z - s.originZ))
                : s.sort != null
                    && s.order.camera(
                        (float) (eye.x - s.originX),
                        (float) (eye.y - s.originY),
                        (float) (eye.z - s.originZ));
        WaveDiagnostics.sortNs += System.nanoTime() - sortStart;
        if (changed) {
          sortStart = System.nanoTime();
          if (WaveDiagnostics.optimized) {
            var result = s.cache.sparseCameraIndices(s.quads);
            WaveDiagnostics.sortNs += System.nanoTime() - sortStart;
            long upload = System.nanoTime();
            s.sparseMesh.update(
                s.cache.sparseArena(),
                result,
                s.cache.sparseType(),
                s.quads.count() * 6,
                s.cache.sparseIndexVersion());
            WaveDiagnostics.vertexBytes += s.sparseMesh.vertexBytes;
            WaveDiagnostics.indexBytes += s.sparseMesh.indexBytes;
            WaveDiagnostics.uploadNs += System.nanoTime() - upload;
          } else
            try (var indices = new ByteBufferBuilder(65536)) {
              var result = s.sort.buildSortedIndexBuffer(indices, s.order);
              WaveDiagnostics.sortNs += System.nanoTime() - sortStart;
              WaveDiagnostics.indexBytes += result.byteBuffer().remaining();
              long upload = System.nanoTime();
              s.mesh.uploadIndexBuffer(result);
              WaveDiagnostics.uploadNs += System.nanoTime() - upload;
            }
        }
        if (WaveDiagnostics.mode != WaveDiagnostics.Mode.DRAW_OFF) {
          long draw = System.nanoTime();
          WaveDiagnostics.gpuBegin();
          try {
            if (WaveDiagnostics.optimized)
              s.sparseMesh.drawWithShader(
                  WorldRenderTransform.anchored(
                      event.getModelViewMatrix(),
                      s.originX,
                      s.originY,
                      s.originZ,
                      eye.x,
                      eye.y,
                      eye.z),
                  event.getProjectionMatrix(),
                  shader,
                  mc.getWindow());
            else
              s.mesh.drawWithShader(
                  WorldRenderTransform.anchored(
                      event.getModelViewMatrix(),
                      s.originX,
                      s.originY,
                      s.originZ,
                      eye.x,
                      eye.y,
                      eye.z),
                  event.getProjectionMatrix(),
                  shader);
            WaveDiagnostics.draws++;
          } finally {
            WaveDiagnostics.gpuEnd();
          }
          WaveDiagnostics.drawNs += System.nanoTime() - draw;
        }
      }
    } finally {
      VertexBuffer.unbind();
      RenderSystem.setShaderColor(1, 1, 1, 1);
      RenderSystem.enableCull();
      RenderSystem.depthMask(true);
      RenderSystem.disableBlend();
      mc.gameRenderer.lightTexture().turnOffLightLayer();
      WaveDiagnostics.endFrame();
    }
  }

  private static net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection section(
      Minecraft mc, BlockPos pos) {
    var area =
        ((com.taremon.anchorlib.environmentmodule.mixin.WaveViewAreaAccessor) mc.levelRenderer)
            .shores$viewArea();
    var render =
        area == null
            ? null
            : ((com.taremon.anchorlib.environmentmodule.mixin.WaveSectionAccessor) area)
                .shores$section(pos);
    return render != null
            && render.getOrigin().equals(net.minecraft.core.SectionPos.of(pos).origin())
        ? render
        : null;
  }

  private static boolean replacementReady(Minecraft mc, BlockPos pos) {
    if (!replaced.contains(pos.asLong())) return false;
    if (activeWater.contains(pos.asLong())) return true;
    var render = section(mc, pos);
    if (render == null
        || render.compiled.get()
            == net.minecraft.client.renderer.chunk.SectionRenderDispatcher.CompiledSection
                .UNCOMPILED) return false;
    long key = net.minecraft.core.SectionPos.of(pos).asLong();
    if (!readiness.requested(key)) {
      readiness.request(key, render.compiled.get());
      var sp = net.minecraft.core.SectionPos.of(pos);
      mc.levelRenderer.setSectionDirty(sp.x(), sp.y(), sp.z());
      return false;
    }
    if (!readiness.ready(
        key,
        render.compiled.get(),
        render.isDirty(),
        mc.level.getLightEngine().lightOnInSection(net.minecraft.core.SectionPos.of(pos))))
      return false;
    activeWater.add(pos.asLong());
    return true;
  }

  public static void clear() {
    // Serialize logical resets independently from GPU retirement during rendering.
    RenderResources.reset(WaveRenderer::clearNow);
  }

  private static void clearNow() {
    var mc = Minecraft.getInstance();
    var old = replaced;
    replaced = it.unimi.dsi.fastutil.longs.LongSets.EMPTY_SET;
    if (mc != null && mc.level != null && mc.levelRenderer != null) {
      var sections = new HashSet<net.minecraft.core.SectionPos>();
      for (long block : old) sections.add(net.minecraft.core.SectionPos.of(BlockPos.of(block)));
      for (var section : sections)
        if (section(mc, section.origin()) != null)
          mc.levelRenderer.setSectionDirty(section.x(), section.y(), section.z());
    }
    readiness.clear();
    activeWater.clear();
    for (var s : surfaces.values()) s.close();
    surfaces.clear();
    queries.clear();
    frustum = null;
    WaveDiagnostics.clear();
    replaced = it.unimi.dsi.fastutil.longs.LongSets.EMPTY_SET;
    volumes = it.unimi.dsi.fastutil.longs.Long2ObjectMaps.emptyMap();
  }

  private WaveRenderer() {}
}
