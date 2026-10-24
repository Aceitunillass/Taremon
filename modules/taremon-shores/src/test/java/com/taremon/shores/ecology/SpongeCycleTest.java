package com.taremon.shores.ecology;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PorousFilterFeedingTest {
  @Test
  void acuteStressDoesNotImmediatelyEmitTerminalPropagules() {
    var s = new PorousFilterFeeding();
    assertFalse(s.terminal(20, true, 5000));
    assertFalse(s.terminal(200, true, 5000));
    assertTrue(s.terminal(100, true, 5000));
    s.cooldown = 6000;
    assertFalse(s.terminal(20, true, 5000));
  }

  @Test
  void paidPropaguleAndHostStatePersistWithoutMintedReserve() {
    var s = new PorousFilterFeeding();
    s.newborn(.1);
    s.host = new UUID(1, 2);
    s.mode = PorousFilterFeeding.Mode.HOSTED;
    s.stress = 300;
    var tag = new CompoundTag();
    s.save(tag);
    var copy = new PorousFilterFeeding();
    copy.load(tag);
    assertEquals(.1, copy.mass(), 1e-12);
    assertEquals(s.host, copy.host);
    assertEquals(s.mode, copy.mode);
    assertEquals(s.stress, copy.stress);
  }

  @Test
  void conversionVisitsEveryRealSurfaceVoxelOnce() {
    var order = PorousFilterFeeding.conversionOrder("baby_mollusk_shell");
    assertEquals(ShellGeometry.voxels("baby_mollusk_shell").size(), order.size());
    assertEquals(order.size(), new HashSet<>(order).size());
  }
}
