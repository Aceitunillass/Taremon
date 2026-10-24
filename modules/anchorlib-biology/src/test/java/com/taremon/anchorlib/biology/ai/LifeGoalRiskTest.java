package com.taremon.anchorlib.biology.ai;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.ai.*;
import java.util.*;

class LifeGoalRiskTest {
  private NormalizedUtility.Candidate c(String action, Genome17.Primary need) {
    return new NormalizedUtility.Candidate(
        action, "block:1", need, 1, 1, .02, .05, .1, .02, 0, true, "");
  }

  @Test
  void riskModifiesAllThreeGoalsContinuouslyWithoutAProhibition() {
    for (var c :
        List.of(
            c("COURT", Genome17.Primary.REPRODUCTION),
            c("FORAGE", Genome17.Primary.RESOURCE),
            c("HABITAT", Genome17.Primary.ENVIRONMENT))) {
      assertTrue(
          LifeGoalRisk.adapt(c, .3, .8, 1, .6, .8, "").risk()
              > LifeGoalRisk.adapt(c, .3, .8, 1, .6, 0, "").risk());
      assertTrue(LifeGoalRisk.adapt(c, .3, .8, 1, .6, .8, "").allowed());
    }
  }

  @Test
  void dangerOfStayingCanPrioritiseAnUnknownPhysicalRoute() {
    var exit =
        LifeGoalRisk.adapt(
            c("EXPLORE", Genome17.Primary.ENVIRONMENT), .95, .8, 1, .05, .6, "HYPOXIA");
    assertEquals(0, GoalPriority.rank(exit));
    var d =
        NormalizedUtility.decide(
            List.of(c("COURT", Genome17.Primary.REPRODUCTION), exit),
            GeneticProfile.of(Genome17.baseline()),
            UtilityEngine.Commitment.empty(),
            UUID.randomUUID(),
            100,
            null,
            true);
    assertEquals("EXPLORE", d.chosen().candidate().action());
  }

  @Test
  void ordinaryGoalOrderAndRealHardInterruptsRemain() {
    assertTrue(
        GoalPriority.rank(c("COURT", Genome17.Primary.REPRODUCTION))
            < GoalPriority.rank(c("FEED", Genome17.Primary.RESOURCE)));
    assertTrue(
        GoalPriority.rank(c("FEED", Genome17.Primary.RESOURCE))
            < GoalPriority.rank(c("HABITAT", Genome17.Primary.ENVIRONMENT)));
    assertEquals(0, GoalPriority.rank(c("FLEE", Genome17.Primary.SAFETY).interrupt(true)));
  }

  @Test
  void realMeasuredScalarDiscomfortMakesRelocationASurvivalNeedWithoutBlockingSex() {
    var json = new com.google.gson.JsonObject();
    var f = new com.google.gson.JsonObject();
    f.addProperty("temperature", .1);
    f.addProperty("food", 0);
    json.add("factors", f);
    var exit = LifeGoalRisk.environmental(c("HABITAT", Genome17.Primary.ENVIRONMENT), json);
    assertEquals(2, GoalPriority.rank(exit));
    assertTrue(exit.allowed());
    assertTrue(
        GoalPriority.rank(c("COURT", Genome17.Primary.REPRODUCTION)) < GoalPriority.rank(exit));
    var rest =
        new NormalizedUtility.Candidate(
            "REST", "", Genome17.Primary.ENERGY, .4, .2, 0, 0, 0, 0, 0, true, "");
    var d =
        NormalizedUtility.decide(
            List.of(rest, exit),
            GeneticProfile.of(Genome17.baseline()),
            UtilityEngine.Commitment.empty(),
            UUID.randomUUID(),
            0,
            null,
            true);
    assertEquals("HABITAT", d.chosen().candidate().action());
  }

  @Test
  void lackOfFoodAloneCannotInventTemperatureOrDepthDistress() {
    var json = new com.google.gson.JsonObject();
    var f = new com.google.gson.JsonObject();
    f.addProperty("food", 0);
    f.addProperty("temperature", 1);
    json.add("factors", f);
    assertEquals(
        c("HABITAT", Genome17.Primary.ENVIRONMENT),
        LifeGoalRisk.environmental(c("HABITAT", Genome17.Primary.ENVIRONMENT), json));
  }

  @Test
  void starvationDoesNotMakeBlindExplorationOutrankPerceivedFood() {
    var meal = c("GRAZE_ANEMONE", Genome17.Primary.RESOURCE);
    assertTrue(LifeGoalRisk.foodAvailable(List.of(meal)));
    var exit =
        LifeGoalRisk.adapt(c("EXPLORE", Genome17.Primary.ENVIRONMENT), 1, .9, 1, .5, 0, "", true);
    assertNotEquals("SURVIVAL_TRANSIT", exit.category());
    var d =
        NormalizedUtility.decide(
            List.of(exit, meal),
            GeneticProfile.of(Genome17.baseline()),
            UtilityEngine.Commitment.empty(),
            UUID.randomUUID(),
            0,
            null,
            true);
    assertEquals("GRAZE_ANEMONE", d.chosen().candidate().action());
  }

  @Test
  void realHypoxiaStillEscapesEvenBesideFood() {
    assertEquals(
        "SURVIVAL_TRANSIT",
        LifeGoalRisk.adapt(
                c("EXPLORE", Genome17.Primary.ENVIRONMENT), 1, .9, 1, .5, 0, "HYPOXIA", true)
            .category());
    assertEquals(
        "SURVIVAL_TRANSIT",
        LifeGoalRisk.adapt(c("EXPLORE", Genome17.Primary.ENVIRONMENT), 1, .9, 1, .5, 0, "", false)
            .category());
  }

  @Test
  void ForbiddenOrSpeculativeFoodCannotSuppressSurvivalSearch() {
    assertFalse(
        LifeGoalRisk.foodAvailable(
            List.of(
                c("FORAGE", Genome17.Primary.RESOURCE),
                c("HUNT", Genome17.Primary.RESOURCE).gate(false, "no perceived prey"))));
  }

  @Test
  void actualCellForageIsFoodButRemoteSearchIsNot() {
    var direct =
        new NormalizedUtility.Candidate(
            "FORAGE", "cell:0", Genome17.Primary.RESOURCE, 1, 1, .01, 0, 0, .02, 0, true, "");
    assertTrue(LifeGoalRisk.foodAvailable(List.of(direct)));
    assertFalse(LifeGoalRisk.foodAvailable(List.of(c("FORAGE", Genome17.Primary.RESOURCE))));
  }

  @Test
  void environmentalDiscomfortCannotTurnUninformedExplorationIntoAProvenHabitatImprovement() {
    var habitat = new com.google.gson.JsonObject();
    var factors = new com.google.gson.JsonObject();
    factors.addProperty("temperature", .05);
    factors.addProperty("depth", .0);
    habitat.add("factors", factors);
    var scan =
        new NormalizedUtility.Candidate(
                "EXPLORE",
                "block:1",
                Genome17.Primary.ENVIRONMENT,
                .9,
                .3,
                .02,
                0,
                .1,
                0,
                0,
                true,
                "")
            .ambient(true);
    assertEquals(scan, LifeGoalRisk.environmental(scan, habitat));
    var relocation =
        new NormalizedUtility.Candidate(
            "HABITAT", "block:2", Genome17.Primary.ENVIRONMENT, 1, .3, .02, 0, .1, 0, 0, true, "");
    assertTrue(LifeGoalRisk.environmental(relocation, habitat).urgency() > .9);
  }
}
