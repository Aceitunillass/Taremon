package com.taremon.shores.inspection;

import com.google.gson.*;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.anchorlib.inspection.workspace.InspectableSubject;
import com.taremon.shores.biology.SessileOrganism;
import com.taremon.shores.ecology.EcosystemData;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/** Local observer snapshot. Each representation counted once; no microscopic population estimates. */
public final class EcosystemDashboard {
  public record Category(String guild, String mobility, String age) {}

  public static Category classify(Object o) {
    if (!(o instanceof Creature c)) return new Category("Unobserved", "Unobserved", "Unobserved");
    var tags = c.capabilities();
    String motion =
        tags.has(CreatureCapabilities.Tag.SESSILE)
            ? "Sessile"
            : tags.has(CreatureCapabilities.Tag.SEMI_SESSILE) ? "Semi-sessile" : "Mobile";
    String age =
        o instanceof BiologicalOrganism b
            ? (b.lifeHistoryState().stage().name().equals("BABY") ? "Young" : "Adult")
            : o instanceof SessileOrganism s
                ? (s.maturity < 1 ? "Developing colony" : "Mature colony")
                : "Not age-classified";
    return new Category(c.morph().guild().id(), motion, age);
  }

  public static boolean matches(
      ServerLevel l, EcosystemData.Anchor a, InspectableSubject s, String filter) {
    var c = classify(ShoreWorkspace.subject(l, a, s.id()));
    return filter.equals("chart:guild:" + c.guild())
        || filter.equals("chart:mobility:" + c.mobility())
        || filter.equals("chart:age:" + c.age());
  }

  public static JsonObject capture(ServerLevel l, EcosystemData.Anchor a) {
    var groups =
        List.of(
            new TreeMap<String, Integer>(),
            new TreeMap<String, Integer>(),
            new TreeMap<String, Integer>());
    int observed = 0, unknown = 0, populations = 0;
    for (var s : a.observations.subjects.living()) {
      if (s.kind() == InspectableSubject.Kind.BIOMASS_ORGANISM) {
        populations++;
        continue;
      }
      var c = classify(ShoreWorkspace.subject(l, a, s.id()));
      groups.get(0).merge(c.guild(), 1, Integer::sum);
      groups.get(1).merge(c.mobility(), 1, Integer::sum);
      groups.get(2).merge(c.age(), 1, Integer::sum);
      if (c.guild().equals("Unobserved")) unknown++;
      else observed++;
    }
    var out = new JsonObject();
    out.addProperty("observed", observed);
    out.addProperty("unobserved", unknown);
    out.addProperty("cellPopulations", populations);
    var charts = new JsonArray();
    String[] titles = {"Guild balance", "Ways of living", "Life stages"},
        ids = {"guild", "mobility", "age"};
    for (int i = 0; i < 3; i++) {
      var chart = new JsonObject();
      chart.addProperty("title", titles[i]);
      var slices = new JsonArray();
      final int axis = i;
      groups.get(i).entrySet().stream()
          .sorted(
              Map.Entry.<String, Integer>comparingByValue()
                  .reversed()
                  .thenComparing(Map.Entry.comparingByKey()))
          .forEach(
              e -> {
                var row = new JsonObject();
                String key = e.getKey();
                row.addProperty(
                    "label",
                    key.contains(":")
                        ? com.taremon.anchorlib.biology.inspection.MindProvider.human(
                            key.substring(key.indexOf(':') + 1))
                        : key);
                row.addProperty("count", e.getValue());
                row.addProperty("filter", "chart:" + ids[axis] + ":" + key);
                slices.add(row);
              });
      chart.add("slices", slices);
      charts.add(chart);
    }
    out.add("charts", charts);
    return out;
  }

  private EcosystemDashboard() {}
}
