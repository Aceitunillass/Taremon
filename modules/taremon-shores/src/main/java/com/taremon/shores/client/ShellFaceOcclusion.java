package com.taremon.shores.client;

/** Neighbouring voxel origins are only a hint: transformed surfaces must actually coincide. */
public final class ShellFaceOcclusion {
  public static boolean sameSurface(float[] a, float[] b) {
    if (a.length != 12 || b.length != 12) return false;
    for (int i = 0; i < 4; i++) {
      boolean found = false;
      for (int k = 0; k < 4; k++) {
        double d = 0;
        for (int axis = 0; axis < 3; axis++) {
          double v = a[i * 3 + axis] - b[k * 3 + axis];
          d += v * v;
        }
        if (d < 1e-12) {
          found = true;
          break;
        }
      }
      if (!found) return false;
    }
    return true;
  }

  private ShellFaceOcclusion() {}
}
