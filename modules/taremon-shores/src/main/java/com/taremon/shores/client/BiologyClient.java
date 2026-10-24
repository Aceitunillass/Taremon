package com.taremon.shores.client;

import com.taremon.shores.biology.*;
import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.environment.CellKey3D;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import java.util.*;

/** Client aggregate cache; lighting is sampled on bounded client ticks, never per render frame. */
public final class BiologyClient {
  public static final class View {
    public volatile BiologyNetwork.Snapshot header;
    public double visualClock, time;
    public final Map<Integer, BiologyNetwork.Cell>
        cells = new java.util.concurrent.ConcurrentHashMap<>(),
        before = new HashMap<>();
    private final Map<Integer, Double> changedAt = new HashMap<>();
    public final BiologyLighting lighting = new BiologyLighting();
    public final BiologyRenderer renderer = new BiologyRenderer();
    public final Map<UUID, BiologyNetwork.Individual> movingPrevious = new HashMap<>();
    private final Set<Integer> loadedScratch = new HashSet<>();
    public final Set<Integer> receivedInStream = new HashSet<>();
    public final Set<Integer> loadedCells = new HashSet<>();
    /** Packet-maintained candidate index, identical to the renderer's former full-map predicate. */
    public final Set<Integer> renderCandidates = new HashSet<>();
    public final Map<Integer, BiologyTransit> transits = new LinkedHashMap<>();
    public long lastTransferSequence;
    private final Set<Integer> movingCells = new HashSet<>();

    /** UI ticks continue while Minecraft is paused; only maintenance may advance then. */
    void advanceClock(boolean paused) {
      if (paused) return;
      visualClock += header.speed();
      time += header.speed();
      if (transits.values().removeIf(t -> t.progress(visualClock) >= 1)) renderer.invalidate();
    }

    /** Compatibility for existing client integrations and the frozen reference renderer. */
    public boolean hasMovingIndividuals() {
      for (int index : movingCells) if (loadedCells.contains(index)) return true;
      return false;
    }

    /** Only require per-frame CPU geometry updates while a streamed organism is interpolating.
     * Its perpetual shader animation remains GPU-driven even when this returns false. */
    public boolean hasActiveMotionInterpolation(double renderClock) {
      for (int index : movingCells) {
        if (!loadedCells.contains(index)) continue;
        // Active transfer opacity/biomass presentation must retain the old per-frame cadence.
        if (!transits.isEmpty()) return true;
        Double began = changedAt.get(index);
        if (began == null || renderClock - began >= 20) continue;
        if (before.containsKey(index)) return true;
        var cell = cells.get(index);
        if (cell != null && !movingPrevious.isEmpty())
          for (var organism : cell.individuals())
            if (movingPrevious.containsKey(organism.id())) return true;
      }
      return false;
    }

    public List<BiologyLayout.Bounds> reservations() {
      return transits.values().stream().map(t -> t.corridor).toList();
    }

    public double pending(int index, boolean zoo) {
      return transits.values().stream()
          .filter(t -> t.event.to() == index && t.event.zoo() == zoo)
          .mapToDouble(t -> t.remaining(visualClock))
          .sum();
    }

    public float[] flowData(double clock) {
      float[] data = new float[BiologyTransit.LIMIT * 4];
      for (var t : transits.values()) {
        t.uniforms(data, clock);
        var c = cells.get(t.event.to());
        double pending = pending(t.event.to(), t.event.zoo()),
            mass = c == null ? 0 : t.event.zoo() ? c.zoo() : c.phyto();
        data[t.slot * 4 + 3] *= (float) (pending > 0 ? Math.min(1, mass / pending) : 0);
      }
      return data;
    }

    public List<BiologyLayout.Bounds> colonies(BiologyVisuals.Seagrass grass) {
      var all = new ArrayList<BiologyLayout.Bounds>();
      for (var c : cells.values())
        if (!c.individuals().isEmpty()) all.addAll(BiologyLayout.solid(c, grass));
      return all;
    }

