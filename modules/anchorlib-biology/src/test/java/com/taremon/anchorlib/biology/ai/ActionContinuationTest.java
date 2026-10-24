package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.lifecycle.*;
import com.taremon.anchorlib.biology.reproduction.*;
import com.taremon.anchorlib.biology.locomotion.*;
import com.taremon.anchorlib.identity.*;
import com.google.gson.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ActionContinuationTest {
  private static final class Organism implements BiologicalOrganism {
    final UUID id = UUID.randomUUID();
    final BiologicalDecisionState state = new BiologicalDecisionState();
    final GeneticState genes = new GeneticState(1);
    final AnimalLifeHistory life = new AnimalLifeHistory(false, 1);
    final AnimalReproduction reproduction = new AnimalReproduction();
    boolean ordered = false;

    public boolean orderedLifeGoals() {
      return ordered;
    }

    double health = 1, hunger = .3, energy = .8, happiness = .8;
    String emergency = "";

    public double healthScore() {
      return health;
    }

    public String physiologicalActionInterrupt() {
      return emergency;
    }

    Organism() {
      genes.set(Genome17.baseline());
    }

    public UUID ecologicalId() {
      return id;
    }

    public UUID anchorId() {
      return id;
    }

    public double ecologicalX() {
      return 0;
    }

    public double ecologicalY() {
      return 0;
    }

    public double ecologicalZ() {
      return 0;
    }

    public boolean ecologicallyActive() {
      return true;
    }

    public long ecologicalAge() {
      return 1000;
    }

    public double ecologicalTime() {
      return 1000;
    }

    public double ecologicalRate() {
      return 1;
    }

    public boolean mobile() {
      return true;
    }

    public double hungerScore() {
      return hunger;
    }

    public double energyScore() {
      return energy;
    }

    public double happinessScore() {
      return happiness;
    }

    public String readableLabel() {
      return "Fixture";
    }

    public Morph morph() {
      return new Morph() {
        public String id() {
          return "fixture:organism";
        }

        public Guild guild() {
          return new Guild("fixture:organism");
        }

        public String displayName() {
          return "Fixture";
        }
      };
    }

    public BiologicalDecisionState decisionState() {
      return state;
    }

    public GeneticState geneticState() {
      return genes;
    }

    public AnimalLifeHistory lifeHistoryState() {
      return life;
    }

    public AnimalReproduction reproductionState() {
      return reproduction;
    }

    public Set<LocomotionMode> locomotionModes() {
      return Set.of(LocomotionMode.GROUND);
    }

    public LocomotionMode currentLocomotionMode() {
      return LocomotionMode.GROUND;
    }

    public String biologicalIntent() {
      return state.commitment.action();
    }

    public String biologicalAction() {
      return biologicalIntent();
    }

    public String biologicalTarget() {
      return state.commitment.target().encoded();
    }

    public NormalizedUtility.Decision biologicalDecision() {
      return new NormalizedUtility.Decision(null, List.of());
    }

    public JsonObject biologicalSuitability() {
      var result = new JsonObject();
      result.addProperty("score", 1);
      return result;
    }
  }

  private final IntentRegistry<List<NormalizedUtility.Candidate>> registry =
      new IntentRegistry<List<NormalizedUtility.Candidate>>().register("fixture", (o, c) -> c);

  private NormalizedUtility.Candidate action(String name, double benefit) {
    return new NormalizedUtility.Candidate(
        name, "block:1", Genome17.Primary.ENVIRONMENT, benefit, 1, .001, 0, 0, 0, 0, true, "");
  }

  private Organism begun() {
    var o = new Organism();
    o.state.commitment = new UtilityEngine.Commitment("EXPLORE", TargetKey.parse("block:1"), 1, 5);
    o.state.continuationHealth = 1;
    return o;
  }

  @Test
  void obsoleteWorkCannotLockOutABetterActionIndefinitely() {
    var o = begun();
    var d = registry.decide(o, List.of(action("EXPLORE", .01), action("COURT", 1)));
    assertEquals("COURT", d.chosen().candidate().action());
    assertFalse(d.chosen().trace().get("continuationLocked").getAsBoolean());
  }

  @Test
  void actualDamageCriticalEnergyHappinessHungerAndHypoxiaPermitAnInterrupt() {
    for (String cause : List.of("damage", "energy", "happiness", "hunger", "hypoxia")) {
      var o = begun();
      switch (cause) {
        case "damage" -> o.health = .9;
        case "energy" -> o.energy = .07;
        case "happiness" -> o.happiness = .07;
        case "hunger" -> o.hunger = .99;
        case "hypoxia" -> o.emergency = "HYPOXIA";
      }
      var d = registry.decide(o, List.of(action("EXPLORE", .01), action("FLEE", 1)));
      assertEquals("FLEE", d.chosen().candidate().action(), cause);
    }
  }

  @Test
  void successfulEndpointAndPhysicallyMissingTargetReleaseTheCommitment() {
    var o = begun();
    o.state.outcome(
        new ActionOutcome(
            "EXPLORE",
            TargetKey.parse("block:1"),
            ActionOutcome.Kind.SUCCESS,
            100,
            0,
            .1,
            0,
            "arrived"),
        1000,
        o.id);
    assertEquals(
        "FLEE",
        registry
            .decide(o, List.of(action("EXPLORE", .01), action("FLEE", 1)))
            .chosen()
            .candidate()
            .action());
    o = begun();
    assertEquals(
        "FLEE",
        registry
            .decide(
                o, List.of(action("EXPLORE", .01).gate(false, "block removed"), action("FLEE", 1)))
            .chosen()
            .candidate()
            .action());
  }

  @Test
  void lowValueWorkCanBeReconsideredWithinTheSameCircadianPhase() {
    var o = begun();
    o.state.continuationPhase = "NIGHT";
    var choices =
        List.of(action("EXPLORE", .01).circadian("DAY", "NOCTURNAL", .7), action("REST", 1));
    assertEquals("REST", registry.decide(o, choices).chosen().candidate().action());
    o = begun();
    o.state.continuationPhase = "DAY";
    assertEquals("REST", registry.decide(o, choices).chosen().candidate().action());
  }

  @Test
  void severeHungerCanFinishAKnownMealBeforeContinuingAnOtherwiseFeasibleWaypoint() {
    var o = begun();
    o.ordered = true;
    o.hunger = .9;
    var food =
        new NormalizedUtility.Candidate(
            "FILTER",
            "cell:0",
            Genome17.Primary.RESOURCE,
            1,
            1,
            .01,
            0,
            0,
            .02,
            0,
            true,
            "measured local finite food");
    var d = registry.decide(o, List.of(action("EXPLORE", 1), food));
    assertEquals("FILTER", d.chosen().candidate().action());
    assertEquals("IMMEDIATE_NUTRITION", d.chosen().candidate().category());
    assertFalse(d.chosen().candidate().hardInterrupt());
    o = begun();
    o.ordered = true;
    o.hunger = .4;
    assertEquals(
        "FILTER",
        registry.decide(o, List.of(action("EXPLORE", 1), food)).chosen().candidate().action());
  }

  @Test
  void urgentMealNeverOutranksARealAirOrSafetyEmergency() {
    var o = begun();
    o.ordered = true;
    o.hunger = .95;
    var food =
        new NormalizedUtility.Candidate(
            "FILTER",
            "cell:0",
            Genome17.Primary.RESOURCE,
            1,
            1,
            .01,
            0,
            0,
            .02,
            0,
            true,
            "measured local food");
    var air =
        new NormalizedUtility.Candidate(
                "SURFACE",
                "",
                Genome17.Primary.SAFETY,
                1,
                1,
                0,
                0,
                0,
                0,
                0,
                true,
                "actual air reserve")
            .interrupt(true);
    assertEquals(
        "SURFACE",
        registry
            .decide(o, List.of(action("EXPLORE", .1), food, air))
            .chosen()
            .candidate()
            .action());
  }

  @Test
  void physicalFallbackUsesTheSameUtilityOrderInsteadOfRestoringSexualPriority() {
    var o = new Organism();
    o.ordered = true;
    var first = action("FIRST", 1);
    var recovery = action("RECOVER", .9).target("block:2", 0, 0);
    var court = action("COURT", .6).target("block:3", 0, 0);
    var d = registry.decide(o, List.of(first, recovery, court));
    var chosen =
        registry.execute(o, d, c -> c.action().equals("FIRST") ? "NO_ROUTE" : "READY", c -> true);
    assertNotNull(chosen);
    assertEquals("RECOVER", chosen.candidate().action());
  }
}
