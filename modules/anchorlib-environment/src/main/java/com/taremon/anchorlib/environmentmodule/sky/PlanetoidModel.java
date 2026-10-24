package com.taremon.anchorlib.environmentmodule.sky;

import java.util.List;

/** Connected irregular clumps; each element is one real Minecraft pixel (1/16 block). */
public final class PlanetoidModel {
  public record Voxel(int x, int y, int z) {}

  private static final List<Voxel> SMALL = List.of(new Voxel(0, 0, 0), new Voxel(1, 0, 0));
  private static final List<Voxel> LARGE =
      List.of(
          new Voxel(0, 0, 0),
          new Voxel(1, 0, 0),
          new Voxel(2, 0, 0),
          new Voxel(-1, 0, 0),
          new Voxel(0, 1, 0),
          new Voxel(1, 1, 0),
          new Voxel(0, 0, 1),
          new Voxel(1, 0, 1),
          new Voxel(0, -1, 0),
          new Voxel(-1, 0, 1),
          new Voxel(2, 0, -1));

  public static List<Voxel> voxels(int satellite) {
    return satellite == 0 ? SMALL : LARGE;
  }

  public static int hiddenFaces(List<Voxel> model, Voxel v) {
    int[][] directions = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
    int mask = 0;
    for (int face = 0; face < 6; face++) {
      var d = directions[face];
      if (model.contains(new Voxel(v.x + d[0], v.y + d[1], v.z + d[2]))) mask |= 1 << face;
    }
    return mask;
  }

  private PlanetoidModel() {}
}
