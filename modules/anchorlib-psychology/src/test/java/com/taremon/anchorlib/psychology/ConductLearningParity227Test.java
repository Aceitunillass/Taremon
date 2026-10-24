package com.taremon.anchorlib.psychology;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class ConductLearningParity227Test {
  @Test
  void learningFailuresPreserveValuesOrderingChangesAndSavedState() {
    var sequences =
        List.of(
            List.of("FEED"),
            List.of("FORAGE", "FEED"),
            List.of("EXPLORE", "LOCATE_MACROALGAE", "FEED"),
            List.of("REST"),
            List.of("FEED", "REST"),
            List.of("SOCIAL", "FEED"));
    var actions = List.of("FEED", "GRAZE", "FORAGE", "REST", "EXPLORE", "SOCIAL");
    for (int seed = 0; seed < 40; seed++) {
      var random = new Random(seed);
      var before = new ReferenceConductLearning227();
      var after = new ConductLearning();
      for (int step = 0; step < 200; step++) {
        long now = step / 3; // Repeated failures at the same timestamp must not be paid twice.
        if (random.nextBoolean()) {
          var steps = sequences.get(random.nextInt(sequences.size()));
          var goal = "GOAL_" + random.nextInt(8);
          double rating = random.nextDouble(), confidence = random.nextDouble();
          int evidence = 1 + random.nextInt(64), failures = random.nextInt(64);
          double trust = random.nextDouble();
          boolean expected =
              before.hear(
                  new ReferenceConductLearning227.Conduct(
                      steps, goal, rating, evidence, true, confidence, failures, now),
                  trust,
                  now);
          assertEquals(
              expected,
              after.hear(
                  new ConductLearning.Conduct(
                      steps, goal, rating, evidence, true, confidence, failures, now),
                  trust,
                  now));
        } else {
          var action = actions.get(random.nextInt(actions.size()));
          before.failure(action, now);
          after.failure(action, now);
        }
        assertEquals(before.save(), after.save(), "seed=" + seed + " step=" + step);
        assertEquals(before.revision(), after.revision());
        assertEquals(before.drainChanges().toString(), after.drainChanges().toString());
      }
    }
  }
}
