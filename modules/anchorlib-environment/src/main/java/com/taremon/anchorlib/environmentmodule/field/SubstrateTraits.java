package com.taremon.anchorlib.environmentmodule.field;

/** Stable physical material categories, independent of Minecraft tag binding. */
public enum SubstrateTraits {
  GRANULAR,
  MUDDY,
  CONSOLIDATED,
  ROUGH,
  POROUS,
  CALCAREOUS,
  BIOGENIC;
  public final long bit = 1L << ordinal();
  private static final SubstrateTraits[] VALUES = values();

  public static String describe(long mask) {
    StringBuilder text = new StringBuilder();
    for (var t : VALUES)
      if ((mask & t.bit) != 0) {
        if (!text.isEmpty()) text.append(", ");
        text.append(t.name().toLowerCase(java.util.Locale.ROOT));
      }
    return text.isEmpty() ? "unclassified" : text.toString();
  }
}
