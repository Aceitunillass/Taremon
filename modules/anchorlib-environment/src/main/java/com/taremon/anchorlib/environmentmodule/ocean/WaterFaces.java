package com.taremon.anchorlib.environmentmodule.ocean;

/** Bit order agrees with the existing biological 3x3x3 survey: y*9+x*3+z. */
public final class WaterFaces {
  private WaterFaces() {}

  public static int open(int from, int to, int face) {
    int count = 0, axis = face / 2, side = (face & 1) == 0 ? 0 : 2;
    for (int a = 0; a < 3; a++)
      for (int b = 0; b < 3; b++) {
        int i =
            axis == 0
                ? a * 9 + side * 3 + b
                : axis == 1 ? side * 9 + a * 3 + b : a * 9 + b * 3 + side;
        int j =
            axis == 0
                ? a * 9 + (2 - side) * 3 + b
                : axis == 1 ? (2 - side) * 9 + a * 3 + b : a * 9 + b * 3 + 2 - side;
        if ((from & (1 << i)) != 0 && (to & (1 << j)) != 0) count++;
      }
    return count;
  }
}
