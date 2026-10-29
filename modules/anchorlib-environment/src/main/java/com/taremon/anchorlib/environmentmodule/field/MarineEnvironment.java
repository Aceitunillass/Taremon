package com.taremon.anchorlib.environmentmodule.field;

import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environment.MarineCellGrid;
import it.unimi.dsi.fastutil.longs.*;

/** One sparse 3D field per Anchor; source scans and double-buffered evolution have separate budgets. */
public final class MarineEnvironment {
  public static final class Cell {
    private long sampledWorld;
    private int stagedEpoch;
    private CellSources local;
    private boolean sourceDirty = true, known;
    private double nextM, nextT;
    private ScalarValue moisture = ScalarValue.UNAVAILABLE, temperature = ScalarValue.UNAVAILABLE;
    private MarineEnvironment owner;
    private long key;
    private double cachedSurface = Double.NaN, cachedExposure;
    private long surfaceRevision = -1;
    private double waveBonus;
    private long lastWave = -80;
    private final double[] values = new double[16];
    private final long[] neighbors = new long[6];
    private final Cell[] neighborCells = new Cell[6];

    private double raw(int channel) {
      return values[(owner == null ? 0 : owner.readBuffer) * 8 + channel];
    }

    public boolean known() {
      return known;
    }

    public ThermalModel.Medium medium() {
      return local == null ? ThermalModel.Medium.AIR : local.medium();
    }

    public ScalarValue moisture() {
      if (!known || owner == null) return ScalarValue.UNAVAILABLE;
      double v = Math.min(1, raw(0) + waveBonus);
      if (local != null
          && owner.sampler.solarActive()
          && local.waterFraction() == 0
          && local.rainExposed()) v = Math.min(1, v + owner.sampler.rainMoisture());
      return ScalarValue.available(v);
    }

    public ScalarValue temperature() {
      return !known || owner == null
          ? ScalarValue.UNAVAILABLE
          : ScalarValue.available(
              Math.max(0, Math.min(1, raw(1) + owner.sampler.debugTemperatureOffset())));
    }

    public long snowSupport() {
      return local == null ? Long.MIN_VALUE : local.snowSupport();
    }

    public double flowComponent(int axis, boolean aquatic) {
      return known
              && (!aquatic
                  || !sourceDirty
                      && (!owner.sampler.oceanManaged() || owner.sampler.oceanEnabled()))
          ? raw((aquatic ? 5 : 2) + axis)
          : 0;
    }

    public com.taremon.anchorlib.environment.FlowVector airFlow() {
      return !known
          ? com.taremon.anchorlib.environment.FlowVector.ZERO
          : new com.taremon.anchorlib.environment.FlowVector(raw(2), raw(3), raw(4));
    }

    public com.taremon.anchorlib.environment.FlowVector fluidFlow() {
      return !known || sourceDirty || owner.sampler.oceanManaged() && !owner.sampler.oceanEnabled()
          ? com.taremon.anchorlib.environment.FlowVector.ZERO
          : new com.taremon.anchorlib.environment.FlowVector(raw(5), raw(6), raw(7));
    }
  }

  public int waterMask(long key) {
    var c = store.get(key & Long.MAX_VALUE);
    return c == null || !c.known || c.sourceDirty || !sampler.loaded(key) ? 0 : c.local.waterMask();
  }

  public double salinity(long key) {
    return sampler.salinity(key);
  }

  public com.taremon.anchorlib.environmentmodule.ocean.Seawater.Kind waterKind(long key) {
    return sampler.waterKind(key);
  }

  public double volume(long key) {
    return sampler.volume(key);
  }

  public boolean oceanEnabled() {
    return sampler.oceanEnabled();
  }

  private com.taremon.anchorlib.environmentmodule.ocean.FiniteVolumeOcean ocean;
  private Cell[] oceanCells;
  private boolean wasOceanActive;
  private long oceanActivatedUnits;
  private com.taremon.anchorlib.environmentmodule.ocean.HydrologicTopology hydrology;
  private int[] hydroWater, hydroBoundary;
  private boolean hydroDirty = true;
  private int hydroOrigin = -1;
  private long hydroRevision;

