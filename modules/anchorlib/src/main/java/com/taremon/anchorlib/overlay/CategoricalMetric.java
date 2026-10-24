package com.taremon.anchorlib.overlay;

import java.util.*;

public record CategoricalMetric<C>(
    String id, OverlayText label, List<Category> categories, int alpha, Provider<C> provider)
    implements OverlayMetric<C> {
  public record Category(String id, OverlayText label, int bit, int rgb) {
    public Category {
      if (bit <= 0 || bit > 128 || Integer.bitCount(bit) != 1 || rgb < 0 || rgb > 0xffffff)
        throw new IllegalArgumentException();
      Objects.requireNonNull(id);
      Objects.requireNonNull(label);
    }

    public boolean matches(int mask) {
      return (mask & bit) != 0;
    }
  }

  @FunctionalInterface
  public interface Provider<C> {
    int sample(C context, int relativeX, int relativeY, int relativeZ);
  }

  public CategoricalMetric {
    categories = List.copyOf(categories);
    if (categories.isEmpty() || alpha <= 0 || alpha >= 255) throw new IllegalArgumentException();
    Objects.requireNonNull(label);
    Objects.requireNonNull(provider);
    int used = 0;
    var ids = new HashSet<String>();
    for (var c : categories) {
      if ((used & c.bit()) != 0 || !ids.add(c.id()))
        throw new IllegalArgumentException("Duplicate category");
      used |= c.bit();
    }
  }

  public Family family() {
    return Family.BLOCK_CATEGORICAL;
  }

  public Category category(String id) {
    return categories.stream().filter(c -> c.id().equals(id)).findFirst().orElse(null);
  }

  public int allowedMask() {
    int mask = 0;
    for (var c : categories) mask |= c.bit();
    return mask;
  }
}
