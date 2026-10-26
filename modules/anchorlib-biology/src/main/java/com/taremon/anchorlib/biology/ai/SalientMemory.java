package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.*;
import java.util.*;
import net.minecraft.nbt.*;

/** Bounded evidence behind AdaptiveExperience's existing associations, not a second learner.
 * Contains only experienced outcomes and copied physiological observations; no world references. */
public final class SalientMemory {
  public static final int CAPACITY = 12, RECEIPT_CAPACITY = 64;
  private static final long REPETITION_WINDOW = 2400;

  public record Scope(UUID organism, UUID anchor, String dimension) {
    public Scope { Objects.requireNonNull(organism); Objects.requireNonNull(dimension); }
  }

  public record Stimulus(String context, double hunger, double energy, double health,
      double threat, double habitat, long observedAt) {
    public Stimulus {
      Objects.requireNonNull(context);
      if (context.length() > 48 || observedAt < 0) throw new IllegalArgumentException("stimulus");
      unit(hunger); unit(energy); unit(health); unit(threat); unit(habitat);
    }
    static Stimulus of(BiologicalSnapshot s, String context) {
      return new Stimulus(context, s.hunger(), s.energy(), s.health(), s.threat(), s.habitat(),
          Math.max(0, s.simulationTime()));
    }
    double relevance() {
      return Math.max(Math.max(hunger, 1 - energy), Math.max(1 - health, Math.max(threat, 1 - habitat)));
    }
  }

  public enum Source { PHYSIOLOGY, OUTCOME }

  public record Episode(long id, Scope scope, String action, TargetKey target, Source source,
      ActionOutcome.Kind result, Stimulus stimulus, double valence, double intensity,
      double surprise, long duration, int repetitions, double physiologicalRelevance,
      long firstTime, long lastTime, double consolidation) {
    public Episode {
      Objects.requireNonNull(scope); Objects.requireNonNull(action); Objects.requireNonNull(target);
      Objects.requireNonNull(source); Objects.requireNonNull(stimulus);
      if (id <= 0 || action.isEmpty() || action.length() > 64 || target.encoded().length() > 256
          || source == Source.OUTCOME && result == null || duration < 0 || repetitions < 1
          || repetitions > 1_000_000 || firstTime < 0 || lastTime < firstTime
          || stimulus.observedAt() > lastTime || !Double.isFinite(valence) || Math.abs(valence) > 1)
        throw new IllegalArgumentException("episode");
      unit(intensity); unit(surprise); unit(physiologicalRelevance); unit(consolidation);
    }
    double retained(long now) {
      return consolidation * Math.exp(-Math.max(0, now - lastTime) / 96000.0);
    }
  }

  private final ArrayList<Episode> episodes = new ArrayList<>();
  private final LinkedHashSet<UUID> receipts = new LinkedHashSet<>();
  private long sequence;
  private int capacity = CAPACITY;

  public void capacity(int value) {
    if (value < 0 || value > CAPACITY) throw new IllegalArgumentException("capacity");
    capacity = value;
    while (episodes.size() > capacity) episodes.remove(0);
  }

  /** Bounded replay window, persisted with the brain. This is not a world-resource transaction. */
  public boolean accept(UUID evidenceId) {
    Objects.requireNonNull(evidenceId);
    if (!receipts.add(evidenceId)) return false;
    while (receipts.size() > RECEIPT_CAPACITY) receipts.remove(receipts.iterator().next());
    return true;
  }

  public void remember(Scope scope, BiologicalSnapshot observed, String context, String action,
      TargetKey target, ActionOutcome.Kind result, double reward, double prediction,
      long duration, long now, double plasticity) {
    // Small ordinary costs still train the bandit, but do not allocate a salient episode.
    if (capacity == 0 || observed == null || scope == null || !scope.organism().equals(observed.organismId())
        || now < observed.simulationTime() || !Double.isFinite(reward + prediction + plasticity)
        || Math.abs(reward) < .08 || action.isEmpty() || action.length() > 64
        || target.encoded().length() > 256) return;
    reward = Math.max(-1, Math.min(1, reward));
    double intensity = Math.abs(reward), surprise = Math.min(1, Math.abs(reward - prediction) / 2);
    var stimulus = Stimulus.of(observed, context);
    double strength = Math.min(1, intensity * (.5 + .5 * stimulus.relevance()) * Math.max(0, plasticity));
    if (intensity >= .75) strength = Math.max(strength, .8);
    Episode old = null;
    for (var e : episodes)
      if (e.scope().equals(scope) && e.action().equals(action) && e.target().equals(target)
          && e.stimulus().context().equals(context) && Math.signum(e.valence()) == Math.signum(reward)
          && now >= e.lastTime() && now - e.lastTime() <= REPETITION_WINDOW
          && (old == null || e.lastTime() > old.lastTime())) old = e;
    if (old != null) episodes.remove(old);
    if (old == null && sequence == Long.MAX_VALUE) return;
    int repetitions = old == null ? 1 : Math.min(1_000_000, old.repetitions() + 1);
    long elapsed = Math.max(0, duration);
    long totalDuration = old == null ? elapsed
        : old.duration() > Long.MAX_VALUE - elapsed ? Long.MAX_VALUE : old.duration() + elapsed;
    episodes.add(new Episode(old == null ? ++sequence : old.id(), scope, action, target,
        result == null ? Source.PHYSIOLOGY : Source.OUTCOME, result, stimulus, reward,
        old == null ? intensity : Math.max(old.intensity(), intensity),
        old == null ? surprise : Math.max(old.surprise(), surprise), totalDuration, repetitions,
        old == null ? stimulus.relevance() : Math.max(old.physiologicalRelevance(), stimulus.relevance()),
        old == null ? now : old.firstTime(), now,
        old == null ? strength : 1 - (1 - old.retained(now)) * (1 - strength)));
    while (episodes.size() > capacity) {
      var weakest = episodes.stream().min(Comparator.comparingDouble((Episode e) -> e.retained(now))
          .thenComparingLong(Episode::lastTime).thenComparingLong(Episode::id)).orElseThrow();
      episodes.remove(weakest);
    }
  }