  public boolean rainExposed(long key) {
    var c = store.get(key);
    return c != null && c.known && c.local.rainExposed();
  }

  public long hydrologyRevision() {
    ensureHydrology();
    return hydroRevision;
  }

  public int[] tidalMasks() {
    ensureHydrology();
    return hydrology.tidalMasks();
  }

  public boolean tidal(long key) {
    ensureHydrology();
    int i = grid.geometry().index(key);
    return i >= 0 && hydrology.tidalMasks()[i] != 0;
  }

  private void ensureHydrology() {
    int origin = sampler.basinOrigin();
    if (hydrology == null) {
      hydrology =
          new com.taremon.anchorlib.environmentmodule.ocean.HydrologicTopology(grid.geometry());
      hydroWater = new int[grid.count()];
      hydroBoundary = new int[grid.count()];
    }
    if (!hydroDirty && origin == hydroOrigin) return;
    java.util.Arrays.fill(hydroWater, 0);
    java.util.Arrays.fill(hydroBoundary, 0);
    for (int n = 0; n < keys.size(); n++) {
      long key = keys.getLong(n);
      var c = store.get(key);
      int i = grid.geometry().index(key);
      if (i < 0 || !c.known || c.sourceDirty || !sampler.loaded(key)) continue;
      hydroWater[i] = c.local.waterMask();
      if (origin == 0
          && hydroWater[i] != 0
          && (Math.abs(CellKey3D.x(key)) == grid.geometry().halfExtentCells()
              || Math.abs(CellKey3D.y(key)) == grid.geometry().halfExtentCells()
              || Math.abs(CellKey3D.z(key)) == grid.geometry().halfExtentCells()))
        hydroBoundary[i] = sampler.oceanBoundary(key, hydroWater[i]);
    }
    hydrology.rebuild(hydroWater, hydroBoundary, origin);
    hydroOrigin = origin;
    hydroDirty = false;
    hydroRevision++;
  }

  private final com.taremon.anchorlib.environmentmodule.ocean.FiniteVolumeOcean.Cells oceanAccess =
      new com.taremon.anchorlib.environmentmodule.ocean.FiniteVolumeOcean.Cells() {
        public int count() {
          return cycleSize;
        }

        public int index(int cursor) {
          return grid.geometry().index(keys.getLong(cursor));
        }

        public boolean wet(int i) {
          var c = oceanCells[i];
          return c != null
              && c.known
              && !c.sourceDirty
              && c.stagedEpoch == epoch
              && c.local.waterMask() != 0
              && sampler.loaded(c.key)
              && Double.isFinite(sampler.salinity(c.key));
        }

        public int mask(int i) {
          return oceanCells[i].local.waterMask();
        }

        public double volume(int i) {
          return sampler.volume(oceanCells[i].key);
        }

        public double salinity(int i) {
          return sampler.salinity(oceanCells[i].key);
        }

        public double temperature(int i) {
          return oceanCells[i].values[(1 - readBuffer) * 8 + 1];
        }

        public double velocity(int i, int a) {
          return oceanCells[i].values[(1 - readBuffer) * 8 + 5 + a];
        }

        public void publish(int i, double s, double t, double x, double y, double z) {
          var c = oceanCells[i];
          int w = (1 - readBuffer) * 8;
          sampler.salinity(c.key, s);
          c.values[w + 1] = t;
          c.values[w + 5] = x;
          c.values[w + 6] = y;
          c.values[w + 7] = z;
        }
      };

  public com.taremon.anchorlib.environmentmodule.ocean.FiniteVolumeOcean oceanDiagnostics() {
    return ocean;
  }

  private void oceanStep() {
    if (!sampler.oceanEnabled()) return;
    if (ocean == null) {
      ocean = new com.taremon.anchorlib.environmentmodule.ocean.FiniteVolumeOcean(grid.geometry());
      oceanCells = new Cell[grid.count()];
    }
    for (int i = 0; i < cycleSize; i++) {
      long k = keys.getLong(i);
      int index = grid.geometry().index(k);
      if (index >= 0) oceanCells[index] = store.get(k);
    }
    double dt = Math.min(periods * 80, Math.max(0, (cycleUnits - oceanActivatedUnits) / 2.));
    ocean.step(oceanAccess, dt, sampler.thermalEnabled(), sampler.oceanForce());
  }

