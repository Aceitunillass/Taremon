package com.taremon.anchorlib.biology.ai;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

class TargetHabituationTest {
  @Test
  void contactIsSpecificAndRecoversWithTime() {
    var m = new TargetHabituation();
    var a = UUID.randomUUID();
    var b = UUID.randomUUID();
    m.contact(a, 100);
    assertEquals(.1, m.novelty(a, 100), 1e-9);
    assertEquals(1, m.novelty(b, 100));
    assertEquals(.55, m.novelty(a, 700), 1e-9);
    assertEquals(1, m.novelty(a, 1300));
  }

  @Test
  void capacityReloadAndClockRollbackAreSafe() {
    var m = new TargetHabituation();
    for (int i = 0; i < 100; i++) m.contact(new UUID(0, i), i);
    assertEquals(32, m.size());
    var n = new TargetHabituation();
    n.load(m.save());
    assertEquals(32, n.size());
    assertEquals(.1, n.novelty(new UUID(0, 99), 99), 1e-9);
    assertEquals(1, n.novelty(new UUID(0, 99), 0));
  }
}