    public void validateTransits(BiologyVisuals.Seagrass grass) {
      if (transits.isEmpty()) return;
      var solids = colonies(grass);
      if (transits.values().removeIf(t -> solids.stream().anyMatch(t.corridor::intersects)))
        renderer.invalidate();
    }

    public void receiveTransfers(
        List<BiologyNetwork.Transfer> events, BiologyVisuals.Seagrass grass) {
      // One stable obstacle snapshot serves both transit validation and new routes.
      // Preserve validation on empty packet batches when transits already exist.
      if (events.isEmpty()) {
        validateTransits(grass);
        return;
      }
      var solids = colonies(grass);
      if (!transits.isEmpty()
          && transits.values().removeIf(t -> solids.stream().anyMatch(t.corridor::intersects)))
        renderer.invalidate();
      for (var event : events) {
        if (event.sequence() <= lastTransferSequence) continue;
        lastTransferSequence = event.sequence();
        before.remove(event.from());
        before.remove(event.to());
        renderer.invalidate();
        int slot = 0;
        while (slot < BiologyTransit.LIMIT && transits.containsKey(slot)) slot++;
        if (slot == BiologyTransit.LIMIT) continue;
        var reserved = new ArrayList<BiologyLayout.Bounds>(reservations());
        reserved.addAll(solids);
        var transit =
            BiologyTransit.route(
                event,
                slot,
                visualClock,
                cells.get(event.from()),
                cells.get(event.to()),
                grass,
                reserved);
        if (transit != null) transits.put(slot, transit);
      }
    }

    private BiologyNetwork.Cell presented(BiologyNetwork.Cell c) {
      if (c == null) return null;
      // A zero-transfer fast path is only equivalent for strictly positive or +0.0f.
      // The old Math.max(0, -0.0f) normalizes negative zero to positive zero;
      // preserve those exact bits for presentation parity and save compatibility.
      if (transits.isEmpty()
          && (c.phyto() > 0 || Float.floatToIntBits(c.phyto()) == 0)
          && (c.zoo() > 0 || Float.floatToIntBits(c.zoo()) == 0)) return c;
      float phyto = (float) Math.max(0, c.phyto() - pending(c.index(), false)),
          zoo = (float) Math.max(0, c.zoo() - pending(c.index(), true));
      if (Float.floatToIntBits(phyto) == Float.floatToIntBits(c.phyto())
          && Float.floatToIntBits(zoo) == Float.floatToIntBits(c.zoo())) return c;
      return new BiologyNetwork.Cell(
              c.index(),
              c.revision(),
              c.waterMask(),
              c.seed(),
              c.salinity(),
              c.oxygen(),
              phyto,
              zoo,
              c.detritus(),
              c.abiotic(),
              c.condition(),
              c.potential(),
              c.composition(),
              c.phytoCondition(),
              c.individuals(),
              c.phytoState(),
              c.zooState(),
              c.zooVariants())
          .inGeometry(c.geometry());
    }

    void beginBlend(int index, BiologyNetwork.Cell previous) {
      if (previous != null) before.put(index, previous);
      changedAt.put(index, visualClock);
    }

    public BiologyNetwork.Cell visible(int index) {
      return visible(index, visualClock);
    }

