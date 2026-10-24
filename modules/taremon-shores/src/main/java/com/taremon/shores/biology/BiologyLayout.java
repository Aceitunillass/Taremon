package com.taremon.shores.biology;

import com.taremon.anchorlib.environment.CellKey3D;
import com.taremon.anchorlib.environment.MarineCellGrid;
import java.util.*;

/** Shared swept-space reservations, bounded to one aggregate cell; no world/entity queries. */
public final class BiologyLayout {
  public record Bounds(double x0, double y0, double z0, double x1, double y1, double z1) {
    public boolean intersects(Bounds b) {
      return x0 < b.x1 && b.x0 < x1 && y0 < b.y1 && b.y0 < y1 && z0 < b.z1 && b.z0 < z1;
    }

    public Bounds move(double x, double y, double z) {
      return new Bounds(x0 + x, y0 + y, z0 + z, x1 + x, y1 + y, z1 + z);
    }

    public Bounds pad(double p) {
      return new Bounds(x0 - p, y0 - p, z0 - p, x1 + p, y1 + p, z1 + p);
    }

    public static Bounds of(float[] xyz) {
      double[] a = {
        Double.POSITIVE_INFINITY,
        Double.POSITIVE_INFINITY,
        Double.POSITIVE_INFINITY,
        Double.NEGATIVE_INFINITY,
        Double.NEGATIVE_INFINITY,
        Double.NEGATIVE_INFINITY
      };
      for (int i = 0; i < xyz.length; i += 3)
        for (int k = 0; k < 3; k++) {
          a[k] = Math.min(a[k], xyz[i + k]);
          a[k + 3] = Math.max(a[k + 3], xyz[i + k]);
        }
      return new Bounds(a[0], a[1], a[2], a[3], a[4], a[5]);
    }
  }

  public record Site(float x, float y, float z, int variant, int yaw, Bounds bounds) {}

  public final List<Bounds> occupied = new ArrayList<>();
  private final BiologyNetwork.Cell cell;
  private final float cx, cy, cz;
  private final int[] wet;

  public BiologyLayout(
      BiologyNetwork.Cell c, BiologyVisuals.Seagrass grass, Collection<Bounds> reservations) {
    cell = c;
    long k = c.geometry().keyAtIndex(c.index());
    cx = CellKey3D.x(k) * 3;
    cy = CellKey3D.y(k) * 3;
    cz = CellKey3D.z(k) * 3;
    wet =
        java.util.stream.IntStream.range(0, 27)
            .filter(i -> (c.waterMask() & (1 << i)) != 0)
            .toArray();
    occupied.addAll(solid(c, grass));
    var cellBounds = new Bounds(cx - 1, cy - 1, cz - 1, cx + 2, cy + 2, cz + 2);
    reservations.stream().filter(cellBounds::intersects).forEach(occupied::add);
  }

  public static List<Bounds> solid(BiologyNetwork.Cell c, BiologyVisuals.Seagrass grass) {
    var result = new ArrayList<Bounds>();
    for (var o : c.individuals())
      if (o.biomass() > 0) {
        if (o.kind() == 4) {
          result.add(
              new Bounds(
                  o.x() - .90, o.y() - .36, o.z() - .90, o.x() + 1.25, o.y() + .90, o.z() + .90));
        } else if (o.kind() >= 2) {
          result.add(
              new Bounds(
                  o.x() - .30, o.y() - .30, o.z() - .30, o.x() + .30, o.y() + .30, o.z() + .30));
        } else if (o.kind() == 0) {
          BiologyVisuals.organism(
              o, grass, (g, col, t, m, xyz, uv) -> result.add(Bounds.of(xyz).pad(.12)));
        } else {
          var units = CoralShape.units(o.seed());
          for (int i = 0; i < Math.min(12, Math.ceil(o.biomass())); i++) {
            var u = units.get(i);
            float x = u.x() * .25f - .125f + CoralShape.offsetX(o.seed()),
                y = u.y() * .25f,
                z = u.z() * .25f - .125f + CoralShape.offsetZ(o.seed());
            float[] corners = {x, y, z, x + .25f, y + .25f, z + .25f};
            result.add(
                Bounds.of(BiologyVisuals.orient(corners, o.face(), o.x(), o.y(), o.z())).pad(.015));
          }
        }
      }
    return result.stream().distinct().toList();
  }

