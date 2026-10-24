package com.taremon.shores.audio;

import java.util.*;

/** Random shuffle bag: all six tracks, no immediate repeat at a bag boundary. */
public final class MusicPlaylist {
  private final ArrayDeque<Integer> bag = new ArrayDeque<>();
  private int last = -1;

  public int next(Random random) {
    if (bag.isEmpty()) {
      var items = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5));
      Collections.shuffle(items, random);
      if (items.getFirst() == last) Collections.swap(items, 0, 1);
      bag.addAll(items);
    }
    last = bag.removeFirst();
    return last;
  }

  public static int silenceTicks(Random random, int minimumSeconds, int maximumSeconds) {
    int lo = Math.max(5, minimumSeconds), hi = Math.max(lo, maximumSeconds);
    return 20 * (lo + random.nextInt(hi - lo + 1));
  }
}
