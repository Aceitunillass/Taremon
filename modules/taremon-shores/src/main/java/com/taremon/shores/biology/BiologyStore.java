package com.taremon.shores.biology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import net.minecraft.nbt.*;
import java.util.*;

/** Owns mass and individual identity. Mutations run on the logical server. */
public final class BiologyStore {
  private final com.taremon.anchorlib.biology.genetics.PopulationGenomeRegistry populationGenomes =
      new com.taremon.anchorlib.biology.genetics.PopulationGenomeRegistry();
  public java.util.function.Consumer<SessileOrganism> inspectorRemoved = o -> {};
  private final Map<UUID, BivalveEggBiomass> bivalveBroods = new LinkedHashMap<>();

  public Collection<BivalveEggBiomass> bivalveBroods() {
    return Collections.unmodifiableCollection(bivalveBroods.values());
  }

  public java.util.List<BivalveEggBiomass> bivalveBroodsAt(long key) {
    return bivalveBroods.values().stream().filter(b -> b.cell == key).toList();
  }

  public BivalveEggBiomass bivalveBrood(UUID id) {
    return bivalveBroods.get(id);
  }

  public boolean addBivalveBrood(BivalveEggBiomass b) {
    if (bivalveBroods.containsKey(b.brood.id) || geometry.index(b.cell) < 0) return false;
    bivalveBroods.put(b.brood.id, b);
    cell(b.cell).revision++;
    return true;
  }

  public void removeBivalveBrood(UUID id) {
    var b = bivalveBroods.remove(id);
    if (b != null) cell(b.cell).revision++;
  }

  private final it.unimi.dsi.fastutil.longs.LongArrayList aquaticKeys =
      new it.unimi.dsi.fastutil.longs.LongArrayList();
  private final it.unimi.dsi.fastutil.longs.LongOpenHashSet aquaticSet =
      new it.unimi.dsi.fastutil.longs.LongOpenHashSet();

  public int aquaticCount() {
    return aquaticKeys.size();
  }

  public long aquaticKey(int i) {
    return aquaticKeys.getLong(i);
  }

  public void observedAquatic(long key, boolean wet) {
    if (wet) {
      if (aquaticSet.add(key)) aquaticKeys.add(key);
    } else if (aquaticSet.remove(key)) aquaticKeys.removeLong(aquaticKeys.indexOf(key));
  }

  private final it.unimi.dsi.fastutil.longs.LongArrayList activeKeys =
      new it.unimi.dsi.fastutil.longs.LongArrayList();

  public int activeCount() {
    return activeKeys.size();
  }

  public long activeKey(int i) {
    return activeKeys.getLong(i);
  }

  private final Map<UUID, List<SessileOrganism>> bySkinHost = new HashMap<>();
  private final Set<SessileOrganism> mobileSkin = new LinkedHashSet<>();
  // Only membership, not per-organism motion, invalidates these ordered snapshots.
  // Iterators already held by a simulation tick must continue seeing its original cohort.
  private List<SessileOrganism> mobileSkinSnapshot;
  private List<SessilePropagule> propaguleSnapshot;
  private final UUID anchor;
  private final Map<Long, CellResources> cells = new LinkedHashMap<>();
  private final Map<UUID, SessileOrganism> organisms = new LinkedHashMap<>();
  private final Map<Long, List<SessileOrganism>> byCell = new HashMap<>();
  private long nextNumber = 1;
  private final Map<UUID, SessilePropagule> propagules = new LinkedHashMap<>();

  /** Historical compatibility constant; no longer enforced as a population ceiling. */
  @Deprecated public static final int MAX_PROPAGULES = 64;

  public Collection<SessilePropagule> propagules() {
    return Collections.unmodifiableCollection(propagules.values());
  }

  /** Ordered snapshot shared across ticks until insertion/removal changes the cohort. */
  public List<SessilePropagule> propaguleSnapshot() {
    if (propaguleSnapshot == null) propaguleSnapshot = List.copyOf(propagules.values());
    return propaguleSnapshot;
  }

  public List<SessilePropagule> propagulesAt(long key) {
    return propagules.values().stream().filter(p -> p.cell == key).toList();
  }

  private com.taremon.anchorlib.environment.AnchorGeometry geometry;

  public com.taremon.anchorlib.environment.AnchorGeometry geometry() {
    return geometry;
  }

