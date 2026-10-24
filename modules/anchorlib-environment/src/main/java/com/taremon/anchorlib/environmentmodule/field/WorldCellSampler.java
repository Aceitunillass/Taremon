package com.taremon.anchorlib.environmentmodule.field;

import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.environmentmodule.EnvironmentAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;

public final class WorldCellSampler implements CellSampler {
  private final ServerLevel level;
  private final EnvironmentAnchor anchor;
  private final MarineCellGrid grid;
  private final CellLayout3D layout;

  public WorldCellSampler(ServerLevel level, EnvironmentAnchor anchor) {
    this.level = level;
    this.anchor = anchor;
    grid = anchor.grid(level.dimension().location().toString());
    layout = grid.layout();
  }

  public boolean oceanManaged() {
    return true;
  }

  public double oceanForce() {
    var data = com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(level);
    var p = data.forAnchor(level, anchor);
    return p == null ? 0 : data.orbital(p.sunPosition()).fade(anchor.clock().now());
  }

  public boolean oceanEnabled() {
    return anchor.oceanEnabled();
  }

  public double salinity(long key) {
    return anchor.oceanSalinity(key);
  }

  public com.taremon.anchorlib.environmentmodule.ocean.Seawater.Kind waterKind(long key) {
    return anchor.oceanKind(key);
  }

  public double volume(long key) {
    return anchor.oceanVolume(key);
  }

  public void salinity(long key, double value) {
    anchor.oceanSalinity(key, value);
  }

  public int basinOrigin() {
    var p =
        com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(level)
            .forAnchor(level, anchor);
    return p == null
        ? 0
        : com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(level)
            .orbital(p.sunPosition())
            .basinOrigin;
  }

  public int oceanBoundary(long key, int mask) {
    int result = 0;
    var p = new BlockPos.MutableBlockPos();
    for (int y = 0; y < 3; y++)
      for (int x = 0; x < 3; x++)
        for (int z = 0; z < 3; z++) {
          int bit = y * 9 + x * 3 + z;
          if ((mask & (1 << bit)) == 0) continue;
          int wx = (int) layout.minX(key) + x,
              wy = (int) layout.minY(key) + y,
              wz = (int) layout.minZ(key) + z;
          for (var d : net.minecraft.core.Direction.values()) {
            int X = wx + d.getStepX(), Y = wy + d.getStepY(), Z = wz + d.getStepZ();
            if (grid.containsWorld(X + .5, Y + .5, Z + .5)
                || Y < level.getMinBuildHeight()
                || Y >= level.getMaxBuildHeight()) continue;
            var chunk =
                level.getChunkSource().getChunkNow(Math.floorDiv(X, 16), Math.floorDiv(Z, 16));
            if (chunk != null
                && chunk.getBlockState(p.set(X, Y, Z)).getFluidState().is(FluidTags.WATER)
                && level.getBiome(p).is(net.minecraft.tags.BiomeTags.IS_OCEAN)) {
              result |= 1 << bit;
              break;
            }
          }
        }
    return result;
  }

  public boolean loaded(long k) {
    int minX = (int) layout.minX(k), minZ = (int) layout.minZ(k);
    for (int x = Math.floorDiv(minX, 16); x <= Math.floorDiv(minX + 2, 16); x++)
      for (int z = Math.floorDiv(minZ, 16); z <= Math.floorDiv(minZ + 2, 16); z++)
        if (level.getChunkSource().getChunkNow(x, z) == null) return false;
    return true;
  }

  public boolean maintenanceStructure() {
    return anchor.structure() == null || !anchor.structure().editsAllowed();
  }

  public boolean canScanStructure() {
    return anchor.structure() == null || anchor.structure().canScan();
  }

  private BlockState state(BlockPos p) {
    if (anchor.structure() != null) return anchor.structure().state(level, p);
    return level
        .getChunkSource()
        .getChunkNow(Math.floorDiv(p.getX(), 16), Math.floorDiv(p.getZ(), 16))
        .getBlockState(p);
  }

  public long worldTick() {
    return level.getGameTime();
  }

  public boolean raining() {
    return anchor.solar() == null && level.isRaining();
  }

  public boolean solarActive() {
    return anchor.solar() != null;
  }

  public double debugTemperatureOffset() {
    return anchor.debugEnvironment().temperatureOffset;
  }

  public double debugLightMultiplier() {
    return anchor.debugEnvironment().lightMultiplier;
  }

  public double temperatureBias() {
    return anchor.solar() == null ? 0 : anchor.solar().state().temperatureBias();
  }

