package com.taremon.anchorlib.biology.ai;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.extension.BiologyExtensions;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.anchorlib.biology.locomotion.LocomotionMode;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.anchorlib.biology.reproduction.AnimalReproduction;
import com.taremon.anchorlib.identity.*;
import java.util.*;
import org.junit.jupiter.api.Test;

/** Exercises the actual registry entry point, including the existing optional learning boundary. */
class DecisionCaptureIntegrationTest {
  private static final class Samples implements BiologyExtensions.Extension {
    final Map<UUID, List<BiologyExtensions.LearningFrame>> received = new HashMap<>();
    public String id() { return "decision-capture-test"; }
    public void sample(UUID id, BiologyExtensions.LearningFrame frame) {
      if (received.containsKey(id)) received.get(id).add(frame);
    }
    public double informationValue(UUID id, UUID peer, BiologyExtensions.LearningFrame frame) {
      if (received.containsKey(id)) received.get(id).add(frame);
      return 0;
    }
    public void remove(UUID id) { received.remove(id); }
  }

  private static final Samples SAMPLES = new Samples();
  static { BiologyExtensions.register(SAMPLES); }

  private static final class Organism implements BiologicalOrganism {
    final UUID id = UUID.randomUUID();
    final BiologicalDecisionState state = new BiologicalDecisionState();
    final GeneticState genes = new GeneticState(1);
    final AnimalLifeHistory life = new AnimalLifeHistory(false, 1);
    final AnimalReproduction reproduction = new AnimalReproduction();
    final Map<String, Integer> reads = new HashMap<>();
    final JsonObject habitat = new JsonObject();
    HydrationState hydration = new HydrationState();
    double hunger = .3, energy = .8, happiness = .8, health = .9, threat, rate = 1;
    long now = 1000;
    boolean advancingClock;
    String interruption = "";
    DecisionContext.BiologicalInputs lastInputs;

    Organism() {
      genes.set(Genome17.baseline());
      habitat.addProperty("score", .8);
      var factors = new JsonObject();
      factors.addProperty("temperature", .8);
      habitat.add("factors", factors);
    }

    void read(String key) { reads.merge(key, 1, Integer::sum); }
    public DecisionContext.BiologicalInputs decisionInputs() {
      return lastInputs = BiologicalOrganism.super.decisionInputs();
    }
    public BiologyExtensions.LearningFrame learningFrame() {
      throw new AssertionError("Registry must reuse its captured frame");
    }
    public UUID ecologicalId() { return id; }
    public UUID anchorId() { return id; }
    public double ecologicalX() { return 0; }
    public double ecologicalY() { return 0; }
    public double ecologicalZ() { return 0; }
    public boolean ecologicallyActive() { return true; }
    public long ecologicalAge() { return 1000; }
    public double ecologicalTime() { read("time"); return advancingClock ? now++ : now; }
    public double ecologicalRate() { return rate; }
    public boolean mobile() { return true; }
    public double hungerScore() { read("hunger"); return hunger; }
    public double energyScore() { read("energy"); return energy; }
    public double happinessScore() { read("happiness"); return happiness; }
    public double healthScore() { read("health"); return health; }
    public double threatScore() { read("threat"); return threat; }
    public String physiologicalActionInterrupt() { read("interrupt"); return interruption; }
    public WaterRequirement waterRequirement() { return WaterRequirement.TERRESTRIAL_AERIAL; }
    public HydrationState hydrationState() { read("hydration"); return hydration; }
    public CreatureCapabilities capabilities() {
      read("capabilities");
      return CreatureCapabilities.of(CreatureCapabilities.Tag.WALK);
    }
    public String readableLabel() { return "Fixture"; }
    public Morph morph() {
      return new Morph() {
        public String id() { return "fixture:organism"; }
        public Guild guild() { return new Guild("fixture:organism"); }
        public String displayName() { return "Fixture"; }
      };
    }
    public BiologicalDecisionState decisionState() { return state; }
    public GeneticState geneticState() { return genes; }
    public AnimalLifeHistory lifeHistoryState() { return life; }
    public AnimalReproduction reproductionState() { return reproduction; }
    public Set<LocomotionMode> locomotionModes() { return Set.of(LocomotionMode.GROUND); }
    public LocomotionMode currentLocomotionMode() { return LocomotionMode.GROUND; }
    public String biologicalIntent() { return state.commitment.action(); }
    public String biologicalAction() { return biologicalIntent(); }
    public String biologicalTarget() { return state.commitment.target().encoded(); }
    public NormalizedUtility.Decision biologicalDecision() {
      return new NormalizedUtility.Decision(null, List.of());
    }
    public JsonObject biologicalSuitability() { read("habitat"); return habitat; }
  }

  private static IntentRegistry<List<NormalizedUtility.Candidate>> registry() {
    return new IntentRegistry<List<NormalizedUtility.Candidate>>().register("fixture", (o, c) -> c);
  }

  private static NormalizedUtility.Candidate candidate(String action, String target, Genome17.Primary need) {
    return new NormalizedUtility.Candidate(action, target, need, 1, .8, .01, .1, 0, 0, 0, true, "");
  }

