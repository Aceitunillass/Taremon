package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.*;
import com.google.gson.*;
import java.util.*;
import net.minecraft.nbt.*;

/** Bounded, recency-weighted contextual bandit. No world access, planning or inherited memories.
 * Values are predictions of experienced outcomes, not fixed bonuses for named species. */
public final class AdaptiveExperience {
  public static final int CAPACITY = 48, EPISODES = 6;

  private record Experience(double value, int samples, long when) {}

  private record Episode(String action, String context, double reward, double delta, long when) {}

  private final LinkedHashMap<String, Experience> values = new LinkedHashMap<>();
  private final ArrayDeque<Episode> episodes = new ArrayDeque<>();
  private final SalientMemory salient = new SalientMemory();
  private UUID owner;
  private BiologicalSnapshot previous;
  private UtilityEngine.Commitment previousAction;
  private String currentContext = "BALANCED";
  private double plasticity = 1, lastReward, lastDelta;
  private boolean outcomeSinceObservation;
  private String spatialScope = "";
  private UUID spatialScopeId;
  private String spatialDimension = "";

  /** Cell IDs are local to an Anchor; never transfer a place preference to a different grid. */
  public void scope(UUID anchor) {
    scope(anchor, "");
  }

  /** A block/cell address is local to both its dimension and its Anchor. */
  public void scope(UUID anchor, String dimension) {
    Objects.requireNonNull(dimension);
    if (!Objects.equals(anchor, spatialScopeId) || !spatialDimension.equals(dimension)) {
      spatialScopeId = anchor;
      spatialDimension = dimension;
      spatialScope = (dimension.isEmpty() ? "" : dimension + ":")
          + (anchor == null ? "" : anchor.toString());
      previous = null;
      previousAction = null;
      outcomeSinceObservation = false;
    }
  }

  /** Mixing incoming biomass is not a reward produced by the previous action. */
  public void discardObservation() {
    previous = null;
    previousAction = null;
    outcomeSinceObservation = false;
  }

  private long updates, successes, failures;

  public static String context(BiologicalSnapshot s) {
    if (s.threat() >= .5) return "DANGER";
    if (s.hunger() >= .55 && s.energy() < .25) return "DEPLETED";
    if (s.hunger() >= .55) return "HUNGRY";
    if (s.energy() < .35) return "TIRED";
    if (s.health() < .65) return "INJURED";
    if (s.habitat() < .3) return "POOR_HABITAT";
    return "BALANCED";
  }

  public void memoryMode(BrainProfile.MemoryMode mode) {
    salient.capacity(mode == BrainProfile.MemoryMode.ASSOCIATIVE ? 0 : SalientMemory.CAPACITY);
  }

  public void observe(BiologicalSnapshot s, UtilityEngine.Commitment action) {
    observe(s, action, s.genome().plasticity());
  }

  /** Population adapters supply the fraction-weighted real plasticity, not a proxy genome. */
  void observe(BiologicalSnapshot s, UtilityEngine.Commitment action, double observedPlasticity) {
    if (!Double.isFinite(observedPlasticity) || observedPlasticity < 0)
      throw new IllegalArgumentException("Invalid measured plasticity");
    // A repeated/rolled-back simulation clock must not replace the physiological baseline.
    if (previous != null && s.simulationTime() <= previous.simulationTime()) return;
    owner = s.organismId();
    plasticity = observedPlasticity;
    if (previous != null && previousAction != null) {
      long dt = s.simulationTime() - previous.simulationTime();
      if (dt <= 1200
          && !action.action().isEmpty()
          && action.equals(previousAction)
          && action.started() <= previous.simulationTime()) {
        double reward =
            6 * (previous.hunger() - s.hunger())
                + 2 * (s.energy() - previous.energy())
                + 3 * (s.health() - previous.health())
                + .5 * (previous.threat() - s.threat());
        // A measured body event already trained this interval; do not count it twice.
        if (outcomeSinceObservation) reward = 0;
        if (!outcomeSinceObservation) reward -= .01 * Math.min(1, dt / 200.0);
        if (Math.abs(reward) >= .002)
          learn(
              action.action(), action.target(), context(previous), reward, s.simulationTime(), .12, null, dt);
      }
    }
    previous = s;
    previousAction = action;
    outcomeSinceObservation = false;
    currentContext = context(s);
  }

