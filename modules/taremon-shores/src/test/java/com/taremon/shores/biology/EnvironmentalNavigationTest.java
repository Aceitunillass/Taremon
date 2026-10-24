package com.taremon.shores.biology;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;

class EnvironmentalNavigationTest {
  private HabitatProfiles.Inputs in(double celsius, double metres, double salt) {
    return new HabitatProfiles.Inputs(
        true, (celsius + 2) / 42, 1, .4, salt / 70, .8, -1L, 0, 0, 0, 0, 0, .5, 0, 0, metres);
  }

  @Test
  void starvationDoesNotMaskTemperatureDepthOrSalinity() {
    var g = GeneticProfile.of(Genome17.baseline());
    var m = ShoreMorph.TURBAN_SNAIL;
    var ideal = HabitatProfiles.evaluate(m, HabitatProfiles.Context.ADULT, in(19, 12, 35), g);
    assertEquals(0, ideal.score());
    for (var other : List.of(in(39, 12, 35), in(19, 250, 35), in(19, 12, 65)))
      assertTrue(
          HabitatSeeking.navigation(ideal)
              > HabitatSeeking.navigation(
                  HabitatProfiles.evaluate(m, HabitatProfiles.Context.ADULT, other, g)));
  }

  @Test
  void everyNewMorphRespondsToItsTemperatureAndDepth() {
    var g = GeneticProfile.of(Genome17.baseline());
    for (var m : FaunaMorph.values()) {
      var p = EnvironmentalNiche.of(m.name());
      double t = (p.temperatureC().preferredLow() + p.temperatureC().preferredHigh()) / 2,
          d =
              Math.max(
                  p.depthMetres().preferredLow(), Math.min(60, p.depthMetres().preferredHigh()));
      var ideal = FaunaHabitat.evaluate(m, HabitatProfiles.Context.ADULT, in(t, d, 35), g);
      assertTrue(
          HabitatSeeking.navigation(ideal)
              > HabitatSeeking.navigation(
                  FaunaHabitat.evaluate(m, HabitatProfiles.Context.ADULT, in(40, d, 35), g)),
          m.name() + " temperature");
      assertTrue(
          HabitatSeeking.navigation(ideal)
              > HabitatSeeking.navigation(
                  FaunaHabitat.evaluate(
                      m,
                      HabitatProfiles.Context.ADULT,
                      in(t, p.depthMetres().maximum() * 2 + 1, 35),
                      g)),
          m.name() + " depth");
    }
  }

  @Test
  void unknownAndHardUnavailableAreNotInventedHabitat() {
    assertEquals(
        0,
        HabitatSeeking.navigation(
            new HabitatProfiles.Result(0, "unavailable", "not sampled", Map.of())));
  }
}
