package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import com.taremon.anchorlib.biology.genetics.Genome17;
import java.util.*;

/** Shores species opportunities, scored by Biology's universal engine. No execution priorities. */
public final class GullIntents {
  public record Inputs(
      double hunger,
      double energy,
      double happiness,
      double health,
      double threat,
      double habitat,
      boolean drySupport,
      boolean route,
      boolean prey,
      boolean mate,
      boolean fertilized,
      boolean eggs,
      boolean young,
      boolean food,
      boolean attacker,
      boolean ambientReady,
      double novelty,
      boolean conspecific) {
    public Inputs(
        double hunger,
        double energy,
        double happiness,
        double health,
        double threat,
        double habitat,
        boolean drySupport,
        boolean route,
        boolean prey,
        boolean mate,
        boolean fertilized,
        boolean eggs,
        boolean young,
        boolean food,
        boolean attacker,
        boolean ambientReady,
        double novelty) {
      this(
          hunger,
          energy,
          happiness,
          health,
          threat,
          habitat,
          drySupport,
          route,
          prey,
          mate,
          fertilized,
          eggs,
          young,
          food,
          attacker,
          ambientReady,
          novelty,
          mate);
    }
  }

  public static List<NormalizedUtility.Candidate> candidates(Inputs n) {
    var list = new ArrayList<NormalizedUtility.Candidate>();
    add(
        list,
        "REST",
        Genome17.Primary.ENERGY,
        1,
        Math.max(.08, 1 - n.energy),
        0,
        n.threat,
        true,
        "",
        0);
    add(
        list,
        "WALK",
        Genome17.Primary.ENVIRONMENT,
        .9,
        .65 + .2 * n.novelty,
        .05,
        .05,
        n.drySupport && n.route && n.ambientReady,
        "dry local ground route and ambient cooldown",
        0);
    add(
        list,
        "PATROL",
        Genome17.Primary.ENVIRONMENT,
        1,
        .70 + .2 * (1 - n.novelty),
        .10,
        .05,
        n.route && n.energy > .30 && n.ambientReady,
        "loaded coastal destination and energy",
        .1);
    add(
        list,
        "SHORT_FLIGHT",
        Genome17.Primary.ENVIRONMENT,
        1,
        .76 + .2 * n.novelty,
        .13,
        .05,
        n.route && n.energy > .40 && n.ambientReady,
        "loaded aerial destination, flight energy and cooldown",
        .08);
    add(
        list,
        "CHANGE_PERCH",
        Genome17.Primary.ENVIRONMENT,
        .95,
        .72 + .2 * (1 - n.novelty),
        .12,
        .05,
        n.route && n.energy > .35 && n.ambientReady,
        "alternative dry support and ambient cooldown",
        .08);
    add(
        list,
        "PREEN",
        Genome17.Primary.CONDITION,
        1,
        .65 + .3 * (1 - n.happiness),
        .02,
        .03,
        n.drySupport && n.ambientReady,
        "dry support and ambient cooldown",
        0);
    add(
        list,
        "SOCIAL",
        Genome17.Primary.CONDITION,
        .95,
        .70 + .25 * (1 - n.happiness),
        .05,
        .05,
        n.conspecific && n.ambientReady,
        "visible nearby conspecific",
        .05);
    add(
        list,
        "FORAGE_SCAN",
        Genome17.Primary.RESOURCE,
        .65,
        .65 + .3 * n.hunger,
        .04,
        .05,
        n.ambientReady && !n.prey,
        "staggered local sensor ready; no accessible prey already detected",
        0);
    add(
        list,
        "HUNT",
        Genome17.Primary.RESOURCE,
        1,
        n.young ? .98 : .55 + .45 * n.hunger,
        .2,
        .1,
        n.prey && n.energy > .2,
        "accessible loaded prey and physical handling energy",
        .2);
    add(
        list,
        "COURT",
        Genome17.Primary.REPRODUCTION,
        1,
        .98,
        .15,
        n.threat,
        n.mate && !n.eggs && !n.young && !n.fertilized,
        "adult eligibility, mate, cooldown, reserves, no dependent brood",
        .1);
    add(
        list,
        "NEST",
        Genome17.Primary.REPRODUCTION,
        1,
        .98,
        .1,
        n.threat,
        n.fertilized && n.route && n.energy > .35 && n.hunger < .6,
        "paid fertilized brood and safe dry nest support",
        .1);
    add(
        list,
        "INCUBATE",
        Genome17.Primary.REPRODUCTION,
        1,
        .99,
        .05,
        n.threat,
        n.eggs && n.hunger < .65 && n.energy > .15,
        "real eggs, incubation physiology and parent energy",
        0);
    add(
        list,
        "GUARD_NEST",
        Genome17.Primary.SAFETY,
        .95,
        .85,
        .03,
        n.threat,
        n.young && !n.food && n.hunger < .55,
        "dependent offspring and no urgent feeding transfer",
        0);
    add(
        list,
        "FEED_CHICK",
        Genome17.Primary.SAFETY,
        1,
        1,
        .03,
        n.threat,
        n.young && n.food && n.energy > .15,
        "finite carried food and dependent young",
        0);
    add(
        list,
        "DEFEND",
        Genome17.Primary.SAFETY,
        1,
        1,
        .25,
        .1,
        n.attacker && n.energy > .2,
        "real recent attacker near brood",
        .1);
    add(
        list,
        "ESCAPE",
        Genome17.Primary.SAFETY,
        1,
        n.threat,
        .15,
        .05,
        n.threat > .2 && n.route,
        "real threat memory and safe route",
        .05);
    add(
        list,
        "IMPROVE_HABITAT",
        Genome17.Primary.ENVIRONMENT,
        1,
        1 - n.habitat,
        .15,
        .08,
        n.route && n.energy > .25,
        "safe alternative loaded habitat",
        .1);
    for (int i = 0; i < list.size(); i++) {
      var c = list.get(i);
      if (n.threat > .2
          && Set.of(
                  "WALK",
                  "PATROL",
                  "SHORT_FLIGHT",
                  "CHANGE_PERCH",
                  "PREEN",
                  "SOCIAL",
                  "FORAGE_SCAN",
                  "HUNT",
                  "COURT",
                  "NEST",
                  "INCUBATE",
                  "GUARD_NEST",
                  "FEED_CHICK",
                  "IMPROVE_HABITAT")
              .contains(c.action()))
        list.set(
            i,
            new NormalizedUtility.Candidate(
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
                false,
                "actual threat requires safety response"));
    }
    if (n.fertilized || n.eggs || n.young)
      for (int i = 0; i < list.size(); i++) {
        var c = list.get(i);
        if (Set.of(
                    "WALK",
                    "PATROL",
                    "SHORT_FLIGHT",
                    "CHANGE_PERCH",
                    "PREEN",
                    "SOCIAL",
                    "FORAGE_SCAN",
                    "IMPROVE_HABITAT")
                .contains(c.action())
            && !(c.action().equals("FORAGE_SCAN") && (n.hunger >= .6 || n.young)))
          list.set(
              i,
              new NormalizedUtility.Candidate(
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
                  false,
                  "paid brood/parental work pending; ambient survey yields"));
      }
    return List.copyOf(list);
  }