    public BiologyNetwork.Cell visible(int index, double renderClock) {
      var c = presented(cells.get(index));
      var old = before.get(index);
      if (c == null) return null;
      // Unrelated moving organisms must not force allocation of a new presentation
      // for every static macroalgae cell. Preserve inter-cell movement history by ID.
      // Maintain signed-zero parity for the rare legacy -0.0 phyto-condition case.
      if (old == null) {
        boolean hasRelevantHistory = false;
        if (!movingPrevious.isEmpty())
          for (var organism : c.individuals())
            if (movingPrevious.containsKey(organism.id())) {
              hasRelevantHistory = true;
              break;
            }
        if (!hasRelevantHistory
            && (movingPrevious.isEmpty()
                || Float.floatToIntBits(c.phytoCondition()) != Float.floatToIntBits(-0.0f)))
          return c;
      }
      if (old == null) old = c;
      double f =
          Math.min(1, Math.max(0, (renderClock - changedAt.getOrDefault(index, renderClock)) / 20));
      if (f >= 1) return c;
      var organisms = new ArrayList<BiologyNetwork.Individual>();
      // Preserve findFirst() semantics if a malformed snapshot repeats an ID,
      // but index the previous cohort once instead of rescanning it per individual.
      Map<UUID, BiologyNetwork.Individual> previousById = null;
      if (before.containsKey(index) && !c.individuals().isEmpty()) {
        previousById = new HashMap<>();
        for (var individual : old.individuals()) previousById.putIfAbsent(individual.id(), individual);
      }
      for (var o : c.individuals()) {
        var prev = previousById == null ? null : previousById.get(o.id());
        if (prev == null) prev = movingPrevious.get(o.id());
        organisms.add(
            prev == null
                ? o
                : new BiologyNetwork.Individual(
                    o.id(),
                    o.kind(),
                    o.seed(),
                    mix(prev.x(), o.x(), f),
                    mix(prev.y(), o.y(), f),
                    mix(prev.z(), o.z(), f),
                    o.face(),
                    mix(prev.biomass(), o.biomass(), f),
                    mix(prev.condition(), o.condition(), f),
                    o.phenotype(),
                    o.symbiontHealth(),
                    o.algalMorph(), o.surfaceMask()));
      }
      return new BiologyNetwork.Cell(
              c.index(),
              c.revision(),
              c.waterMask(),
              c.seed(),
              c.salinity(),
              c.oxygen(),
              mix(old.phyto(), c.phyto(), f),
              mix(old.zoo(), c.zoo(), f),
              c.detritus(),
              c.abiotic(),
              c.condition(),
              c.potential(),
              c.composition(),
              mix(old.phytoCondition(), c.phytoCondition(), f),
              organisms,
              c.phytoState(),
              c.zooState(),
              c.zooVariants())
          .inGeometry(c.geometry());
    }
  }

  public static final Map<UUID, View> VIEWS = new java.util.concurrent.ConcurrentHashMap<>();
  private static String dimension;
  private static final com.taremon.anchorlib.client.ClientWorldScope WORLD =
      new com.taremon.anchorlib.client.ClientWorldScope();

  private static void context(Object world) {
    if (WORLD.changed(world)) clear();
  }

  public static long ticks;

  private static float mix(float a, float b, double f) {
    return (float) (a + (b - a) * f);
  }

  private static void dirty(View v, int index) {
    var mc = Minecraft.getInstance();
    if (mc.level == null) return;
    long key = v.header.geometry().keyAtIndex(index);
    int x = v.header.x() + CellKey3D.x(key) * 3,
        y = v.header.y() + CellKey3D.y(key) * 3,
        z = v.header.z() + CellKey3D.z(key) * 3;
    mc.levelRenderer.setBlocksDirty(x - 3, y - 3, z - 3, x + 4, y + 4, z + 4);
  }

  private static boolean changesWaterTint(BiologyNetwork.Snapshot s) {
    if (s.reset() || s.remove()) return true;
    var v = VIEWS.get(s.anchor());
    if (v == null || v.header == null) return true;
    var h = v.header;
    if (h.x() != s.x() || h.y() != s.y() || h.z() != s.z() || !h.geometry().equals(s.geometry()))
      return true;
    for (var c : s.cells()) {
      var old = v.cells.get(c.index());
      if (old != null && v.receivedInStream.contains(c.index()) && c.revision() < old.revision())
        continue;
      if (old == null || old.waterMask() != c.waterMask()) return true;
    }
    return false;
  }