  private static final Cell UNAVAILABLE = new Cell();
  private final MarineCellGrid grid;
  private final CellSampler sampler;
  private final SparseCellStore<Cell> store;
  private final WaterSurfaceCache surfaces;
  private final LongArrayList keys = new LongArrayList();
  private final LongArrayFIFOQueue pending = new LongArrayFIFOQueue();
  private final LongOpenHashSet queued = new LongOpenHashSet();
  private long lastSweepWorld = Long.MIN_VALUE;
  private int readBuffer;
  private FlowClimate climate = FlowClimate.NONE;
  private long completedCycles;
  private int processedThisTick;

  public int processedThisTick() {
    return processedThisTick;
  }

  public long completedCycles() {
    return completedCycles;
  }

  public int activeCount() {
    return keys.size();
  }

  public long activeKey(int index) {
    return keys.getLong(index);
  }

  private long budgetTick = Long.MIN_VALUE,
      debugTick = Long.MIN_VALUE,
      lastUnits = Long.MIN_VALUE,
      observedUnits = Long.MIN_VALUE,
      cycleUnits,
      scans,
      revision;
  private int scanCount, known, cycleCursor, cycleSize;
  private boolean cycle;
  private int epoch;
  private double periods;

  public MarineEnvironment(MarineCellGrid grid, CellSampler sampler) {
    this.grid = grid;
    this.sampler = sampler;
    store = new SparseCellStore<>(grid, grid.count());
    surfaces = new WaterSurfaceCache(sampler);
  }

  public MarineCellGrid grid() {
    return grid;
  }

  public int materialized() {
    return store.size();
  }

  public int known() {
    return known;
  }

  public long scans() {
    return scans;
  }

  public int scansThisTick() {
    budget();
    return scanCount;
  }

  public long revision() {
    return revision;
  }

  /** Read-only readiness epoch for operation-local presentation reuse. */
  public long waterSurfaceRevision() {
    return surfaces.revision();
  }

  private VisualOptics visualOptics;

  public void beginVisualOptics() {
    visualOptics = new VisualOptics(grid.geometry());
  }

  public VisualOptics visualOptics() {
    return visualOptics;
  }

  /** Reuses the same bounded water-body surveys as ecological light. Never materializes populations/cells. */
  public boolean prepareVisualOptics() {
    if (visualOptics == null) beginVisualOptics();
    return visualOptics.prepare(
        key -> {
          var p = surfaces.profile(key, false);
          return surfaces.ready(key) ? p : null;
        });
  }

  public void debugBudget() {
    debugTick = sampler.worldTick();
  }

  private void budget() {
    if (budgetTick != sampler.worldTick()) {
      budgetTick = sampler.worldTick();
      scanCount = 0;
    }
  }

  private void queue(long key) {
    if (queued.add(key)) pending.enqueue(key);
  }

  private Cell request(long key) {
    key &= Long.MAX_VALUE;
    if (!grid.containsCell(key) || !sampler.loaded(key)) return null;
    Cell c = store.get(key);
    if (c == null) {
      store.drainDirty(65536, k -> {});
      c =
          store.materialize(
              key,
              k -> {
                var value = new Cell();
                value.owner = this;
                value.key = k;
                int n = 0;
                for (int axis = 0; axis < 3; axis++)
                  for (int sign = -1; sign <= 1; sign += 2)
                    value.neighbors[n++] = CellKey3D.neighbor(k, axis, sign);
                for (int face = 0; face < 6; face++) {
                  var adjacent = store.get(value.neighbors[face]);
                  if (adjacent != null) {
                    value.neighborCells[face] = adjacent;
                    adjacent.neighborCells[face ^ 1] = value;
                  }
                }
                return value;
              });
      keys.add(key);
      queue(key);
    }
    return c;
  }

  public boolean prepareStructure() {
    sources();
    boolean surfacesReady = surfaces.prepare();
    for (int i = 0; i < keys.size(); i++) {
      var c = store.get(keys.getLong(i));
      // Never-sampled cells contain no stale observation; keep their normal
      // bounded survey queued rather than extending structural preparation.
      if (c.known && c.sourceDirty && sampler.loaded(keys.getLong(i))) return false;
    }
    return surfacesReady;
  }

