package com.taremon.anchorlib.environmentmodule.sky;

import com.taremon.anchorlib.environment.*;
import java.util.*;

/** Exact horizontal storm footprint, without hidden coplanar tile edges. */
public final class CloudCanopy {
  public record Strip(int x, int z, int maxX, int maxZ) {}

  private static final Map<AnchorGeometry, List<Strip>> CACHE = new HashMap<>();

  public static List<Strip> strips(AnchorGeometry g) {
    return CACHE.computeIfAbsent(
        g,
        k -> {
          if (k.shape() == AnchorShape.CUBE)
            return List.of(
                new Strip(
                    k.minBlock(), k.minBlock(), k.maxBlockExclusive(), k.maxBlockExclusive()));
          var rows = new ArrayList<Strip>();
          for (int z = -k.halfExtentCells(); z <= k.halfExtentCells(); z++) {
            int first = 99, last = -99;
            for (int x = -k.halfExtentCells(); x <= k.halfExtentCells(); x++)
              if (k.horizontal(x, z)) {
                first = Math.min(first, x);
                last = Math.max(last, x);
              }
            if (last >= first)
              rows.add(new Strip(first * 3 - 1, z * 3 - 1, last * 3 + 2, z * 3 + 2));
          }
          return List.copyOf(rows);
        });
  }

  private CloudCanopy() {}
}
