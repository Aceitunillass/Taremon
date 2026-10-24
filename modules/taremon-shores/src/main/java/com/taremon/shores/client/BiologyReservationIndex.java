package com.taremon.shores.client;

import com.taremon.shores.biology.*;
import com.taremon.anchorlib.environment.CellKey3D;
import java.util.*;

/** Ordered cell-local broad phase. The original exact intersection remains the narrow phase. */
final class BiologyReservationIndex {
  private final Map<Long, List<BiologyLayout.Bounds>> cells = new HashMap<>();

  BiologyReservationIndex(Collection<BiologyLayout.Bounds> bounds) {
    for (var b : bounds)
      for (int x = (int) Math.floor((b.x0() + 1) / 3);
          x <= (int) Math.ceil((b.x1() + 1) / 3) - 1;
          x++)
        for (int y = (int) Math.floor((b.y0() + 1) / 3);
            y <= (int) Math.ceil((b.y1() + 1) / 3) - 1;
            y++)
          for (int z = (int) Math.floor((b.z0() + 1) / 3);
              z <= (int) Math.ceil((b.z1() + 1) / 3) - 1;
              z++) cells.computeIfAbsent(CellKey3D.pack(x, y, z), k -> new ArrayList<>()).add(b);
  }

  Collection<BiologyLayout.Bounds> at(BiologyNetwork.Cell cell) {
    return cells.getOrDefault(cell.geometry().keyAtIndex(cell.index()), List.of());
  }
}
