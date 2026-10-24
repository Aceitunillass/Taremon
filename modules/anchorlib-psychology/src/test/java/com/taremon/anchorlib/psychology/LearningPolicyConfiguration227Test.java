package com.taremon.anchorlib.psychology;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class LearningPolicyConfiguration227Test {
  final double influence = LearningPolicy.influence,
      social = LearningPolicy.socialConfidence,
      care = LearningPolicy.careConfidence;
  final long place = LearningPolicy.placeMemoryTicks, half = LearningPolicy.conductHalfLifeTicks;

  @AfterEach
  void restore() {
    LearningPolicy.influence = influence;
    LearningPolicy.socialConfidence = social;
    LearningPolicy.careConfidence = care;
    LearningPolicy.placeMemoryTicks = place;
    LearningPolicy.conductHalfLifeTicks = half;
  }

  @Test
  void filenameWithoutParentCreatesAndLoadsThePolicy() throws Exception {
    Path file = Path.of("qa-learning-" + UUID.randomUUID() + ".properties");
    try {
      LearningPolicy.influence = .1;
      LearningPolicy.load(file);
      assertTrue(Files.isRegularFile(file));
      assertEquals(.32, LearningPolicy.influence);
    } finally {
      Files.deleteIfExists(file);
    }
  }

  @Test
  void invalidAndMissingNumbersKeepDocumentedDefaults(@TempDir Path dir) throws Exception {
    var p = dir.resolve("policy.properties");
    Files.writeString(
        p, "influence=NaN\nsocialConfidence=not-a-number\nplaceMemoryTicks=Infinity\n");
    LearningPolicy.load(p);
    assertEquals(.32, LearningPolicy.influence);
    assertEquals(.65, LearningPolicy.socialConfidence);
    assertEquals(.85, LearningPolicy.careConfidence);
    assertEquals(11200, LearningPolicy.placeMemoryTicks);
    assertEquals(44800, LearningPolicy.conductHalfLifeTicks);
  }

  @Test
  void malformedPropertiesDoNotPartiallyChangeExistingCalibration(@TempDir Path dir)
      throws Exception {
    var p = dir.resolve("bad.properties");
    Files.writeString(p, "influence=\\uZZZZ\n");
    LearningPolicy.influence = .2;
    assertDoesNotThrow(() -> LearningPolicy.load(p));
    assertEquals(.2, LearningPolicy.influence);
  }
}
