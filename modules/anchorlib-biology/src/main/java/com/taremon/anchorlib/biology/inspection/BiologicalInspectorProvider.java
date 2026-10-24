package com.taremon.anchorlib.biology.inspection;

import com.google.gson.*;
import java.util.*;
import com.taremon.anchorlib.inspection.protocol.*;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;

/** UI reads cached state, never runs sensors/pathfinding/biologyDiagnostics' monolithic builder. */
public final class BiologicalInspectorProvider
    implements InspectorSectionProvider<BiologicalOrganism> {
  public Set<String> sections(BiologicalOrganism o) {
    return Set.of("biology", "genome", "utility", "movement", "reproduction", "family", "failures");
  }

  public long revision(BiologicalOrganism o, String section, long now) {
    return section.equals("genome")
        ? o.geneticState().genome().hashCode()
        : section.equals("utility")
            ? o.decisionState().decisions
            : section.equals("movement") ? now / 10 : now / 20;
  }

  public static JsonObject playerOverview(
      BiologicalOrganism b, java.util.function.Function<String, String> target) {
    var fields = new JsonObject();
    fields.addProperty("Life stage", MindProvider.human(b.lifeHistoryState().stage().name()));
    fields.addProperty("Sex", MindProvider.human(b.lifeHistoryState().sex().name()));
    fields.addProperty("Health", b.healthScore());
    fields.addProperty("Hunger", b.hungerScore());
    fields.addProperty("Energy", b.energyScore());
    fields.addProperty("Happiness", b.happinessScore());
    fields.addProperty("Current behavior", MindProvider.human(b.biologicalAction()));
    fields.addProperty("Target", target.apply(b.biologicalTarget()));
    var h = b.biologicalSuitability();
    boolean unavailable =
        !h.has("score")
            || h.has("limitingFactor")
                && h.get("limitingFactor").getAsString().equals("unavailable");
    if (unavailable)
      fields.addProperty("Habitat", "Unavailable — awaiting local environmental sample");
    else fields.add("Habitat", h.get("score"));
    if (h.has("limitingFactor"))
      fields.addProperty(
          "Habitat limiting factor", MindProvider.human(h.get("limitingFactor").getAsString()));
    if (h.has("hardGate") && !h.get("hardGate").getAsString().isBlank())
      fields.add("Habitat condition", h.get("hardGate"));
    if (b.hydrationState() != null && b.waterRequirement().needsDrinking()) {
      fields.addProperty("Water", b.hydrationState().water);
      fields.addProperty("Thirst", b.hydrationState().thirst());
    }
    fields.addProperty(
        "Reproductive state", b.reproductionState().fertilized ? "Gestating" : "Available cycle");
    return fields;
  }

  public static void playerBiology(BiologicalOrganism b, JsonObject fields) {
    var habitat = b.biologicalSuitability();
    if (habitat.has("factors"))
      for (var entry : habitat.getAsJsonObject("factors").entrySet())
        fields.add("Habitat / " + MindProvider.human(entry.getKey()), entry.getValue());
    if (b.hydrationState() != null && b.waterRequirement().needsDrinking()) {
      fields.addProperty("Water", b.hydrationState().water);
      fields.addProperty("Thirst", b.hydrationState().thirst());
      fields.addProperty(
          "Empty water exposure (simulation ticks)", b.hydrationState().exposedEmptyTicks);
    }
    fields.addProperty(
        "Age", com.taremon.anchorlib.time.SimulationCalendar.duration(b.ecologicalAge()));
    fields.addProperty("Development", b.lifeHistoryState().development());
    if (b.reproductionState().fertilized)
      fields.addProperty(
          "Internal development", Math.min(1, b.reproductionState().gestation / 600));
  }

  public static JsonObject overview(BiologicalOrganism b) {
    var o = new JsonObject();
    o.addProperty("uuid", b.ecologicalId().toString());
    o.addProperty("name", InspectorProtocol.clean(b.readableLabel(), 256));
    o.addProperty("morph", b.morph().id());
    o.addProperty("biological", true);
    o.addProperty("mobile", b.mobile());
    o.addProperty("hungerScore", b.hungerScore());
    o.addProperty("energyScore", b.energyScore());
    o.addProperty("happinessScore", b.happinessScore());
    o.addProperty("hunger", b.hungerScore() * 1000);
    o.addProperty("energy", b.energyScore() * 1000);
    o.addProperty("happiness", b.happinessScore() * 1000);
    o.addProperty("healthScore", b.healthScore());
    o.addProperty("threat", b.threatScore());
    o.addProperty("intent", b.biologicalIntent());
    o.addProperty("state", b.biologicalAction());
    o.addProperty("target", InspectorProtocol.clean(b.biologicalTarget(), 128));
    o.addProperty("movementMode", b.currentLocomotionMode().name());
    o.addProperty("ageStage", b.lifeHistoryState().stage().name());
    o.addProperty("sex", b.lifeHistoryState().sex().name());
    o.addProperty("age", b.ecologicalAge());
    o.addProperty("development", b.lifeHistoryState().development());
    o.addProperty(
        "reproduction",
        b.reproductionState().fertilized ? "FERTILIZED" : "ADULT / CYCLE AVAILABILITY");
    var suitability = b.biologicalSuitability();
    var compact = new JsonObject();
    for (String k : List.of("score", "limitingFactor", "hardGate"))
      if (suitability.has(k)) compact.add(k, suitability.get(k));
    o.add("habitatSuitability", compact);
    return o;
  }

  public InspectorProtocol.Document section(
      BiologicalOrganism b, String section, int page, long now) {
    var out = new JsonObject();
    boolean next = false;
    switch (section) {
      case "genome" ->
          out.add(
              "genomeCompact",
              GenomeInspectorCodec.compact(b.geneticState().genome(), b.expressedGenes()));
      case "biology" -> {
        out = overview(b);
        out.add("habitatSuitability", b.biologicalSuitability());
      }
      case "utility" -> {
        out.add("learning", b.decisionState().adaptation.diagnostics((long) b.ecologicalTime()));
        var rows = InspectorPages.of(b.biologicalDecision().evaluations(), page, 16);
        var list = new JsonArray();
        for (var row : rows.rows()) {
          var compact = row.trace().deepCopy();
          compact.remove("gate");
          compact.remove("rejection");
          compact.addProperty("gateCode", row.candidate().allowed() ? "ALLOWED" : "PHYSICAL_GATE");
          compact.addProperty(
              "rejectionCode",
              row.eligible()
                  ? "ELIGIBLE"
                  : row.candidate().allowed() ? "UTILITY_POLICY" : "PHYSICAL_GATE");
          list.add(compact);
        }
        out.add("utilityCandidates", list);
        out.addProperty("total", rows.total());
        out.addProperty("utilityStartThreshold", b.geneticState().profile().startThreshold());
        out.addProperty("utilityAbortThreshold", b.geneticState().profile().abortThreshold());
        out.addProperty("perceivedCostSensitivity", b.geneticState().profile().costSensitivity());
        next = rows.hasNext();
      }
      case "failures" -> {
        var rows =
            InspectorPages.of(
                new ArrayList<>(b.decisionState().failures.entries().entrySet()), page, 16);
        var list = new JsonArray();
        for (var entry : rows.rows()) {
          var r = new JsonObject();
          r.addProperty("target", entry.getKey().encoded());
          r.addProperty("count", entry.getValue().count());
          r.addProperty("until", entry.getValue().until());
          r.addProperty("reason", entry.getValue().reason());
          list.add(r);
        }
        out.add("failedTargets", list);
        next = rows.hasNext();
      }
      case "movement" -> out.add("movementDiagnostics", b.movementDiagnostics());
      case "reproduction" -> {
        var r = b.reproductionState();
        out.addProperty("reproduction", r.fertilized ? "FERTILIZED" : "ADULT / CYCLE AVAILABILITY");
        out.addProperty("gestation", r.gestation);
        out.addProperty("brood", Objects.toString(r.brood, "none"));
        out.addProperty("broodReservedMass", r.reservedMass);
        out.addProperty(
            "reproductiveCooldown", Math.max(0, r.cooldownUntil - (long) b.ecologicalTime()));
      }
      case "family" -> {
        var f = b.biologicalSnapshot().familyState();
        out.addProperty("family", Objects.toString(f, "none"));
      }
      default -> {
        return InspectorProtocol.error(
            InspectorProtocol.document(b.ecologicalId(), section, page, 0, false, out),
            "UNKNOWN_SECTION");
      }
    }
    var doc =
        InspectorProtocol.document(
            b.ecologicalId(), section, page, revision(b, section, now), next, out);
    // Encode targets as tagged UUID / packed block / cell / bounded semantic ID, never a long
    // diagnostic String.
    if (section.equals("utility") || section.equals("failures")) {
      var data = new LinkedHashMap<>(doc.data().values());
      String key = section.equals("utility") ? "utilityCandidates" : "failedTargets";
      var values = (InspectorProtocol.Items) data.get(key);
      var typed = new ArrayList<InspectorProtocol.Value>();
      for (var value : values.values()) {
        var row = new LinkedHashMap<>(((InspectorProtocol.Fields) value).values());
        if (row.get("target") instanceof InspectorProtocol.Text text)
          row.put(
              "target",
              new InspectorProtocol.Target(com.taremon.anchorlib.ai.TargetKey.parse(text.value())));
        typed.add(new InspectorProtocol.Fields(row));
      }
      data.put(key, new InspectorProtocol.Items(typed));
      doc =
          new InspectorProtocol.Document(
              doc.target(),
              section,
              page,
              doc.revision(),
              next,
              false,
              "",
              new InspectorProtocol.Fields(data),
              Map.of());
    }
    return doc;
  }
}
