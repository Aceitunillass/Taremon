package com.taremon.anchorlib.overlay;

/** Relative block coordinates, exclusive maxima. Flattened indices never refer to cells. */
public record BlockBox(int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ) {
  public static final int MAX_BLOCKS = 1000000;

  public BlockBox {
    long count = (long) sizeX * sizeY * sizeZ;
    if (sizeX <= 0
        || sizeY <= 0
        || sizeZ <= 0
        || sizeX > 512
        || sizeY > 512
        || sizeZ > 512
        || count > MAX_BLOCKS
        || minX < -4096
        || minY < -4096
        || minZ < -4096
        || minX + sizeX > 4096
        || minY + sizeY > 4096
        || minZ + sizeZ > 4096) throw new IllegalArgumentException("Bounded block volume required");
  }

  public int count() {
    return sizeX * sizeY * sizeZ;
  }

  public int index(int x, int y, int z) {
    if (x < minX
        || x >= minX + sizeX
        || y < minY
        || y >= minY + sizeY
        || z < minZ
        || z >= minZ + sizeZ) return -1;
    return ((y - minY) * sizeX + x - minX) * sizeZ + z - minZ;
  }

  public int x(int i) {
    check(i);
    return minX + (i / sizeZ) % sizeX;
  }

  public int y(int i) {
    check(i);
    return minY + i / (sizeX * sizeZ);
  }

  public int z(int i) {
    check(i);
    return minZ + i % sizeZ;
  }

  private void check(int i) {
    if (i < 0 || i >= count()) throw new IllegalArgumentException();
  }
}
