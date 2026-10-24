package com.taremon.shores.ecology;

import com.taremon.anchorlib.biology.reproduction.AnimalReproduction;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Wip12ReproductionTest {
  @Test
  void lifeStageAndPaidReservesAreRequiredWithoutReintroducingOldStatGates() {
    var reproduction = new AnimalReproduction();
    var female = new AnimalLifeHistory(false, 0);
    // Current contract: adult females require >= 0.8 reserves, males >= 0.2.
    assertFalse(reproduction.ready(3000, female, .1, 1, 1, 0, .20, 1));
    assertFalse(reproduction.ready(3000, female, .1, 1, 1, 0, .79, 1));
    assertTrue(reproduction.ready(3000, female, .1, 1, 1, 0, .8, 1));
    // Environment/continuous needs remain utility inputs, not hard readiness gates.
    assertTrue(reproduction.ready(3000, female, .45, .55, .65, .25, 1, .199));
    var male = new AnimalLifeHistory(false, 1);
    assertFalse(reproduction.ready(3000, male, .1, 1, 1, 0, .199, 1));
    assertTrue(reproduction.ready(3000, male, .1, 1, 1, 0, .2, 1));
    // Neither sex can reproduce in the juvenile life stage.
    female.newborn();
    assertFalse(reproduction.ready(3000, female, 0, 1, 1, 0, 100, 1));
    male.newborn();
    assertFalse(reproduction.ready(3000, male, 0, 1, 1, 0, 100, 1));
  }
}