  private void sources() {
    if (!sampler.canScanStructure()) return;
    budget();
    int limit =
        debugTick == budgetTick
            ? Math.min(
                com.taremon.anchorlib.environment.GridWorkConfig.environmentUpdates(
                    grid.geometry()),
                com.taremon.anchorlib.environment.GridWorkConfig.environmentDebugScans)
            : com.taremon.anchorlib.environment.GridWorkConfig.environmentScans(grid.geometry());
    int attempts = Math.min(pending.size(), 4 * Math.max(1, limit));
    while (attempts-- > 0 && !pending.isEmpty() && scanCount < limit) {
      long key = pending.dequeueLong();
      queued.remove(key);
      Cell c = store.get(key);
      if (c == null || !c.sourceDirty) continue;
      if (!sampler.loaded(key)) {
        queue(key);
        continue;
      }
      CellSources local = sampler.scan(key);
      scanCount++;
      scans++;
      if (local == null) {
        queue(key);
        continue;
      }
      c.sampledWorld = sampler.worldTick();
      if (c.local == null || c.local.waterMask() != local.waterMask()) hydroDirty = true;
      c.local = local;
      c.sourceDirty = false;
      if (!c.known) {
        c.known = true;
        known++;
        c.moisture = ScalarValue.available(local.moisture());
        c.temperature = ScalarValue.available(.5);
        for (int buffer = 0; buffer < 2; buffer++) {
          c.values[buffer * 8] = local.moisture();
          c.values[buffer * 8 + 1] = .5;
        }
        revision++;
      }
    }
  }

  public Cell cell(long key) {
    Cell c = request(key);
    if (c == null) return UNAVAILABLE;
    for (int axis = 0; axis < 3; axis++)
      for (int sign = -1; sign <= 1; sign += 2) request(CellKey3D.neighbor(key, axis, sign));
    sources();
    return c;
  }

  public Cell cached(long key) {
    var c = store.get(key & Long.MAX_VALUE);
    return c == null ? UNAVAILABLE : c;
  }

  public ScalarValue moisture(double x, double y, double z) {
    return grid.containsWorld(x, y, z)
        ? cell(grid.cellAt(x, y, z)).moisture()
        : ScalarValue.UNAVAILABLE;
  }

  /** Cached physical water-column depth; no terrain scans or cell allocation. */
  public WaterDepthMetres cachedWaterDepthMetres(long key) {
    double surface = surfaces.cached(key);
    return grid.containsCell(key) && Double.isFinite(surface)
        ? WaterDepthMetres.available(
            Math.max(0, surface - grid.layout().centerY(key))
                * com.taremon.anchorlib.environmentmodule.ocean.Seawater.METRES_PER_BLOCK)
        : WaterDepthMetres.UNAVAILABLE;
  }

  /** Habitat belongs to the water intersecting the cell. A mixed surface cell can have its centre in air.
   * An entirely dry/disconnected cell still has no water-body profile. */
  public ScalarValue habitatDepth(long key, boolean debug) {
    return habitatDepthAtSurface(key, surfaces.get(key, debug));
  }

  public ScalarValue cachedHabitatDepth(long key) {
    return habitatDepthAtSurface(key, surfaces.cached(key));
  }

  private ScalarValue habitatDepthAtSurface(long key, double surface) {
    return PhysicalModel.depth(
        surface,
        Math.min(surface, grid.layout().centerY(key)),
        grid.layout().originY() - grid.geometry().halfExtentCells() * 3 + .5);
  }

  public ScalarValue cachedDepth(long key) {
    return PhysicalModel.depth(
        surfaces.cached(key),
        grid.layout().centerY(key),
        grid.layout().originY() - grid.geometry().halfExtentCells() * 3 + .5);
  }

  public ScalarValue depth(long key, boolean debug) {
    return PhysicalModel.depth(
        surfaces.get(key, debug),
        grid.layout().centerY(key),
        grid.layout().originY() - grid.geometry().halfExtentCells() * 3 + .5);
  }

  public ScalarValue light(long key, boolean debug) {
    return light(key, debug, true);
  }

