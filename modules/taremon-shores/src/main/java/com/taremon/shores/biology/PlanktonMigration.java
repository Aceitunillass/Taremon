package com.taremon.shores.biology;

/** Conservative aggregate transfers. No entities, IDs, physiology updates or sessile movement. */
public final class PlanktonMigration {
  public static final int PERIOD_UNITS = 40, WORK_BUDGET = 2, QUEUE_LIMIT = 64;
  public static final double FRACTION = .12;

  private PlanktonMigration() {}

  public static boolean connected(int sourceMask, int destinationMask, int axis, int sign) {
    if (axis < 0 || axis > 2 || (sign != -1 && sign != 1)) throw new IllegalArgumentException();
    int from = sign > 0 ? 2 : 0, to = 2 - from;
    for (int a = 0; a < 3; a++)
      for (int b = 0; b < 3; b++) {
        int s =
            switch (axis) {
              case 0 -> a * 9 + from * 3 + b;
              case 1 -> from * 9 + b * 3 + a;
              default -> b * 9 + a * 3 + from;
            };
        int d =
            switch (axis) {
              case 0 -> a * 9 + to * 3 + b;
              case 1 -> to * 9 + b * 3 + a;
              default -> b * 9 + a * 3 + to;
            };
        if ((sourceMask & (1 << s)) != 0 && (destinationMask & (1 << d)) != 0) return true;
      }
    return false;
  }

  public static double transfer(
      CellResources from, CellResources to, boolean zoo, double fraction) {
    if (from == to || !from.known || !to.known || !from.aquatic || !to.aquatic) return 0;
    var r = zoo ? CellResources.Resource.ZOOPLANKTON : CellResources.Resource.PHYTOPLANKTON;
    double existing = to.amount(r), moved = from.amount(r) * CellResources.clamp(fraction);
    if (!(moved > 0)) return 0;
    double w = moved / (existing + moved);
    if (zoo) {
      to.zooCondition += (from.zooCondition - to.zooCondition) * w;
      to.zooPotential += (from.zooPotential - to.zooPotential) * w;
      to.zooComposition += (from.zooComposition - to.zooComposition) * w;
    } else to.phytoVisualCondition += (from.phytoVisualCondition - to.phytoVisualCondition) * w;

    (zoo ? to.zooGenetics : to.phytoGenetics).mix(zoo ? from.zooGenetics : from.phytoGenetics, w);
    // Credit exactly the debit; all masses retain their existing native units.
    moved = from.take(r, moved);
    to.add(r, moved);
    (zoo ? to.zooBehavior : to.phytoBehavior).blend(zoo ? from.zooBehavior : from.phytoBehavior, w);
    return moved;
  }
}
