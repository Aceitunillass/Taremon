package com.taremon.anchorlib.environmentmodule.field;

import com.taremon.anchorlib.environmentmodule.*;
import com.taremon.anchorlib.environmentmodule.sky.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;

/** Cached exposed supports only. At most sixteen visits/changes per tick and no chunk forcing. */
public final class LocalSnow {
  private static final Map<UUID, Schedule> schedules = new HashMap<>();

  private static final class Schedule {
    int cursor;
    final it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap changed =
        new it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap();
  }

  public static int tick(ServerLevel level, EnvironmentAnchor anchor) {
    if (anchor.solar() == null || anchor.clock().deltaUnits() == 0) return 0;
    var env = anchor.environment(level);
    int size = env.activeCount();
    if (size == 0) return 0;
    var schedule = schedules.computeIfAbsent(anchor.id(), k -> new Schedule());
    var climate = anchor.solar().state();
    long now = anchor.clock().now();
    int changes = 0;
    for (int visit = 0; visit < Math.min(16, size); visit++) {
      long key = env.activeKey(schedule.cursor++ % size);
      var cell = env.cached(key);
      long support = cell.snowSupport();
      if (support == Long.MIN_VALUE || !cell.temperature().available()) continue;
      var pos = BlockPos.of(support).above();
      if (level
              .getChunkSource()
              .getChunkNow(Math.floorDiv(pos.getX(), 16), Math.floorDiv(pos.getZ(), 16))
          == null) continue;
      double t = cell.temperature().value(),
          fraction =
              anchor.debugEnvironment().weather == DebugEnvironment.WeatherOverride.SNOW
                  ? 1
                  : Math.max(0, Math.min(1, (.32 - t) / .08));
      var state = level.getBlockState(pos);
      boolean snow = state.is(Blocks.SNOW);
      int layers = snow ? state.getValue(SnowLayerBlock.LAYERS) : 0;
      boolean melt = layers > 0 && (climate.season() != SolarClimate.Season.WINTER || t > .35);
      double speed = t > .50 ? 2 : climate.rain() > 0 && t > .32 ? 1.5 : 1;
      long period = melt ? (long) (240 / speed) : 320;
      if (now - schedule.changed.get(pos.asLong()) < period) continue;
      if (melt) {
        com.taremon.anchorlib.environmentmodule.structure.ConstructionPolicy.climateSet(
            level,
            pos,
            layers == 1
                ? Blocks.AIR.defaultBlockState()
                : state.setValue(SnowLayerBlock.LAYERS, layers - 1),
            3);
        changes++;
        schedule.changed.put(pos.asLong(), now);
      } else if (climate.rain() > .1
          && Math.floorMod(LocalLightning.mix(pos.asLong() ^ now / 320), 1000) / 1000. < fraction
          && layers < 4
          && (state.isAir() || snow)) {
        var next = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers + 1);
        if (next.canSurvive(level, pos)) {
          com.taremon.anchorlib.environmentmodule.structure.ConstructionPolicy.climateSet(
              level, pos, next, 3);
          changes++;
          schedule.changed.put(pos.asLong(), now);
        }
      }
    }
    return changes;
  }

  public static void clear() {
    schedules.clear();
  }

  private LocalSnow() {}
}
