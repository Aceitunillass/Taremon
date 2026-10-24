package com.taremon.anchorlib.environmentmodule.ocean;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SourceBalance061Test {
  @Test
  void sourceReachesLocalMarineRangeWithinOneDayWithoutOvershootingItsTarget() {
    var w = new WaterInventory();
    double s = w.survey(0, 27, 0, 0, 1);
    for (int t = 0; t < 5600; t += 20) s = w.exchange(s, 20, 0, 0, .5, false, 1, .003, .52);
    assertEquals(.52, s, 1e-10);
    assertEquals(s * w.volume, w.importedSalt, 1e-10);
    assertEquals(s, w.exchange(s, 5600, 0, 0, .5, false, 1, .003, .52), 1e-10);
  }

  @Test
  void sourceTargetNeverFreshensBrineAndContactStillRequired() {
    var w = new WaterInventory();
    double s = w.survey(.8, 27, 0, 0, 1);
    assertEquals(.8, w.exchange(s, 5600, 0, 0, .5, false, 1, .003, .52), 1e-12);
    var dry = new WaterInventory();
    s = dry.survey(0, 27, 0, 0, 1);
    assertEquals(0, dry.exchange(s, 5600, 0, 0, .5, false, 0, .003, .52));
    assertEquals(0, dry.importedSalt);
  }
}
