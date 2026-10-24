package com.taremon.shores.biology;

import com.taremon.anchorlib.environmentmodule.field.WaterBodyProfile;

/** Shores-only effective dissolved oxygen. Rates are per simulation tick. */
public final class OxygenEcology {
  private OxygenEcology() {}

  public static double capacity(double temperature, double salinity) {
    return (1 - .32 * CellResources.clamp(temperature)) * (1 - .12 * CellResources.clamp(salinity));
  }

  public static double basalTarget(
      double temperature, double salinity, WaterBodyProfile body, double y) {
    if (!body.available()) return Double.NaN;
    double volumeDilution = 1 / Math.sqrt(Math.max(1, body.meanDepth()));
    double attenuation = Math.exp(-Math.max(0, body.surfaceY() - y - 1) / (5 + 12 * body.mixing()));
    return capacity(temperature, salinity) * body.exposure() * volumeDilution * attenuation;
  }

  public static void atmosphere(
      CellResources cell, double ticks, WaterBodyProfile body, double y, double temperature) {
    if (!(ticks > 0) || !body.available()) return;
    cell.oxygenKnown = true;
    double target = basalTarget(temperature, cell.salinity, body, y);
    // Closed pools have no atmospheric source. Their oxygen changes through actual
    // metabolism/exchange.
    if (body.exposure() <= 0) return;
    double rate = BiologyRates.get("oxygen_reaeration") * (1 + 2 * body.mixing());
    // Depth/exposure attenuate incoming air, not an oxygen sink throughout the water column.
    // Existing dissolved oxygen is consumed by paid respiration, not by this source estimate.
    cell.oxygen =
        CellResources.clamp(
            cell.oxygen + Math.max(0, target - cell.oxygen) * (-Math.expm1(-rate * ticks)));
  }

  public static double consume(CellResources c, double amount) {
    if (!(c.waterVolume > 0) || !Double.isFinite(c.waterVolume)) return 0;
    double paid =
        Math.min(CellResources.safe(amount), CellResources.clamp(c.oxygen) * c.waterVolume);
    c.oxygen = CellResources.clamp(c.oxygen - paid / c.waterVolume);
    if (paid > 0) c.revision++;
    return paid;
  }

  public static void produce(CellResources c, double organicAssimilation) {
    if (!(c.waterVolume > 0)
        || !Double.isFinite(c.waterVolume)
        || !(organicAssimilation > 0)
        || !Double.isFinite(organicAssimilation)) return;
    c.oxygen =
        CellResources.clamp(
            c.oxygen
                + organicAssimilation * BiologyRates.get("photosynthetic_oxygen") / c.waterVolume);
  }

  /** Pair flux is conservative in oxygen inventory, even for partially wet cells. */
  public static void exchange(CellResources a, CellResources b, double ticks) {
    if (!(ticks > 0) || !a.aquatic || !b.aquatic || !a.oxygenKnown || !b.oxygenKnown) return;
    double flux =
        (a.oxygen - b.oxygen)
            * Math.min(a.waterVolume, b.waterVolume)
            * Math.min(.08, -Math.expm1(-BiologyRates.get("oxygen_exchange") * ticks));
    a.oxygen = CellResources.clamp(a.oxygen - flux / a.waterVolume);
    b.oxygen = CellResources.clamp(b.oxygen + flux / b.waterVolume);
    if (flux != 0) {
      a.revision++;
      b.revision++;
    }
  }

  public static double aerobic(double oxygen) {
    return CellResources.clamp(oxygen / .25);
  }
}
