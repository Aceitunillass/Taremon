package com.taremon.shores.ecology;

import com.google.gson.JsonObject;

/** Historical growth-credit conversion only; this never scales the rendered model. */
public final class LegacyShellScale {
  public static double read(JsonObject document, String resource) {
    if (!document.has("removed_interior_voxels")) return 1;
    long count = count(document, "count", resource);
    long removed = count(document, "removed_interior_voxels", resource);
    if (count + removed == 0)
      throw new IllegalArgumentException("Zero legacy shell voxel total: " + resource);
    return (double) count / (count + removed);
  }

  private static long count(JsonObject document, String field, String resource) {
    var value = document.get(field);
    if (value == null || !value.isJsonPrimitive())
      throw new IllegalArgumentException("Missing legacy shell count " + field + ": " + resource);
    double number = value.getAsDouble();
    if (!Double.isFinite(number) || number < 0 || number > Integer.MAX_VALUE || number != Math.rint(number))
      throw new IllegalArgumentException("Invalid legacy shell count " + field + ": " + resource);
    return (long) number;
  }

  private LegacyShellScale() {}
}
