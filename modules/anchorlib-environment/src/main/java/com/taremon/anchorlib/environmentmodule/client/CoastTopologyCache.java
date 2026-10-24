package com.taremon.anchorlib.environmentmodule.client;

import net.minecraft.core.BlockPos;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.*;

/** Render-only connectivity. Same directed frontiers/first-visit distance, shared static openness, no change to swash math. */
final class CoastTopologyCache {
  static final int MAX_PATHS = 4096;

  final CoastWaveFrame motion = new CoastWaveFrame();

  interface Access {
    boolean open(BlockPos p);

    boolean dynamic(BlockPos p);
  }

  record Origin(long water, int side) {}

  record Path(BlockPos[] positions, byte[] distances, boolean reusable, int reach) {}

  private record Node(BlockPos position, boolean open, boolean dynamic) {}

  private final Long2ObjectOpenHashMap<Node> nodes = new Long2ObjectOpenHashMap<>();
  private final LinkedHashMap<Origin, Path> paths = new LinkedHashMap<>(256, .75f, true);
  private long epoch = Long.MIN_VALUE;
  private WaveAnchorBounds bounds;
  private int references;
  long discoveries, queries, hits;

  void begin(long revision, WaveAnchorBounds bounds) {
    if (epoch != revision || !Objects.equals(this.bounds, bounds)) {
      clear();
      epoch = revision;
      this.bounds = bounds;
    }
  }

  Path path(BlockPos water, int side, Access access) {
    return path(water, side, 16, access);
  }

  Path path(BlockPos water, int side, int reach, Access access) {
    var key = new Origin(water.asLong(), side);
    var found = paths.get(key);
    if (found != null && found.reach >= reach) {
      hits++;
      return found;
    }
    if (found != null) {
      paths.remove(key);
      references -= found.distances.length;
    }
    discoveries++;
    int nx = side == 2 ? -1 : side == 3 ? 1 : 0, nz = side == 0 ? -1 : side == 1 ? 1 : 0;
    var frontier = new HashSet<BlockPos>();
    frontier.add(water.offset(nx, 0, nz));
    var visited = new HashSet<BlockPos>();
    visited.add(water);
    var positions = new ArrayList<BlockPos>();
    var distances = new ArrayList<Byte>();
    boolean reusable = true;
    for (int distance = 1; distance <= reach && !frontier.isEmpty(); distance++) {
      var next = new HashSet<BlockPos>();
      for (var front : frontier) {
        if (!visited.add(front) || !bounds.contains(front)) continue;
        var node = nodes.get(front.asLong());
        if (node == null || node.dynamic) {
          queries++;
          boolean dynamic = access.dynamic(front);
          node = new Node(front, access.open(front), dynamic);
          if (!dynamic && nodes.size() < 65536) nodes.put(front.asLong(), node);
        }
        reusable &= !node.dynamic;
        if (!node.open) continue;
        positions.add(node.position);
        distances.add((byte) distance);
        next.add(front.offset(nx, 0, nz));
        next.add(front.offset(nz, 0, nx));
        next.add(front.offset(-nz, 0, -nx));
      }
      frontier = next;
    }
    var d = new byte[distances.size()];
    for (int i = 0; i < d.length; i++) d[i] = distances.get(i);
    found =
        new Path(positions.toArray(BlockPos[]::new), d, reusable, frontier.isEmpty() ? 16 : reach);
    if (reusable) {
      while ((paths.size() >= MAX_PATHS || references + d.length > 1_000_000) && !paths.isEmpty()) {
        var it = paths.entrySet().iterator();
        references -= it.next().getValue().distances.length;
        it.remove();
      }
      paths.put(key, found);
      references += d.length;
    }
    return found;
  }

  void clear() {
    nodes.clear();
    paths.clear();
    references = 0;
  }

  int paths() {
    return paths.size();
  }

  int references() {
    return references;
  }

  int nodes() {
    return nodes.size();
  }
}
