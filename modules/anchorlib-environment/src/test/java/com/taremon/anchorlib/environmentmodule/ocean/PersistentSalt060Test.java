package com.taremon.anchorlib.environmentmodule.ocean;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PersistentSalt060Test {
  @Test
  void sourceBlocksContinueAfterOldInventoryIsEmptyAndLedgerBalances() {
    var p = new WaterInventory();
    double s = p.survey(0, 27, 0, 0, 1);
    p.mineralSalt = 0;
    for (int i = 0; i < 100; i++) s = p.exchange(s, 1000, 0, 0, .5, false, 5);
    assertTrue(s > 0);
    assertEquals(0, p.mineralSalt);
    assertEquals(p.importedSalt, s * p.volume, 1e-10);
    double before = s;
    s = p.exchange(s, 1000, 0, 0, .5, false, 5);
    assertTrue(s > before);
    var copy = new WaterInventory();
    copy.load(p.save());
    double next = copy.exchange(s, 1000, 0, 0, .5, false, 5);
    assertTrue(next > s);
  }

  @Test
  void removalDrynessNoContactAndPauseCannotGenerateSalt() {
    var p = new WaterInventory();
    double s = p.survey(.1, 27, 0, 0, 1);
    assertEquals(s, p.exchange(s, 0, 0, 0, .5, false, 5));
    assertEquals(s, p.exchange(s, 1000, 0, 0, .5, false, 0));
    p.survey(s, 27, 0, 0, 0);
    assertEquals(s, p.exchange(s, 1000, 0, 0, .5, false, 0));
    p.survey(s, 0, 0, 0, 1);
    assertEquals(s, p.exchange(s, 1000, 0, 0, .5, false, 5));
  }

  @Test
  void continuousInputSaturatesInsteadOfCreatingInvalidConcentrations() {
    var p = new WaterInventory();
    double s = p.survey(.99, 1, 0, 0, 1);
    s = p.exchange(s, 1e9, 0, 0, .5, false, 27);
    assertEquals(1, s, 1e-12);
    assertEquals(s, p.exchange(s, 1e9, 0, 0, .5, false, 27), 1e-12);
  }
}