  /** Confidence is contextual evidence for the existing prediction, never a new reward or score. */
  public double confidence(Scope scope, String action, TargetKey target, String context, long now) {
    double value = 0;
    for (var e : episodes)
      if (e.scope().equals(scope) && e.action().equals(action) && e.target().equals(target)
          && e.stimulus().context().equals(context) && now >= e.lastTime())
        value = Math.max(value, e.retained(now));
    return value;
  }

  public List<Episode> entries() { return List.copyOf(episodes); }
  public int receiptCount() { return receipts.size(); }

  public CompoundTag save() {
    var t = new CompoundTag(); t.putInt("Version", 1); t.putLong("Sequence", sequence);
    var seen = new ListTag();
    for (var id : receipts) { var row = new CompoundTag(); row.putUUID("Id", id); seen.add(row); }
    t.put("Receipts", seen);
    var rows = new ListTag();
    for (var e : episodes) {
      var r = new CompoundTag(); r.putLong("Id", e.id()); r.putUUID("Organism", e.scope().organism());
      if (e.scope().anchor() != null) r.putUUID("Anchor", e.scope().anchor());
      r.putString("Dimension", e.scope().dimension()); r.putString("Action", e.action());
      r.putString("Target", e.target().encoded()); r.putString("Source", e.source().name());
      if (e.result() != null) r.putString("Result", e.result().name());
      var v = e.stimulus(); r.putString("Context", v.context()); r.putLong("ObservedAt", v.observedAt());
      r.putDouble("Hunger", v.hunger()); r.putDouble("Energy", v.energy()); r.putDouble("Health", v.health());
      r.putDouble("Threat", v.threat()); r.putDouble("Habitat", v.habitat());
      r.putDouble("Valence", e.valence()); r.putDouble("Intensity", e.intensity());
      r.putDouble("Surprise", e.surprise()); r.putLong("Duration", e.duration());
      r.putInt("Repetitions", e.repetitions()); r.putDouble("Relevance", e.physiologicalRelevance());
      r.putLong("FirstTime", e.firstTime()); r.putLong("LastTime", e.lastTime());
      r.putDouble("Consolidation", e.consolidation()); rows.add(r);
    }
    t.put("Episodes", rows); return t;
  }

  public void load(CompoundTag t) {
    episodes.clear(); receipts.clear(); sequence = 0;
    if (t.getInt("Version") != 1) return;
    var seen = t.getList("Receipts", Tag.TAG_COMPOUND);
    for (int i = 0; i < Math.min(RECEIPT_CAPACITY, seen.size()); i++)
      if (seen.getCompound(i).hasUUID("Id")) receipts.add(seen.getCompound(i).getUUID("Id"));
    var rows = t.getList("Episodes", Tag.TAG_COMPOUND);
    var ids = new HashSet<Long>();
    for (int i = 0; i < Math.min(capacity, rows.size()); i++) {
      var r = rows.getCompound(i);
      try {
        if (!r.hasUUID("Organism") || r.getString("Dimension").length() > 256) continue;
        var scope = new Scope(r.getUUID("Organism"), r.hasUUID("Anchor") ? r.getUUID("Anchor") : null,
            r.getString("Dimension"));
        var stimulus = new Stimulus(r.getString("Context"), r.getDouble("Hunger"), r.getDouble("Energy"),
            r.getDouble("Health"), r.getDouble("Threat"), r.getDouble("Habitat"), r.getLong("ObservedAt"));
        var source = Source.valueOf(r.getString("Source"));
        var e = new Episode(r.getLong("Id"), scope, r.getString("Action"), TargetKey.parse(r.getString("Target")),
            source, source == Source.OUTCOME ? ActionOutcome.Kind.valueOf(r.getString("Result")) : null,
            stimulus, r.getDouble("Valence"), r.getDouble("Intensity"), r.getDouble("Surprise"),
            r.getLong("Duration"), r.getInt("Repetitions"), r.getDouble("Relevance"),
            r.getLong("FirstTime"), r.getLong("LastTime"), r.getDouble("Consolidation"));
        if (ids.add(e.id())) { episodes.add(e); sequence = Math.max(sequence, e.id()); }
      } catch (IllegalArgumentException ignored) { /* Optional malformed evidence cannot invalidate an old organism. */ }
    }
    sequence = Math.max(sequence, Math.max(0, t.getLong("Sequence")));
  }

  private static void unit(double value) {
    if (!Double.isFinite(value) || value < 0 || value > 1) throw new IllegalArgumentException("unit value");
  }
}