  private ScalarValue light(long key, boolean debug, boolean materialize) {
    return light(key,debug,materialize,false);
  }

  /** Cached geometric access to daylight; does not manufacture current illumination at night. */
  public ScalarValue cachedDaylightPotential(long key) {
    return light(key,false,false,true);
  }

  private ScalarValue light(long key, boolean debug, boolean materialize, boolean potential) {
    key &= Long.MAX_VALUE;
    if (!grid.containsCell(key)) return ScalarValue.UNAVAILABLE;
    var d = depth(key, debug);
    if (!sampler.solarActive()) {
      double surface = surface(key);
      return d.available() && Double.isFinite(surface)
          ? ScalarValue.available(
              com.taremon.anchorlib.environmentmodule.sky.SolarClimate.effectiveLight(
                  1,
                  d.value(),
                  Math.max(0, surface - grid.layout().centerY(key)),
                  sampler.externalLightExposure(key),
                  true,
                  com.taremon.anchorlib.environmentmodule.sky.SolarClimate
                      .CLEAR_WATER_ATTENUATION_PER_METRE))
          : ScalarValue.UNAVAILABLE;
    }
    var c = materialize ? cell(key) : cached(key);
    if (!c.known || c.local == null) return ScalarValue.UNAVAILABLE;
    boolean underwater = c.local.waterFraction() > 0;
    double exposure = sampler.lightExposure(key, c.local), output = potential ? 1 : sampler.solarOutput();
    if (exposure <= 0 || output <= 0) return ScalarValue.available(0);
    double surface = underwater ? surface(key) : 0;
    if (underwater && !Double.isFinite(surface)) return ScalarValue.UNAVAILABLE;
    double waterDepth = underwater ? Math.max(0, surface - grid.layout().centerY(key)) : 0;
    double value =
        com.taremon.anchorlib.environmentmodule.sky.SolarClimate.effectiveLight(
            output,
            d.available() ? d.value() : 0,
            waterDepth,
            exposure,
            underwater,
            com.taremon.anchorlib.environmentmodule.sky.LocalSunConfig.WATER_ATTENUATION.get());
    return ScalarValue.available(Math.max(0, Math.min(1, value * sampler.debugLightMultiplier())));
  }

  public ScalarValue cachedLight(long key) {
    return light(key, false, false);
  }

  public WaterBodyProfile waterBody(long key) {
    return surfaces.profile(key, false);
  }

  public double surface(long key) {
    return surfaces.get(key, false);
  }

