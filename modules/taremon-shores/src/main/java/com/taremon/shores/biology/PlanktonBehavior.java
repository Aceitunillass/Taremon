package com.taremon.shores.biology;

import net.minecraft.nbt.CompoundTag;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.PopulationGenetics;
import java.util.*;
import net.minecraft.nbt.Tag;

/** One behavioral state per aggregate, never an AI or entity per visible particle. */
public final class PlanktonBehavior implements com.taremon.anchorlib.biology.organism.Creature {
  private boolean zooplankton;

  public PlanktonMorph morph() {
    return zooplankton ? PlanktonMorph.ZOOPLANKTON : PlanktonMorph.PHYTOPLANKTON;
  }

  public PlanktonBehavior() {
    this(false);
  }

  public PlanktonBehavior(boolean zoo) {
    zooplankton = zoo;
  }

  public com.taremon.anchorlib.biology.organism.CreatureCapabilities capabilities() {
    return morph().traits();
  }

  public enum Activity {
    IDLE,
    SEEK_LIGHT,
    SEEK_FOOD,
    FEED,
    REST,
    FLEE
  }

  private static final Activity[] ACTIVITIES = Activity.values();
  private static final List<List<ActionArbiter.Proposal>> REGIME_OFFERS = regimeOffers();
  private int lastRegimeMask = -1;
  private boolean lastRegimeZoo;

  private static List<List<ActionArbiter.Proposal>> regimeOffers() {
    var variants = new ArrayList<List<ActionArbiter.Proposal>>(ACTIVITIES.length);
    for (var active : ACTIVITIES) {
      var offers = new ArrayList<ActionArbiter.Proposal>(ACTIVITIES.length);
      for (var mode : ACTIVITIES) {
        var action = new com.taremon.anchorlib.ai.UtilityEngine.ActionProposal(mode.name(),
            new com.taremon.anchorlib.ai.TargetKey.NoTarget(), "PHYSIOLOGICAL_REGIME", 1, 0, 0, 0, 0, 0,
            com.taremon.anchorlib.ai.UtilityEngine.Profile.GENERAL, mode == active,
            mode == active ? "" : "Regime unavailable in the measured physical state", false);
        offers.add(new ActionArbiter.Proposal(action, 1, 0, 0));
      }
      variants.add(List.copyOf(offers));
    }
    return List.copyOf(variants);
  }

  public double hunger = .3, energy = .9, happiness = .8, pressure;

  /** Exposure of this update only; mass loss is paid by CellResources, never a second HP pool. */
  public com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase circadianPhase;

  public double activityFactor(boolean zoo) {
    return zoo && pressure < .2 && activity != Activity.FLEE
        ? CircadianProfiles.zooActivity(circadianPhase)
        : 1;
  }

  public double movementFactor(boolean zoo) {
    return activityFactor(zoo);
  }

  public double starvingTicks;
  public boolean resting;
  public Activity activity = Activity.IDLE;
  public long migrationTarget;

  // Lazy: only aggregates reaching spatial migration allocate a decision state.
  private BiologicalDecisionState migrationBrain;
  private CompoundTag restoredBrain;
  private UUID aggregateId;

