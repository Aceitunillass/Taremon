package com.taremon.shores.biology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.shores.ecology.*;
import com.taremon.shores.environment.*;
import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.anchorlib.environment.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

/** Budgeted per-cell inputs/support cache. Rendering never calls this class. */
public final class SpatialEcosystem {
  private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> PERMEABLE =
      net.minecraft.tags.BlockTags.create(
          net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
              "taremon_shores", "hydrology/permeable"));

  public record Support(long block, long target, int face, double x, double y, double z) {}

  public static final class Inputs {
    public boolean dirty = true, loaded, aquatic, solid, scanned;
    public double saltTarget = .5, mineralUnits, mineralContact, poreCapacity;
    public int waterMask, travelMask, mineralMask;
    public List<Support> supports = List.of();
  }

  public final SessileReproduction reproduction;
  private final ServerLevel level;
  private final EcosystemData.Anchor anchor;
  private final BiologyStore store;
  private final MarineCellGrid grid;
  private final ArrayDeque<Long> migrationQueue = new ArrayDeque<>();
  private final Set<Long> queued = new HashSet<>();
  private int migrationsThisTick;
  public long migrationTransfers, phytoMigrationTransfers, zooMigrationTransfers;
  private final ArrayDeque<BiologyNetwork.Transfer> transferHistory = new ArrayDeque<>();
  private long transferSequence;

  public long transferSequence() {
    return transferSequence;
  }

  public List<BiologyNetwork.Transfer> transfersAfter(long sequence, long units) {
    return transferHistory.stream()
        .filter(t -> t.sequence() > sequence && units - t.units() <= 100)
        .toList();
  }

  public int migrationsThisTick() {
    return migrationsThisTick;
  }

  private final Map<Long, Inputs> inputs = new HashMap<>();
  private final java.util.LinkedHashSet<Long> dirty = new java.util.LinkedHashSet<>();
  private int surveyCursor, updateCursor, scansThisTick;
  private long budgetTick = Long.MIN_VALUE;
  public long scans;

  public SpatialEcosystem(ServerLevel level, EcosystemData.Anchor anchor) {
    this.level = level;
    this.anchor = anchor;
    store = anchor.biology;
    grid = anchor.grid(level.dimension().location().toString());
    reproduction = new SessileReproduction(anchor, this, grid, level);
  }

  public Inputs cached(long key) {
    return inputs.get(key);
  }

  public int scansThisTick() {
    return scansThisTick;
  }

  public boolean loaded(long key) {
    var layout = grid.layout();
    double y = layout.minY(key);
    // The horizontal chunk can exist while the cell lies outside the world's
    // build height. scan() cannot resolve such a cell and must not be retried
    // forever ahead of valid cells during structural preparation.
    if (y < level.getMinBuildHeight() || y + 2 >= level.getMaxBuildHeight()) return false;
    int x = (int) layout.minX(key), z = (int) layout.minZ(key);
    for (int cx = Math.floorDiv(x, 16); cx <= Math.floorDiv(x + 2, 16); cx++)
      for (int cz = Math.floorDiv(z, 16); cz <= Math.floorDiv(z + 2, 16); cz++)
        if (level.getChunkSource().getChunkNow(cx, cz) == null) return false;
    return true;
  }

  private void budget() {
    if (budgetTick != level.getGameTime()) {
      budgetTick = level.getGameTime();
      scansThisTick = 0;
    }
  }

  public Inputs request(long key) {
    if (!grid.containsCell(key)) return null;
    budget();
    var in = inputs.computeIfAbsent(key, k -> new Inputs());
    in.loaded = loaded(key);
    if (in.loaded && in.dirty && anchor.structure().canScan()) {
      dirty.add(key);
      if (scansThisTick < BiologyRates.scanBudget(anchor.geometry)) scan(key, in);
    }
    return in;
  }

  private final BlockState[] scanStates = new BlockState[27];
  private final BlockPos[] scanPositions = new BlockPos[27];

  private void scan(long key, Inputs in) {
    scansThisTick++;
    scans++;
    var layout = grid.layout();
    int minX = (int) layout.minX(key), minY = (int) layout.minY(key), minZ = (int) layout.minZ(key);
    if (minY < level.getMinBuildHeight() || minY + 2 >= level.getMaxBuildHeight()) {
      in.loaded = false;
      return;
    }
    BlockState[] states = scanStates;
    BlockPos[] positions = scanPositions;
    double salt = 0, fresh = 0, pore = 0;
    int air = 0, water = 0, travel = 0, mineralMask = 0;
    boolean solid = false;
    for (int y = 0; y < 3; y++)
      for (int x = 0; x < 3; x++)
        for (int z = 0; z < 3; z++) {
          int i = y * 9 + x * 3 + z;
          var p = new BlockPos(minX + x, minY + y, minZ + z);
          positions[i] = p;
          var s = anchor.structure().state(level, p);
          states[i] = s;
          if (s.isAir()) air++;
          if (s.isSolid()) solid = true;
          if (s.getFluidState().is(FluidTags.WATER)) {
            water |= 1 << i;
            if (s.getCollisionShape(level, p).isEmpty()) travel |= 1 << i;
          }
          double mineral = ScalarSources.salinity(s);
          salt += mineral;
          if (mineral > 0) mineralMask |= 1 << i;
          fresh += ScalarSources.freshening(s);
          if (s.is(PERMEABLE)) pore += .5;
        }
    var supports = new ArrayList<Support>();
    // Supports belong to the water target's cell, including substrate just outside it.
    for (int i = 0; i < 27; i++) {
      if ((water & (1 << i)) == 0 || !states[i].getCollisionShape(level, positions[i]).isEmpty())
        continue;
      var target = positions[i];
      for (Direction d : Direction.values()) {
        var p = target.relative(d.getOpposite());
        var chunk =
            level
                .getChunkSource()
                .getChunkNow(Math.floorDiv(p.getX(), 16), Math.floorDiv(p.getZ(), 16));
        if (chunk == null) continue;
        var state = anchor.structure().state(level, p);
        if (SubstrateLookup.mask(state) == 0) continue;
        var shape = state.getCollisionShape(level, p);
        if (shape.isEmpty()) continue;
        double ox = .5, oy = .5, oz = .5;
        switch (d) {
          case UP -> oy = shape.max(Direction.Axis.Y);
          case DOWN -> oy = shape.min(Direction.Axis.Y);
          case EAST -> ox = shape.max(Direction.Axis.X);
          case WEST -> ox = shape.min(Direction.Axis.X);
          case SOUTH -> oz = shape.max(Direction.Axis.Z);
          case NORTH -> oz = shape.min(Direction.Axis.Z);
        }
        supports.add(
            new Support(
                p.asLong(),
                target.asLong(),
                d.ordinal(),
                p.getX() + ox - anchor.pos.getX(),
                p.getY() + oy - anchor.pos.getY(),
                p.getZ() + oz - anchor.pos.getZ()));
      }
    }
    in.solid = solid;
    in.aquatic = water != 0;
    in.waterMask = water;
    in.travelMask = travel;
    in.saltTarget = SalinityResponse.target(salt, fresh);
    in.mineralUnits = salt * .5;
    in.mineralMask = mineralMask;
    in.mineralContact = internalContact(mineralMask, water);
    in.poreCapacity = pore;
    in.supports = List.copyOf(supports);
    in.scanned = true;
    in.dirty = false;
    var c = store.cell(key);
    if (anchor.oceanEnabled() && !c.hydrology.initialized && !c.restoredSalinity)
      c.salinity =
          level
                  .getBiome(new BlockPos(minX + 1, minY + 1, minZ + 1))
                  .is(net.minecraft.tags.BiomeTags.IS_OCEAN)
              ? .5
              : 0;
    if (anchor.oceanEnabled())
      c.salinity =
          c.hydrology.survey(c.salinity, Integer.bitCount(water), salt * .5, pore, mineralMask);
    boolean firstObservation = !c.known;
    if (in.aquatic) c.initializeWater(Integer.bitCount(water), firstObservation);
    c.initializeAir(air);
    if (!c.known) {
      c.lastUnits = anchor.clock.units();
      c.lastMigrationUnits = c.lastUnits;
    }
    c.known = true;
    c.aquatic = in.aquatic;
    store.observedAquatic(key, in.aquatic);
    c.oxygenKnown = in.aquatic;
    c.waterVolume = Math.max(1, Integer.bitCount(water));
    c.revision++;
    for (var o : store.at(key)) {
      boolean immersedSupport = supports.stream().anyMatch(
          s -> s.block == o.support && s.target == o.target && s.face == o.face);
      o.waterContact = o.skinHost != null ? in.aquatic : immersedSupport;
      // An ebbing tide removes a WET settlement site, not the existing physical holdfast.
      o.attachmentValid = o.skinHost != null
          || !o.falling && (immersedSupport || retainedSupport(o));
    }
  }

  private boolean retainedSupport(SessileOrganism o) {
    var p = BlockPos.of(o.support);
    var direction = Direction.from3DDataValue(o.face);
    if (!p.relative(direction).equals(BlockPos.of(o.target)) || !level.hasChunkAt(p)) return false;
    var state = anchor.structure().state(level, p);
    if (SubstrateLookup.mask(state) == 0) return false;
    var shape = state.getCollisionShape(level, p);
    if (shape.isEmpty()) return false;
    double surface = switch (direction) {
      case UP -> p.getY()+shape.max(Direction.Axis.Y)-anchor.pos.getY();
      case DOWN -> p.getY()+shape.min(Direction.Axis.Y)-anchor.pos.getY();
      case EAST -> p.getX()+shape.max(Direction.Axis.X)-anchor.pos.getX();
      case WEST -> p.getX()+shape.min(Direction.Axis.X)-anchor.pos.getX();
      case SOUTH -> p.getZ()+shape.max(Direction.Axis.Z)-anchor.pos.getZ();
      case NORTH -> p.getZ()+shape.min(Direction.Axis.Z)-anchor.pos.getZ();
    };
    double actual = direction.getAxis()==Direction.Axis.Y ? o.y
        : direction.getAxis()==Direction.Axis.X ? o.x : o.z;
    return Math.abs(surface-actual)<1./64;
  }

  public void invalidate(BlockPos pos) {
    if (!SpatialInvalidationBounds.mayIntersect(anchor.geometry, anchor.pos, pos)) return;
    var neighbors = new ArrayList<BlockPos>();
    neighbors.add(pos);
    for (Direction d : Direction.values()) neighbors.add(pos.relative(d));
    for (var p : neighbors) {
      if (!grid.containsWorld(p.getX() + .5, p.getY() + .5, p.getZ() + .5)) continue;
      long key = grid.cellAt(p.getX() + .5, p.getY() + .5, p.getZ() + .5);
      if (!grid.containsCell(key)) continue;
      var in = inputs.get(key);
      if (in != null) {
        in.dirty = true;
        dirty.add(key);
      }
    }
  }

  public void invalidateAll() {
    inputs.forEach(
        (key, i) -> {
          i.dirty = true;
          i.loaded = false;
          dirty.add(key);
        });
  }

  public void invalidateChunk(int cx, int cz) {
    for (var e : inputs.entrySet()) {
      var l = grid.layout();
      int x = (int) l.minX(e.getKey()), z = (int) l.minZ(e.getKey());
      if (Math.floorDiv(x - 1, 16) <= cx
          && Math.floorDiv(x + 3, 16) >= cx
          && Math.floorDiv(z - 1, 16) <= cz
          && Math.floorDiv(z + 3, 16) >= cz) {
        e.getValue().dirty = true;
        e.getValue().loaded = false;
        dirty.add(e.getKey());
      }
    }
  }

  private static int internalContact(int mineral, int water) {
    int count = 0;
    for (int bit = 0; bit < 27; bit++)
      if ((mineral & (1 << bit)) != 0) {
        int x = bit / 3 % 3, y = bit / 9, z = bit % 3;
        if (x > 0 && (water & (1 << (bit - 3))) != 0) count++;
        if (x < 2 && (water & (1 << (bit + 3))) != 0) count++;
        if (y > 0 && (water & (1 << (bit - 9))) != 0) count++;
        if (y < 2 && (water & (1 << (bit + 9))) != 0) count++;
        if (z > 0 && (water & (1 << (bit - 1))) != 0) count++;
        if (z < 2 && (water & (1 << (bit + 1))) != 0) count++;
      }
    return count;
  }

  private final BivalveRecruitment bivalveRecruitment = new BivalveRecruitment();

  public boolean prepareStructure() {
    budget();
    for (var e : inputs.entrySet())
      // A newly materialized cell has no previously observed state to reconcile.
      // Its first scan remains queued for the normal bounded survey after Resume.
      if (e.getValue().scanned && e.getValue().dirty && loaded(e.getKey())) {
        if (scansThisTick >= BiologyRates.scanBudget(anchor.geometry)) return false;
        scan(e.getKey(), e.getValue());
        dirty.remove(e.getKey());
      }
    return true;
  }

  public void tick() {
    long started = System.nanoTime();
    try {
      budget();
      if (!anchor.structure().editsAllowed())
        for (long key :
            dirty.stream().limit(4L * BiologyRates.scanBudget(anchor.geometry)).toList()) {
          if (scansThisTick >= BiologyRates.scanBudget(anchor.geometry)) break;
          var in = request(key);
          if (in == null || !in.loaded || !in.dirty) dirty.remove(key);
        }
      // Resume validates the already materialized structural consumers. Background surveys
      // must not keep extending that set while the owning clock is held for preparation.
      if (anchor.structure().preparing()) return;
      if (!anchor.structure().editsAllowed())
        for (int n = 0;
            n < BiologyRates.scanBudget(anchor.geometry)
                && scansThisTick < BiologyRates.scanBudget(anchor.geometry)
                && surveyCursor < grid.count();
            n++) {
          long key = grid.cellKey(surveyCursor);
          surveyCursor++;
          request(key);
        }
      long units = anchor.clock.units();
      SkinColonies.algaeTick(level, anchor, anchor.paused() ? 0 : anchor.clock.deltaUnits() / 2.);
      refillStep();
      for (int n = 0; n < BiologyRates.updateBudget(anchor.geometry); n++) {
        long key = grid.cellKey(updateCursor);
        updateCursor = (updateCursor + 1) % grid.count();
        var c = store.cached(key);
        if (c == null) continue;
        var in = anchor.structure().editsAllowed() ? inputs.get(key) : request(key);
        double ticks = Math.max(0, (units - c.lastUnits) / 2.0);
        c.lastUnits = units;
        if (in == null
            || !in.loaded
            || in.dirty
            || anchor.paused()
            || anchor.clock.deltaUnits() == 0) continue;
        var env = anchor.environment(level);
        env.cell(key);
        var depth = env.habitatDepth(key, false);
        double target = c.salinity;
        var body = env.waterBody(key);
        var temperature = env.cached(key).temperature();
        if (anchor.oceanEnabled()) {
          if (!c.hydrology.initialized && !c.restoredSalinity)
            c.salinity =
                level
                        .getBiome(
                            new BlockPos(
                                (int) grid.layout().minX(key) + 1,
                                (int) grid.layout().minY(key) + 1,
                                (int) grid.layout().minZ(key) + 1))
                        .is(net.minecraft.tags.BiomeTags.IS_OCEAN)
                    ? .5
                    : 0;
          c.salinity =
              c.hydrology.survey(
                  c.salinity,
                  Integer.bitCount(in.waterMask),
                  in.mineralUnits,
                  in.poreCapacity,
                  in.mineralMask);
          boolean exposed = env.rainExposed(key) && (in.aquatic || in.solid);
          double rain =
              anchor.solar() == null ? (level.isRaining() ? 1 : 0) : anchor.solar().state().rain();
          double sun =
              anchor.solar() == null
                  ? Math.max(0, Math.cos(level.getSunAngle(1)))
                  : anchor.solar().state().output();
          c.salinity =
              c.hydrology.exchange(
                  c.salinity,
                  ticks,
                  rain,
                  sun,
                  temperature.available() ? temperature.value() : .5,
                  exposed,
                  in.mineralContact,
                  BiologyRates.get("salt_source_dissolution"),
                  in.saltTarget);
          if (in.mineralMask != 0)
            for (int face = 0; face < 6; face++) {
              long nk = CellKey3D.neighbor(key, face / 2, (face & 1) == 0 ? -1 : 1);
              var ni = inputs.get(nk);
              var nc = store.cached(nk);
              if (ni == null
                  || nc == null
                  || ni.dirty
                  || !ni.loaded
                  || !ni.aquatic
                  || nc.hydrology.volume <= 0) continue;
              int contact =
                  com.taremon.anchorlib.environmentmodule.ocean.WaterFaces.open(
                      in.mineralMask, ni.waterMask, face);
              double dissolved =
                  Math.min(
                      ticks * BiologyRates.get("salt_source_dissolution") * contact,
                      Math.max(0, nc.hydrology.volume * (in.saltTarget - nc.salinity)));
              if (dissolved > 0) {
                nc.salinity += dissolved / nc.hydrology.volume;
                nc.hydrology.importedSalt += dissolved;
                nc.revision++;
              }
            }
          // Recharge comes only from actual precipitation; permeable rock is storage/conduction,
          // never a generator.
          if (c.hydrology.groundwater > 0 && in.poreCapacity > 0)
            for (int face = 0; face < 6; face++) {
              long nk = CellKey3D.neighbor(key, face / 2, (face & 1) == 0 ? -1 : 1);
              var ni = inputs.get(nk);
              var nc = store.cached(nk);
              if (ni == null || nc == null || ni.dirty || !ni.loaded || !nc.hydrology.initialized)
                continue;
              if (ni.aquatic) {
                double q = c.hydrology.discharge(ticks * .00003 * in.poreCapacity);
                nc.salinity = nc.hydrology.receiveFresh(nc.salinity, q);
                nc.revision++;
              } else if (ni.poreCapacity > 0 && face != 3) {
                double head =
                    c.hydrology.groundwater / in.poreCapacity
                        - nc.hydrology.groundwater / ni.poreCapacity
                        + (face == 2 ? 1 : 0);
                double q =
                    c.hydrology.discharge(
                        Math.min(ticks * .00002 * in.poreCapacity, Math.max(0, head) * .1));
                nc.hydrology.receiveRunoff(q);
              }
            }
          if (c.hydrology.runoff > 0)
            for (int face = 0; face < 6; face++) {
              if (face == 3) continue;
              long nk = CellKey3D.neighbor(key, face / 2, (face & 1) == 0 ? -1 : 1);
              var ni = inputs.get(nk);
              var nc = store.cached(nk);
              if (ni == null || nc == null || ni.dirty || !ni.loaded || !nc.hydrology.initialized)
                continue;
              double head = c.hydrology.runoff / 9 - nc.hydrology.runoff / 9 + (face == 2 ? 1 : 0);
              double q =
                  c.hydrology.dischargeRunoff(Math.min(ticks * .0001, Math.max(0, head) * .1));
              if (ni.aquatic) {
                nc.salinity = nc.hydrology.receiveFresh(nc.salinity, q);
                nc.revision++;
              } else nc.hydrology.receiveRunoff(q);
            }
        }
        target = c.salinity;
        if (in.aquatic)
          OxygenEcology.atmosphere(
              c,
              ticks,
              body,
              grid.layout().centerY(key),
              temperature.available() ? temperature.value() : .5);
        var light = env.light(key, false);
        var waterDepth = env.cachedWaterDepthMetres(key);
        AlgalSurfaceLayout.refresh(level, anchor, store.at(key));
        store.advance(
            key,
            ticks,
            in.aquatic,
            depth.available() ? depth.value() : Double.NaN,
            target,
            light.available() ? light.value() : 0,
            anchor.solar() == null ? null : anchor.solar().state().phase(),
            temperature.available() ? temperature.value() : .5,
            waterDepth.available() ? waterDepth.value() : Double.NaN);
        reproduction.parent(key, ticks);
        if (in.aquatic)
          for (int axis = 0; axis < 3; axis++) {
            long other = CellKey3D.neighbor(key, axis, 1);
            var ni = inputs.get(other);
            var nc = store.cached(other);
            if (nc != null
                && ni != null
                && ni.loaded
                && !ni.dirty
                && PlanktonMigration.connected(in.waterMask, ni.waterMask, axis, 1))
              OxygenEcology.exchange(c, nc, ticks);
          }
      }
      migrationsThisTick = 0;
      reproduction.tick();
      bivalveRecruitment.tick(level, anchor);
    } finally {
      lastTickNanos = System.nanoTime() - started;
      totalTickNanos += lastTickNanos;
      tickSamples++;
    }
  }

  private long lastTickNanos, totalTickNanos, tickSamples;

  public com.google.gson.JsonObject workDiagnostics() {
    var out = new com.google.gson.JsonObject();
    out.addProperty("refillRunning", refillRunning());
    out.addProperty("refillCompletedCells", refillDone);
    out.addProperty("refillSkippedUnloaded", refillSkipped);
    out.addProperty("cells", grid.count());
    out.addProperty("materialized", inputs.size());
    out.addProperty("known", inputs.values().stream().filter(v -> v.loaded && !v.dirty).count());
    out.addProperty("pending", dirty.size());
    out.addProperty("scansPerTick", BiologyRates.scanBudget(anchor.geometry));
    out.addProperty("updatesPerTick", BiologyRates.updateBudget(anchor.geometry));
    out.addProperty("lastTickMs", lastTickNanos / 1000000.);
    out.addProperty(
        "averageTickMs", tickSamples == 0 ? 0 : totalTickNanos / (1000000. * tickSamples));
    long age = 0;
    for (var c : store.cells().values())
      if (c.known) age = Math.max(age, (anchor.clock.units() - c.lastUnits) / 2);
    out.addProperty("oldestSampleSimulationTicks", age);
    return out;
  }

  private void migrate(long units) {
    migrationsThisTick = 0;
    if (anchor.paused() || anchor.clock.deltaUnits() == 0) return;
    while (!migrationQueue.isEmpty() && migrationsThisTick < PlanktonMigration.WORK_BUDGET) {
      long key = migrationQueue.remove();
      queued.remove(key);
      migrationsThisTick++;
      var c = store.cached(key);
      var from = inputs.get(key);
      if (c == null || from == null || !from.loaded || from.dirty || !from.aquatic) continue;
      c.lastMigrationUnits = units;
      long phytoKey = selectDestination(key, c, from, false),
          zooKey = selectDestination(key, c, from, true);
      if (phytoKey != key) move(key, phytoKey, c, store.cell(phytoKey), false);
      if (zooKey != key) move(key, zooKey, c, store.cell(zooKey), true);
    }
  }

  private double light(long key) {
    var light = anchor.environment(level).light(key, false);
    return light.available() ? light.value() : 0;
  }

  private long selectDestination(long key, CellResources source, Inputs from, boolean zoo) {
    var behavior = zoo ? source.zooBehavior : source.phytoBehavior;
    var genes = zoo ? source.zooGenetics : source.phytoGenetics;
    var candidates = new ArrayList<com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate>();
    double currentLight = light(key);
    boolean flee = behavior.activity == PlanktonBehavior.Activity.FLEE;
    double urgency = flee ? Math.max(.9, behavior.pressure) : Math.max(.75, behavior.hunger);
    var need =
        flee
            ? com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY
            : zoo
                ? com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE
                : com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENVIRONMENT;
    double stay =
        flee
            ? 1 - PlanktonBehavior.risk(source, zoo)
            : .5 + .5 * PlanktonBehavior.score(source, zoo, currentLight);
    candidates.add(
        new com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate(
            "STAY",
            "cell:" + key,
            need,
            stay,
            urgency,
            0,
            PlanktonBehavior.risk(source, zoo),
            0,
            0,
            0,
            true,
            ""));
    for (int direction = 0; direction < 6; direction++) {
      int axis = direction / 2, sign = direction % 2 == 0 ? -1 : 1;
      long other = CellKey3D.neighbor(key, axis, sign);
      boolean allowed = false;
      double benefit = 0, risk = 0;
      if (grid.containsCell(other)) {
        var in = request(other);
        var to = store.cached(other);
        if (in != null && in.dirty) dirty.add(other);
        if (in != null
            && in.loaded
            && !in.dirty
            && in.aquatic
            && to != null
            && PlanktonMigration.connected(from.waterMask, in.waterMask, axis, sign)) {
          double destinationLight = light(other);
          allowed = PlanktonBehavior.preferable(source, to, zoo, currentLight, destinationLight);
          double vertical =
              zoo && !flee
                  ? CircadianProfiles.verticalPreference(
                      anchor.solar() == null ? null : anchor.solar().state().phase(),
                      CellKey3D.y(key),
                      CellKey3D.y(other))
                  : 0;
          allowed =
              allowed
                  || behavior.mayMove()
                      && !flee
                      && zoo
                      && vertical > 0
                      && PlanktonBehavior.score(to, zoo, destinationLight) + vertical
                          > PlanktonBehavior.score(source, zoo, currentLight) + .035;
          risk = PlanktonBehavior.risk(to, zoo);
          benefit =
              flee
                  ? 1 - risk
                  : .5 + .5 * (PlanktonBehavior.score(to, zoo, destinationLight) + vertical);
        }
      }
      candidates.add(
          new com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate(
              "MIGRATE",
              "cell:" + other,
              need,
              benefit,
              urgency,
              .1 * (zoo && !flee ? CircadianProfiles.restTendency(behavior.circadianPhase) : 1),
              risk,
              .25,
              .05,
              0,
              allowed,
              "loaded connected water, valid cell, favorable destination, energy/rest gate"));
    }
    var decision = behavior.decideMigration(anchor.id, level.dimension().location().toString(), key,
        anchor.environment(level).revision(), anchor.clock.units() / 2, genes,
        PlanktonBehavior.score(source, zoo, currentLight), candidates);
    long result = decision.chosen() == null ? key
        : ((com.taremon.anchorlib.ai.TargetKey.CellTarget)
            com.taremon.anchorlib.ai.TargetKey.parse(decision.chosen().candidate().target())).id();
    behavior.migrationTarget = result;
    return result;
  }

  private void move(
      long from, long to, CellResources source, CellResources destination, boolean zoo) {
    double before = zoo ? source.zoo : source.phyto;
    double moved =
        PlanktonMigration.transfer(
            source,
            destination,
            zoo,
            Math.min(
                .95,
                PlanktonMigration.FRACTION
                    * (zoo ? source.zooBehavior : source.phytoBehavior).movementFactor(zoo)));
    if (moved > 0) {
      destination.lastMigrationUnits = anchor.clock.units();
      (zoo ? source.zooBehavior : source.phytoBehavior)
          .moved(
              moved
                  / before
                  / (zoo ? source.zooGenetics : source.phytoGenetics).metabolicEfficiency());
      (zoo ? destination.zooBehavior : destination.phytoBehavior)
          .moved(
              moved
                  / before
                  / (zoo ? destination.zooGenetics : destination.phytoGenetics)
                      .metabolicEfficiency());
      transferHistory.add(
          new BiologyNetwork.Transfer(
              ++transferSequence,
              anchor.clock.units(),
              grid.cellIndex(from),
              grid.cellIndex(to),
              zoo,
              (float) moved,
              anchor.geometry));
      while (transferHistory.size() > 128) transferHistory.removeFirst();
      migrationTransfers++;
      if (zoo) zooMigrationTransfers++;
      else phytoMigrationTransfers++;
    }
  }

  private int refillCursor = -1, refillSkipped, refillDone;

  public String requestInitialRefill() {
    if (refillCursor < 0) {
      refillCursor = 0;
      refillSkipped = refillDone = 0;
    }
    return "OK";
  }

  public boolean refillRunning() {
    return refillCursor >= 0;
  }

  private void refillStep() {
    while (refillCursor >= 0
        && refillCursor < grid.count()
        && scansThisTick < BiologyRates.scanBudget(anchor.geometry)) {
      long key = grid.cellKey(refillCursor);
      if (!loaded(key)) {
        refillSkipped++;
        refillCursor++;
        continue;
      }
      var in = inputs.computeIfAbsent(key, k -> new Inputs());
      in.loaded = true;
      scan(key, in);
      store.cell(key).refillInitial();
      refillDone++;
      refillCursor++;
    }
    if (refillCursor >= grid.count()) refillCursor = -1;
  }

  public double passiveTransfer(long from, long to, boolean zoo, double mass) {
    var source = store.cached(from);
    var destination = store.cached(to);
    if (source == null || destination == null) return 0;
    double amount = zoo ? source.zoo : source.phyto;
    if (amount <= 0) return 0;
    double paid =
        PlanktonMigration.transfer(source, destination, zoo, Math.min(mass, amount) / amount);
    if (paid > 0) {
      transferHistory.add(
          new BiologyNetwork.Transfer(
              ++transferSequence,
              anchor.clock.units(),
              grid.cellIndex(from),
              grid.cellIndex(to),
              zoo,
              (float) paid,
              anchor.geometry));
      while (transferHistory.size() > 128) transferHistory.removeFirst();
      migrationTransfers++;
      if (zoo) zooMigrationTransfers++;
      else phytoMigrationTransfers++;
    }
    return paid;
  }

  public SessileOrganism spawn(long key, SessileOrganism.Kind kind) {
    return spawn(key, kind, null);
  }

  public SessileOrganism spawn(long key, SessileOrganism.Kind kind, Support requested) {
    return spawn(key,kind,requested,null);
  }
  public SessileOrganism spawn(long key, SessileOrganism.Kind kind, Support requested, AlgalMorph morph) {
    var in = request(key);
    if (in == null || !in.loaded || in.dirty || !in.aquatic) return null;
    var used = store.at(key);
    var support =
        in.supports.stream()
            .filter(s -> requested == null || s.equals(requested))
            .filter(s -> morph==null || morph.support(SubstrateLookup.mask(level.getBlockState(BlockPos.of(s.block())))))
            .filter(s -> kind != SessileOrganism.Kind.MACROALGAE || AlgalSurfaceLayout.available(used,s.block(),s.face()))
            .filter(
                s ->
                    used.stream()
                        .noneMatch(
                            o ->
                                o.support == s.block
                                    && o.face == s.face
                                    && kind != SessileOrganism.Kind.MACROALGAE
                                    && o.kind != SessileOrganism.Kind.MACROALGAE))
            .filter(
                s ->
                    kind == SessileOrganism.Kind.MACROALGAE
                        ? AlgalSurfaceLayout.available(store.at(key),s.block(),s.face(),
                            AlgalSurfaceLayout.blocked(level,anchor,s,morph==AlgalMorph.CLADOPHORA))
                        : SessileClearance.free(level,anchor,SessileClearance.placement(anchor,s,kind),null))
            .findFirst()
            .orElse(null);
    if (support == null) return null;
    var o = store.spawn(key, kind);
    if (o == null) return null;
    if(morph!=null)o.algalMorph=morph;
    o.support = support.block;
    o.target = support.target;
    o.face = support.face;
    o.x = support.x;
    o.y = support.y;
    o.z = support.z;
    AlgalSurfaceLayout.refresh(level,anchor,store.at(key));
    return o;
  }

  public Support clickedSupport(long key, BlockPos block, Direction face) {
    var in = request(key);
    if (in == null || in.dirty || !in.loaded) return null;
    return in.supports.stream()
        .filter(s -> s.block == block.asLong() && s.face == face.ordinal())
        .findFirst()
        .orElse(null);
  }

  public boolean add(long key, CellResources.Resource resource, double value) {
    var in = request(key);
    if (in == null || !in.loaded || in.dirty || !in.aquatic) return false;
    store.cell(key).add(resource, value);
    return true;
  }

  public void debugSet(long key, CellResources.Resource resource, double value) {
    var in = request(key);
    if (in != null && in.loaded && !in.dirty && in.aquatic) store.cell(key).set(resource, value);
  }

  public ScalarValue scalar(long key, String id) {
    var c = store.cached(key);
    var in = inputs.get(key);
    if (c == null
        || !c.known
        || in == null
        || !in.loaded
        || in.dirty
        || !c.aquatic && !id.equals("oxygen")) return ScalarValue.UNAVAILABLE;
    return switch (id) {
      case "salinity" -> ScalarValue.available(c.salinity);
      case "oxygen" ->
          c.aquatic
              ? (c.oxygenKnown ? ScalarValue.available(c.oxygen) : ScalarValue.UNAVAILABLE)
              : (c.airKnown ? ScalarValue.available(c.airOxygen) : ScalarValue.UNAVAILABLE);
      case "phytoplankton" -> ScalarValue.available(CellResources.normalize(c.phyto));
      case "zooplankton" -> ScalarValue.available(CellResources.normalize(c.zoo));
      case "detritus" -> ScalarValue.available(CellResources.normalize(c.detritus));
      case "abiotic" -> ScalarValue.available(CellResources.normalize(c.abiotic));
      default -> ScalarValue.UNAVAILABLE;
    };
  }
}
