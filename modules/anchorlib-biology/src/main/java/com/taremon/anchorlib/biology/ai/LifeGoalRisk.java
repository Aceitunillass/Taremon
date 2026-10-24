package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import java.util.Set;

/** Compare the known danger of staying with the cost of leaving, without inventing remote resources. */
public final class LifeGoalRisk {
  private static final java.util.Set<String> FOOD_ACTIONS =
      Set.of(
          "FEED",
          "FILTER",
          "SEDIMENT_FILTER",
          "GRAZE",
          "DEPOSIT_FEED",
          "FILTER_PLANKTON",
          "SUCTION_FEED",
          "MICRO_FEED",
          "LUNGE_FEED",
          "HUNT",
          "SCAVENGE",
          "VENTRAL_FEED",
          "GRAZE_ANEMONE",
          "GRAZE_CORAL",
          "GRAZE_POLYP",
          "GRAZE_SPONGE",
          "GRAZE_OPAL");

  private LifeGoalRisk() {}

  public static boolean nutritionCandidate(NormalizedUtility.Candidate c) {
    return c.allowed()
        && c.need() == com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE
        && (c.action().equals("FORAGE") && c.distance() == 0 || FOOD_ACTIONS.contains(c.action()))
        && c.benefit() > .2;
  }

  private static NormalizedUtility.Candidate immediate(NormalizedUtility.Candidate c, String category) {
    return new NormalizedUtility.Candidate(
        c.action(),
        c.target(),
        c.need(),
        c.benefit(),
        c.urgency(),
        c.energyCost(),
        c.risk(),
        c.distance(),
        c.handling(),
        c.switching(),
        c.allowed(),
        c.gate(),
        c.profile(),
        category,
        false,
        c.hardInterrupt(),
        c.circadianPhase(),
        c.circadianAffinity(),
        c.circadianMultiplier());
  }

  public static NormalizedUtility.Candidate adapt(
      NormalizedUtility.Candidate c, BiologicalOrganism o) {
    return adapt(c, o, false);
  }

  public static NormalizedUtility.Candidate adapt(
      NormalizedUtility.Candidate c, BiologicalOrganism o, boolean foodAvailable) {
    if (c.action().equals("EXPLORE") && !c.hardInterrupt()) {
      double search =
          foodAvailable
              ? .70 * (1 - .50 * NeedCurves.feed(o.hungerScore()))
              : .75 + .10 * NeedCurves.forage(o.hungerScore());
      double urgency = Math.max(.12, search * (.50 + .50 * o.energyScore()));
      c =
          new NormalizedUtility.Candidate(
              c.action(),
              c.target(),
              c.need(),
              c.benefit(),
              urgency,
              c.energyCost(),
              c.risk(),
              c.distance(),
              c.handling(),
              c.switching(),
              c.allowed(),
              c.gate(),
              c.profile(),
              "INFORMATION_GATHERING",
              true,
              false,
              c.circadianPhase(),
              c.circadianAffinity(),
              c.circadianMultiplier());
    }
    if (c.allowed() && c.action().equals("DRINK") && o.waterRequirement().needsDrinking()
        && o.hydrationState() != null && o.hydrationState().water <= .2
        && o.threatScore() < .7 && o.physiologicalActionInterrupt().isEmpty())
      return immediate(c, "IMMEDIATE_HYDRATION");
    var habitat = o.biologicalSuitability();
    var adapted =
        environmental(
            adapt(
                c,
                o.hungerScore(),
                o.energyScore(),
                o.healthScore(),
                o.biologicalSnapshot().habitat(),
                o.threatScore(),
                o.physiologicalActionInterrupt(),
                foodAvailable),
            habitat);
    boolean gated =
        habitat.has("hardGate")
            && habitat.get("hardGate").isJsonPrimitive()
            && !habitat.get("hardGate").getAsString().isEmpty();
    return foodAvailable
            && o.hungerScore() >= .8
            && o.threatScore() < .7
            && o.physiologicalActionInterrupt().isEmpty()
            && !gated
            && nutritionCandidate(c)
        ? immediate(adapted, "IMMEDIATE_NUTRITION")
        : adapted;
  }

