package com.taremon.shores.biology;

/** Detect a retained custom pose before adding another offset; no per-frame accumulation. */
public final class StablePoseOffset {
  public record Pose(float baseX, float baseZ, float x, float z) {}

  public static Pose next(
      float currentX, float currentZ, Pose previous, float offsetX, float offsetZ) {
    boolean retained =
        previous != null
            && Float.floatToIntBits(currentX) == Float.floatToIntBits(previous.x())
            && Float.floatToIntBits(currentZ) == Float.floatToIntBits(previous.z());
    float baseX = retained ? previous.baseX() : currentX,
        baseZ = retained ? previous.baseZ() : currentZ;
    return new Pose(baseX, baseZ, baseX + offsetX, baseZ + offsetZ);
  }

  private StablePoseOffset() {}
}
