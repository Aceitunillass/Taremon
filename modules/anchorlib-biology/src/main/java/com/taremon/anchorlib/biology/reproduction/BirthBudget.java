package com.taremon.anchorlib.biology.reproduction;

import java.util.*;
import net.minecraft.server.level.ServerLevel;

/** World/Anchor birth budgets count real work, never accelerated simulation ticks. */
public final class BirthBudget {
  private static final Map<ServerLevel, BirthBudget> WORLDS = new WeakHashMap<>();
  private long tick = Long.MIN_VALUE;
  private int total;
  private final Map<UUID, Integer> anchors = new HashMap<>();

  private BirthBudget() {}

  public static boolean acquire(ServerLevel level, UUID anchor) {
    var b = WORLDS.computeIfAbsent(level, k -> new BirthBudget());
    if (b.tick != level.getGameTime()) {
      b.tick = level.getGameTime();
      b.total = 0;
      b.anchors.clear();
    }
    int n = b.anchors.getOrDefault(anchor, 0);
    if (b.total >= 8 || n >= 2) return false;
    b.total++;
    b.anchors.put(anchor, n + 1);
    return true;
  }
}