  /** One real Anchor/dimension/cell/morph mass pool, never an agent per visible particle. */
  public NormalizedUtility.Decision decideMigration(UUID anchor, String dimension, long cell,
      long revision, long now, PopulationGenetics genes, double habitat,
      List<NormalizedUtility.Candidate> candidates) {
    UUID identity = UUID.nameUUIDFromBytes((anchor + "/" + dimension + "/" + cell + "/" + morph().id())
        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    if (aggregateId != null && !aggregateId.equals(identity)) {
      migrationBrain = null; restoredBrain = null;
    }
    aggregateId = identity;
    if (migrationBrain == null) {
      migrationBrain = new BiologicalDecisionState();
      if (restoredBrain != null) {
        migrationBrain.load(restoredBrain, "", "", now);
        restoredBrain = null;
      }
    }
    var current = migrationBrain.commitment;
    habitat = CellResources.clamp(habitat);
    // Snapshot metadata uses an actual cohort. All genetic scoring and plasticity
    // are evaluated over the actual fractions by PopulationDecision, never this proxy.
    var snapshot = new BiologicalSnapshot(identity, now, hunger, energy, happiness, 1,
        pressure, habitat, "AGGREGATE", 0, genes.cohorts().getFirst().profile(), current.action(),
        current.target(), Math.max(0, now - current.started()), "AQUATIC", "", "");
    var learning = new com.taremon.anchorlib.biology.extension.BiologyExtensions.LearningFrame(
        current.action(), hunger, energy, 1, happiness, pressure, habitat, false, "", now,
        false, 0, 0, 0);
    var inputs = new DecisionContext.BiologicalInputs(snapshot, capabilities(),
        new DecisionContext.Habitat(habitat, true, "", Map.of()), learning, "", false,
        OptionalDouble.empty());
    var signals = pressure > 0 ? new InstinctSignals(List.of(new InstinctSignals.Signal(
        InstinctSignals.Hazard.DAMAGE, InstinctSignals.Urgency.ELEVATED, pressure,
        Double.POSITIVE_INFINITY, Set.of("MIGRATE"), "Observed aggregate consumption pressure")))
        : InstinctSignals.NONE;
    var scope = new DecisionScope(anchor, dimension, revision, BrainProfiles.of(morph()), signals);
    var decision = genes.choose(inputs, scope, migrationBrain, candidates);
    migrationBrain.accept(decision.chosen(), now);
    return decision;
  }

  public void consumed(double mass, double before) {
    if (mass > 0 && before > 0) pressure = 1 - (1 - pressure) * Math.exp(-4 * mass / before);
  }

  public void relaxThreat(double ticks) {
    double before = pressure;
    pressure *= Math.exp(-BiologyRates.get("plankton_threat_decay") * ticks);
    happiness = CellResources.clamp(happiness + Math.max(0, before - pressure) * .015 * 1.01);
  }

  public void advance(
      boolean zoo, double ticks, boolean wet, double light, double intake, double biomass) {
    advance(zoo, ticks, wet, light, intake, biomass, 0, 1);
  }

  public void advance(
      boolean zoo,
      double ticks,
      boolean wet,
      double light,
      double intake,
      double biomass,
      double respiratoryRecovery,
      double aerobic) {
    zooplankton = zoo;
    starvingTicks = 0;
    if (!(ticks > 0) || !Double.isFinite(ticks)) return;
    if (!(biomass > 0)) {
      activity = Activity.IDLE;
      return;
    }
    double fed = biomass > 0 ? Math.max(0, intake) / biomass : 0;
    double previousEnergy = energy, previousHappiness = happiness;
    double previousHunger = hunger, change = BiologyRates.get("plankton_hunger") - fed * 25 / ticks;
    hunger = CellResources.clamp(hunger + change * ticks);
    energy =
        CellResources.clamp(
            energy
                + -(resting || !zoo && energy <= .18 ? .25 : 1)
                    * (zoo && pressure < .2 ? CircadianProfiles.zooActivity(circadianPhase) : 1)
                    * BiologyRates.get("plankton_activity_cost")
                    * ticks
                + respiratoryRecovery);
    // Reserve replenishment requires actual assimilation; darkness/empty food cannot pay it.
    energy = CellResources.clamp(energy + fed * .8 - (zoo ? 1 - aerobic : 0) * .00015 * ticks);
    starvingTicks =
        hunger >= 1 ? (change > 0 ? Math.max(0, ticks - (1 - previousHunger) / change) : ticks) : 0;
    double comfort =
        wet ? CellResources.clamp((1 - hunger) * .4 + energy * .3 + (1 - pressure) * .3) : 0;
    comfort *= .3 + .7 * aerobic;
    happiness += (comfort - happiness) * (-Math.expm1(-.0005 * ticks));
    happiness =
        CellResources.clamp(
            happiness
                + Math.max(0, previousHunger - hunger) * .02
                + Math.max(0, energy - previousEnergy) * .01
                + Math.max(0, happiness - previousHappiness) * .01);
    select(zoo, wet, light, fed > 0);
  }

  private void select(boolean zoo, boolean wet, double light, boolean feeding) {
    if (energy <= .18) resting = !(!zoo && wet && light >= .12 && feeding);
    else if (energy >= .8) resting = false;
    // Regime classification keeps the authored physiology contract. Selection authority
    // is shared with other brains; no second score, simulated genome or particle memory.
    boolean danger = wet && pressure >= .2;
    boolean active = wet && !danger && !resting;
    boolean dark = active && !zoo && light < .12;
    int mask = 0;
    for (var mode : ACTIVITIES) {
      boolean allowed = switch (mode) {
        case IDLE -> !wet;
        case FLEE -> danger;
        case REST -> wet && !danger && resting;
        case SEEK_LIGHT -> dark;
        case FEED -> active && !dark && feeding;
        case SEEK_FOOD -> active && !dark && !feeding;
      };
      if (allowed) mask |= 1 << mode.ordinal();
    }
    if (Integer.bitCount(mask) != 1)
      throw new IllegalStateException("Plankton physical regimes must be an exclusive partition");
    int modeIndex = Integer.numberOfTrailingZeros(mask);
    if (mask == lastRegimeMask && zooplankton == lastRegimeZoo && activity.ordinal() == modeIndex) return;
    var offers = REGIME_OFFERS.get(modeIndex);
    var resolved = BrainPipeline.minimal(BrainProfiles.of(morph()), InstinctSignals.NONE, offers,
        com.taremon.anchorlib.ai.UtilityEngine.Commitment.empty(), 0);
    if (resolved.selection().chosen() == null)
      throw new IllegalStateException("Plankton regime partition has no valid physical state");
    activity = Activity.valueOf(resolved.selection().chosen().proposal().action());
    lastRegimeMask = mask;
    lastRegimeZoo = zooplankton;
  }

  public boolean mayMove() {
    return activity == Activity.FLEE || !resting && energy > .18;
  }

  public void moved(double fraction) {
    energy =
        CellResources.clamp(
            energy - CellResources.clamp(fraction) * BiologyRates.get("plankton_move_cost"));
    if (energy <= .18) {
      resting = true;
      if (activity != Activity.FLEE) activity = Activity.REST;
    }
  }

  public void blend(PlanktonBehavior from, double weight) {
    if (weight > 0 && migrationBrain != null) migrationBrain.adaptation.discardObservation();
    hunger += (from.hunger - hunger) * weight;
    energy += (from.energy - energy) * weight;
    happiness += (from.happiness - happiness) * weight;
    pressure += (from.pressure - pressure) * weight;
    resting = energy <= .18 || energy < .8 && (resting || from.resting);
    activity = pressure >= .2 ? Activity.FLEE : resting ? Activity.REST : from.activity;
  }

  public static double light(double depth) {
    return Double.isFinite(depth) ? 1 - CellResources.clamp(depth) : 0;
  }

  public static double risk(CellResources c, boolean zoo) {
    return zoo
        ? c.zooBehavior.pressure
        : CellResources.clamp(
            .65 * CellResources.normalize(c.zoo) + .35 * c.phytoBehavior.pressure);
  }

  public static double score(CellResources c, boolean zoo, double light) {
    double supply =
        zoo
            ? CellResources.normalize(c.phyto / (1 + c.zoo * .1))
            : Math.max(0, light)
                * (.2 + .8 * CellResources.normalize(c.abiotic / (1 + c.phyto * .1)));
    return supply - risk(c, zoo) * .6 + .25 * OxygenEcology.aerobic(c.oxygen);
  }

  public static boolean preferable(
      CellResources current,
      CellResources candidate,
      boolean zoo,
      double currentLight,
      double candidateLight) {
    var behavior = zoo ? current.zooBehavior : current.phytoBehavior;
    if (!behavior.mayMove()) return false;
    if (behavior.activity == Activity.FLEE && risk(candidate, zoo) < risk(current, zoo) - .04)
      return true;
    return score(candidate, zoo, candidateLight) > score(current, zoo, currentLight) + .035;
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    t.putDouble("Hunger", hunger);
    t.putDouble("Energy", energy);
    t.putDouble("Happiness", happiness);
    t.putDouble("Pressure", pressure);
    t.putBoolean("Resting", resting);
    t.putString("Activity", activity.name());
    t.putLong("MigrationTarget", migrationTarget);
    if (aggregateId != null) t.putUUID("AggregateDecisionId", aggregateId);
    if (migrationBrain != null) migrationBrain.save(t);
    else if (restoredBrain != null && restoredBrain.contains("DecisionPipeline"))
      t.put("DecisionPipeline", restoredBrain.getCompound("DecisionPipeline").copy());
    return t;
  }

  public void load(CompoundTag t) {
    migrationBrain = null;
    aggregateId = t.hasUUID("AggregateDecisionId") ? t.getUUID("AggregateDecisionId") : null;
    restoredBrain = t.contains("DecisionPipeline") ? t.copy() : null;
    hunger = read(t, "Hunger", .3);
    energy = read(t, "Energy", .9);
    happiness = read(t, "Happiness", .8);
    pressure = read(t, "Pressure", 0);
    resting = t.getBoolean("Resting");
    migrationTarget = t.getLong("MigrationTarget");
    try {
      activity = Activity.valueOf(t.getString("Activity"));
    } catch (IllegalArgumentException ignored) {
      activity = Activity.IDLE;
    }
  }

  public void reset() {
    migrationBrain = null; restoredBrain = null; aggregateId = null;
    hunger = .3;
    energy = .9;
    happiness = .8;
    starvingTicks = 0;
    pressure = 0;
    migrationTarget = 0;
    resting = false;
    activity = Activity.IDLE;
  }

  private static double read(CompoundTag t, String key, double fallback) {
    double v = t.getDouble(key);
    return t.contains(key, Tag.TAG_ANY_NUMERIC) && Double.isFinite(v)
        ? CellResources.clamp(v)
        : fallback;
  }
}
