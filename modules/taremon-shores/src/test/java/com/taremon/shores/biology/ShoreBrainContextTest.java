package com.taremon.shores.biology;

import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.ai.TargetKey;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.extension.BiologyExtensions.LearningFrame;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.organism.CreatureCapabilities;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShoreBrainContextTest {
  private DecisionContext.BiologicalInputs inputs(String interrupt, double hunger, double water,
      double respiratoryStress, boolean needsDrinking) {
    var biology = new BiologicalSnapshot(new UUID(1, 2), 100, hunger, .7, .7, .9, .1, .8,
        "ADULT", 0, GeneticProfile.of(Genome17.baseline()), "", TargetKey.parse(""), 0, "AQUATIC", "", "");
    return new DecisionContext.BiologicalInputs(biology, new CreatureCapabilities(0),
        DecisionContext.Habitat.unavailable(), new LearningFrame("", hunger, .7, .9, .7, .1, .8,
            false, "", 100, false, 1 - water, 0, respiratoryStress), interrupt, needsDrinking, OptionalDouble.of(water));
  }

  @Test void physiologicalHypoxiaIsCriticalEvenWithAnAttractiveHabitatAndNoLearnedFear() {
    var r = ShoreBrainContext.physiology(inputs("HYPOXIA", .2, .9, 1, false), 0, Double.POSITIVE_INFINITY);
    var emergency = r.emergency().orElseThrow();
    assertEquals(InstinctSignals.Hazard.RESPIRATION, emergency.hazard());
    assertEquals(0, emergency.timeToHarmTicks());
    assertTrue(emergency.responseActions().contains("SURFACE"));
    assertFalse(emergency.responseActions().contains("COURT"));
  }

  @Test void measuredDehydrationAndAnticipatoryThirstRemainDifferentLevelsOfUrgency() {
    var actual = ShoreBrainContext.physiology(inputs("DESICCATION", .2, .1, 0, true), Double.POSITIVE_INFINITY, 0);
    assertEquals(InstinctSignals.Hazard.HYDRATION, actual.emergency().orElseThrow().hazard());
    var anticipated = ShoreBrainContext.physiology(inputs("", .2, .1, 0, true), Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);
    assertTrue(anticipated.emergency().isEmpty());
    assertEquals(InstinctSignals.Urgency.URGENT, anticipated.signals().getFirst().urgency());
    assertEquals(Double.POSITIVE_INFINITY, anticipated.signals().getFirst().timeToHarmTicks());
  }

  @Test void nonDrinkingMarineOrganismsCannotAcquireAThirstEmergencyFromAUnusedWaterField() {
    var r = ShoreBrainContext.physiology(inputs("", .2, 0, 0, false), Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);
    assertTrue(r.signals().isEmpty());
  }

  @Test void severeHungerDoesNotFabricateACriticalPhysicalDeadlineOrALocomotionCapability() {
    var r = ShoreBrainContext.physiology(inputs("", .95, .9, 0, false), Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);
    assertTrue(r.emergency().isEmpty());
    var nutrition = r.signals().getFirst();
    assertEquals(InstinctSignals.Urgency.URGENT, nutrition.urgency());
    assertEquals(Double.POSITIVE_INFINITY, nutrition.timeToHarmTicks());
    assertFalse(nutrition.responseActions().contains("FLY"));
  }

  @Test void exposureBudgetIsConvertedWithTheActualQuadraticDoseRatherThanAssumingFullDeficit() {
    assertEquals(400, ShoreBrainContext.exposureDeadline(100, .5));
    assertEquals(100, ShoreBrainContext.exposureDeadline(100, 1));
    assertEquals(0, ShoreBrainContext.exposureDeadline(-1, 0));
    assertEquals(Double.POSITIVE_INFINITY, ShoreBrainContext.exposureDeadline(100, 0));
  }
}
