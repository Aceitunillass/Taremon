package com.taremon.anchorlib.biology.inspection;

import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.inspection.protocol.*;
import com.google.gson.*;
import java.util.*;

public final class PopulationGeneticsInspectorProvider {
  public static InspectorProtocol.Document genome(UUID id, PopulationGenetics g, int page) {
    var rows = InspectorPages.of(g.inspectionCohorts(), page, 16);
    var out = new JsonObject();
    var pop = new JsonObject();
    pop.addProperty("representation", "aggregate cohorts; no individual entity per plankter");
    var a = new JsonArray();
    var composition = new JsonArray();
    for (var c : rows.rows()) {
      var row = new JsonObject();
      row.addProperty("fraction", c.fraction());
      row.add(
          "genomeCompact",
          GenomeInspectorCodec.compact(c.genome(), EnumSet.allOf(Genome17.Locus.class)));
      a.add(row);
      var v = new JsonObject();
      v.addProperty("variant", c.genome().phenotype().toString());
      v.addProperty("fraction", c.fraction());
      composition.add(v);
    }
    pop.add("cohorts", a);
    pop.add("composition", composition);
    out.add("populationGenetics", pop);
    return InspectorProtocol.document(
        id, "genome", page, g.inspectionRevision(), rows.hasNext(), out);
  }

  public static InspectorProtocol.Document utility(
      UUID id, PopulationGenetics g, int page, long now) {
    var rows = InspectorPages.of(g.inspectionDecision().evaluations(), page, 16);
    var list = new ArrayList<InspectorProtocol.Value>();
    for (var e : rows.rows()) {
      var json = e.trace().deepCopy();
      json.remove("gate");
      json.remove("rejection");
      json.addProperty("gateCode", e.candidate().allowed() ? "ALLOWED" : "PHYSICAL_GATE");
      json.addProperty("rejectionCode", e.eligible() ? "ELIGIBLE" : "UTILITY_POLICY");
      var fields = new LinkedHashMap<>(InspectorProtocol.fields(json).values());
      fields.put(
          "target",
          new InspectorProtocol.Target(
              com.taremon.anchorlib.ai.TargetKey.parse(e.candidate().target())));
      list.add(new InspectorProtocol.Fields(fields));
    }
    return new InspectorProtocol.Document(
        id,
        "utility",
        page,
        now / 20,
        rows.hasNext(),
        false,
        "",
        new InspectorProtocol.Fields(
            Map.of("utilityCandidates", new InspectorProtocol.Items(list))),
        Map.of());
  }

  private PopulationGeneticsInspectorProvider() {}
}