  public static List<NormalizedUtility.Candidate> candidates(Inputs n, String activeRoute) {
    if (activeRoute.isEmpty()) return candidates(n);
    var ambient =
        Set.of(
            "WALK",
            "PATROL",
            "SHORT_FLIGHT",
            "CHANGE_PERCH",
            "PREEN",
            "SOCIAL",
            "FORAGE_SCAN",
            "IMPROVE_HABITAT");
    return candidates(n).stream()
        .map(
            c -> {
              if (!ambient.contains(c.action())) return c;
              boolean same = c.action().equals(activeRoute);
              return new NormalizedUtility.Candidate(
                  c.action(),
                  c.target(),
                  c.need(),
                  c.benefit(),
                  c.urgency(),
                  same ? c.energyCost() * .5 : c.energyCost(),
                  c.risk(),
                  c.distance(),
                  c.handling(),
                  c.switching(),
                  same
                      && n.energy > .25
                      && n.threat <= .2
                      && (!(n.fertilized || n.eggs || n.young)
                          || same
                              && activeRoute.equals("FORAGE_SCAN")
                              && (n.hunger >= .6 || n.young)),
                  same
                      ? "continue valid multi-waypoint flight"
                      : "another ambient action waits for current route");
            })
        .toList();
  }

  private static void add(
      List<NormalizedUtility.Candidate> list,
      String action,
      Genome17.Primary need,
      double benefit,
      double urgency,
      double cost,
      double risk,
      boolean allowed,
      String gate,
      double handling) {
    list.add(
        new NormalizedUtility.Candidate(
            action, "", need, benefit, urgency, cost, risk, 0, handling, 0, allowed, gate));
  }

  private GullIntents() {}
}