  /** Called once per world tick after the existing Anchor clock has advanced. Pause holds all current fields. */
  public void tick(long units) {
    long started = System.nanoTime();
    try {
      boolean active = sampler.oceanEnabled();
      if (active && !wasOceanActive) oceanActivatedUnits = units;
      wasOceanActive = active;
      if (sampler.maintenanceStructure()) sources();
      processedThisTick = 0;
      if (lastUnits == Long.MIN_VALUE) {
        lastUnits = units;
        lastSweepWorld = sampler.worldTick();
        observedUnits = units;
        return;
      }
      if (units == observedUnits) return;
      observedUnits = units;
      if (!cycle) {
        if (units - lastUnits < 2L * PhysicalModel.ENV_UPDATE_INTERVAL
            || sampler.worldTick() - lastSweepWorld < 80) return;
        lastSweepWorld = sampler.worldTick();
        cycle = true;
        epoch++;
        cycleCursor = 0;
        cycleSize = keys.size();
        cycleUnits = units;
        periods = Math.min(3, (units - lastUnits) / 160.);
        climate = sampler.flowClimate();
      }
      int write = (1 - readBuffer) * 8;
      int stop =
          Math.min(
              cycleSize,
              cycleCursor
                  + Math.max(
                      0,
                      com.taremon.anchorlib.environment.GridWorkConfig.environmentUpdates(
                              grid.geometry())
                          - scanCount));
      for (; cycleCursor < stop; cycleCursor++) {
        long key = keys.getLong(cycleCursor);
        Cell c = store.get(key);
        c.sampledWorld = sampler.worldTick();
        processedThisTick++;
        if (!c.known || c.local == null) continue;
        c.stagedEpoch = epoch;
        double t = c.raw(1), sum = 0, m = c.local.moisture();
        int n = 0;
        for (int face = 0; face < 6; face++) {
          Cell other = c.neighborCells[face];
          if (other == null || !other.known) continue;
          sum += other.raw(1);
          n++;
          m = Math.max(m, other.raw(0) * PhysicalModel.MOISTURE_COUPLING);
        }
        if (climate.fade() > 0 && c.local.rainExposed() && c.local.waterFraction() == 0) {
          boolean coast = false;
          for (int face = 0; face < 6; face++) {
            var neighbor = c.neighborCells[face];
            if (neighbor != null && neighbor.known && neighbor.local.waterFraction() > 0) {
              coast = true;
              break;
            }
          }
          if (coast
              && cycleUnits / 2 - c.lastWave >= 80
              && com.taremon.anchorlib.environmentmodule.sky.WaveModel.height(
                      key, CellKey3D.x(key) * 3, CellKey3D.z(key) * 3, cycleUnits / 2., .5)
                  > .20) {
            c.waveBonus = Math.min(.15, c.waveBonus + .03);
            c.lastWave = cycleUnits / 2;
          }
        }
        c.waveBonus *= .94;
        if (sampler.raining() && c.local.rainExposed() && c.local.waterFraction() == 0)
          m = Math.min(1, m + PhysicalModel.RAIN_MOISTURE);
        if (c.surfaceRevision != surfaces.revision()
            || c.medium() == ThermalModel.Medium.WATER && !Double.isFinite(c.cachedSurface)) {
          c.cachedExposure =
              c.medium() == ThermalModel.Medium.WATER ? sampler.exposure(key, c.local) : 0;
          c.cachedSurface = surfaces.cached(key);
          c.surfaceRevision = surfaces.revision();
        }
        double average = n == 0 ? t : sum / n, waterDepth = 0, surf = c.cachedSurface;
        if (c.medium() == ThermalModel.Medium.WATER && Double.isFinite(surf))
          waterDepth = Math.max(0, surf - grid.layout().centerY(key));
        double radiation =
            c.local.rainExposed()
                ? climate.radiation()
                : c.medium() == ThermalModel.Medium.WATER
                    ? climate.radiation() * c.cachedExposure
                    : 0;
        boolean wet = c.medium() == ThermalModel.Medium.WATER;
        double x, z, y, fade = climate.fade();
        if (wet) {
          double wx = (grid.layout().minX(key) + 1.5) - grid.layout().originX(),
              wz = (grid.layout().minZ(key) + 1.5) - grid.layout().originZ(),
              distance = Math.sqrt(wx * wx + wz * wz),
              drag = FlowClimate.windDrag(waterDepth);
          double coastX = 0, coastZ = 0;
          for (int face = 0; face < 6; face++) {
            if (face / 2 == 1) continue;
            var land = c.neighborCells[face];
            if (land != null && land.known && land.medium() != ThermalModel.Medium.WATER) {
              double sign = face % 2 == 0 ? -1 : 1;
              if (face / 2 == 0) coastX += sign;
              else coastZ += sign;
            }
          }
          double shore = Math.hypot(coastX, coastZ);
          if (shore > 0) {
            coastX /= shore;
            coastZ /= shore;
          } else if (distance > 0) {
            coastX = -wx / distance;
            coastZ = -wz / distance;
          }
          double tidal = (!sampler.oceanEnabled() || tidal(key)) ? climate.tideVelocity() : 0;
          x = fade * (.012 + climate.windX() * drag + coastX * tidal * .18);
          z = fade * (climate.windZ() * drag + coastZ * tidal * .18);
          y =
              fade
                  * (!sampler.oceanEnabled() && sampler.thermalEnabled()
                      ? ThermalModel.convection(t, average, .04)
                      : 0);
        } else if (c.medium() == ThermalModel.Medium.AIR) {
          x = fade * climate.windX();
          z = fade * climate.windZ();
          y = fade * (sampler.thermalEnabled() ? ThermalModel.convection(t, average, .08) : 0);
        } else {
          x = y = z = 0;
        }
        int channel = wet ? 5 : 2;
        double nx = 0, ny = 0, nz = 0;
        int nf = 0;
        for (int neighborFace = 0; neighborFace < 6; neighborFace++) {
          var other = c.neighborCells[neighborFace];
          if (other != null && other.known && other.medium() == c.medium()) {
            nx += other.raw(channel);
            ny += other.raw(channel + 1);
            nz += other.raw(channel + 2);
            nf++;
          }
        }
        double fx = c.raw(channel) * .50 + x * .45 + (nf == 0 ? c.raw(channel) : nx / nf) * .05,
            fy =
                c.raw(channel + 1) * .50 + y * .45 + (nf == 0 ? c.raw(channel + 1) : ny / nf) * .05,
            fz =
                c.raw(channel + 2) * .50 + z * .45 + (nf == 0 ? c.raw(channel + 2) : nz / nf) * .05;
        if (fade == 0 && (!wet || !sampler.oceanEnabled())
            || wet && sampler.oceanManaged() && !sampler.oceanEnabled()) fx = fy = fz = 0;
        double ax = Math.abs(fx), ay = Math.abs(fy), az = Math.abs(fz);
        int axis = ay > ax && ay >= az ? 1 : az > ax ? 2 : 0;
        double component = axis == 0 ? fx : axis == 1 ? fy : fz;
        int face = axis * 2 + (component > 0 ? 0 : 1);
        Cell upstream = c.neighborCells[face];
        double up =
            upstream != null && upstream.known && upstream.medium() == c.medium()
                ? upstream.raw(1)
                : t;
        double target = PhysicalModel.temperature(c.local.heat(), c.local.cold()) + climate.bias();
        c.values[write] = PhysicalModel.relax(c.raw(0), Math.min(1, m), periods);
        c.values[write + 1] =
            ThermalModel.evolve(
                c.medium(),
                t,
                target,
                radiation,
                waterDepth,
                average,
                climate.cooling(),
                up,
                wet && sampler.oceanEnabled() ? 0 : Math.abs(component),
                periods * 80,
                c.local.heat() - c.local.cold());
        for (int k = 2; k < 8; k++) c.values[write + k] = 0;
        c.values[write + channel] = fx;
        c.values[write + channel + 1] = fy;
        c.values[write + channel + 2] = fz;
      }
      if (cycleCursor == cycleSize) {
        oceanStep();
        readBuffer = 1 - readBuffer;
        revision++;
        completedCycles++;
        lastUnits = cycleUnits;
        cycle = false;
      }
    } finally {
      lastTickNanos = System.nanoTime() - started;
      totalTickNanos += lastTickNanos;
      tickSamples++;
    }
  }

