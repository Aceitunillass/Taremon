package com.taremon.anchorlib.environmentmodule.client;

import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Render-thread, one-frame memoization. Original ClientLevel still supplies contextual collision shapes and light. */
final class FrameWaveQueries {
  interface Access {
    boolean loaded(BlockPos p);

    BlockState state(BlockPos p);

    FluidState fluid(BlockPos p);

    VoxelShape shape(BlockPos p, BlockState state);

    int light(BlockPos p);

    boolean lightReady(BlockPos p);
  }

  private Access access;
  private boolean cached, persistent;
  private ClientLevel owner;
  public long structuralReads, invalidations;
  private final Long2ObjectOpenHashMap<BlockState> states = new Long2ObjectOpenHashMap<>();
  private final Long2ObjectOpenHashMap<FluidState> fluids = new Long2ObjectOpenHashMap<>();
  private final Long2ObjectOpenHashMap<VoxelShape> shapes = new Long2ObjectOpenHashMap<>();
  private final Long2IntOpenHashMap loaded = new Long2IntOpenHashMap(),
      lights = new Long2IntOpenHashMap(),
      sections = new Long2IntOpenHashMap();
  long requested, reads;

  void begin(ClientLevel world, boolean cached) {
    if (owner != world) {
      clear();
      owner = world;
    }
    persistent = cached;
    begin(
        new Access() {
          public boolean loaded(BlockPos p) {
            return world.hasChunkAt(p);
          }

          public BlockState state(BlockPos p) {
            return world.getBlockState(p);
          }

          public FluidState fluid(BlockPos p) {
            return world.getFluidState(p);
          }

          public VoxelShape shape(BlockPos p, BlockState state) {
            return state.getCollisionShape(world, p);
          }

          public int light(BlockPos p) {
            return LevelRenderer.getLightColor(world, p);
          }

          public boolean lightReady(BlockPos p) {
            return world.getLightEngine().lightOnInSection(SectionPos.of(p));
          }
        },
        cached);
  }

  void beginPersistent(Access access) {
    persistent = true;
    begin(access, true);
  }

  void begin(Access access, boolean cached) {
    this.access = access;
    this.cached = cached;
    if (!persistent) {
      states.clear();
      fluids.clear();
      shapes.clear();
    }
    loaded.clear();
    lights.clear();
    sections.clear();
    requested = reads = 0;
    lights.defaultReturnValue(-1);
  }

  boolean loaded(BlockPos p) {
    requested++;
    long key = ChunkPosKey(p);
    int v = cached ? loaded.get(key) : 0;
    if (v == 0) {
      reads++;
      v = access.loaded(p) ? 1 : 2;
      if (cached) loaded.put(key, v);
    }
    return v == 1;
  }

  private static long ChunkPosKey(BlockPos p) {
    return net.minecraft.world.level.ChunkPos.asLong(p.getX() >> 4, p.getZ() >> 4);
  }

  BlockState state(BlockPos p) {
    requested++;
    var v = cached ? states.get(p.asLong()) : null;
    if (v == null) {
      reads++;
      structuralReads++;
      v = access.state(p);
      if (cached) states.put(p.asLong(), v);
    }
    return v;
  }

  FluidState fluid(BlockPos p) {
    requested++;
    var v = cached ? fluids.get(p.asLong()) : null;
    if (v == null) {
      reads++;
      structuralReads++;
      v = persistent ? state(p).getFluidState() : access.fluid(p);
      if (cached) fluids.put(p.asLong(), v);
    }
    return v;
  }

  VoxelShape shape(BlockPos p) {
    requested++;
    var v = cached ? shapes.get(p.asLong()) : null;
    if (v == null) {
      reads++;
      structuralReads++;
      var state = state(p);
      v = access.shape(p, state);
      if (cached && (!persistent || (state == null || !state.getBlock().hasDynamicShape())))
        shapes.put(p.asLong(), v);
    }
    return v;
  }

  /** Collision can stop water without hiding its visible boundary (barriers/light blocks). */
  VoxelShape visualOcclusion(BlockPos p) {
    var state = state(p);
    return state != null
            && state.getRenderShape() == net.minecraft.world.level.block.RenderShape.INVISIBLE
        ? net.minecraft.world.phys.shapes.Shapes.empty()
        : shape(p);
  }

  int light(BlockPos p) {
    requested++;
    int v = cached ? lights.get(p.asLong()) : -1;
    if (v == -1) {
      reads++;
      v = access.light(p);
      if (cached) lights.put(p.asLong(), v);
    }
    return v;
  }

  boolean lightReady(BlockPos p) {
    requested++;
    long key = SectionPos.of(p).asLong();
    int v = cached ? sections.get(key) : 0;
    if (v == 0) {
      reads++;
      v = access.lightReady(p) ? 1 : 2;
      if (cached) sections.put(key, v);
    }
    return v == 1;
  }

  boolean openColumn(BlockPos start, double top) {
    if (!Double.isFinite(top)) return false;
    for (int y = start.getY(); y <= Math.floor(top - 1e-6); y++) {
      var at = start.atY(y);
      var shape = shape(at);
      if (!shape.isEmpty())
        for (var box : shape.toAabbs())
          if (y + box.minY < top - 1e-6 && y + box.maxY > start.getY() + 1e-6) return false;
    }
    return true;
  }

  /** First physical ceiling above a source; clipping must not change ownership as waves rise/fall. */
  double ceiling(BlockPos start, double top) {
    for (int y = start.getY(); y <= Math.floor(top - 1e-6); y++) {
      var shape = shape(start.atY(y));
      if (!shape.isEmpty()) {
        double low = 1;
        for (var box : shape.toAabbs()) low = Math.min(low, box.minY);
        return y + low;
      }
    }
    return top;
  }

  void invalidate(BlockPos p) {
    invalidations++;
    for (int dx = -1; dx <= 1; dx++)
      for (int dy = -1; dy <= 1; dy++)
        for (int dz = -1; dz <= 1; dz++) {
          long k = p.offset(dx, dy, dz).asLong();
          states.remove(k);
          fluids.remove(k);
          shapes.remove(k);
        }
  }

  void chunk(int x, int z) {
    invalidations++;
    states
        .keySet()
        .removeIf(
            (java.util.function.LongPredicate)
                k -> (BlockPos.getX(k) >> 4) == x && (BlockPos.getZ(k) >> 4) == z);
    fluids
        .keySet()
        .removeIf(
            (java.util.function.LongPredicate)
                k -> (BlockPos.getX(k) >> 4) == x && (BlockPos.getZ(k) >> 4) == z);
    shapes
        .keySet()
        .removeIf(
            (java.util.function.LongPredicate)
                k ->
                    (BlockPos.getX(k) >> 4) >= x - 1
                        && (BlockPos.getX(k) >> 4) <= x + 1
                        && (BlockPos.getZ(k) >> 4) >= z - 1
                        && (BlockPos.getZ(k) >> 4) <= z + 1);
  }

  int cachedPositions() {
    return states.size();
  }

  void clear() {
    owner = null;
    persistent = false;
    access = null;
    states.clear();
    fluids.clear();
    shapes.clear();
    loaded.clear();
    lights.clear();
    sections.clear();
  }
}
