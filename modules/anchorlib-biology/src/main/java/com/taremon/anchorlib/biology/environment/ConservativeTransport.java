package com.taremon.anchorlib.biology.environment;

import com.taremon.anchorlib.environment.CappedAdvection;

/** Snapshot -> all fluxes -> bounded application. Buffers reuse canonical cell indices; never a grid. */
public final class ConservativeTransport {
  public interface Pools {
    int activeCount();

    int activeIndex(int cursor);

    boolean aquatic(int index);

    int neighbor(int index, int face);

    double amount(int index, int resource);

    double flow(int index, int axis);

    double transfer(int from, int to, int resource, double mass);

    boolean settling();

    default long worldTick() {
      return -1;
    }

    default double dispersion(int index) {
      return 0;
    }

    default double factor(int resource) {
      return FACTOR[resource];
    }

    default double advectionRate() {
      return .12;
    }

    default double maxOutflow() {
      return .20;
    }

    default int workLimit() {
      return 128;
    }

    default double maxStep() {
      return 240;
    }

    default long minimumWorldPeriod() {
      return 80;
    }
  }

  private final double[] stock, flux, incoming, outgoing, down, flow, dispersion;
  private final int[] epoch, targets, order;
  private boolean settling;
  private final int capacity;
  private int generation, cursor, count, phase = -1, processed;
  private long last = Long.MIN_VALUE, lastWorld = Long.MIN_VALUE, started, startedWorld, cycles;
  private double dt;
  private static final double[] FACTOR = {.90, .75, .55, 1.};

  public ConservativeTransport(int capacity) {
    this.capacity = capacity;
    flow = new double[capacity * 3];
    dispersion = new double[capacity];
    stock = new double[capacity * 4];
    flux = new double[capacity * 24];
    incoming = new double[capacity * 4];
    outgoing = new double[capacity * 4];
    down = new double[capacity];
    order = new int[capacity];
    epoch = new int[capacity];
    targets = new int[capacity * 6];
  }

  public int processed() {
    return processed;
  }

  public long cycles() {
    return cycles;
  }

  public double incoming(int i, int r) {
    return incoming[i * 4 + r];
  }

  public double outgoing(int i, int r) {
    return outgoing[i * 4 + r];
  }

  public double detritusDown(int i) {
    return down[i];
  }

  public void tick(long ticks, boolean running, Pools pools) {
    tick(ticks, running, pools, 128);
  }

  public void tick(long ticks, boolean running, Pools pools, int budget) {
    processed = 0;
    long world = pools.worldTick() < 0 ? ticks : pools.worldTick();
    if (!running) return;
    if (last == Long.MIN_VALUE) {
      last = ticks;
      lastWorld = world;
      return;
    }
    if (phase < 0) {
      if (ticks - last < 80 || world - lastWorld < pools.minimumWorldPeriod()) return;
      generation++;
      cursor = 0;
      count = pools.activeCount();
      phase = 0;
      started = ticks;
      startedWorld = world;
      dt = Math.min(pools.maxStep(), ticks - last);
      settling = pools.settling();
    }
    for (int work = 0;
        work < Math.max(0, Math.min(pools.workLimit(), budget)) && cursor < count;
        work++, cursor++) {
      processed++;
      int i =
          phase == 0
              ? (order[cursor] = cursor < pools.activeCount() ? pools.activeIndex(cursor) : -1)
              : order[cursor];
      if (i < 0 || i >= capacity) continue;
      if (phase == 0) {
        if (!pools.aquatic(i) || epoch[i] == generation) {
          order[cursor] = -1;
          continue;
        }
        epoch[i] = generation;
        dispersion[i] = pools.dispersion(i);
        down[i] = 0;
        for (int axis = 0; axis < 3; axis++) flow[i * 3 + axis] = pools.flow(i, axis);
        for (int q = 0; q < 4; q++) {
          stock[i * 4 + q] = Math.max(0, pools.amount(i, q));
          incoming[i * 4 + q] = outgoing[i * 4 + q] = 0;
        }
        for (int f = 0; f < 6; f++) targets[i * 6 + f] = pools.neighbor(i, f);
      } else if (phase == 1) {
        for (int q = 0; q < 4; q++) {
          double sum = 0;
          for (int f = 0; f < 6; f++) {
            int to = targets[i * 6 + f], axis = f / 2;
            double vector = flow[i * 3 + axis];
            if (q == 2 && axis == 1 && settling) vector -= .025;
            double strength = (f % 2 == 0 ? -vector : vector);
            double amount =
                epoch[i] == generation && to >= 0 && to < capacity && epoch[to] == generation
                    ? CappedAdvection.outflow(
                            stock[i * 4 + q],
                            strength,
                            pools.factor(q) * pools.advectionRate(),
                            dt,
                            pools.maxOutflow())
                        + Math.max(0, stock[i * 4 + q] - stock[to * 4 + q])
                            * Math.min(dispersion[i], dispersion[to])
                            * dt
                    : 0;
            flux[i * 24 + q * 6 + f] = amount;
            sum += amount;
          }
          double scale =
              sum > stock[i * 4 + q] * pools.maxOutflow()
                  ? stock[i * 4 + q] * pools.maxOutflow() / sum
                  : 1;
          for (int f = 0; f < 6; f++) flux[i * 24 + q * 6 + f] *= scale;
        }
      } else if (epoch[i] == generation) {
        for (int q = 0; q < 4; q++)
          for (int f = 0; f < 6; f++) {
            double asked = flux[i * 24 + q * 6 + f];
            if (asked <= 0) continue;
            int to = targets[i * 6 + f];
            if (!pools.aquatic(i) || !pools.aquatic(to) || pools.neighbor(i, f) != to) continue;
            double paid = pools.transfer(i, to, q, asked);
            outgoing[i * 4 + q] += paid;
            incoming[to * 4 + q] += paid;
            if (q == 2 && f == 2) down[i] += paid;
          }
      }
    }
    if (cursor == count) {
      cursor = 0;
      if (++phase == 3) {
        phase = -1;
        last = started;
        lastWorld = startedWorld;
        cycles++;
      }
    }
  }

  public double marineSnow(int index, double detritus) {
    return Math.max(0, Math.min(1, detritus / (detritus + 1) * down[index] / (down[index] + .01)));
  }
}
