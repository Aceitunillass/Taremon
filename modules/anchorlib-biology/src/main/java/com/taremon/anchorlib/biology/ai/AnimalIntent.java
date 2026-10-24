package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;

/** Morph-valid action competition; execution remains in the physical species controllers. */
public final class AnimalIntent {
  private AnimalIntent() {}

  public record Needs(
      double hunger,
      double energy,
      double condition,
      double threat,
      double habitat,
      boolean feed,
      boolean hunt,
      boolean reproduce,
      boolean shell,
      boolean family,
      boolean mobile) {}

  public static NormalizedUtility.Decision choose(Needs n, GeneticProfile genes, String incumbent) {
    return NormalizedUtility.choose(candidates(n), genes, incumbent, "");
  }

  public static List<NormalizedUtility.Candidate> candidates(Needs n) {
    var candidates = new ArrayList<NormalizedUtility.Candidate>();
    candidates.add(
        c(
            "SAFE",
            Genome17.Primary.SAFETY,
            1,
            NeedCurves.safety(n.threat, .5),
            0,
            0,
            0,
            n.threat > .2,
            "perceived threat needs a physical memory"));
    candidates.add(
        c(
            "REST",
            Genome17.Primary.ENERGY,
            1,
            NeedCurves.rest(n.energy),
            0,
            n.threat,
            .0,
            true,
            ""));
    candidates.add(
        c(
            "FEED",
            Genome17.Primary.RESOURCE,
            1,
            NeedCurves.feed(n.hunger),
            .1,
            NeedCurves.safety(n.threat, .5),
            .1,
            n.feed && n.energy > .1,
            "local real food, handling energy, cached habitat"));
    candidates.add(
        c(
            "HUNT",
            Genome17.Primary.RESOURCE,
            1,
            NeedCurves.feed(n.hunger),
            .2,
            n.threat,
            .2,
            n.hunt && n.energy > .2,
            "visible loaded prey, physical access and energy"));
    candidates.add(
        c(
            "REPRODUCE",
            Genome17.Primary.REPRODUCTION,
            .9,
            .75,
            .15,
            n.threat,
            .1,
            n.reproduce,
            "adult role, reserves, physiology, cooldown and eligible mate/brood"));
    candidates.add(
        c(
            "SHELL",
            Genome17.Primary.SAFETY,
            1,
            .95,
            .15,
            n.threat,
            .15,
            n.shell && n.energy > .15,
            "real fitting unoccupied shell and physical inspection"));
    candidates.add(
        c(
            "FAMILY",
            Genome17.Primary.SAFETY,
            1,
            .85,
            .1,
            NeedCurves.safety(n.threat, .5),
            .1,
            n.family,
            "dependent young or maternal brood"));
    candidates.add(
        c(
            "HABITAT",
            Genome17.Primary.ENVIRONMENT,
            1,
            NeedCurves.habitat(n.habitat),
            .2,
            n.threat,
            .15,
            n.mobile && n.habitat < .5 && n.energy > .25,
            "loaded physical destination needed; hard habitat gates remain"));
    candidates.add(
        c(
            "RECOVER",
            Genome17.Primary.CONDITION,
            .8,
            NeedCurves.health(n.condition),
            0,
            n.threat,
            0,
            true,
            ""));
    return List.copyOf(candidates);
  }

  private static NormalizedUtility.Candidate c(
      String action,
      Genome17.Primary need,
      double benefit,
      double urgency,
      double cost,
      double risk,
      double handling,
      boolean allowed,
      String gate) {
    return new NormalizedUtility.Candidate(
        action, "", need, benefit, urgency, cost, risk, 0, handling, 0, allowed, gate);
  }
}
