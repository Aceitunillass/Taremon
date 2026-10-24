package com.taremon.anchorlib.environmentmodule.ocean;

import com.taremon.anchorlib.environment.*;
import java.util.Arrays;

/** Aquatic phase of MarineEnvironment. One conservative face flux drives both tracers and public currents.
 * No world queries, no stochastic forcing, no density persistence; closed/unloaded faces are impermeable.
 * Pressure projection is a graph Neumann solve. Pairwise transfers preserve salt and thermal content.
 */
public final class FiniteVolumeOcean {
  public interface Cells {
    int count();

    int index(int cursor);

    boolean wet(int index);

    int mask(int index);

    double volume(int index);

    double salinity(int index);

    double temperature(int index);

    double velocity(int index, int axis);

    void publish(int index, double salinity, double temperature, double x, double y, double z);
  }

  public static final double DIFFUSIVITY = .0005; // block^2 / simulation tick, subgrid mixing
  private final AnchorTopology topology;
  private final int[] active;
  private final boolean[] valid;
  private final double[] volume,
      salt,
      heat,
      rho,
      vx,
      vy,
      vz,
      area,
      flux,
      diagonal,
      pressure,
      residual,
      z,
      direction,
      product,
      ds,
      dh;
  private final int[] edgeFrom, edgeTo;
  private final double[] edgeArea;
  private int edgeCount;
  private final boolean warmStart;
  private final RectangularPressure rectangular;
  public boolean rectangularUsed;
  private int count;
  public int pressureIterations, substeps;
  public double saltBefore, saltAfter, divergenceBefore, divergenceAfter, energyBefore, energyAfter;

  public FiniteVolumeOcean(AnchorGeometry geometry) {
    this(geometry, true);
  }

  public FiniteVolumeOcean(AnchorGeometry geometry, boolean warmStart) {
    this.warmStart = warmStart;
    rectangular = new RectangularPressure(geometry);
    topology = AnchorTopology.of(geometry);
    int n = topology.count();
    active = new int[n];
    edgeFrom = new int[3 * n];
    edgeTo = new int[3 * n];
    edgeArea = new double[3 * n];
    valid = new boolean[n];
    volume = new double[n];
    salt = new double[n];
    heat = new double[n];
    rho = new double[n];
    vx = new double[n];
    vy = new double[n];
    vz = new double[n];
    area = new double[3 * n];
    flux = new double[3 * n];
    diagonal = new double[n];
    pressure = new double[n];
    residual = new double[n];
    z = new double[n];
    direction = new double[n];
    product = new double[n];
    ds = new double[n];
    dh = new double[n];
  }

  public void step(Cells cells, double dt, boolean thermal) {
    step(cells, dt, thermal, 1);
  }

  public void step(Cells cells, double dt, boolean thermal, double forcing) {
    if (!(dt > 0)) return;
    for (int a = 0; a < count; a++) valid[active[a]] = false;
    count = 0;
    saltBefore = saltAfter = 0;
    for (int a = 0; a < cells.count(); a++) {
      int i = cells.index(a);
      if (i < 0 || !cells.wet(i)) continue;
      double v = cells.volume(i), s = cells.salinity(i), t = cells.temperature(i);
      if (!(v > 0) || !Double.isFinite(s) || !Double.isFinite(t)) continue;
      active[count++] = i;
      valid[i] = true;
      volume[i] = v;
      salt[i] = s;
      heat[i] = t;
      rho[i] = Seawater.density(thermal ? t : .5, s);
      vx[i] = cells.velocity(i, 0);
      vy[i] = cells.velocity(i, 1);
      vz[i] = cells.velocity(i, 2);
      saltBefore += v * s;
      if (!warmStart) pressure[i] = 0;
      residual[i] = diagonal[i] = 0;
      for (int axis = 0; axis < 3; axis++) {
        area[i * 3 + axis] = flux[i * 3 + axis] = 0;
      }
    }
    // A spatially uniform hydrostatic force is annihilated by the projection. Density contrasts
    // supply buoyant work.
    double impulse = -Math.expm1(-.02 * dt) / .02;
    for (int a = 0; a < count; a++) {
      int i = active[a];
      vy[i] += -Seawater.GRAVITY * (rho[i] - 1025) / 1025 * impulse * forcing;
    }
    energyBefore = 0;
    edgeCount = 0;
    for (int a = 0; a < count; a++) {
      int i = active[a];
      for (int axis = 0; axis < 3; axis++) {
        int j = topology.neighbor(i, axis * 2 + 1);
        if (j < 0 || !valid[j]) continue;
        double w = WaterFaces.open(cells.mask(i), cells.mask(j), axis * 2 + 1);
        if (w == 0) continue;
        int e = i * 3 + axis;
        area[e] = w;
        edgeFrom[edgeCount] = i;
        edgeTo[edgeCount] = j;
        edgeArea[edgeCount++] = w;
        double q = w * .5 * (component(i, axis) + component(j, axis));
        flux[e] = q;
        residual[i] += q;
        residual[j] -= q;
        diagonal[i] += w;
        diagonal[j] += w;
        energyBefore += q * q / w;
      }
    }
    divergenceBefore = maxResidual();
    project();
    energyAfter = 0;
    for (int a = 0; a < count; a++) {
      int i = active[a];
      for (int axis = 0; axis < 3; axis++) {
        int e = i * 3 + axis;
        double w = area[e];
        if (w == 0) continue;
        int j = topology.neighbor(i, axis * 2 + 1);
        flux[e] -= w * (pressure[i] - pressure[j]);
        energyAfter += flux[e] * flux[e] / w;
      }
    }
    for (int a = 0; a < count; a++) residual[active[a]] = 0;
    double courant = 0;
    for (int a = 0; a < count; a++) {
      int i = active[a];
      double out = 0;
      for (int axis = 0; axis < 3; axis++) {
        int e = i * 3 + axis, j = topology.neighbor(i, axis * 2);
        double qp = flux[e], qm = j >= 0 && valid[j] ? flux[j * 3 + axis] : 0;
        residual[i] += qp - qm;
        out +=
            Math.max(0, qp)
                + Math.max(0, -qm)
                + DIFFUSIVITY / 3 * (area[e] + (j >= 0 && valid[j] ? area[j * 3 + axis] : 0));
      }
      courant = Math.max(courant, out / volume[i]);
    }
    divergenceAfter = maxResidual();
    substeps = Math.max(1, (int) Math.ceil(dt * courant / .45));
    double h = dt / substeps;
    for (int step = 0; step < substeps; step++) {
      for (int a = 0; a < count; a++) {
        int i = active[a];
        ds[i] = dh[i] = 0;
      }
      for (int a = 0; a < count; a++) {
        int i = active[a];
        for (int axis = 0; axis < 3; axis++) {
          int e = i * 3 + axis;
          double w = area[e];
          if (w == 0) continue;
          int j = topology.neighbor(i, axis * 2 + 1);
          double q = flux[e];
          double s =
              h * (q * (q >= 0 ? salt[i] : salt[j]) + DIFFUSIVITY * w / 3 * (salt[i] - salt[j]));
          double t = h * q * (q >= 0 ? heat[i] : heat[j]);
          ds[i] -= s;
          ds[j] += s;
          dh[i] -= t;
          dh[j] += t;
        }
      }
      for (int a = 0; a < count; a++) {
        int i = active[a];
        salt[i] += ds[i] / volume[i];
        heat[i] += dh[i] / volume[i];
      }
    }
    for (int a = 0; a < count; a++) {
      int i = active[a];
      saltAfter += salt[i] * volume[i];
      cells.publish(i, salt[i], heat[i], projected(i, 0), projected(i, 1), projected(i, 2));
    }
  }