  public void outcome(ActionOutcome o, long now) {
    outcome(o, now, owner);
  }

  /** Returns false for a replay so the caller also suppresses duplicate extension/goal delivery. */
  public boolean outcome(ActionOutcome o, long now, UUID organism) {
    if (!salient.accept(o.evidenceId())) return false;
    if (organism != null) owner = organism;
    double reward =
        switch (o.kind()) {
          case SUCCESS, PARTIAL_SUCCESS -> 2 * Math.max(0, o.benefitReceived());
          case FAIL_ROUTE, FAIL_TARGET, STALE -> -.35;
          case FAIL_COST -> -.25;
          default -> 0;
        };
    reward -= 3 * Math.max(0, o.damageReceived());
    // Resource accounting is observed; an animation or a zero-benefit completion is not reward.
    if (!Double.isFinite(reward) || reward == 0) return true;
    String cue =
        previousAction != null
                && previousAction.action().equals(o.action())
                && previousAction.target().equals(o.target())
                && previous != null
            ? context(previous)
            : currentContext;
    learn(o.action(), o.target(), cue, reward, now, .2, o.kind(), o.duration());
    if (previousAction != null
        && previousAction.action().equals(o.action())
        && previousAction.target().equals(o.target())) outcomeSinceObservation = true;
    return true;
  }

  private static double retained(Experience e, long now) {
    return e.value() * Math.exp(-Math.max(0, now - e.when()) / 24000.0);
  }

  /** Spatial arms refer only to already-perceived candidates. Entity identities do not create
   * persistent cognitive maps; local contact habituation has its own bounded memory. */
  private String place(TargetKey target) {
    return target instanceof TargetKey.CellTarget || target instanceof TargetKey.BlockTarget
        ? spatialScope + ":" + target.encoded()
        : "";
  }

  private double update(String key, double reward, long now, double rate) {
    var old = values.remove(key);
    double before = old == null ? 0 : retained(old, now);
    double alpha = Math.max(.02, Math.min(.4, rate * plasticity));
    double after = before + alpha * (Math.max(-1, Math.min(1, reward)) - before);
    values.put(
        key, new Experience(after, old == null ? 1 : Math.min(1000000, old.samples() + 1), now));
    while (values.size() > CAPACITY) values.remove(values.keySet().iterator().next());
    return after - before;
  }

  private void learn(
      String action, TargetKey target, String context, double reward, long now, double rate,
      ActionOutcome.Kind result, long duration) {
    if (action.isEmpty() || !Double.isFinite(reward)) return;
    reward = Math.max(-1, Math.min(1, reward));
    String place = place(target);
    var prediction = values.get(context + "/" + action + (place.isEmpty() ? "" : "/" + place));
    if (prediction == null) prediction = values.get(context + "/" + action);
    double expected = prediction == null ? 0 : retained(prediction, now);
    lastDelta = update(context + "/" + action, reward, now, rate);
    if (!place.isEmpty())
      lastDelta = update(context + "/" + action + "/" + place, reward, now, rate);
    lastReward = reward;
    updates++;
    if (reward > 0) successes++;
    else failures++;
    episodes.addLast(new Episode(action, context, reward, lastDelta, now));
    while (episodes.size() > EPISODES) episodes.removeFirst();
    salient.remember(owner == null ? null : new SalientMemory.Scope(owner, spatialScopeId, spatialDimension),
        previous, context, action, target, result, reward, expected, duration, now, plasticity);
  }

  public double modifier(String action, BiologicalSnapshot s, double urgency) {
    return modifier(action, new TargetKey.NoTarget(), s, urgency);
  }

