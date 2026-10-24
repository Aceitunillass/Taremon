package com.taremon.anchorlib.inspection.workspace;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;

class InvalidHistoryIdentifier227Test {
  @Test
  void invalidSavedSubjectIdentifierDoesNotHideValidEventSubjects() {
    var id = UUID.randomUUID();
    var events = new EventAggregator();
    events.add(new HistoryLog.Event(10, "FEED", id, "Clam 1", "meal", 1, false, 0, 0, 0));
    var tag = events.save();
    var group = tag.getList("Groups", 10).getCompound(0);
    var subjects = group.getList("Subjects", 8);
    subjects.add(StringTag.valueOf("not-a-uuid"));
    var restored = new EventAggregator();
    assertDoesNotThrow(() -> restored.load(tag));
    assertEquals(Set.of(id), restored.newest().getFirst().subjects);
  }

  @Test
  void invalidSubjectKindIsSkippedWithoutLosingExistingLabels() {
    var id = UUID.randomUUID();
    var registry = new SubjectRegistry();
    registry.update(id, "Clam", InspectableSubject.Kind.ENTITY, true, true, 0, 0, 0, 0);
    var tag = registry.save();
    var rows = tag.getList("Subjects", 10);
    var bad = rows.getCompound(0).copy();
    bad.putUUID("Id", UUID.randomUUID());
    bad.putString("Kind", "NOT_A_KIND");
    rows.add(bad);
    var restored = new SubjectRegistry();
    assertDoesNotThrow(() -> restored.load(tag));
    assertEquals("Clam 1", restored.label(id));
  }
}
