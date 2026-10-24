package com.taremon.anchorlib.inspection.workspace;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

class SubjectNameRepair062Test {
  @Test
  void repairSavedGenericNamesOnceWithoutCollision() {
    var r = new SubjectRegistry();
    var a = UUID.randomUUID();
    var b = UUID.randomUUID();
    r.update(a, "Subject", InspectableSubject.Kind.ENTITY, true, true, 0, 0, 0, 0);
    r.update(b, "Gull", InspectableSubject.Kind.ENTITY, true, true, 0, 0, 0, 0);
    var copy = new SubjectRegistry();
    copy.load(r.save());
    assertEquals(
        "Gull 2",
        copy.update(a, "Gull", InspectableSubject.Kind.ENTITY, true, true, 0, 0, 0, 1).displayId());
    assertEquals("Gull 1", copy.label(b));
    copy.update(a, "Gull", InspectableSubject.Kind.ENTITY, true, true, 0, 0, 0, 2);
    var again = new SubjectRegistry();
    again.load(copy.save());
    assertEquals("Gull 2", again.label(a));
    assertEquals(
        "Gull 3",
        again
            .update(
                UUID.randomUUID(), "Gull", InspectableSubject.Kind.ENTITY, true, true, 0, 0, 0, 3)
            .displayId());
  }

  @Test
  void remainsAndBroodsCannotInflateLivingCounts() {
    var r = new SubjectRegistry();
    for (var kind :
        List.of(
            InspectableSubject.Kind.REMAINS,
            InspectableSubject.Kind.BROOD,
            InspectableSubject.Kind.EXTERNAL))
      r.update(UUID.randomUUID(), "Related", kind, true, true, 0, 0, 0, 0);
    assertTrue(r.living().isEmpty());
    var copy = new SubjectRegistry();
    copy.load(r.save());
    assertTrue(copy.search("Animals", "").isEmpty());
  }
}