  public boolean free(Bounds b) {
    return occupied.stream().noneMatch(b::intersects);
  }

  public boolean aquatic(Bounds b) {
    int x0 = (int) Math.floor(b.x0 - cx + 1),
        x1 = (int) Math.floor(b.x1 - cx + 1 - 1e-7),
        y0 = (int) Math.floor(b.y0 - cy + 1),
        y1 = (int) Math.floor(b.y1 - cy + 1 - 1e-7),
        z0 = (int) Math.floor(b.z0 - cz + 1),
        z1 = (int) Math.floor(b.z1 - cz + 1 - 1e-7);
    if (x0 < 0 || y0 < 0 || z0 < 0 || x1 > 2 || y1 > 2 || z1 > 2) return false;
    for (int x = x0; x <= x1; x++)
      for (int y = y0; y <= y1; y++)
        for (int z = z0; z <= z1; z++)
          if ((cell.waterMask() & (1 << (y * 9 + x * 3 + z))) == 0) return false;
    return true;
  }

  /** Exact swept envelope for aggregate patches, bounded attempts; never draws through dry geometry. */
  public Site placeAggregate(float side, int ordinal, long salt) {
    if (wet.length == 0) return null;
    var random = new Random(BiologyStore.mix(cell.seed() + salt + ordinal * 931L));
    for (int attempt = 0; attempt < 64; attempt++) {
      int block = wet[random.nextInt(wet.length)];
      float x = cx + (block % 9) / 3 - 1 + random.nextFloat() - side / 2,
          y = cy + block / 9 - 1 + random.nextFloat() - side / 2,
          z = cz + block % 3 - 1 + random.nextFloat() - side / 2;
      var bounds =
          new Bounds(x - .11, y - .11, z - .11, x + side + .11, y + side + .11, z + side + .11);
      if (aquatic(bounds) && free(bounds)) {
        occupied.add(bounds);
        return new Site(x, y, z, -1, 0, bounds);
      }
    }
    return null;
  }

  /** Try the requested shape, then actual smaller voxel species when a narrow wet pocket cannot fit it. */
  private Site lattice(int variant, int turn, Bounds envelope) {
    for (int block : wet)
      for (int iy = 1; iy <= 14; iy++)
        for (int ix = 1; ix <= 14; ix++)
          for (int iz = 1; iz <= 14; iz++) {
            float x = cx + (block % 9) / 3 - 1 + ix / 16f,
                y = cy + block / 9 - 1 + iy / 16f,
                z = cz + block % 3 - 1 + iz / 16f;
            var b = envelope.move(x, y, z).pad(.008);
            if (aquatic(b) && free(b)) {
              occupied.add(b);
              return new Site(x, y, z, variant, turn, b);
            }
          }
    return null;
  }

  public Site place(int requested, int yaw, int ordinal, long salt) {
    if (wet.length == 0) return null;
    if (wet.length < 4 && requested < 0)
      return lattice(requested, yaw, BiologyVisuals.envelope(requested, yaw));
    for (int fallback = 0; fallback < 3; fallback++) {
      int variant =
          fallback == 0
              ? (wet.length < 4 && requested >= 0 ? 8 + ordinal % 4 : requested)
              : fallback == 2 ? 8 : requested < 4 ? 4 + ordinal % 4 : 8 + ordinal % 4;
      int turn = variant >= 4 ? 0 : yaw;
      var envelope = BiologyVisuals.envelope(variant, turn, variant < 8);
      long seed = BiologyStore.mix(cell.seed() + salt + ordinal * 931L);
      var random = new Random(seed);
      int offset = Math.floorMod((int) seed, wet.length);
      for (int attempt = 0; attempt < 1024; attempt++) {
        int block = wet[(offset + attempt) % wet.length];
        float x = cx + (block % 9) / 3 - 1 + (1 + random.nextInt(14)) / 16f,
            y = cy + block / 9 - 1 + (1 + random.nextInt(14)) / 16f,
            z = cz + block % 3 - 1 + (1 + random.nextInt(14)) / 16f;
        var b = envelope.move(x, y, z).pad(.008);
        if (aquatic(b) && free(b)) {
          occupied.add(b);
          return new Site(x, y, z, variant, turn, b);
        }
      }
      if (requested < 0) break;
    }
    return null;
  }
}
