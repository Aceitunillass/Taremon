package com.taremon.shores.biology;

import com.taremon.shores.ecology.ShoreMorph;
import com.taremon.anchorlib.environmentmodule.sky.SolarClimate.*;
import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import java.util.*;

/** Scalar benefit modifiers on existing candidates; never changes physical gates or interrupts. */
public final class CircadianProfiles {
  private static final Map<ShoreMorph, Map<String, double[]>> TABLE =
      new EnumMap<>(ShoreMorph.class);

  static {
    TABLE.put(
        ShoreMorph.CLAM,
        Map.ofEntries(
            Map.entry("REST", new double[] {0.95, 1.1, 0.9, 0.85}),
            Map.entry("RECOVER", new double[] {1, 1.05, 0.95, 0.95}),
            Map.entry("FILTER", new double[] {1.05, 0.9, 1.15, 1.2}),
            Map.entry("FORAGE", new double[] {1, 0.9, 1.05, 1.05}),
            Map.entry("EXPLORE", new double[] {1, 0.9, 1.05, 1.05}),
            Map.entry("SOCIAL", new double[] {1, 0.95, 1.05, 1}),
            Map.entry("COURT", new double[] {1, 0.95, 1.05, 1.05})));
    TABLE.put(
        ShoreMorph.MUSSEL,
        Map.ofEntries(
            Map.entry("REST", new double[] {0.95, 1.15, 0.85, 0.8}),
            Map.entry("RECOVER", new double[] {1, 1.05, 0.95, 0.95}),
            Map.entry("FILTER", new double[] {1.05, 0.85, 1.2, 1.3})));
    TABLE.put(
        ShoreMorph.OYSTER,
        Map.ofEntries(
            Map.entry("REST", new double[] {0.95, 1.05, 0.95, 0.9}),
            Map.entry("RECOVER", new double[] {1, 1.05, 1, 1}),
            Map.entry("FILTER", new double[] {1.05, 0.95, 1.1, 1.15})));
    TABLE.put(
        ShoreMorph.URCHIN,
        Map.ofEntries(
            Map.entry("REST", new double[] {0.9, 1.2, 0.75, 0.85}),
            Map.entry("FILTER", new double[] {1.1, 0.85, 1.2, 1.15}),
            Map.entry("FORAGE", new double[] {1.15, 0.8, 1.3, 1.2}),
            Map.entry("EXPLORE", new double[] {1.1, 0.8, 1.25, 1.15})));
    TABLE.put(
        ShoreMorph.RAZOR_LIMPET,
        Map.ofEntries(
            Map.entry("REST", new double[] {0.95, 1.05, 0.95, 0.95}),
            Map.entry("FILTER", new double[] {1.05, 0.95, 1.1, 1.1})));
    TABLE.put(
        ShoreMorph.TURBAN_SNAIL,
        Map.ofEntries(
            Map.entry("REST", new double[] {0.95, 1.25, 0.75, 0.7}),
            Map.entry("FEED", new double[] {1.1, 0.75, 1.3, 1.35}),
            Map.entry("FORAGE", new double[] {1.05, 0.75, 1.25, 1.3}),
            Map.entry("EXPLORE", new double[] {1, 0.75, 1.2, 1.2}),
            Map.entry("SOCIAL", new double[] {1, 0.95, 1.05, 1.05})));
    TABLE.put(
        ShoreMorph.MUREX,
        Map.ofEntries(
            Map.entry("REST", new double[] {0.95, 1.3, 0.75, 0.7}),
            Map.entry("HUNT", new double[] {1.1, 0.7, 1.3, 1.4}),
            Map.entry("FORAGE", new double[] {1.05, 0.75, 1.25, 1.3}),
            Map.entry("EXPLORE", new double[] {1, 0.7, 1.2, 1.2})));
    TABLE.put(
        ShoreMorph.HERMIT_CRAB,
        Map.ofEntries(
            Map.entry("REST", new double[] {0.95, 1.15, 0.8, 0.85}),
            Map.entry("FEED", new double[] {1.05, 0.9, 1.2, 1.2}),
            Map.entry("FORAGE", new double[] {1.05, 0.9, 1.2, 1.2}),
            Map.entry("EXPLORE", new double[] {1.05, 0.85, 1.25, 1.15}),
            Map.entry("SHELL_SEARCH", new double[] {1.05, 0.9, 1.2, 1.15}),
            Map.entry("SOCIAL", new double[] {1, 0.95, 1.1, 1.05})));
    TABLE.put(
        ShoreMorph.CHONKY_SHRIMP,
        Map.ofEntries(
            Map.entry("REST", new double[] {1.1, 1.35, 0.75, 0.65}),
            Map.entry("RECOVER", new double[] {1.05, 1.1, 0.95, 0.95}),
            Map.entry("FEED", new double[] {0.95, 0.8, 1.2, 1.25}),
            Map.entry("HUNT", new double[] {0.95, 0.7, 1.25, 1.4}),
            Map.entry("FORAGE", new double[] {0.95, 0.8, 1.2, 1.25}),
            Map.entry("EXPLORE", new double[] {0.9, 0.7, 1.3, 1.3}),
            Map.entry("PLAY", new double[] {0.9, 0.85, 1.15, 1.2}),
            Map.entry("SOCIAL", new double[] {1, 0.9, 1.15, 1.15}),
            Map.entry("TERRITORY", new double[] {0.95, 0.85, 1.1, 1.1})));
    TABLE.put(ShoreMorph.MANTIS_SHRIMP, TABLE.get(ShoreMorph.HERMIT_CRAB));
    TABLE.put(ShoreMorph.PRAWN, TABLE.get(ShoreMorph.TURBAN_SNAIL));
    TABLE.put(ShoreMorph.CRAYFISH, TABLE.get(ShoreMorph.CHONKY_SHRIMP));
    TABLE.put(ShoreMorph.SEA_SLUG, TABLE.get(ShoreMorph.TURBAN_SNAIL));
  }

