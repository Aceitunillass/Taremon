package com.taremon.shores.biology;

import com.taremon.anchorlib.environmentmodule.sky.*;
import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.environmentmodule.sky.*;
import com.taremon.shores.ecology.*;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.anchorlib.biology.inspection.MindProvider;
import com.taremon.anchorlib.environment.*;
import com.taremon.shores.environment.*;
import com.taremon.anchorlib.environmentmodule.field.*;
import com.google.gson.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import static com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase.*;

class CircadianIntegrationTest {
  static NormalizedUtility.Candidate candidate(
      String action, Genome17.Primary need, double urgency) {
    return new NormalizedUtility.Candidate(
        action, "", need, .5, urgency, .02, .03, 0, 0, 0, true, "");
  }

  static double m(
      ShoreMorph morph,
      SolarClimate.Phase phase,
      String action,
      Genome17.Primary need,
      double urgency) {
    return CircadianProfiles.multiplier(morph, phase, candidate(action, need, urgency), false);
  }

  static NormalizedUtility.Evaluation evaluate(
      ShoreMorph morph, SolarClimate.Phase phase, String action, Genome17.Primary need) {
    var c = candidate(action, need, .7);
    return NormalizedUtility.evaluate(
        c.circadian(
            phase.name(),
            CircadianProfiles.affinity(morph).name(),
            CircadianProfiles.multiplier(morph, phase, c, false)),
        GeneticProfile.of(Genome17.baseline()),
        false);
  }

  @Test
  void murexRealScoresAndTraceChangeDayNight() {
    var dayHunt = evaluate(ShoreMorph.MUREX, DAY, "HUNT", Genome17.Primary.RESOURCE);
    var nightHunt = evaluate(ShoreMorph.MUREX, NIGHT, "HUNT", Genome17.Primary.RESOURCE);
    assertTrue(dayHunt.score() < nightHunt.score());
    assertTrue(
        evaluate(ShoreMorph.MUREX, DAY, "REST", Genome17.Primary.ENERGY).score()
            > evaluate(ShoreMorph.MUREX, NIGHT, "REST", Genome17.Primary.ENERGY).score());
    assertEquals(.7, dayHunt.trace().get("circadianMultiplier").getAsDouble());
    assertEquals(.5, dayHunt.trace().get("preCircadianBenefit").getAsDouble());
    assertEquals(.35, dayHunt.trace().get("postCircadianBenefit").getAsDouble(), 1e-9);
    assertEquals(dayHunt.score(), dayHunt.trace().get("finalScore").getAsDouble());
  }

  @Test
  void murexPhenotypesShareOneMorphProfile() {
    assertEquals(5, com.taremon.shores.genetics.PhenotypeCatalog.MUREX.size());
    for (String shell : com.taremon.shores.genetics.PhenotypeCatalog.MUREX) {
      assertFalse(shell.isEmpty());
      assertEquals(
          SolarClimate.CircadianAffinity.NOCTURNAL, CircadianProfiles.affinity(ShoreMorph.MUREX));
      assertEquals(1.4, m(ShoreMorph.MUREX, NIGHT, "HUNT", Genome17.Primary.RESOURCE, .7));
    }
  }

  @Test
  void crisesAndEmergencyActionsRemainNeutral() {
    for (var morph : ShoreMorph.values())
      for (var phase : SolarClimate.Phase.values()) {
        assertEquals(1, m(morph, phase, "REST", Genome17.Primary.ENERGY, .95));
        assertEquals(1, m(morph, phase, "HUNT", Genome17.Primary.RESOURCE, .95));
        for (String action : List.of("SAFE", "FLEE", "REFUGE_HOLD", "SEEK_WATER", "DEFEND_BROOD"))
          assertEquals(1, m(morph, phase, action, Genome17.Primary.SAFETY, .5));
        assertEquals(
            1,
            CircadianProfiles.multiplier(
                morph,
                phase,
                candidate("REST", Genome17.Primary.ENERGY, .4).interrupt(true),
                false));
      }
  }

  @Test
  void musselAndChonkyHaveExactBiases() {
    assertEquals(.85, m(ShoreMorph.MUSSEL, DAY, "FILTER", Genome17.Primary.RESOURCE, .5));
    assertEquals(1.3, m(ShoreMorph.MUSSEL, NIGHT, "FILTER", Genome17.Primary.RESOURCE, .5));
    assertEquals(1.35, m(ShoreMorph.CHONKY_SHRIMP, DAY, "REST", Genome17.Primary.ENERGY, .5));
    assertEquals(1.4, m(ShoreMorph.CHONKY_SHRIMP, NIGHT, "HUNT", Genome17.Primary.RESOURCE, .5));
    assertEquals(
        1.3, m(ShoreMorph.CHONKY_SHRIMP, NIGHT, "EXPLORE", Genome17.Primary.ENVIRONMENT, .5));
  }

