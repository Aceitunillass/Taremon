package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.time.SimulationWorkGate;
import com.taremon.anchorlib.time.SimulationClock;
import com.taremon.anchorlib.identity.Guild;
import com.taremon.shores.entity.ArticulatedBody;
import com.taremon.shores.entity.PorousBody;
import com.taremon.shores.network.InspectorNetwork;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;
import static com.taremon.shores.ecology.EcologyMath.*;

public final class EcosystemData extends SavedData {
  public final Map<UUID, Anchor> anchors = new LinkedHashMap<>();
  public final Map<UUID, ArticulatedBody> loaded = new HashMap<>();

  public static EcosystemData get(ServerLevel l) {
    return l.getDataStorage()
        .computeIfAbsent(
            new SavedData.Factory<>(EcosystemData::new, EcosystemData::load, null),
            "taremon_shores_ecosystems");
  }

  public static final class Anchor extends com.taremon.anchorlib.ecology.EcosystemAnchor
      implements com.taremon.anchorlib.environmentmodule.EnvironmentAnchor {
    /** Transient index; reconstructed by loaded free populations, never a second mass store. */
    public final Map<Long, UUID> freeSymbiontPopulations = new HashMap<>();

    public final com.taremon.shores.biology.AnemoneHabitat livingHabitat =
        new com.taremon.shores.biology.AnemoneHabitat();
    public final com.taremon.anchorlib.inspection.workspace.ObservationStore observations =
        new com.taremon.anchorlib.inspection.workspace.ObservationStore();
    public final com.taremon.anchorlib.inspection.workspace.TrendStore climateHistory =
        new com.taremon.anchorlib.inspection.workspace.TrendStore();
    public Long climateWaterKey;
    public boolean geometryConflict;
    public com.taremon.anchorlib.environment.AnchorGeometry geometry;
    public final BlockPos pos;
    public long readableNumber;
    private boolean readableRegistered;

    /** Retired save compatibility only; never used as nutrition. */
    public int food, activeFilters;

    public double lastConsumption, reserve;
    public final com.taremon.shores.biology.BiologyStore biology;
    private com.taremon.shores.biology.SpatialEcosystem spatial;

    public com.taremon.shores.biology.SpatialEcosystem spatial(ServerLevel level) {
      if (spatial == null) spatial = new com.taremon.shores.biology.SpatialEcosystem(level, this);
      return spatial;
    }

    public com.taremon.shores.biology.SpatialEcosystem cachedSpatial() {
      return spatial;
    }

    private boolean legacyClock;
    private long settledAt;
    private long nextSettlement = 100, nextColonization = 200;
    private final SimulationWorkGate settlementGate = new SimulationWorkGate(),
        colonizationGate = new SimulationWorkGate();
    private com.taremon.anchorlib.environmentmodule.structure.AnchorStructure structure;

    public com.taremon.anchorlib.environmentmodule.structure.AnchorStructure structure() {
      if (structure == null)
        structure = new com.taremon.anchorlib.environmentmodule.structure.AnchorStructure(this);
      return structure;
    }

    public boolean prepareStructuralConsumers(ServerLevel level) {
      boolean spatialReady = spatial == null || spatial.prepareStructure();
      boolean environmentReady = environment == null || environment.prepareStructure();
      return spatialReady && environmentReady;
    }

    private ServerLevel solarLevel;
    private boolean oceanInstalled;

    @Override
    public void simulationRate(int rate) {
      structure().rate(rate);
      if (solarLevel != null)
        com.taremon.anchorlib.environmentmodule.sky.LocalSunNetwork.synchronize(solarLevel);
    }

    private com.taremon.anchorlib.environmentmodule.sky.SolarClimate solar;

    public com.taremon.anchorlib.environmentmodule.sky.SolarClimate solar() {
      return solar;
    }

    public boolean simulationLoaded() {
      return solarLevel == null || solarLevel.hasChunkAt(pos);
    }

    public double localDayProgress() {
      return solar == null ? Double.NaN : solar.state().dayProgress();
    }

    public com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase circadianPhase() {
      return solar == null ? null : solar.state().phase();
    }

    public void synchronizeSolar(ServerLevel level) {
      solarLevel = level;
      var previous = solar;
      var p =
          com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(level)
              .forAnchor(level, this);
      oceanInstalled =
          p != null
              && com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(level)
                  .orbital(p.sunPosition())
                  .installed;
      if (p == null) solar = null;
      else if (solar == null || solar.dayLength() != p.localDayLengthTicks())
        solar =
            new com.taremon.anchorlib.environmentmodule.sky.SolarClimate(
                this, p.localDayLengthTicks());
      if (previous != solar && environment != null) environment.solarChanged();
    }

    public final com.taremon.anchorlib.environmentmodule.sky.DebugEnvironment debugEnvironment =
        new com.taremon.anchorlib.environmentmodule.sky.DebugEnvironment();
    private com.taremon.shores.biology.ShoreCurrentTransport currentTransport;

    public com.taremon.shores.biology.ShoreCurrentTransport currentTransport(ServerLevel l) {
      if (currentTransport == null)
        currentTransport = new com.taremon.shores.biology.ShoreCurrentTransport(this, l);
      return currentTransport;
    }

    private MarineCellGrid environmentalGrid;
    private com.taremon.anchorlib.environmentmodule.field.MarineEnvironment environment;

    public com.taremon.anchorlib.environmentmodule.field.MarineEnvironment environment(
        ServerLevel level) {
      if (environment == null) {
        environment =
            new com.taremon.anchorlib.environmentmodule.field.MarineEnvironment(
                grid(level.dimension().location().toString()),
                new com.taremon.anchorlib.environmentmodule.field.WorldCellSampler(level, this));
        com.taremon.anchorlib.environmentmodule.field.EnvironmentEvents.register(
            level, this, environment);
      }
      return environment;
    }

    public MarineCellGrid grid(String world) {
      if (environmentalGrid == null)
        environmentalGrid =
            new MarineCellGrid(
                new com.taremon.anchorlib.environment.GridScope(world, id),
                pos.getX(),
                pos.getY(),
                pos.getZ(),
                geometry);
      else if (!environmentalGrid.scope().world().equals(world))
        throw new IllegalArgumentException("Anchor belongs to another world");
      return environmentalGrid;
    }

    public final ResourceSurvey survey = new ResourceSurvey();
    public final TerritoryIndex territories = new TerritoryIndex();
    public final Set<UUID> spongeColonies = new HashSet<>();
    public final List<ArticulatedBody> members = new ArrayList<>();
    public final Map<Guild, Integer> counts = new HashMap<>();
    public final Map<Guild, Long> criticalSince = new HashMap<>(), lastDecline = new HashMap<>();
    public final Deque<String> events = new ArrayDeque<>();

    public Anchor(UUID id, BlockPos p) {
      this(id, p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    }

    public Anchor(UUID id, BlockPos p, com.taremon.anchorlib.environment.AnchorGeometry geometry) {
      super(id, (x, y, z) -> geometry.contains(p.getX(), p.getY(), p.getZ(), x, y, z));
      this.geometry = geometry;
      pos = p.immutable();
      biology = new com.taremon.shores.biology.BiologyStore(id, geometry);
      biology.inspectorRemoved =
          o -> {
            var subject =
                observations.subjects.update(
                    o.id,
                    com.taremon.shores.inspection.ShoreObservations.type(o),
                    com.taremon.anchorlib.inspection.workspace.InspectableSubject.Kind.COLONY,
                    false,
                    true,
                    pos.getX() + o.x,
                    pos.getY() + o.y,
                    pos.getZ() + o.z,
                    clock.now());
            com.taremon.shores.inspection.ShoreObservations.event(
                this, subject, "DIED", "Colony collapse", true, true);
          };
      nextSettlement = 100 + SimulationClock.phase(id, 100);
      nextColonization = 200 + SimulationClock.phase(id, 200);
      for (Guild g : ShoreGuilds.values()) counts.put(g, 0);
    }

    public void synchronizeVisuals() {
      if (solarLevel != null)
        com.taremon.anchorlib.environmentmodule.sky.LocalSunNetwork.synchronize(solarLevel);
    }

    public com.google.gson.JsonObject transportDiagnostics(long key) {
      return currentTransport == null
          ? new com.google.gson.JsonObject()
          : currentTransport.diagnostics(key);
    }

    public boolean oceanEnabled() {
      return oceanInstalled;
    }

    public double oceanSalinity(long key) {
      var c = biology.cached(key);
      var in = spatial == null ? null : spatial.cached(key);
      return c == null || in == null || in.dirty || !in.loaded || !c.aquatic
          ? Double.NaN
          : c.salinity;
    }

    public com.taremon.anchorlib.environmentmodule.ocean.Seawater.Kind oceanKind(long key) {
      var c = biology.cached(key);
      return c == null
          ? null
          : c.hydrology.kind == null
              ? com.taremon.anchorlib.environmentmodule.ocean.Seawater.classify(c.salinity, null)
              : c.hydrology.kind;
    }

    public double oceanVolume(long key) {
      var c = biology.cached(key);
      return c == null ? 0 : c.hydrology.volume;
    }

    public void oceanSalinity(long key, double value) {
      var c = biology.cached(key);
      if (c != null) {
        c.salinity = value;
        c.hydrology.kind =
            com.taremon.anchorlib.environmentmodule.ocean.Seawater.classify(
                value, c.hydrology.kind);
        c.revision++;
      }
    }

    public double marineSnow(long key) {
      if (currentTransport == null) return 0;
      var c = biology.cached(key);
      int index = geometry.index(key);
      return c == null || index < 0 ? 0 : currentTransport.solver.marineSnow(index, c.detritus);
    }

    public UUID id() {
      return id;
    }

    public BlockPos pos() {
      return pos;
    }

    public SimulationClock clock() {
      return clock;
    }

    public com.taremon.anchorlib.environmentmodule.sky.DebugEnvironment debugEnvironment() {
      return debugEnvironment;
    }

    public void observeTerrain(net.minecraft.world.level.block.state.BlockState state) {
      survey.observe(com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(state));
    }

    public void clearTerrainSurvey() {
      survey.clear();
    }

    @Override
    public boolean contains(double x, double y, double z) {
      return geometry.contains(pos.getX(), pos.getY(), pos.getZ(), x, y, z);
    }

    @Override
    public com.taremon.anchorlib.environment.AnchorGeometry geometry() {
      return geometry;
    }

    public boolean contains(ArticulatedBody c) {
      return contains(c.getX(), c.getY(), c.getZ());
    }

    /** Historical compatibility method. Population counts never block ecological actions. */
    @Deprecated
    public boolean over(Guild g) {
      return false;
    }

    public void log(long tick, String message) {
      while (events.size() >= 64) events.removeFirst();
      events.addLast(tick + " | " + message);
    }
  }

  public Anchor at(BlockPos p) {
    return anchors.values().stream().filter(a -> a.pos.equals(p)).findFirst().orElse(null);
  }

  public Anchor add(BlockPos p) {
    return add(p, com.taremon.anchorlib.environment.GridWorkConfig.newGeometry);
  }

  public Anchor add(BlockPos p, com.taremon.anchorlib.environment.AnchorGeometry geometry) {
    for (Anchor a : anchors.values())
      if (com.taremon.anchorlib.environment.AnchorGeometry.overlaps(
          geometry,
          p.getX(),
          p.getY(),
          p.getZ(),
          a.geometry,
          a.pos.getX(),
          a.pos.getY(),
          a.pos.getZ())) return null;
    Anchor a = new Anchor(UUID.randomUUID(), p, geometry);
    anchors.put(a.id, a);
    setDirty();
    return a;
  }

  public boolean expand(ServerLevel level, Anchor a) {
    var target = com.taremon.anchorlib.environment.AnchorGeometry.CUBE_93;
    if (a.geometry.equals(target)) return true;
    for (var other : anchors.values())
      if (other != a
          && com.taremon.anchorlib.environment.AnchorGeometry.overlaps(
              target,
              a.pos.getX(),
              a.pos.getY(),
              a.pos.getZ(),
              other.geometry,
              other.pos.getX(),
              other.pos.getY(),
              other.pos.getZ())) return false;
    for (long key : a.biology.cells().keySet()) if (target.index(key) < 0) return false;
    com.taremon.anchorlib.environmentmodule.field.EnvironmentEvents.remove(level, a);
    a.geometry = target;
    a.biology.geometry(target);
    if (a.structure != null) a.structure.clear();
    a.structure = null;
    a.spatial = null;
    a.environmentalGrid = null;
    a.environment = null;
    a.currentTransport = null;
    a.livingHabitat.invalidate();
    a.survey.clear();
    com.taremon.shores.overlay.ShoreOverlays.removed(level, a.id);
    com.taremon.shores.biology.BiologyNetwork.reset(a.id);
    for (var sun : com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(level).profiles())
      com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(level)
          .put(com.taremon.anchorlib.environmentmodule.sky.LocalSunData.bind(level, sun));
    a.synchronizeSolar(level);
    a.synchronizeVisuals();
    a.log(a.clock.now(), "GEOMETRY_MIGRATION cube93; spatial keys and organism memory retained");
    setDirty();
    return true;
  }

  public void remove(ServerLevel level, BlockPos p) {
    Anchor a = at(p);
    if (a != null) {
      com.taremon.anchorlib.environmentmodule.field.EnvironmentEvents.remove(level, a);
      if (a.structure != null) a.structure.clear();
      anchors.remove(a.id);
      loaded
          .values()
          .forEach(
              c -> {
                if (a.id.equals(c.ecosystemId)) c.ecosystemId = null;
              });
      setDirty();
      InspectorNetwork.anchorRemoved(level, a.id);
    }
  }

  public Anchor register(ArticulatedBody c) {
    loaded.put(c.getUUID(), c);
    long now = c.simulationNow();
    Anchor a = anchors.get(c.ecosystemId);
    if (a != null && c.excludedFrom(a.id, now) && !a.contains(c)) {
      c.ecosystemId = null;
      a = null;
      setDirty();
    }
    if (a == null) {
      a =
          anchors.values().stream()
              .filter(v -> v.contains(c) && !c.excludedFrom(v.id, now))
              .findFirst()
              .orElse(null);
      if (a != null) {
        c.ecosystemId = a.id;
        if (c.excludedAnchorId != null && !c.excludedAnchorId.equals(a.id)) {
          a.log(now, "MIGRATION_IN " + c.label() + " from excluded " + c.excludedAnchorId);
          c.excludedAnchorId = null;
          c.expelledUntil = 0;
        } else a.log(now, "JOIN " + c.label());
        setDirty();
      }
    }
    if (a != null) a.participants.register(c);
    return a;
  }

  public void register(com.taremon.shores.entity.PorousBody sponge) {
    var a = anchors.get(sponge.anchorId());
    if (a != null) a.participants.register(sponge);
  }

  public void advanceClocks(ServerLevel l) {
    long world = l.getGameTime();
    for (Anchor a : anchors.values()) {
      if (!a.readableRegistered) {
        a.readableNumber =
            com.taremon.anchorlib.identity.ReadableIds.get(l)
                .assign(a.id, "taremon_shores:ecosystem", "Ecosystem", a.readableNumber);
        a.readableRegistered = true;
        setDirty();
      }
      if (a.legacyClock) {
        a.clock.restore(a.clock.rate(), world * 2);
        a.settledAt = world - Math.floorMod(world, 100);
        a.nextSettlement = a.clock.after(100 - Math.floorMod(world, 100));
        a.nextColonization = a.clock.after(200 - Math.floorMod(world, 200));
        a.legacyClock = false;
        setDirty();
      }
      a.structure().prepare(l);
      a.clock.advance(world, l.hasChunkAt(a.pos));
      a.synchronizeSolar(l);
      if (a.clock.deltaUnits() != 0) setDirty();
    }
  }

  public void tick(ServerLevel l) {
    advanceClocks(l);
    long world = l.getGameTime();
    if (world % 20 == 0) loaded.values().removeIf(c -> c.isRemoved() || c.level() != l);
    for (Anchor a : anchors.values()) {
      if (SimulationWorkGate.maintenance(world, a.id, 20)) {
        a.participants.prune(a.id);
        a.territories.prune(
            id -> {
              var c = loaded.get(id);
              return c != null
                  && c.isAlive()
                  && !c.isRemoved()
                  && a.id.equals(c.ecosystemId)
                  && a.contains(c);
            });
        a.members.clear();
        for (Guild g : ShoreGuilds.values()) a.counts.put(g, 0);
        for (var participant : a.participants.values())
          if (participant instanceof ArticulatedBody c && a.id.equals(c.ecosystemId)) {
            a.members.add(c);
            if (c.isAlive() && a.contains(c)) a.counts.merge(c.morph().guild, 1, Integer::sum);
          } else if (participant instanceof com.taremon.shores.fauna.MetabolicBody n
              && n.ecologicallyActive()
              && a.id.equals(n.anchorId())
              && a.contains(n.getX(), n.getY(), n.getZ()))
            a.counts.merge(n.morph().guild(), 1, Integer::sum);
      }
      com.taremon.shores.inspection.ShoreObservations.tick(l, a);
      a.spatial(l).tick();
      if (a.environment != null) a.environment.tick(a.clock.units());
      var sun = com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(l).forAnchor(l, a);
      boolean flowActive = a.oceanEnabled();
      a.currentTransport(l).tick();
      com.taremon.anchorlib.environmentmodule.field.LocalSnow.tick(l, a);
      if (a.paused() || a.clock.deltaUnits() == 0) continue;
      long now = a.clock.now();
      // D23D laboratory: spontaneous sponge colonization is disabled; use the Creative spawn item.
      if (!a.clock.due(a.nextSettlement) || !a.settlementGate.allow(world, 100)) continue;
      long elapsed = Math.max(0, now - a.settledAt);
      a.settledAt = now;
      a.nextSettlement = SimulationClock.coalesce(a.nextSettlement, now, 100);
      settleLocal(l, a);
      /* Population counts are observations, never a mortality controller (0.4.0).
      Competition is resolved by actual food, oxygen, predation and individual decisions. */
      a.criticalSince.clear();
      a.lastDecline.clear();
      setDirty();
    }
  }

  public static void settleLocal(ServerLevel l, Anchor a) {
    a.activeFilters = 0;
    a.lastConsumption = 0;
    var byCell = new java.util.HashMap<Long, java.util.List<ArticulatedBody>>();
    for (ArticulatedBody c : a.members)
      if (c.foodDemand > 0 && c.isAlive() && !c.paused() && a.contains(c)) {
        long key = a.grid(l.dimension().location().toString()).cellAt(c.getX(), c.getY(), c.getZ());
        byCell.computeIfAbsent(key, k -> new java.util.ArrayList<>()).add(c);
        a.activeFilters++;
      }
    var served = new java.util.HashSet<ArticulatedBody>();
    byCell.forEach(
        (key, animals) -> {
          var requests =
              animals.stream()
                  .map(
                      c ->
                          new com.taremon.shores.biology.LocalFeeding.FilterRequest(
                              c.morph(), c.larvalDiet(), c.foodDemand))
                  .toList();
          var meals = com.taremon.shores.biology.LocalFeeding.filterMeals(a.biology, key, requests);
          for (int i = 0; i < animals.size(); i++) {
            var c = animals.get(i);
            served.add(c);
            var meal = meals.get(i);
            double ratio = c.foodDemand > 0 ? meal.mass() / c.foodDemand : 0;
            a.lastConsumption += meal.mass();
            c.receiveNutrition(
                meal.mass(), ratio, meal.nutrition(), meal.assimilable(), c.larvalDiet());
          }
        });
    for (ArticulatedBody c : a.members) {
      if (!served.contains(c)) c.receiveNutrition(0, 0);
      c.foodDemand = 0;
      c.filterTicks = 0;
      c.productionTicks = 0;
    }
  }

  private static EcosystemData load(CompoundTag t, HolderLookup.Provider p) {
    EcosystemData d = new EcosystemData();
    for (Tag v : t.getList("Anchors", Tag.TAG_COMPOUND)) {
      CompoundTag x = (CompoundTag) v;
      Anchor a =
          new Anchor(
              x.getUUID("Id"),
              BlockPos.of(x.getLong("Pos")),
              com.taremon.anchorlib.ecology.AnchorGeometryCodec.load(x.getCompound("Geometry")));
      a.readableNumber = x.getLong("ReadableNumber");
      a.food = clamp(x.getInt("Food"));
      a.reserve = Math.max(0, Math.min(1, x.getDouble("Reserve")));
      a.clock.restore(
          SimulationClock.legacyRate(
              x.contains("SimulationRate"), x.getInt("SimulationRate"), x.getBoolean("Paused")),
          x.getLong("SimulationUnits"));
      a.debugEnvironment.load(x.getCompound("DebugEnvironment"));
      a.biology.load(x.getCompound("Biology"), a.clock.units());
      a.observations.load(x.getCompound("Observations"));
      a.climateHistory.load(x.getCompound("ClimateHistory"));
      a.climateWaterKey = x.contains("ClimateWaterKey") ? x.getLong("ClimateWaterKey") : null;
      a.legacyClock = !x.contains("SimulationUnits") || x.getBoolean("LegacyClock");
      a.settledAt = x.getLong("SettledAt");
      a.nextSettlement = x.contains("NextSettlement") ? x.getLong("NextSettlement") : 100;
      a.nextColonization = x.contains("NextColonization") ? x.getLong("NextColonization") : 200;
      for (Tag colony : x.getList("SpongeColonies", Tag.TAG_STRING))
        try {
          a.spongeColonies.add(UUID.fromString(colony.getAsString()));
        } catch (IllegalArgumentException ignored) {
        }
      for (Tag e : x.getList("Events", Tag.TAG_STRING)) a.events.addLast(e.getAsString());
      for (Guild g : ShoreGuilds.values()) {
        if (x.contains("Critical_" + g)) a.criticalSince.put(g, x.getLong("Critical_" + g));
        if (x.contains("Decline_" + g)) a.lastDecline.put(g, x.getLong("Decline_" + g));
      }
      d.anchors.put(a.id, a);
    }
    var list = new ArrayList<>(d.anchors.values());
    for (int i = 0; i < list.size(); i++)
      for (int j = 0; j < i; j++) {
        var a = list.get(i);
        var b = list.get(j);
        if (com.taremon.anchorlib.environment.AnchorGeometry.overlaps(
            a.geometry,
            a.pos.getX(),
            a.pos.getY(),
            a.pos.getZ(),
            b.geometry,
            b.pos.getX(),
            b.pos.getY(),
            b.pos.getZ())) {
          a.geometryConflict = b.geometryConflict = true;
          com.mojang.logging.LogUtils.getLogger()
              .warn(
                  "D22.2 expanded Anchor footprints overlap at {} and {}; existing saves retained",
                  a.pos,
                  b.pos);
        }
      }
    return d;
  }

  @Override
  public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
    ListTag list = new ListTag();
    for (Anchor a : anchors.values()) {
      CompoundTag x = new CompoundTag();
      x.putUUID("Id", a.id);
      x.putLong("ReadableNumber", a.readableNumber);
      x.putLong("Pos", a.pos.asLong());
      x.put("Geometry", com.taremon.anchorlib.ecology.AnchorGeometryCodec.save(a.geometry));
      x.putBoolean("FilterFoodRetired", true);
      x.put("DebugEnvironment", a.debugEnvironment.save());
      x.put("Biology", a.biology.save());
      x.put("Observations", a.observations.save());
      x.put("ClimateHistory", a.climateHistory.save());
      if (a.climateWaterKey != null) x.putLong("ClimateWaterKey", a.climateWaterKey);
      x.putInt("Food", a.food);
      x.putDouble("Reserve", a.reserve);
      x.putBoolean("LegacyClock", a.legacyClock);
      x.putInt("SimulationRate", a.structure == null ? a.clock.rate() : a.structure.savedRate());
      x.putLong("SimulationUnits", a.clock.units());
      x.putLong("SettledAt", a.settledAt);
      x.putLong("NextSettlement", a.nextSettlement);
      x.putLong("NextColonization", a.nextColonization);
      ListTag colonies = new ListTag();
      a.spongeColonies.forEach(id -> colonies.add(StringTag.valueOf(id.toString())));
      x.put("SpongeColonies", colonies);
      ListTag events = new ListTag();
      a.events.forEach(e -> events.add(StringTag.valueOf(e)));
      x.put("Events", events);
      a.criticalSince.forEach((g, v) -> x.putLong("Critical_" + g, v));
      a.lastDecline.forEach((g, v) -> x.putLong("Decline_" + g, v));
      list.add(x);
    }
    t.put("Anchors", list);
    return t;
  }
}
