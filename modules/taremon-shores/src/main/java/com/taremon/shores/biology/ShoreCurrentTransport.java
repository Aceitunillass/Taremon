package com.taremon.shores.biology;

import com.taremon.shores.ecology.EcosystemData;
import com.taremon.anchorlib.biology.environment.ConservativeTransport;
import com.taremon.anchorlib.environment.*;
import net.minecraft.server.level.ServerLevel;

/** Adapter over the actual four existing stocks and cached water-face connectivity. */
public final class ShoreCurrentTransport implements ConservativeTransport.Pools {
  public final ConservativeTransport solver;
  private final EcosystemData.Anchor a;
  private final ServerLevel level;
  private final AnchorTopology topology;
  private final TransportValidationCache validation =
      new TransportValidationCache(this::aquaticNow, this::neighborNow);
  private static final CellResources.Resource[] RESOURCE = CellResources.Resource.values();

  public ShoreCurrentTransport(EcosystemData.Anchor a, ServerLevel l) {
    this.a = a;
    level = l;
    topology = AnchorTopology.of(a.geometry);
    solver = new ConservativeTransport(a.geometry.cellCount());
  }

  public void tick() {
    var env = a.environment(level);
    validation.begin();
    try {
      solver.tick(a.clock.now(), !a.paused() && a.clock.deltaUnits() != 0, this, workLimit());
    } finally {
      validation.end();
    }
  }

  public double dispersion(int index) {
    return BiologyRates.get("passive_dispersion");
  }

  public double factor(int q) {
    return 1;
  }

  public double advectionRate() {
    return .6;
  }

  public double maxOutflow() {
    return .9;
  }

  public int workLimit() {
    return 640 * (int) Math.ceil(Math.max(1, a.clock.speed()));
  }

  public double maxStep() {
    return Double.POSITIVE_INFINITY;
  }

  public long minimumWorldPeriod() {
    return 1;
  }

  public long worldTick() {
    return level.getGameTime();
  }

  public int activeCount() {
    return a.biology.aquaticCount();
  }

  public int activeIndex(int cursor) {
    return a.geometry.index(a.biology.aquaticKey(cursor));
  }

  private long key(int index) {
    return topology.key(index);
  }

  public boolean aquatic(int i) {
    return validation.aquatic(i);
  }

  private boolean aquaticNow(int i) {
    if (i < 0) return false;
    var c = a.biology.cached(key(i));
    var input = a.spatial(level).cached(key(i));
    return c != null && c.known && c.aquatic && input != null && input.loaded && !input.dirty;
  }

  public int neighbor(int i, int face) {
    return validation.neighbor(i, face);
  }

  private int neighborNow(int i, int face) {
    long from = key(i);
    int index = topology.neighbor(i, face);
    long to = index < 0 ? 0 : key(index);
    if (index < 0 || !aquatic(index)) return -1;
    var f = a.spatial(level).cached(from);
    var t = a.spatial(level).cached(to);
    return f != null
            && PlanktonMigration.connected(
                f.waterMask, t.waterMask, face / 2, face % 2 == 0 ? -1 : 1)
        ? index
        : -1;
  }

  public double amount(int i, int q) {
    var c = a.biology.cached(key(i));
    return c == null ? 0 : c.amount(RESOURCE[q]);
  }

  public double flow(int i, int axis) {
    return a.oceanEnabled() ? a.environment(level).cached(key(i)).flowComponent(axis, true) : 0;
  }

  public boolean settling() {
    var p = com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(level).forAnchor(level, a);
    return p != null
        && com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(level)
                .orbital(p.sunPosition())
                .fade(a.clock.now())
            > 0;
  }

  public double transfer(int from, int to, int q, double wanted) {
    var f = a.biology.cached(key(from));
    var t = a.biology.cached(key(to));
    if (f == null || t == null) return 0;
    double mass = Math.min(wanted, f.amount(RESOURCE[q]));
    if (mass <= 0) return 0;
    if (q < 2) return a.spatial(level).passiveTransfer(key(from), key(to), q == 1, mass);
    double paid = f.take(RESOURCE[q], mass);
    t.add(RESOURCE[q], paid);
    return paid;
  }

  public com.google.gson.JsonObject diagnostics(long key) {
    int i = a.geometry.index(key);
    var o = new com.google.gson.JsonObject();
    if (i < 0) return o;
    for (int q = 0; q < 4; q++) {
      o.addProperty(RESOURCE[q] + "Incoming", solver.incoming(i, q));
      o.addProperty(RESOURCE[q] + "Outgoing", solver.outgoing(i, q));
    }
    o.addProperty("detritusDownwardFlux", solver.detritusDown(i));
    o.addProperty("marineSnowVisualIntensity", solver.marineSnow(i, amount(i, 2)));
    o.addProperty("workThisTick", solver.processed());
    return o;
  }
}