  public double rainMoisture() {
    return anchor.solar() == null ? 0 : anchor.solar().state().rainMoisture();
  }

  public double solarOutput() {
    return anchor.solar() == null ? Double.NaN : anchor.solar().state().output();
  }

  public double exposure(long key, CellSources sources) {
    if (sources.rainExposed()) return 1;
    var body = anchor.environment(level).waterBody(key);
    return sources.waterFraction() > 0 && body.available() ? body.exposure() : 0;
  }

  private boolean hasLightBarriers;
  private long lightEpoch = Long.MIN_VALUE, lightSource = Long.MIN_VALUE;
  private final java.util.Map<Long, Integer> barrierRays = new java.util.HashMap<>();

  private int barrierMask(long key, BlockPos source) {
    long epoch = BarrierLightTrace.epoch(level),
        packed = source == null ? Long.MIN_VALUE : source.asLong();
    if (epoch != lightEpoch || packed != lightSource) {
      barrierRays.clear();
      lightEpoch = epoch;
      lightSource = packed;
      hasLightBarriers = false;
      int minX = anchor.pos().getX() + grid.geometry().minBlock(),
          maxX = anchor.pos().getX() + grid.geometry().maxBlockExclusive() - 1;
      int minZ = anchor.pos().getZ() + grid.geometry().minBlock(),
          maxZ = anchor.pos().getZ() + grid.geometry().maxBlockExclusive() - 1;
      if (source != null) {
        minX = Math.min(minX, source.getX());
        maxX = Math.max(maxX, source.getX());
        minZ = Math.min(minZ, source.getZ());
        maxZ = Math.max(maxZ, source.getZ());
      }
      for (int x = minX >> 4; x <= (maxX >> 4); x++)
        for (int z = minZ >> 4; z <= (maxZ >> 4); z++) {
          var chunk = level.getChunkSource().getChunkNow(x, z);
          if (chunk == null) continue;
          for (var section : chunk.getSections())
            if (section.getStates().maybeHas(s -> s.getBlock() instanceof LightBarrier)) {
              hasLightBarriers = true;
              break;
            }
        }
    }
    if (!hasLightBarriers) return 0;
    var known = barrierRays.get(key);
    if (known != null) return known;
    var target =
        BlockPos.containing(layout.minX(key) + 1.5, layout.centerY(key), layout.minZ(key) + 1.5);
    int mask =
        (BarrierLightTrace.ceiling(level, target) ? 1 : 0)
            | (source != null && BarrierLightTrace.crosses(level, source, target) ? 2 : 0);
    barrierRays.put(key, mask);
    return mask;
  }

  @Override
  public double externalLightExposure(long key) {
    return (barrierMask(key, null) & 1) != 0 ? 0 : 1;
  }

  @Override
  public double lightExposure(long key, CellSources sources) {
    var profile =
        com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(level)
            .forAnchor(level, anchor);
    if (profile == null) return exposure(key, sources);
    int mask = barrierMask(key, BlockPos.of(profile.sunPosition()));
    return BarrierLightTrace.resolve(
        exposure(key, sources), (mask & 1) != 0, true, (mask & 2) != 0);
  }

  public CellSources scan(long key) {
    if (!loaded(key)) return null;
    int minX = (int) layout.minX(key), minY = (int) layout.minY(key), minZ = (int) layout.minZ(key);
    if (minY < level.getMinBuildHeight() || minY + 2 >= level.getMaxBuildHeight()) return null;
    var p = new BlockPos.MutableBlockPos();
    int free = 0, thermal = 0, water = 0, mask = 0;
    double m = 0, h = 0, c = 0;
    for (int x = minX; x < minX + 3; x++)
      for (int y = minY; y < minY + 3; y++)
        for (int z = minZ; z < minZ + 3; z++) {
          var s = state(p.set(x, y, z));
          boolean wet = s.getFluidState().is(FluidTags.WATER), space = wet || !s.isSolid();
          double heat = ScalarSources.heat(s), cold = ScalarSources.cold(s);
          if (wet) {
            water++;
            mask |= 1 << ((y - minY) * 9 + (x - minX) * 3 + z - minZ);
          }
          if (space) free++;
          if (space || heat > 0 || cold > 0) thermal++;
          m += ScalarSources.moisture(s);
          h += heat;
          c += cold;
          if (s.isSolid()) anchor.observeTerrain(s);
        }
    boolean exposed = level.canSeeSky(p.set(minX + 1, minY + 2, minZ + 1));
    return new CellSources(
        PhysicalModel.concentration(m, free, PhysicalModel.MOISTURE_GAIN),
        PhysicalModel.concentration(h, thermal, PhysicalModel.THERMAL_GAIN),
        PhysicalModel.concentration(c, thermal, PhysicalModel.THERMAL_GAIN),
        water / 27.0,
        exposed,
        1 - free / 27.0,
        snowSurface(minX, minY, minZ, exposed),
        mask);
  }

