package com.taremon.shores.biology;

import java.util.*;

/** One network batch, on the server thread: capture does not mutate larvae/broods. */
final class BiologyCaptureIndex {
  private final BiologyStore store;
  private Map<Long, List<SessilePropagule>> propagules;
  private Map<Long, List<BivalveEggBiomass>> broods;

  BiologyCaptureIndex(BiologyStore store) {
    this.store = store;
  }

  List<SessilePropagule> propagules(long key) {
    if (propagules == null) {
      propagules = new HashMap<>();
      for (var p : store.propagules())
        propagules.computeIfAbsent(p.cell, k -> new ArrayList<>()).add(p);
    }
    return propagules.getOrDefault(key, List.of());
  }

  List<BivalveEggBiomass> broods(long key) {
    if (broods == null) {
      broods = new HashMap<>();
      for (var b : store.bivalveBroods())
        broods.computeIfAbsent(b.cell, k -> new ArrayList<>()).add(b);
    }
    return broods.getOrDefault(key, List.of());
  }
}