  public double modifier(String action, TargetKey target, BiologicalSnapshot s, double urgency) {
    String key = context(s) + "/" + action;
    var general = values.get(key);
    if (general == null) return 0;
    String localPlace = place(target);
    var specific = localPlace.isEmpty() ? null : values.get(key + "/" + localPlace);
    var e = specific == null ? general : specific;
    double confidence = e.samples() / (e.samples() + 4.0);
    confidence = Math.max(confidence, salient.confidence(
        new SalientMemory.Scope(s.organismId(), spatialScopeId, spatialDimension),
        action, target, context(s), s.simulationTime()));
    double value = retained(e, s.simulationTime()) * confidence * .14;
    // Small uncertainty bonus only among legal, noncritical, already-perceived alternatives.
    // It cannot create a need or overpower survival/hard interrupts (guarded by the selector).
    if (!localPlace.isEmpty() && s.threat() < .5 && s.health() > .5 && s.hunger() < .9)
      value += .008 / Math.sqrt(1 + (specific == null ? 0 : specific.samples()));
    return value > 0 ? value * UtilityEngine.unit(urgency * 2) : value;
  }

  public int size() {
    return values.size();
  }

  public long updates() {
    return updates;
  }

  public java.util.List<SalientMemory.Episode> salientEpisodes() { return salient.entries(); }

  /** Constructed on inspector request only; deliberately omits target IDs and UUIDs. */
  public JsonObject diagnostics(long now) {
    var o = new JsonObject();
    o.addProperty("Model", "Contextual associative bandit; bounded local memory");
    o.addProperty("Context", currentContext);
    o.addProperty("Experiences", updates);
    o.addProperty("Positive outcomes", successes);
    o.addProperty("Negative outcomes", failures);
    o.addProperty("Memory entries", values.size());
    o.addProperty("Last reward (signed)", lastReward);
    o.addProperty("Last preference change (signed)", lastDelta);
    o.addProperty("Inherited plasticity", UtilityEngine.unit((plasticity - .8) / .4));
    o.addProperty("Instinct", "Physiological needs, inherited traits and physical gates");
    var rows = new JsonArray();
    for (var entry : values.entrySet()) {
      String[] key = entry.getKey().split("/", 3);
      if (key.length < 2) continue;
      var e = entry.getValue();
      var row = new JsonObject();
      row.addProperty("Context", key[0]);
      row.addProperty("Action", key[1]);
      row.addProperty("Scope", key.length == 3 ? "Observed local destination" : "Action");
      row.addProperty("Preference", (retained(e, now) + 1) / 2);
      row.addProperty("Confidence", e.samples() / (e.samples() + 4.0));
      row.addProperty("Evidence", e.samples());
      rows.add(row);
    }
    o.add("Learned preferences", rows);
    var recent = new JsonArray();
    for (var e : episodes) {
      var row = new JsonObject();
      row.addProperty("Action", e.action());
      row.addProperty("Context", e.context());
      row.addProperty("Reward (signed)", e.reward());
      row.addProperty("Preference change (signed)", e.delta());
      row.addProperty("Age (simulation ticks)", Math.max(0, now - e.when()));
      recent.add(row);
    }
    o.add("Recent experiences", recent);
    var consolidated = new JsonArray();
    for (var e : salient.entries()) {
      var row = new JsonObject();
      row.addProperty("Action", e.action()); row.addProperty("Context", e.stimulus().context());
      row.addProperty("Valence", e.valence()); row.addProperty("Intensity", e.intensity());
      row.addProperty("Surprise", e.surprise()); row.addProperty("Repetitions", e.repetitions());
      row.addProperty("Consolidation", e.consolidation());
      row.addProperty("Age (simulation ticks)", Math.max(0, now - e.lastTime()));
      consolidated.add(row);
    }
    o.add("Salient experiences", consolidated);
    return o;
  }