  private double component(int i, int a) {
    return a == 0 ? vx[i] : a == 1 ? vy[i] : vz[i];
  }

  private double projected(int i, int axis) {
    int e = i * 3 + axis, j = topology.neighbor(i, axis * 2);
    double w = area[e], q = flux[e];
    if (j >= 0 && valid[j]) {
      w += area[j * 3 + axis];
      q += flux[j * 3 + axis];
    }
    return w == 0 ? 0 : q / w;
  }

  private double maxResidual() {
    double max = 0;
    for (int a = 0; a < count; a++) max = Math.max(max, Math.abs(residual[active[a]]));
    return max;
  }

  private void project() {
    rectangularUsed =
        warmStart && rectangular.solve(active, count, valid, area, residual, pressure);
    double rhs = 0;
    for (int a = 0; a < count; a++) {
      int i = active[a];
      if (diagonal[i] > 0) rhs += residual[i] * residual[i] / diagonal[i];
    }
    // Retain only a numerical initial guess. Recompute A*p against the current graph and solve the
    // fresh residual.
    // Changed terrain, wet masks, loading or sources never turn a cached pressure into a published
    // answer.
    if (warmStart && rhs > 0) {
      for (int a = 0; a < count; a++) product[active[a]] = 0;
      for (int e = 0; e < edgeCount; e++) {
        int i = edgeFrom[e], j = edgeTo[e];
        double q = edgeArea[e] * (pressure[i] - pressure[j]);
        product[i] += q;
        product[j] -= q;
      }
      for (int a = 0; a < count; a++) {
        int i = active[a];
        residual[i] -= product[i];
      }
    } else for (int a = 0; a < count; a++) pressure[active[a]] = 0;
    double rr = 0;
    for (int a = 0; a < count; a++) {
      int i = active[a];
      z[i] = diagonal[i] > 0 ? residual[i] / diagonal[i] : 0;
      direction[i] = z[i];
      rr += residual[i] * z[i];
    }
    double tolerance = Math.max(1e-28, rhs * 1e-20);
    pressureIterations = 0;
    for (; pressureIterations < 320 && rr > tolerance; pressureIterations++) {
      for (int a = 0; a < count; a++) product[active[a]] = 0;
      for (int e = 0; e < edgeCount; e++) {
        int i = edgeFrom[e], j = edgeTo[e];
        double q = edgeArea[e] * (direction[i] - direction[j]);
        product[i] += q;
        product[j] -= q;
      }
      double den = 0;
      for (int a = 0; a < count; a++) {
        int i = active[a];
        den += direction[i] * product[i];
      }
      if (!(den > 0)) break;
      double alpha = rr / den, next = 0;
      for (int a = 0; a < count; a++) {
        int i = active[a];
        pressure[i] += alpha * direction[i];
        residual[i] -= alpha * product[i];
        z[i] = diagonal[i] > 0 ? residual[i] / diagonal[i] : 0;
        next += residual[i] * z[i];
      }
      double beta = next / rr;
      for (int a = 0; a < count; a++) {
        int i = active[a];
        direction[i] = z[i] + beta * direction[i];
      }
      rr = next;
    }
  }
}