  @Test void oneCaptureFeedsEveryCandidateAndTheExistingLearningExtension() {
    var o = new Organism();
    SAMPLES.received.put(o.id, new ArrayList<>());
    try {
      var options = new ArrayList<NormalizedUtility.Candidate>();
      for (int i = 0; i < 30; i++)
        options.add(candidate("MOVE" + i, "cell:" + i, Genome17.Primary.ENVIRONMENT));
      for (int i = 0; i < 3; i++)
        options.add(candidate("SOCIAL", UUID.randomUUID().toString(), Genome17.Primary.CONDITION));
      assertNotNull(registry().decide(o, options).chosen());
      for (String key : List.of("habitat", "time", "hunger", "energy", "happiness", "health",
          "threat", "hydration", "capabilities", "interrupt"))
        assertEquals(1, o.reads.get(key), key + " must not scale with proposal count");
      var frames = SAMPLES.received.get(o.id);
      assertEquals(4, frames.size());
      for (var frame : frames) assertSame(o.lastInputs.learning(), frame);
      assertEquals(o.lastInputs.biology().health(), o.state.continuationHealth);
    } finally { BiologyExtensions.remove(o.id); }
  }

  @Test void aDecisionHasOneClockEvenWhenTheAdapterClockAdvancesOnRead() {
    var o = new Organism();
    o.advancingClock = true;
    registry().decide(o, List.of(candidate("REST", "", Genome17.Primary.ENERGY)));
    assertEquals(1000, o.lastInputs.biology().simulationTime());
    assertEquals(1000, o.lastInputs.learning().now());
    assertEquals(1, o.reads.get("time"));
  }

  @Test void capturedValuesDoNotFollowMutableHabitatWaterOrPhysiologyAndNextCycleResamples() {
    var o = new Organism();
    var first = o.decisionInputs();
    o.habitat.addProperty("score", .1);
    o.habitat.getAsJsonObject("factors").addProperty("temperature", 0);
    o.hydration.water = .1;
    o.health = .2;
    o.now++;
    assertEquals(.8, first.habitat().score());
    assertEquals(.8, first.habitat().factors().get("temperature"));
    assertEquals(1, first.water().orElseThrow());
    assertEquals(.9, first.biology().health());
    assertThrows(UnsupportedOperationException.class, () -> first.habitat().factors().put("oxygen", 0.0));
    var next = o.decisionInputs();
    assertEquals(.1, next.habitat().score());
    assertEquals(.1, next.water().orElseThrow());
    assertEquals(.2, next.biology().health());
    assertEquals(first.biology().simulationTime() + 1, next.learning().now());
  }

  @Test void drinkingUsesTheExactExistingWaterBoundaryAndRetainsPhysicalInterrupts() {
    var o = new Organism();
    var drink = candidate("DRINK", "block:1", Genome17.Primary.RESOURCE);
    o.hydration.water = .2;
    assertEquals("IMMEDIATE_HYDRATION", LifeGoalRisk.adapt(drink, o.decisionInputs(), false).category());
    o.hydration.water = Math.nextUp(.2);
    assertNotEquals("IMMEDIATE_HYDRATION", LifeGoalRisk.adapt(drink, o.decisionInputs(), false).category());
    o.hydration.water = .1;
    o.interruption = "HYPOXIA";
    assertNotEquals("IMMEDIATE_HYDRATION", LifeGoalRisk.adapt(drink, o.decisionInputs(), false).category());
    o.interruption = "";
    o.hydration = null;
    assertNotEquals("IMMEDIATE_HYDRATION", LifeGoalRisk.adapt(drink, o.decisionInputs(), false).category());
  }

  @Test void unknownHabitatIsNotLearnedAsAHostileSampleAndInvalidFactorsDoNotCreateDistress() {
    var o = new Organism();
    o.habitat.remove("score");
    var factors = o.habitat.getAsJsonObject("factors");
    factors.addProperty("oxygen", Double.NaN);
    factors.addProperty("temperature", "unknown");
    var inputs = o.decisionInputs();
    assertFalse(inputs.habitat().available());
    assertEquals(-1, inputs.learning().habitat());
    assertTrue(inputs.habitat().factors().isEmpty());
    var move = candidate("HABITAT", "cell:1", Genome17.Primary.ENVIRONMENT);
    assertEquals(move, LifeGoalRisk.environmental(move, inputs.habitat()));
  }

  @Test void pausedOrganismSkipsLearningUpdatesButSocialInformationUsesTheCapturedFrame() {
    var o = new Organism();
    o.rate = 0;
    SAMPLES.received.put(o.id, new ArrayList<>());
    try {
      registry().decide(o, List.of(candidate("SOCIAL", UUID.randomUUID().toString(), Genome17.Primary.CONDITION)));
      assertEquals(List.of(o.lastInputs.learning()), SAMPLES.received.get(o.id));
    } finally { BiologyExtensions.remove(o.id); }
  }

  @Test void measuredOutcomesStillUseTheSamePersistedAdaptiveExperienceStore() {
    var o = new Organism();
    var food = candidate("FEED", "cell:1", Genome17.Primary.RESOURCE);
    var registry = registry();
    var decision = registry.decide(o, List.of(food));
    assertNotNull(registry.execute(o, decision, c -> "READY", c -> true));
    o.state.outcome(new ActionOutcome("FEED", TargetKey.parse("cell:1"), ActionOutcome.Kind.SUCCESS,
        1, .01, .2, 0, "actual nutrient transfer"), o.now, o.id);
    assertEquals(1, o.state.adaptation.updates());
    var saved = new net.minecraft.nbt.CompoundTag();
    o.state.save(saved);
    var restored = new BiologicalDecisionState();
    restored.load(saved, "", "", o.now);
    assertEquals(1, saved.getCompound("DecisionPipeline").getInt("Version"));
    assertEquals(1, restored.adaptation.updates());
    assertEquals(o.state.adaptation.size(), restored.adaptation.size());
    assertEquals(o.state.adaptation.modifier("FEED", TargetKey.parse("cell:1"), o.lastInputs.biology(), .8),
        restored.adaptation.modifier("FEED", TargetKey.parse("cell:1"), o.lastInputs.biology(), .8));
    assertFalse(saved.getCompound("DecisionPipeline").contains("DecisionContext"));
  }
}
