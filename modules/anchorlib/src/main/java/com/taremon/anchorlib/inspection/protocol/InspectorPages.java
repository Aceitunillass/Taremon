package com.taremon.anchorlib.inspection.protocol;

import java.util.*;

public final class InspectorPages {
  public record Page<T>(int index, List<T> rows, boolean hasNext, int total) {
    public Page {
      rows = List.copyOf(rows);
    }
  }

  public static <T> Page<T> of(List<T> all, int page, int size) {
    if (size < 1 || size > 32) throw new IllegalArgumentException("page size");
    page = Math.max(0, Math.min(100000, page));
    int start = Math.min(all.size(), page * size), end = Math.min(all.size(), start + size);
    return new Page<>(page, all.subList(start, end), end < all.size(), all.size());
  }

  public static <T> Page<T> of(Iterator<T> all, int page, int size) {
    if (size < 1 || size > 32) throw new IllegalArgumentException("page size");
    page = Math.max(0, Math.min(100000, page));
    for (int i = 0; i < page * size && all.hasNext(); i++) all.next();
    var rows = new ArrayList<T>();
    while (rows.size() < size && all.hasNext()) rows.add(all.next());
    return new Page<>(page, rows, all.hasNext(), -1);
  }

  private InspectorPages() {}
}
