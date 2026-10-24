package com.taremon.anchorlib.biology.inspection;

import com.google.gson.*;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import java.util.*;
import java.util.function.Function;

/** Read the most recent server decision; never run sensors or score candidates for UI. */
public final class MindProvider {
  public static String human(String s) {
    if (s == null || s.isBlank()) return "None";
    String n = s.replace('_', ' ').toLowerCase(Locale.ROOT);
    return Character.toUpperCase(n.charAt(0)) + n.substring(1);
  }

  public static JsonObject snapshot(BiologicalOrganism b, Function<String, String> target) {
    var o = new JsonObject();
    var states = new JsonObject();
    states.addProperty("Hunger", b.hungerScore());
    states.addProperty("Energy", b.energyScore());
    states.addProperty("Happiness", b.happinessScore());
    states.addProperty("Threat", b.threatScore());
    var suit = b.biologicalSuitability();
    if (suit.has("score")
        && (!suit.has("limitingFactor")
            || !suit.get("limitingFactor").getAsString().equals("unavailable")))
      states.add("Habitat", suit.get("score"));
    else states.addProperty("Habitat", "Unavailable");
    if (b.hydrationState() != null && b.waterRequirement().needsDrinking())
      states.addProperty("Thirst", b.hydrationState().thirst());
    o.add("influences", states);
    o.add("learning", b.decisionState().adaptation.diagnostics((long) b.ecologicalTime()));
    var d = b.biologicalDecision();
    for (var evaluation : d.evaluations())
      if (evaluation.trace().has("circadianPhase")
          && !evaluation.trace().get("circadianPhase").getAsString().isEmpty()) {
        states.addProperty(
            "Circadian Phase", evaluation.trace().get("circadianPhase").getAsString());
        states.addProperty(
            "Circadian Affinity", evaluation.trace().get("circadianAffinity").getAsString());
        break;
      }
    var options = new JsonArray();
    for (var e :
        d.evaluations().stream()
            .sorted(Comparator.comparingDouble(NormalizedUtility.Evaluation::score).reversed())
            .limit(6)
            .toList()) {
      var row = new JsonObject();
      row.addProperty(
          "label",
          human(e.candidate().action())
              + (e.candidate().target().isBlank()
                  ? ""
                  : " · " + target.apply(e.candidate().target())));
      row.addProperty("score", Math.max(0, Math.min(1, e.score())));
      row.addProperty("need", human(e.candidate().need().name()));
      row.addProperty("selected", e == d.chosen());
      row.addProperty("available", e.eligible());
      double delta = experience(e.trace());
      if (Math.abs(delta) > .0001) {
        row.addProperty("experience", delta);
        row.addProperty(
            "biology",
            e.trace().has("baseBiologicalScore")
                ? e.trace().get("baseBiologicalScore").getAsDouble()
                : e.score() - delta);
        if (states.size() < 6) states.addProperty("Experience", delta);
      }
      if (e.trace().has("circadianMultiplier")) {
        double multiplier = e.trace().get("circadianMultiplier").getAsDouble();
        row.addProperty("circadianMultiplier", multiplier);
        if (Math.abs(multiplier - 1) > .0001)
          row.addProperty(
              "label",
              row.get("label").getAsString()
                  + String.format(java.util.Locale.ROOT, " · Circadian: ×%.2f", multiplier));
      }
      options.add(row);
    }
    o.add("options", options);
    o.addProperty(
        "selected",
        d.chosen() == null
            ? "None"
            : human(d.chosen().candidate().action())
                + (d.chosen().candidate().target().isBlank()
                    ? ""
                    : " · " + target.apply(d.chosen().candidate().target())));
    o.addProperty("execution", human(b.biologicalAction()));
    o.addProperty("target", target.apply(b.biologicalTarget()));
    var last = b.decisionState().lastOutcome;
    if (last != null) {
      var outcome = new JsonObject();
      outcome.addProperty("action", human(last.action()));
      outcome.addProperty("result", switch (last.kind()) {
        case SUCCESS -> "Completed";
        case PARTIAL_SUCCESS -> "Partly completed";
        case FAIL_ROUTE -> "Could not reach the destination; another route or target is needed";
        case FAIL_TARGET, STALE -> "The target is no longer usable";
        case FAIL_COST -> "Insufficient reserves for the action";
        case FAIL_THREAT, CANCEL_HARD_INTERRUPT -> "Interrupted by a more urgent need";
        case CANCEL_LIFECYCLE -> "Interrupted by a life stage change";
      });
      o.add("lastOutcome", outcome);
    }
    return o;
  }

  private static double experience(JsonObject trace) {
    for (String k :
        List.of(
            "adaptiveDelta", "psychDelta", "experienceDelta", "psychologyDelta", "extensionDelta"))
      if (trace.has(k)
          && trace.get(k).isJsonPrimitive()
          && trace.get(k).getAsJsonPrimitive().isNumber()) return trace.get(k).getAsDouble();
    return 0;
  }

  private MindProvider() {}
}