  public boolean thermalEnabled() {
    return anchor.debugEnvironment().thermalFlow;
  }

  private long snowSurface(int x, int y, int z, boolean exposed) {
    if (!exposed) return Long.MIN_VALUE;
    var p = new BlockPos.MutableBlockPos();
    for (int Y = y + 2; Y >= y; Y--) {
      var state = state(p.set(x + 1, Y, z + 1));
      if (state.isFaceSturdy(level, p, net.minecraft.core.Direction.UP)
          && state.getFluidState().isEmpty()) return p.asLong();
    }
    return Long.MIN_VALUE;
  }

  public FlowClimate flowClimate() {
    var solar = anchor.solar();
    if (solar == null) return FlowClimate.NONE;
    var c = solar.state();
    var profile =
        com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(level)
            .forAnchor(level, anchor);
    var orbit =
        com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(level)
            .orbital(profile == null ? 0 : profile.sunPosition());
    double time = c.simulationTicks(),
        fade = orbit.fade(time),
        strength = FlowClimate.windStrength(c.cloudiness(), c.rain()),
        heading = (anchor.id().getLeastSignificantBits() & 1023) * Math.PI / 512 + time / 40000.;
    var debug = anchor.debugEnvironment();
    strength = Math.max(0, Math.min(1, strength + debug.windAdjustment));
    double wx = Math.cos(heading) * strength, wz = Math.sin(heading) * strength;
    switch (debug.wind) {
      case N -> {
        wx = 0;
        wz = -strength;
      }
      case S -> {
        wx = 0;
        wz = strength;
      }
      case E -> {
        wx = strength;
        wz = 0;
      }
      case W -> {
        wx = -strength;
        wz = 0;
      }
      case NONE -> {
        wx = wz = 0;
      }
      default -> {}
    }
    double tidal =
        switch (debug.tide) {
          case HIGH, LOW -> 0;
          case FLOOD -> 1;
          case EBB -> -1;
          case AUTO -> com.taremon.anchorlib.environmentmodule.sky.OrbitalState.velocity(time);
        };
    return new FlowClimate(
        fade, wx, wz, tidal, c.output(), c.temperatureBias(), .3 * c.cloudiness() + c.rain());
  }

  public int minY(long key) {
    return (int) layout.minY(key);
  }

  public DominantWaterBody waterBody(long stack) {
    if (!loaded(stack)) return null;
    int low = Math.max(level.getMinBuildHeight(), anchor.pos().getY() + grid.geometry().minBlock()),
        high =
            Math.min(
                level.getMaxBuildHeight() - 2,
                anchor.pos().getY() + grid.geometry().maxBlockExclusive() - 1);
    int height = high - low + 1, size = height * 9;
    boolean[] water = new boolean[size],
        source = new boolean[size],
        airAbove = new boolean[size],
        exposed = new boolean[size];
    int minX = (int) layout.minX(stack), minZ = (int) layout.minZ(stack);
    var p = new BlockPos.MutableBlockPos();
    for (int x = 0; x < 3; x++)
      for (int z = 0; z < 3; z++) {
        var above = state(p.set(minX + x, high + 1, minZ + z));
        for (int y = high; y >= low; y--) {
          var s = state(p.set(minX + x, y, minZ + z));
          int i = (y - low) * 9 + x * 3 + z;
          water[i] = s.getFluidState().is(FluidTags.WATER);
          source[i] = water[i] && s.getFluidState().isSource();
          // Solar Depth remains physical under a cap; exposure independently decides whether
          // sunlight reaches it.
          airAbove[i] =
              above.isAir() || anchor.solar() != null && !above.getFluidState().is(FluidTags.WATER);
          if (source[i] && airAbove[i])
            exposed[i] = level.canSeeSky(p.set(minX + x, y + 1, minZ + z));
          above = s;
        }
      }
    return new DominantWaterBody(low, height, water, source, airAbove, exposed);
  }

  public double surface(long stack) {
    var body = waterBody(stack);
    return body == null ? Double.NaN : body.at((int) layout.minY(stack)).surfaceY();
  }
}