  public CompoundTag save() {
    var tag = new CompoundTag();
    tag.putInt("Version", 2);
    tag.putString("SpatialScope", spatialScopeId == null ? "" : spatialScopeId.toString());
    if (!spatialDimension.isEmpty()) tag.putString("SpatialDimension", spatialDimension);
    tag.putLong("Updates", updates);
    tag.putLong("Successes", successes);
    tag.putLong("Failures", failures);
    tag.putDouble("LastReward", lastReward);
    tag.putDouble("LastDelta", lastDelta);
    var list = new ListTag();
    values.forEach(
        (k, e) -> {
          var row = new CompoundTag();
          row.putString("Key", k);
          row.putDouble("Value", e.value());
          row.putInt("Samples", e.samples());
          row.putLong("When", e.when());
          list.add(row);
        });
    tag.put("Experiences", list);
    var recent = new ListTag();
    for (var e : episodes) {
      var row = new CompoundTag();
      row.putString("Action", e.action());
      row.putString("Context", e.context());
      row.putDouble("Reward", e.reward());
      row.putDouble("Delta", e.delta());
      row.putLong("When", e.when());
      recent.add(row);
    }
    tag.put("Recent", recent);
    tag.put("SalientMemory", salient.save());
    return tag;
  }

  public void load(CompoundTag tag) {
    values.clear();
    episodes.clear();
    salient.load(new CompoundTag());
    owner = null;
    spatialScope = "";
    spatialScopeId = null;
    spatialDimension = "";
    previous = null;
    previousAction = null;
    currentContext = "BALANCED";
    plasticity = 1;
    outcomeSinceObservation = false;
    updates = successes = failures = 0;
    lastReward = lastDelta = 0;
    if (tag.getInt("Version") != 1 && tag.getInt("Version") != 2) return;
    salient.load(tag.getCompound("SalientMemory"));
    String savedScope = tag.getString("SpatialScope");
    spatialDimension = tag.getString("SpatialDimension");
    try {
      if (!savedScope.isEmpty()) {
        spatialScopeId = UUID.fromString(savedScope);
        spatialScope = (spatialDimension.isEmpty() ? "" : spatialDimension + ":") + spatialScopeId;
      }
    } catch (IllegalArgumentException ignored) {
    }
    spatialScope = (spatialDimension.isEmpty() ? "" : spatialDimension + ":")
        + (spatialScopeId == null ? "" : spatialScopeId.toString());
    var list = tag.getList("Experiences", Tag.TAG_COMPOUND);
    for (int i = 0; i < Math.min(CAPACITY, list.size()); i++) {
      var row = list.getCompound(i);
      String key = row.getString("Key");
      double v = row.getDouble("Value");
      if (key.isEmpty() || key.length() > 160 || !Double.isFinite(v)) continue;
      values.put(
          key,
          new Experience(
              Math.max(-1, Math.min(1, v)),
              Math.max(1, Math.min(1000000, row.getInt("Samples"))),
              Math.max(0, row.getLong("When"))));
    }
    updates = Math.max(0, tag.getLong("Updates"));
    successes = Math.max(0, tag.getLong("Successes"));
    failures = Math.max(0, tag.getLong("Failures"));
    lastReward = finiteUnit(tag.getDouble("LastReward"));
    lastDelta = finiteUnit(tag.getDouble("LastDelta"));
    var recent = tag.getList("Recent", Tag.TAG_COMPOUND);
    for (int i = 0; i < Math.min(EPISODES, recent.size()); i++) {
      var row = recent.getCompound(i);
      String action = row.getString("Action"), context = row.getString("Context");
      if (!action.matches("[A-Z_]{1,48}") || !context.matches("[A-Z_]{1,48}")) continue;
      episodes.addLast(
          new Episode(
              action,
              context,
              finiteUnit(row.getDouble("Reward")),
              finiteUnit(row.getDouble("Delta")),
              Math.max(0, row.getLong("When"))));
    }
  }

  private static double finiteUnit(double v) {
    return Double.isFinite(v) ? Math.max(-1, Math.min(1, v)) : 0;
  }
}
