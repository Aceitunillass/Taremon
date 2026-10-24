package com.taremon.shores.biology;

import com.taremon.anchorlib.environment.CellKey3D;
import com.taremon.anchorlib.environment.MarineCellGrid;
import java.util.*;

/** Client-only aggregate transfer presentation, expressed in simulation time, not entity health or AI. */
public final class BiologyTransit {
  public static final int LIMIT = 96;
  public static final double DURATION = 20;
  public final BiologyNetwork.Transfer event;
  public final int slot;
  public final double start;
  public final float[] from, to;
  public final BiologyLayout.Bounds corridor;

  public BiologyTransit(
      BiologyNetwork.Transfer e,
      int slot,
      double start,
      float[] from,
      float[] to,
      BiologyLayout.Bounds corridor) {
    this.event = e;
    this.slot = slot;
    this.start = start;
    this.from = from.clone();
    this.to = to.clone();
    this.corridor = corridor;
  }

  public double progress(double clock) {
    return Math.max(0, Math.min(1, (clock - start) / DURATION));
  }

  public double remaining(double clock) {
    return event.mass() * (1 - progress(clock));
  }

  public double[] offset(double clock) {
    double t = progress(clock), s = t * t * (3 - 2 * t);
    return new double[] {(to[0] - from[0]) * s, (to[1] - from[1]) * s, (to[2] - from[2]) * s};
  }

  public void uniforms(float[] data, double clock) {
    var d = offset(clock);
    int i = slot * 4;
    for (int a = 0; a < 3; a++) data[i + a] = (float) d[a];
    data[i + 3] = (float) (1 - progress(clock));
  }

  /** Choose an actual open shared water boundary. Keep its swept corridor empty in both cells. */
  public static BiologyTransit route(
      BiologyNetwork.Transfer e,
      int slot,
      double start,
      BiologyNetwork.Cell source,
      BiologyNetwork.Cell destination,
      BiologyVisuals.Seagrass grass,
      Collection<BiologyLayout.Bounds> reserved) {
    if (source == null || destination == null) return null;
    long a = e.geometry().keyAtIndex(e.from()), b = e.geometry().keyAtIndex(e.to());
    int[] origin = {CellKey3D.x(a) * 3, CellKey3D.y(a) * 3, CellKey3D.z(a) * 3},
        delta =
            {
              CellKey3D.x(b) - CellKey3D.x(a),
              CellKey3D.y(b) - CellKey3D.y(a),
              CellKey3D.z(b) - CellKey3D.z(a)
            };
    int axis = delta[0] != 0 ? 0 : delta[1] != 0 ? 1 : 2, sign = delta[axis];
    var solids = new ArrayList<BiologyLayout.Bounds>(reserved);
    solids.addAll(BiologyLayout.solid(source, grass));
    solids.addAll(BiologyLayout.solid(destination, grass));
    int first = Math.floorMod((int) e.sequence(), 9);
    for (int n = 0; n < 9; n++) {
      int transverse = (first + n) % 9;
      int[] p = new int[3], q = new int[3];
      p[axis] = sign > 0 ? 2 : 0;
      q[axis] = sign > 0 ? 0 : 2;
      p[(axis + 1) % 3] = q[(axis + 1) % 3] = transverse / 3;
      p[(axis + 2) % 3] = q[(axis + 2) % 3] = transverse % 3;
      int si = p[1] * 9 + p[0] * 3 + p[2], di = q[1] * 9 + q[0] * 3 + q[2];
      if ((source.waterMask() & (1 << si)) == 0 || (destination.waterMask() & (1 << di)) == 0)
        continue;
      for (float transverseOffset : new float[] {.5f, .25f, .75f})
        for (float secondOffset : new float[] {.5f, .25f, .75f}) {
          float[] from = new float[3], to = new float[3];
          for (int k = 0; k < 3; k++) {
            from[k] =
                origin[k]
                    - 1
                    + p[k]
                    + (k == axis ? .5f : k == (axis + 1) % 3 ? transverseOffset : secondOffset);
            to[k] = from[k] + delta[k];
          }
          var corridor =
              new BiologyLayout.Bounds(
                  Math.min(from[0], to[0]) - .36,
                  Math.min(from[1], to[1]) - .15,
                  Math.min(from[2], to[2]) - .36,
                  Math.max(from[0], to[0]) + .36,
                  Math.max(from[1], to[1]) + .23,
                  Math.max(from[2], to[2]) + .36);
          if (wet(corridor, source, destination) && solids.stream().noneMatch(corridor::intersects))
            return new BiologyTransit(e, slot, start, from, to, corridor);
        }
    }
    return null;
  }

  private static boolean wet(BiologyLayout.Bounds r, BiologyNetwork.Cell a, BiologyNetwork.Cell b) {
    for (int x = (int) Math.floor(r.x0()); x < Math.ceil(r.x1()); x++)
      for (int y = (int) Math.floor(r.y0()); y < Math.ceil(r.y1()); y++)
        for (int z = (int) Math.floor(r.z0()); z < Math.ceil(r.z1()); z++) {
          boolean found = false;
          for (var c : List.of(a, b)) {
            long k = c.geometry().keyAtIndex(c.index());
            int X = x - CellKey3D.x(k) * 3 + 1,
                Y = y - CellKey3D.y(k) * 3 + 1,
                Z = z - CellKey3D.z(k) * 3 + 1;
            if (X >= 0
                && X < 3
                && Y >= 0
                && Y < 3
                && Z >= 0
                && Z < 3
                && (c.waterMask() & (1 << (Y * 9 + X * 3 + Z))) != 0) found = true;
          }
          if (!found) return false;
        }
    return true;
  }

  public void geometry(BiologyVisuals.Quad out) {
    var kind = event.zoo() ? BiomassVisibility.Kind.ZOO : BiomassVisibility.Kind.PHYTO;
    int band = BiomassVisibility.band(kind, CellResources.normalize(event.mass()));
    if (band == 0) return;
    float x = from[0] - .03f, y = from[1], z = from[2] - .03f;
    int phase = (int) (event.sequence() * 17) % 127;
    var motion = new BiologyVisuals.Motion(7, phase, 0, x, y, z).action(2).flow(slot);
    BiologyVisuals.patch(
        event.zoo() ? 2 : 1,
        (24 + band * 4) << 24 | (event.zoo() ? 0xBCDDE6 : 0x83C78A),
        motion,
        x,
        y,
        z,
        .06f,
        out);
  }
}