  public static CircadianAffinity affinity(ShoreMorph morph) {
    return switch (morph) {
      case MUSSEL, TURBAN_SNAIL, SEA_SLUG, MUREX, CHONKY_SHRIMP, PRAWN, CRAYFISH ->
          CircadianAffinity.NOCTURNAL;
      case URCHIN, HERMIT_CRAB, MANTIS_SHRIMP -> CircadianAffinity.CREPUSCULAR;
      default -> CircadianAffinity.WEAK;
    };
  }

  private static int index(Phase phase) {
    return switch (phase) {
      case DAWN -> 0;
      case DAY -> 1;
      case DUSK -> 2;
      case NIGHT -> 3;
    };
  }

  public static double multiplier(
      ShoreMorph morph, Phase phase, NormalizedUtility.Candidate c, boolean criticalShell) {
    if (phase == null
        || c.hardInterrupt()
        || Set.of("SAFE", "FLEE", "REFUGE_HOLD", "SEEK_WATER", "DEFEND_BROOD", "DEFEND")
            .contains(c.action())) return 1;
    if (c.urgency() >= .95
        && Set.of(
                com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENERGY,
                com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
                com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY,
                com.taremon.anchorlib.biology.genetics.Genome17.Primary.CONDITION)
            .contains(c.need())) return 1;
    String action = c.action();
    if (action.equals("SHELL_BUILD") && (morph == ShoreMorph.CLAM || morph == ShoreMorph.MUSSEL)
        || action.equals("SEDIMENT_FILTER") && morph == ShoreMorph.CLAM) action = "FILTER";
    var row = TABLE.get(morph).get(action);
    double value = row == null ? 1 : row[index(phase)];
    if (Set.of("COURT", "RECEPTIVE", "SEEK_MATE", "LAY_BROOD").contains(action)
        && !(morph == ShoreMorph.CLAM && action.equals("COURT")))
      value =
          switch (affinity(morph)) {
            case NOCTURNAL -> new double[] {1, .95, 1.1, 1.05}[index(phase)];
            case CREPUSCULAR -> new double[] {1.1, .95, 1.1, 1}[index(phase)];
            case DIURNAL -> new double[] {1, 1.05, 1.05, .95}[index(phase)];
            default -> 1;
          };
    if (Set.of("SETTLEMENT", "HABITAT").contains(action))
      value = Math.max(.95, Math.min(1.05, value));
    if (action.equals("SHELL_SEARCH") && criticalShell) value = Math.max(1, value);
    return Math.max(.65, Math.min(1.4, value));
  }

  public static double readiness(Phase phase) {
    return phase == null
        ? 1
        : switch (phase) {
          case DAWN -> .7;
          case DAY -> 1;
          case DUSK -> .55;
          case NIGHT -> .1;
        };
  }

  public static double zooActivity(Phase phase) {
    return phase == null
        ? 1
        : switch (phase) {
          case DAWN -> .9;
          case DAY -> .75;
          case DUSK -> 1.2;
          case NIGHT -> 1.25;
        };
  }

  public static double restTendency(Phase phase) {
    return phase == null
        ? 1
        : switch (phase) {
          case DAWN -> 1.1;
          case DAY -> 1.2;
          case DUSK -> .8;
          case NIGHT -> .75;
        };
  }

  public static double verticalPreference(Phase phase, int fromY, int toY) {
    return phase == null
        ? 0
        : (phase == Phase.DAY || phase == Phase.DAWN ? -1 : 1) * (toY - fromY) * .08;
  }

  public static double aerialMultiplier(Phase phase, NormalizedUtility.Candidate c) {
    if (phase == null
        || c.hardInterrupt()
        || c.need() == com.taremon.anchorlib.biology.genetics.Genome17.Primary.SAFETY
        || c.urgency() >= .95
            && java.util.Set.of(
                    com.taremon.anchorlib.biology.genetics.Genome17.Primary.RESOURCE,
                    com.taremon.anchorlib.biology.genetics.Genome17.Primary.ENERGY,
                    com.taremon.anchorlib.biology.genetics.Genome17.Primary.CONDITION)
                .contains(c.need())) return 1;
    if (c.need() == com.taremon.anchorlib.biology.genetics.Genome17.Primary.REPRODUCTION)
      return phase == Phase.NIGHT ? .98 : 1.02;
    if (c.action().equals("REST")) return phase == Phase.NIGHT ? 1.25 : .9;
    return phase == Phase.NIGHT ? .8 : 1.05;
  }

  private CircadianProfiles() {}
}
