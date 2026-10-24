package com.taremon.shores.biology;

import java.util.Locale;

/** Cropped native texels, distinct quarter-block roots, single-sided sheets in the NO_CULL pass. */
public final class AlgalGeometry {
  public static String texture(BiologyNetwork.Individual o) {
    return "taremon_shores:block/algae/"
        + AlgalMorph.network(o.algalMorph()).name().toLowerCase(Locale.ROOT)
        + "_p"
        + o.phenotype();
  }

  public static int mask(BiologyNetwork.Individual o) {
    return o.surfaceMask() < 0
        ? AlgalSurfaceLayout.fallback(o.seed(), o.biomass())
        : o.surfaceMask();
  }

  public static int color(BiologyNetwork.Individual o) {
    return 0xFF000000 | AlgalMorph.network(o.algalMorph()).color(o.condition(), o.phenotype());
  }

  public static void emit(BiologyNetwork.Individual o, BiologyVisuals.Quad out) {
    int mask = mask(o), color = color(o);
    String base = texture(o).replace("_p" + o.phenotype(), "");
    int phase = Math.floorMod((int) o.seed(), 255) - 127;

    boolean carpet = AlgalMorph.network(o.algalMorph()) == AlgalMorph.CLADOPHORA;
    // Greedy rectangular mat runs preserve the exact quarter-site mask and native UV density.
    int remaining = mask;
    while (remaining != 0) {
      int site = Integer.numberOfTrailingZeros(remaining),
          col = site % 4,
          row = site / 4,
          width = 1,
          height = 1;
      while (col + width < 4 && (remaining & (1 << (site + width))) != 0) width++;
      int rowBits = ((1 << width) - 1) << col;
      while (row + height < 4 && ((remaining >>> ((row + height) * 4)) & rowBits) == rowBits)
        height++;
      for (int y = 0; y < height; y++) remaining &= ~(rowBits << ((row + y) * 4));
      float x = -.5f + col * .25f,
          z = -.5f + row * .25f,
          w = width * .25f,
          d = height * .25f,
          h = 1 / 16f;
      float u = col * .25f, v = row * .25f;
      float[] mat = {x, h, z, x + w, h, z, x + w, h, z + d, x, h, z + d};
      out.emit(
          0,
          color,
          base + "_mat_p" + o.phenotype(),
          region(o,phase,x,z,w,d),
          BiologyVisuals.orient(mat, o.face(), o.x(), o.y(), o.z()),
          new float[] {u, v, u + w, v, u + w, v + d, u, v + d});
    }
    if (carpet) return;
    // Adjacent stems share an authored four-column atlas. A full face needs eight frond sheets,
    // not thirty-two, without stretching any texel or filling an unoccupied plot.
    for (int axis = 0; axis < 2; axis++)
      for (int line = 0; line < 4; line++) {
        int n = 0;
        while (n < 4) {
          int site = axis == 0 ? line * 4 + n : n * 4 + line;
          if ((mask & (1 << site)) == 0) {
            n++;
            continue;
          }
          int first = n++;
          while (n < 4 && (mask & (1 << (axis == 0 ? line * 4 + n : n * 4 + line))) != 0) n++;
          float lo = -.5f + first * .25f, hi = -.5f + n * .25f, center = -.375f + line * .25f;
          float[] xyz =
              axis == 0
                  ? new float[] {lo, 0, center, hi, 0, center, hi, 1, center, lo, 1, center}
                  : new float[] {center, 0, lo, center, 0, hi, center, 1, hi, center, 1, lo};
          float[] uv = {first * .25f, 1, n * .25f, 1, n * .25f, 0, first * .25f, 0};
          out.emit(
              0,
              color,
              base + "_tile_p" + o.phenotype(),
              axis == 0 ? region(o,phase,lo,-.5f+line*.25f,hi-lo,.25f)
                  : region(o,phase,-.5f+line*.25f,lo,.25f,hi-lo),
              BiologyVisuals.orient(xyz, o.face(), o.x(), o.y(), o.z()),
              uv);
        }
      }
  }

  /** Quantized quarter-plot extents in the existing motion channel, no extra vertices or UV scaling. */
  private static BiologyVisuals.Motion region(BiologyNetwork.Individual o,int phase,
      float x,float z,float width,float depth) {
    var pivot=BiologyVisuals.orient(new float[]{x+width/2,0,z+depth/2},o.face(),o.x(),o.y(),o.z());
    int code=(Math.round(width*4)-1)+4*(Math.round(depth*4)-1)+1;
    return new BiologyVisuals.Motion(1+o.face(),phase,(code+.25f)/127f,pivot[0],pivot[1],pivot[2]);
  }

  private AlgalGeometry() {}
}