  private long lastTickNanos, totalTickNanos, tickSamples;

  public com.google.gson.JsonObject workDiagnostics() {
    var out = new com.google.gson.JsonObject();
    out.addProperty("shape", grid.geometry().shape().name());
    out.addProperty("capacity", grid.count());
    out.addProperty("active", keys.size());
    out.addProperty("known", known);
    out.addProperty("pending", pending.size());
    out.addProperty("lastTickMs", lastTickNanos / 1000000.);
    out.addProperty(
        "averageTickMs", tickSamples == 0 ? 0 : totalTickNanos / (1000000. * tickSamples));
    long age = 0;
    for (int i = 0; i < keys.size(); i++) {
      var c = store.get(keys.getLong(i));
      if (c != null && c.known) age = Math.max(age, sampler.worldTick() - c.sampledWorld);
    }
    out.addProperty("oldestSampleWorldTicks", age);
    return out;
  }

  public com.google.gson.JsonObject thermalDiagnostics(long key) {
    var out = new com.google.gson.JsonObject();
    var c = store.get(key);
    if (c == null || !c.known || c.local == null) return out;
    out.addProperty("trend", c.raw(1) - c.values[(1 - readBuffer) * 8 + 1]);
    double depth =
        c.medium() == ThermalModel.Medium.WATER && Double.isFinite(c.cachedSurface)
            ? Math.max(0, c.cachedSurface - grid.layout().centerY(key))
            : 0;
    double radiation =
        c.local.rainExposed()
            ? climate.radiation()
            : c.medium() == ThermalModel.Medium.WATER ? climate.radiation() * c.cachedExposure : 0;
    out.addProperty("solarHeating", ThermalModel.solar(c.medium(), radiation, depth));
    out.addProperty(
        "cooling",
        ThermalModel.cooling(
            c.medium(),
            c.raw(1),
            PhysicalModel.temperature(c.local.heat(), c.local.cold()) + climate.bias(),
            climate.cooling()));
    out.addProperty("waterDepth", depth);
    out.addProperty("coastalMoistureBonus", c.waveBonus);
    out.addProperty("thermalYComponent", c.raw(c.medium() == ThermalModel.Medium.WATER ? 6 : 3));
    if (c.medium() == ThermalModel.Medium.WATER) {
      double drag = FlowClimate.windDrag(depth) * climate.fade();
      out.addProperty("windXTarget", climate.windX() * drag);
      out.addProperty("windZTarget", climate.windZ() * drag);
      out.addProperty("tidalVelocityTarget", climate.tideVelocity() * climate.fade());
      out.addProperty("tidalCurrentMaximum", .18 * climate.fade());
      out.addProperty("backgroundX", .012 * climate.fade());
    }
    return out;
  }