  public static void receive(BiologyNetwork.Snapshot s) {
    var mc = Minecraft.getInstance();
    context(mc.level);
    if (mc.level == null || !s.dimension().equals(mc.level.dimension().location().toString()))
      return;
    boolean tintUpdate = changesWaterTint(s);
    if (tintUpdate) WaterTintCache.beginUpdate();
    try {
      if (s.remove()) {
        var old = VIEWS.remove(s.anchor());
        if (old != null) {
          old.cells.keySet().forEach(i -> dirty(old, i));
          old.renderer.clear();
        }
        return;
      }
      if (s.reset()) {
        var old = VIEWS.get(s.anchor());
        if (old != null && old.header != null && !old.header.geometry().equals(s.geometry())) {
          old.cells.keySet().forEach(i -> dirty(old, i));
          old.renderer.clear();
          old.lighting.clear();
          old.cells.clear();
          old.renderCandidates.clear();
          old.movingCells.clear();
          old.loadedCells.clear();
        }
        if (old != null) {
          old.receivedInStream.clear();
          old.lastTransferSequence = 0;
          old.transits.clear();
          old.before.clear();
          old.movingPrevious.clear();
        }
      }
      var v = VIEWS.computeIfAbsent(s.anchor(), id -> new View());
      v.header = s;
      v.time = s.units() / 2.0;
      var moving = new HashMap<UUID, BiologyNetwork.Individual>();
      for (int index : v.cells.keySet()) {
        if (!v.movingCells.contains(index)) continue;
        var raw = v.cells.get(index);
        if (raw == null) continue;
        var shown = v.visible(index);
        if (shown != null)
          for (var individual : shown.individuals())
            if (individual.kind() == 2 || individual.kind() == 3)
              moving.put(individual.id(), individual);
      }
      v.movingPrevious.keySet().retainAll(moving.keySet());
      v.movingPrevious.putAll(moving);
      for (var c : s.cells()) {
        var old = v.cells.get(c.index());
        if (old != null && v.receivedInStream.contains(c.index()) && c.revision() < old.revision())
          continue;
        v.receivedInStream.add(c.index());
        var visible = v.visible(c.index());
        v.beginBlend(c.index(), visible);
        v.cells.put(c.index(), c);
        // Maintain exactly the same candidate predicate previously evaluated per frame.
        if (BiologyRenderer.renderCandidate(c))
          v.renderCandidates.add(c.index());
        else v.renderCandidates.remove(c.index());
        if (c.individuals().stream().anyMatch(o -> o.kind() == 2 || o.kind() == 3))
          v.movingCells.add(c.index());
        else v.movingCells.remove(c.index());
        if (old == null || old.waterMask() != c.waterMask()) dirty(v, c.index());
      }
      v.receiveTransfers(s.transfers(), v.renderer::seagrass);
    } finally {
      if (tintUpdate) WaterTintCache.endUpdate();
    }
  }

  public static void tick() {
    var mc = Minecraft.getInstance();
    context(mc.level);
    if (mc.level == null || mc.player == null) {
      clear();
      return;
    }
    String now = mc.level.dimension().location().toString();
    if (dimension != null && !dimension.equals(now)) clear();
    dimension = now;
    ticks++;
    for (var v : VIEWS.values()) {
      var loaded = v.loadedScratch;
      loaded.clear();
      var visibility =
          new BiologyVisibility.Evaluation(
              v.header.x(), v.header.z(), v.header.geometry(), mc.level::hasChunk);
      for (int index : v.cells.keySet()) if (visibility.cell(index)) loaded.add(index);
      if (!loaded.equals(v.loadedCells)) {
        v.loadedCells.clear();
        v.loadedCells.addAll(loaded);
        v.renderer.invalidate();
      }
      v.advanceClock(mc.isPaused());
      v.renderer.prewarm(v);
    }
    BiologyLighting.tick(VIEWS.values());
  }

  public static void clear() {
    WaterTintCache.beginUpdate();
    try {
      VIEWS.values().forEach(v -> v.renderer.clear());
      VIEWS.clear();
      dimension = null;
    } finally {
      WaterTintCache.endUpdate();
    }
  }

  /** Dissolved salts are not pigments. Keep the vanilla biome/light water appearance; use the Salinity overlay. */
  public static int waterTint(BlockPos pos, int base) {
    return base;
  }

  static int computeWaterTint(BlockPos pos, int base) {
    return base;
  }
}