  public void geometry(com.taremon.anchorlib.environment.AnchorGeometry next) {
    for (long k : cells.keySet())
      if (next.index(k) < 0)
        throw new IllegalArgumentException("Migration would discard occupied cells");
    geometry = next;
  }

  public BiologyStore(UUID anchor) {
    this(anchor, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
  }

  public BiologyStore(UUID anchor, com.taremon.anchorlib.environment.AnchorGeometry geometry) {
    this.anchor = anchor;
    this.geometry = geometry;
  }

  public Map<Long, CellResources> cells() {
    return Collections.unmodifiableMap(cells);
  }

  public Collection<SessileOrganism> organisms() {
    return Collections.unmodifiableCollection(organisms.values());
  }

  public List<SessileOrganism> at(long key) {
    return byCell.getOrDefault(key, List.of());
  }

  public SessileOrganism get(UUID id) {
    return organisms.get(id);
  }

  public CellResources cached(long key) {
    return cells.get(key);
  }

  public CellResources cell(long key) {
    if (key < 0 || geometry.index(key) < 0) throw new IllegalArgumentException("Outside Anchor grid");
    return cells.computeIfAbsent(
        key,
        k -> {
          activeKeys.add(k);
          return new CellResources(mix(anchor.getLeastSignificantBits() ^ k),populationGenomes);
        });
  }

  public static long mix(long v) {
    v = (v ^ (v >>> 30)) * 0xbf58476d1ce4e5b9L;
    v = (v ^ (v >>> 27)) * 0x94d049bb133111ebL;
    return v ^ (v >>> 31);
  }

  public SessileOrganism spawn(long key, SessileOrganism.Kind kind) {
    if (geometry.index(key) < 0) return null;
    var c = cell(key);
    long number = nextNumber++;
    UUID id =
        UUID.nameUUIDFromBytes(
            (anchor + ":" + number).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    var o = new SessileOrganism(id, number, key, mix(id.getLeastSignificantBits()), kind);
    if (kind == SessileOrganism.Kind.MACROALGAE)
      o.algalMorph = AlgalMorph.values()[Math.floorMod(o.visualSeed, AlgalMorph.values().length)];
    organisms.put(id, o);
    byCell.computeIfAbsent(key, k -> new ArrayList<>()).add(o);
    c.revision++;
    return o;
  }

  public List<SessileOrganism> hosted(UUID host) {
    return Collections.unmodifiableList(bySkinHost.getOrDefault(host, List.of()));
  }

  public List<SessileOrganism> mobileSkin() {
    if (mobileSkinSnapshot == null) mobileSkinSnapshot = List.copyOf(mobileSkin);
    return mobileSkinSnapshot;
  }

  public void skinLanded(SessileOrganism o) {
    o.falling = false;
    if (o.skinHost == null && mobileSkin.remove(o)) mobileSkinSnapshot = null;
  }

  private void unindexSkin(SessileOrganism o) {
    if (o.skinHost != null) {
      var list = bySkinHost.get(o.skinHost);
      if (list != null) {
        list.remove(o);
        if (list.isEmpty()) bySkinHost.remove(o.skinHost);
      }
    }
    if (mobileSkin.remove(o)) mobileSkinSnapshot = null;
  }

  private void indexSkin(SessileOrganism o) {
    if (o.skinHost != null) bySkinHost.computeIfAbsent(o.skinHost, k -> new ArrayList<>()).add(o);
    if ((o.skinHost != null || o.falling) && mobileSkin.add(o)) mobileSkinSnapshot = null;
  }

  public void attachSkin(SessileOrganism o, UUID host, String socket) {
    unindexSkin(o);
    o.skinHost = host;
    o.skinSocket = socket;
    o.falling = host == null;
    o.attachmentValid = host != null;
    indexSkin(o);
    cell(o.cellKey).revision++;
  }

  public void relocate(SessileOrganism o, long key) {
    if (key == o.cellKey) return;
    byCell.get(o.cellKey).remove(o);
    cell(o.cellKey).revision++;
    o.cellKey = key;
    byCell.computeIfAbsent(key, k -> new ArrayList<>()).add(o);
    cell(key).revision++;
  }

  public SessileOrganism settleSkin(SessilePropagule p, UUID host, String socket) {
    if (propagules.get(p.id) != p) return null;

    var o = spawn(p.cell, p.kind);
    if (o == null) return null;
    o.algalMorph = p.algalMorph;
    o.genetics.set(p.genetics.genome());
    o.biomass = p.mass;
    o.parentId = p.parent;
    o.x = p.x;
    o.y = p.y;
    o.z = p.z;
    attachSkin(o, host, socket);
    propagules.remove(p.id);
    propaguleSnapshot = null;
    p.mass = 0;
    cell(p.cell).revision++;
    return o;
  }

  public boolean die(UUID id) {
    var o = organisms.remove(id);
    if (o == null) return false;
    unindexSkin(o);
    inspectorRemoved.accept(o);
    com.taremon.anchorlib.biology.extension.BiologyExtensions.remove(id);
    var c = cell(o.cellKey);
    if (!o.deathCredited) {
      c.add(CellResources.Resource.DETRITUS, o.biomass);
      o.deathCredited = true;
      o.biomass = 0;
    }
    byCell.get(o.cellKey).remove(o);
    c.revision++;
    return true;
  }

  public void advance(long key, double ticks, boolean wet, double depth, double saltTarget) {
    advance(key, ticks, wet, depth, saltTarget, PlanktonBehavior.light(depth));
  }

  public void advance(
      long key, double ticks, boolean wet, double depth, double saltTarget, double light) {
    advance(key, ticks, wet, depth, saltTarget, light, null);
  }

  public void advance(
      long key,
      double ticks,
      boolean wet,
      double depth,
      double saltTarget,
      double light,
      com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase phase) {
    advance(key, ticks, wet, depth, saltTarget, light, phase, .5);
  }

  public void advance(
      long key,
      double ticks,
      boolean wet,
      double depth,
      double saltTarget,
      double light,
      com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase phase,
      double temperature) {
    advance(key, ticks, wet, depth, saltTarget, light, phase, temperature, Double.NaN);
  }

  public void advance(
      long key,
      double ticks,
      boolean wet,
      double depth,
      double saltTarget,
      double light,
      com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase phase,
      double temperature,
      double depthMetres) {
    var c = cell(key);
    if (!(ticks > 0)) return;
    c.advance(ticks, wet, depth, saltTarget, light, phase);
    AlgalSurfaceLayout.allocate(at(key));
    for (var o : List.copyOf(at(key))) {
      o.advance(
          c,
          ticks,
          depth,
          light,
          o.kind == SessileOrganism.Kind.CORAL
              ? coralReadiness(phase)
              : CircadianProfiles.readiness(phase),
          temperature,
          depthMetres);
      if (o.health <= 0) die(o.id);
    }
    AlgalSurfaceLayout.allocate(at(key));
  }

  public static double coralReadiness(
      com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase phase) {
    return phase == null
        ? 1
        : switch (phase) {
          case DAWN -> .65;
          case DAY -> 1;
          case DUSK -> .50;
          case NIGHT -> .05;
        };
  }

  /** Indexed cell list is bounded to eight colonies; no world query or persistent cell state. */
  public double coralStructure(long key) {
    return CellResources.clamp(
        at(key).stream()
                .filter(o -> o.kind == SessileOrganism.Kind.CORAL && o.health > 0)
                .mapToDouble(o -> o.biomass * o.health * (.5 + .5 * o.symbiontHealth))
                .sum()
            / 24);
  }

  public java.util.List<SessileOrganism> organismsNear(double x,double y,double z) {
    var out=new java.util.ArrayList<SessileOrganism>();
    int cx=(int)Math.floor((x+1)/3),cy=(int)Math.floor((y+1)/3),cz=(int)Math.floor((z+1)/3);
    for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)for(int dz=-1;dz<=1;dz++)
      out.addAll(at(com.taremon.anchorlib.environment.CellKey3D.pack(cx+dx,cy+dy,cz+dz)));
    return out;
  }

  public double macroalgaeMass(long key) {
    return at(key).stream()
        .filter(o -> o.kind == SessileOrganism.Kind.MACROALGAE && o.health > 0)
        .mapToDouble(o -> o.biomass)
        .sum();
  }

  public double grazeMacroalgae(long key, double demand) {
    double total = macroalgaeMass(key), paid = Math.min(CellResources.safe(demand), total);
    if (!(paid > 0)) return 0;
    double fraction = paid / total;
    for (var o : List.copyOf(at(key)))
      if (o.kind == SessileOrganism.Kind.MACROALGAE && o.health > 0) {
        o.biomass = Math.max(0, o.biomass * (1 - fraction));
        if (o.biomass == 0) die(o.id);
      }
    cell(key).revision++;
    return paid;
  }

  public double localFood(long key) {
    var c = cached(key);
    return c == null ? 0 : c.food();
  }

  public SessilePropagule release(
      SessileOrganism o, long key, double x, double y, double z, long units) {
    double cost = BiologyRates.get(o.kind == SessileOrganism.Kind.MACROALGAE ? "macroalgae_propagule_mass" : "propagule_mass");
    if (get(o.id) != o
        || !o.recruitmentPrepared()
        || o.reproductionProgress < o.reproductionPeriod()
        || cost <= 0
        || o.biomass < cost + (o.kind == SessileOrganism.Kind.MACROALGAE ? .5 : 1)
        || propagules.values().stream().anyMatch(p -> p.parent.equals(o.id))) return null;
    UUID id =
        UUID.nameUUIDFromBytes(
            (anchor + ":propagule:" + nextNumber++)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    var p =
        new SessilePropagule(
            id, o.id, o.kind, mix(id.getLeastSignificantBits()), key, x, y, z, cost);
    p.algalMorph = o.algalMorph;
    p.genetics.set(
        com.taremon.anchorlib.biology.genetics.Genome17.asexual(
            o.genetics.genome(), new java.util.Random(p.seed)));
    p.lastUnits = units;
    propagules.put(id, p);
    propaguleSnapshot = null;
    o.biomass -= cost;
    o.energy -= .1;
    o.reproductionProgress = 0;
    o.happiness = CellResources.clamp(o.happiness + .0202);
    cell(o.cellKey).revision++;
    cell(key).revision++;
    return p;
  }

  public boolean expire(SessilePropagule p) {
    if (!propagules.remove(p.id, p)) return false;
    propaguleSnapshot = null;
    cell(p.cell).add(CellResources.Resource.DETRITUS, p.mass);
    p.mass = 0;
    cell(p.cell).revision++;
    return true;
  }

  public SessileOrganism settle(SessilePropagule p, SpatialEcosystem.Support s) {
    if (propagules.get(p.id) != p) return null;
    if(p.kind==SessileOrganism.Kind.MACROALGAE && !AlgalSurfaceLayout.available(at(p.goalCell),s.block(),s.face()))return null;
    var o = spawn(p.goalCell, p.kind);
    if (o == null) return null;
    o.algalMorph = p.algalMorph;
    o.genetics.set(p.genetics.genome());
    o.biomass = p.mass;
    o.parentId = p.parent;
    o.support = s.block();
    o.target = s.target();
    o.face = s.face();
    o.x = s.x();
    o.y = s.y();
    o.z = s.z();
    propagules.remove(p.id);
    propaguleSnapshot = null;
    p.mass = 0;
    AlgalSurfaceLayout.allocate(at(o.cellKey));
    cell(p.cell).revision++;
    return o;
  }

  public CompoundTag save() {
    for(var local:byCell.values())AlgalSurfaceLayout.allocate(local);
    var t = new CompoundTag();
    t.putInt("Version", 5);
    var dictionary=new com.taremon.anchorlib.biology.genetics.PopulationGenomeTable.Writer();
    t.putLong("NextNumber", nextNumber);
    ListTag list = new ListTag();
    for (var e : cells.entrySet()) {
      var c = e.getValue().save(dictionary);
      c.putLong("Cell", e.getKey());
      list.add(c);
    }
    t.put("Cells", list);
    t.put("PopulationGenomes",dictionary.save());
    var individuals = new ListTag();
    for (var o : organisms.values()) individuals.add(o.save());
    t.put("Individuals", individuals);
    var larvae = new ListTag();
    for (var p : propagules.values()) larvae.add(p.save());
    t.put("Propagules", larvae);
    var eggs = new ListTag();
    for (var brood : bivalveBroods.values()) eggs.add(brood.save());
    t.put("BivalveBroods", eggs);
    return t;
  }

  private static void mergeLegacyStocks(CellResources to, CellResources from) {
    if(from.phyto>0) {
      double w=from.phyto/(from.phyto+to.phyto);
      if(to.phyto==0)to.phytoGenetics.load(from.phytoGenetics.save());else to.phytoGenetics.mix(from.phytoGenetics,w);
      to.phytoBehavior.blend(from.phytoBehavior,w);
      to.phytoVisualCondition+=(from.phytoVisualCondition-to.phytoVisualCondition)*w;
    }
    if(from.zoo>0) {
      double w=from.zoo/(from.zoo+to.zoo);
      if(to.zoo==0)to.zooGenetics.load(from.zooGenetics.save());else to.zooGenetics.mix(from.zooGenetics,w);
      to.zooBehavior.blend(from.zooBehavior,w);
      to.zooCondition+=(from.zooCondition-to.zooCondition)*w;
      to.zooPotential+=(from.zooPotential-to.zooPotential)*w;
      to.zooComposition+=(from.zooComposition-to.zooComposition)*w;
    }
    for(var resource:CellResources.Resource.values())to.add(resource,from.amount(resource));
    to.revision++;
  }
  public void load(CompoundTag t, long units) {
    cells.clear();
    activeKeys.clear();
    aquaticKeys.clear();
    aquaticSet.clear();
    organisms.clear();
    bySkinHost.clear();
    mobileSkin.clear();
    mobileSkinSnapshot = null;
    propagules.clear();
    propaguleSnapshot = null;
    bivalveBroods.clear();
    byCell.clear();
    nextNumber = Math.max(1, t.getLong("NextNumber"));
    var dictionary=t.contains("PopulationGenomes",Tag.TAG_COMPOUND)
      ?new com.taremon.anchorlib.biology.genetics.PopulationGenomeTable.Reader(t.getCompound("PopulationGenomes")):null;
    var legacyAliases=new ArrayList<CompoundTag>();
    for (Tag raw : t.getList("Cells", Tag.TAG_COMPOUND)) {
      var v = (CompoundTag) raw;
      long k = v.getLong("Cell");
      // Old saves may contain a high-bit alias. Validate its canonical cell only here,
      // before the existing one-time stock recovery; live spatial queries reject aliases.
      if (geometry.index(k & Long.MAX_VALUE) < 0) continue;
      if(k<0){legacyAliases.add(v);continue;}
      var c = CellResources.load(v,populationGenomes,dictionary);
      c.lastUnits = units;
      c.lastMigrationUnits = units;
      cells.put(k, c);
      activeKeys.add(k);
      observedAquatic(k, c.known && c.aquatic);
    }
    for(var row:legacyAliases)mergeLegacyStocks(cell(row.getLong("Cell")&Long.MAX_VALUE),CellResources.load(row,populationGenomes,dictionary));
    for (Tag raw : t.getList("Individuals", Tag.TAG_COMPOUND)) {
      var v = (CompoundTag) raw;
      try {
        var o = SessileOrganism.load(v);
        if (!geometry.validPosition(o.x, o.y, o.z)
            || geometry.index(o.cellKey) < 0
            || organisms.containsKey(o.id)) continue;
        organisms.put(o.id, o);
        indexSkin(o);
        byCell.computeIfAbsent(o.cellKey, k -> new ArrayList<>()).add(o);
        cell(o.cellKey);
        nextNumber = Math.max(nextNumber, o.number + 1);
      } catch (IllegalArgumentException ignored) {
      }
    }
    for (Tag raw : t.getList("Propagules", Tag.TAG_COMPOUND))
      try {
        var p = SessilePropagule.load((CompoundTag) raw, units);
        if (!geometry.validPosition(p.x, p.y, p.z) || geometry.index(p.cell) < 0 || p.mass <= 0)
          continue;
        propagules.putIfAbsent(p.id, p);
        cell(p.cell);
      } catch (IllegalArgumentException ignored) {
      }
    for (Tag raw : t.getList("BivalveBroods", Tag.TAG_COMPOUND))
      try {
        var b = BivalveEggBiomass.load((CompoundTag) raw, units);
        if (b.brood.mass > 0
            && b.brood.consumed < b.brood.eggs
            && Double.isFinite(b.x + b.y + b.z)
            && geometry.validPosition(b.x, b.y, b.z)) addBivalveBrood(b);
      } catch (IllegalArgumentException ignored) {
      }
    for(var local:byCell.values())AlgalSurfaceLayout.allocate(local);
  }
}