  /** Availability means a real permitted sensory candidate, never knowledge of remote pools. */
  public static boolean foodAvailable(java.util.List<NormalizedUtility.Candidate> candidates) {
    return candidates.stream()
        .anyMatch(
            c ->
                c.allowed()
                    && c.need() == com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE
                    && (c.action().equals("FORAGE") && c.distance() == 0
                        || FOOD_ACTIONS.contains(c.action()))
                    && c.benefit() > .2);
  }

  public static NormalizedUtility.Candidate adapt(
      NormalizedUtility.Candidate c,
      double hunger,
      double energy,
      double health,
      double habitat,
      double threat,
      String interruption) {
    return adapt(c, hunger, energy, health, habitat, threat, interruption, false);
  }

  public static NormalizedUtility.Candidate adapt(
      NormalizedUtility.Candidate c,
      double hunger,
      double energy,
      double health,
      double habitat,
      double threat,
      String interruption,
      boolean foodAvailable) {
    boolean moves =
        Set.of(
                "EXPLORE",
                "HABITAT",
                "IMPROVE_HABITAT",
                "SEEK_HABITAT",
                "SEEK_MATE",
                "FORAGE",
                "SEARCH_WATER")
            .contains(c.action());
    boolean immediate =
        hunger >= .90 && !foodAvailable || !interruption.isEmpty() || health < .3 && habitat < .15;
    double risk = c.risk();
    if (c.need() == com.taremon.anchorlib.biology.genetics.Genome17.Primary.REPRODUCTION || moves)
      risk = Math.max(risk, threat * .65);
    if (moves
        && c.need() != com.taremon.anchorlib.biology.genetics.Genome17.Primary.REPRODUCTION
        && immediate
        && energy > .08) return c.risk(risk * .4).survivalTransit();
    return c.risk(risk);
  }

  /** Current sensory factors create a reason to relocate even when food masks total suitability.
   * This is a continuous need modifier; physical gates and action commitment remain intact. */
  public static NormalizedUtility.Candidate environmental(
      NormalizedUtility.Candidate c, com.google.gson.JsonObject habitat) {
    if (c.need() != com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENVIRONMENT
        || c.hardInterrupt()
        || !Set.of("HABITAT", "SEEK_WATER", "SEEK_MOISTURE").contains(c.action())
        || c.category().equals("SURVIVAL_TRANSIT")
        || !habitat.has("factors")
        || !habitat.get("factors").isJsonObject()) return c;
    double pressure = 0;
    var f = habitat.getAsJsonObject("factors");
    for (String name :
        Set.of("temperature", "depth", "depthLight", "light", "salinity", "moisture", "oxygen")) {
      if (!f.has(name) || !f.get(name).isJsonPrimitive()) continue;
      try {
        double value = f.get(name).getAsDouble();
        if (Double.isFinite(value))
          pressure = Math.max(pressure, 1 - Math.max(0, Math.min(1, value)));
      } catch (RuntimeException ignored) {
      }
    }
    if (pressure <= .5) return c;
    double urgency = Math.max(c.urgency(), .5 + .5 * pressure);
    return new NormalizedUtility.Candidate(
        c.action(),
        c.target(),
        c.need(),
        c.benefit(),
        urgency,
        c.energyCost(),
        c.risk(),
        c.distance(),
        c.handling(),
        c.switching(),
        c.allowed(),
        c.gate(),
        c.profile(),
        "ENVIRONMENTAL_NEED",
        false,
        c.hardInterrupt(),
        c.circadianPhase(),
        c.circadianAffinity(),
        c.circadianMultiplier());
  }
}