  @Test
  void criticalShellCannotBePenalized() {
    var c = candidate("SHELL_SEARCH", Genome17.Primary.SAFETY, .7);
    assertEquals(.9, CircadianProfiles.multiplier(ShoreMorph.HERMIT_CRAB, DAY, c, false));
    assertEquals(1, CircadianProfiles.multiplier(ShoreMorph.HERMIT_CRAB, DAY, c, true));
  }

  @Test
  void recoverGateRemainsPhysicalAndIndependent() {
    var c =
        candidate("RECOVER", Genome17.Primary.CONDITION, .7)
            .gate(false, "actual reserve required")
            .circadian("DAY", "NOCTURNAL", 1.1);
    var e = NormalizedUtility.evaluate(c, GeneticProfile.of(Genome17.baseline()), false);
    assertFalse(e.eligible());
    assertEquals(0, e.score());
    assertFalse(c.allowed());
  }

  @Test
  void reproductionHabitatAndNoSunRemainMild() {
    for (var morph : ShoreMorph.values())
      for (var phase : SolarClimate.Phase.values()) {
        for (String action : List.of("COURT", "RECEPTIVE", "SEEK_MATE", "LAY_BROOD")) {
          double v = m(morph, phase, action, Genome17.Primary.REPRODUCTION, .5);
          assertTrue(v >= .95 && v <= 1.1);
        }
        assertTrue(
            Math.abs(m(morph, phase, "HABITAT", Genome17.Primary.ENVIRONMENT, .6) - 1) <= .05);
        assertEquals(1, m(morph, null, "REST", Genome17.Primary.ENERGY, .5));
      }
  }

  @Test
  void candidateCopyOperationsRetainTraceMetadata() {
    var c =
        candidate("HUNT", Genome17.Primary.RESOURCE, .7)
            .circadian("NIGHT", "NOCTURNAL", 1.4)
            .gate(true, "")
            .ambient(false)
            .target("", 0, 0)
            .switching(.1)
            .interrupt(false);
    assertEquals(1.4, c.circadianMultiplier());
    assertEquals("NIGHT", c.circadianPhase());
  }