  public void solarChanged() {
    surfaces.clear();
    revision++;
  }

  public void invalidate(long key) {
    if (!grid.containsCell(key)) return;
    Cell c = store.get(key);
    if (c != null) {
      c.sourceDirty = true;
      queue(key);
      hydroDirty = true;
    }
    surfaces.invalidate(key);
  }

  public void invalidateBlock(int x, int y, int z) {
    for (int a = 0; a < 3; a++)
      for (int sign = -1; sign <= 1; sign += 2) {
        int X = x + (a == 0 ? sign : 0), Y = y + (a == 1 ? sign : 0), Z = z + (a == 2 ? sign : 0);
        if (grid.containsWorld(X + .5, Y + .5, Z + .5))
          invalidate(grid.cellAt(X + .5, Y + .5, Z + .5));
      }
    if (grid.containsWorld(x + .5, y + .5, z + .5)) invalidate(grid.cellAt(x + .5, y + .5, z + .5));
    if (grid.containsWorld(x + .5, grid.layout().originY() + .5, z + .5)) {
      long column = grid.cellAt(x + .5, grid.layout().originY() + .5, z + .5);
      surfaces.invalidate(column);
      if (sampler.solarActive())
        for (int layer = -grid.geometry().halfExtentCells();
            layer <= grid.geometry().halfExtentCells();
            layer++) invalidate(CellKey3D.pack(CellKey3D.x(column), layer, CellKey3D.z(column)));
    }
  }

  public void invalidateChunk(int chunkX, int chunkZ) {
    int minX = grid.layout().originX() + grid.geometry().minBlock() - 1,
        maxX = grid.layout().originX() + grid.geometry().maxBlockExclusive(),
        minZ = grid.layout().originZ() + grid.geometry().minBlock() - 1,
        maxZ = grid.layout().originZ() + grid.geometry().maxBlockExclusive();
    if (chunkX < Math.floorDiv(minX, 16)
        || chunkX > Math.floorDiv(maxX, 16)
        || chunkZ < Math.floorDiv(minZ, 16)
        || chunkZ > Math.floorDiv(maxZ, 16)) return;
    hydroDirty = true;
    for (int i = 0; i < keys.size(); i++) {
      long k = keys.getLong(i);
      long x = grid.layout().minX(k), z = grid.layout().minZ(k);
      if (Math.floorDiv(x, 16) <= chunkX
          && Math.floorDiv(x + 2, 16) >= chunkX
          && Math.floorDiv(z, 16) <= chunkZ
          && Math.floorDiv(z + 2, 16) >= chunkZ) {
        Cell c = store.get(k);
        if (c.known && !sampler.loaded(k)) {
          c.known = false;
          known--;
          c.moisture = ScalarValue.UNAVAILABLE;
          c.temperature = ScalarValue.UNAVAILABLE;
          revision++;
        }
        invalidate(k);
      }
    }
    surfaces.clear();
  }

  public void invalidateAll() {
    for (int i = 0; i < keys.size(); i++) invalidate(keys.getLong(i));
    surfaces.clear();
  }
}