  @Test
  void mindUsesExistingFinalScoreAndCircadianContribution() {
    var e = evaluate(ShoreMorph.MUREX, NIGHT, "HUNT", Genome17.Primary.RESOURCE);
    var decision = new NormalizedUtility.Decision(e, List.of(e));
    var b =
        (BiologicalOrganism)
            java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class[] {BiologicalOrganism.class},
                (proxy, method, args) ->
                    switch (method.getName()) {
                      case "decisionState" -> new BiologicalDecisionState();
                      case "ecologicalTime" -> 0.;
                      case "capabilities" ->
                          CreatureCapabilities.of(CreatureCapabilities.Tag.CRAWL);
                      case "hydrationState" -> null;
                      case "biologicalDecision" -> decision;
                      case "biologicalSuitability" -> new JsonObject();
                      case "biologicalAction" -> "HUNT";
                      case "biologicalTarget" -> "";
                      case "hungerScore", "energyScore", "happinessScore", "threatScore" -> .5;
                      default -> throw new UnsupportedOperationException(method.getName());
                    });
    var view = MindProvider.snapshot(b, s -> s);
    assertEquals("NIGHT", view.getAsJsonObject("influences").get("Circadian Phase").getAsString());
    var row = view.getAsJsonArray("options").get(0).getAsJsonObject();
    assertEquals(e.score(), row.get("score").getAsDouble());
    assertTrue(row.get("label").getAsString().contains("×1.40"));
    assertEquals(
        1.4, decision.debug().get(0).getAsJsonObject().get("circadianMultiplier").getAsDouble());
  }

  @Test
  void planktonFleeAndHysteresisIgnoreClock() {
    for (var phase : SolarClimate.Phase.values()) {
      var b = new PlanktonBehavior();
      b.circadianPhase = phase;
      b.energy = .18;
      b.advance(true, 1, true, .1, 0, 10);
      assertTrue(b.resting);
      assertEquals(PlanktonBehavior.Activity.REST, b.activity);
      b.energy = .79;
      b.advance(true, 1, true, .1, 0, 10);
      assertTrue(b.resting);
      b.energy = .9;
      b.advance(true, 1, true, .1, 0, 10);
      assertFalse(b.resting);
      b.pressure = .8;
      assertEquals(1, b.activityFactor(true));
      b.energy = .1;
      b.advance(true, 1, true, .1, 0, 10);
      assertEquals(PlanktonBehavior.Activity.FLEE, b.activity);
      assertTrue(b.mayMove());
      assertEquals(1, b.activityFactor(true));
      assertEquals(1, b.movementFactor(true));
    }
  }

  @Test
  void planktonVerticalBiasAndActivityHaveExactDirection() {
    assertEquals(.75, CircadianProfiles.zooActivity(DAY));
    assertEquals(1.25, CircadianProfiles.zooActivity(NIGHT));
    assertTrue(CircadianProfiles.verticalPreference(DAY, 0, -1) > 0);
    assertTrue(CircadianProfiles.verticalPreference(DUSK, 0, 1) > 0);
  }

  static CellResources producer() {
    var c = new CellResources(1);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.phyto = 20;
    c.abiotic = 100;
    c.oxygen = .9;
    return c;
  }

  @Test
  void darkNightRespirationConsumesOxygenAndPreservesMatter() {
    var c = producer();
    double mass = c.mass(), oxygen = c.oxygen, phyto = c.phyto;
    c.advance(100, true, 0, .5, 0, NIGHT);
    assertTrue(c.oxygen < oxygen);
    assertTrue(c.phyto < phyto);
    assertEquals(mass, c.mass(), 1e-8);
  }

  @Test
  void readinessActsOnExistingPhotosynthesis() {
    var day = producer();
    var night = producer();
    day.advance(20, true, 0, .5, 1, DAY);
    night.advance(20, true, 0, .5, 1, NIGHT);
    assertTrue(day.phyto > night.phyto);
    assertEquals(.7, CircadianProfiles.readiness(DAWN));
    assertEquals(.55, CircadianProfiles.readiness(DUSK));
    var c = producer();
    var o = new SessileOrganism(UUID.randomUUID(), 1, 0, 1, SessileOrganism.Kind.MACROALGAE);
    double mass = c.mass() + o.biomass, oxygen = c.oxygen;
    o.advance(c, 100, 0, 0, .1);
    assertEquals(mass, c.mass() + o.biomass, 1e-8);
    assertTrue(c.oxygen < oxygen);
  }

  @Test
  void debugWeatherPersistenceClampsAndReset() {
    var d = new DebugEnvironment();
    assertEquals(.05, forced(d, DebugEnvironment.WeatherOverride.CLEAR));
    assertEquals(0, d.rain(.4));
    assertEquals(.75, forced(d, DebugEnvironment.WeatherOverride.CLOUDY));
    assertEquals(0, d.rain(.4));
    assertEquals(.9, forced(d, DebugEnvironment.WeatherOverride.RAIN));
    assertEquals(.75, d.rain(0));
    d.light(1.25);
    d.temperature(.1);
    var restored = new DebugEnvironment();
    restored.load(d.save());
    assertEquals(d.weather, restored.weather);
    assertEquals(1.25, restored.lightMultiplier);
    assertEquals(.1, restored.temperatureOffset);
    restored.light(5);
    assertEquals(2, restored.lightMultiplier);
    restored.temperature(-2);
    assertEquals(-.5, restored.temperatureOffset);
    restored.reset();
    assertEquals(DebugEnvironment.WeatherOverride.AUTO, restored.weather);
    assertEquals(1, restored.lightMultiplier);
    assertEquals(0, restored.temperatureOffset);
  }

  static double forced(DebugEnvironment d, DebugEnvironment.WeatherOverride weather) {
    d.weather(weather, 0);
    return d.cloudiness(.2);
  }

  @Test
  void temperatureOffsetIsFinalAdditiveAndLightLeavesLegacyDepthIntact() {
    var grid = new MarineCellGrid(new GridScope("test", UUID.randomUUID()), 0, 0, 0);
    var sampler = new OffsetSampler();
    var env = new MarineEnvironment(grid, sampler);
    var cell = env.cell(0);
    assertEquals(.6, cell.temperature().value(), 1e-9);
    sampler.bias = .05;
    assertEquals(.6, cell.temperature().value(), 1e-9);
    sampler.solar = false;
    assertEquals(.6, cell.temperature().value(), 1e-9);
    double legacy = env.light(0, false).value();
    sampler.multiplier = 2;
    assertEquals(legacy, env.light(0, false).value());
  }

  static class OffsetSampler implements CellSampler {
    boolean solar = true;
    double bias = -.08, multiplier = 1;

    public boolean loaded(long key) {
      return true;
    }

    public CellSources scan(long key) {
      return new CellSources(0, 0, 0, 0, true);
    }

    public long worldTick() {
      return 0;
    }

    public boolean raining() {
      return false;
    }

    public boolean solarActive() {
      return solar;
    }

    public double temperatureBias() {
      return bias;
    }

    public double debugTemperatureOffset() {
      return .1;
    }

    public double debugLightMultiplier() {
      return multiplier;
    }

    public double solarOutput() {
      return .3;
    }

    public double surface(long key) {
      return 30.5;
    }
  }
}
