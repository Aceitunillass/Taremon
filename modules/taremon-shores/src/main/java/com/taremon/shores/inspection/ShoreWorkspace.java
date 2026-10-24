package com.taremon.shores.inspection;

import com.google.gson.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.inspection.*;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.anchorlib.inspection.protocol.*;
import com.taremon.anchorlib.inspection.workspace.*;
import com.taremon.anchorlib.time.SimulationCalendar;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.network.*;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;

/**
 * Concrete species providers. Core owns registry, paging, transport, time, trends, actions and UI.
 */
public final class ShoreWorkspace {
  public static final List<String> DEBUG =
      List.of(
          "debug.actions",
          "debug.ai",
          "debug.biology",
          "debug.environment",
          "debug.movement",
          "debug.network",
          "debug.rendering",
          "debug.telemetry",
          "debug.identity");

  public static Object subject(ServerLevel level, EcosystemData.Anchor a, UUID id) {
    var e = level.getEntity(id);
    if (e != null) return e;
    if (a == null) return null;
    var organism = a.biology.get(id);
    return organism != null ? organism : PlanktonColony.find(a, id);
  }

  public static Map<String, Long> revisions(
      ServerLevel l, EcosystemData.Anchor a, UUID id, boolean anchor, long now) {
    var map = new LinkedHashMap<String, Long>();
    if (anchor) {
      for (var s : List.of("overview", "individuals", "trends", "history", "weather"))
        map.put(s, now / 20);
    } else {
      Object o = subject(l, a, id);
      if (o == null) return map;
      map.put("overview", now / 10);
      if (o instanceof com.taremon.anchorlib.biology.organism.DecisionAgent)
        map.put("mind", now / 5);
      map.put("biology", now / 20);
      if (genetic(o) != null) map.put("genome", (long) genetic(o).genome().hashCode());
      map.put("history", now / 20);
      if (!relations(l, a, o).isEmpty()) map.put("relations", now / 20);
      if (o instanceof ArticulatedBody c && c.shell() != null) map.put("shell", now / 10);
    }
    for (var s : DEBUG) {
      Object o = anchor ? a : subject(l, a, id);
      if ((s.equals("debug.ai") || s.equals("debug.movement"))
          && !(o instanceof BiologicalOrganism)) continue;
      if (s.equals("debug.rendering") && !(o instanceof Entity)) continue;
      if (s.equals("debug.biology") && anchor) continue;
      map.put(s, now / 10);
    }
    return map;
  }

  public static GeneticState genetic(Object o) {
    return o instanceof BiologicalOrganism b
        ? b.geneticState()
        : o instanceof SessileOrganism s
            ? s.genetics
            : o instanceof PorousBody b ? b.genetics : null;
  }

  public static String name(EcosystemData.Anchor a, UUID id) {
    return a == null ? "Subject" : a.observations.subjects.label(id);
  }

  public static String target(EcosystemData.Anchor a, String raw) {
    if (raw == null || raw.isBlank() || raw.equals("none")) return "None";
    try {
      return name(a, UUID.fromString(raw));
    } catch (RuntimeException ignored) {
    }
    if (raw.startsWith("cell:")) return "Local habitat";
    if (raw.startsWith("block:")) return "Local destination";
    if (raw.contains("shell")) return "Shell";
    return raw.length() < 40 && !raw.matches(".*[0-9]{5,}.*")
        ? MindProvider.human(raw)
        : "Local target";
  }

  public static JsonObject overview(ServerLevel l, EcosystemData.Anchor a, UUID id) {
    Object o = subject(l, a, id);
    if (a != null && o instanceof Entity e) ShoreObservations.identify(a, e);
    var root = new JsonObject();
    root.addProperty("uuid", id.toString());
    root.addProperty(
        "name",
        a != null
            ? name(a, id)
            : o instanceof BiologicalOrganism b
                ? b.readableLabel()
                : o instanceof PorousBody b ? b.readableLabel() : ShoreObservations.type(o));
    root.addProperty("morph", ShoreObservations.type(o));
    String guideKey = com.taremon.shores.guide.GuideCatalog.key(o);
    if (!guideKey.isEmpty())
      root.add("guideEntry", com.taremon.shores.guide.GuideCatalog.reference(guideKey));
    var fields = new JsonObject();
    if (o instanceof BiologicalOrganism b) {
      fields = BiologicalInspectorProvider.playerOverview(b, t -> target(a, t));
      if (o instanceof com.taremon.shores.reef.ReefSymbiontEntity sym) {
        fields.addProperty("Population mass", sym.state.mass);
        fields.addProperty("Pigmentation", sym.state.pigment);
        fields.addProperty(
            "Symbiotic host", sym.host == null ? "None" : target(a, sym.host.toString()));
      }
      if (o instanceof com.taremon.shores.reef.ReefEchinodermEntity reef) {
        fields.addProperty("Reef branches", reef.branches().size());
        fields.addProperty("Symbiotic pigmentation", reef.pigment());
      }
      if (o instanceof ArticulatedBody c && c.morph() == ShoreMorph.SEA_SLUG) {
        fields.addProperty("Algae-derived reserve credit", c.slugPhysiology.algalCredit);
        fields.addProperty("Anemone camouflage", c.seaSlugCamouflaged());
        fields.addProperty("Organic reserve", c.metabolism.reserve);
        fields.addProperty(
            "Photosynthetic gain /t",
            c.slugPhysiology.flux.growth / Math.max(1, c.slugPhysiology.flux.ticks));
      }
      if (o instanceof ModularBody c) {
        fields.addProperty("Life form", c.cycle.mode.name());
        fields.addProperty("Polyps", c.cycle.colony.nodes.size());
        fields.addProperty("Oxygen", c.cycle.localOxygen);
        fields.addProperty(
            "Hypoxia",
            ModularFeeding.hypoxia(c.cycle.localOxygen, c.genetics.profile().oxygenTolerance()));
        fields.addProperty(
            "Physiological stress",
            com.taremon.anchorlib.stats.Normalized.score(
                c.cycle.stress,
                (a == null ? 5600 : AnimalPhysiology.day(a))
                    * AnimalPhysiology.of(c.morph().name()).anoxiaGraceDays()
                    * c.genetics.profile().resilience()));
      }
    } else if (o instanceof SessileOrganism s) {
      fields.addProperty("Health", s.health);
      fields.addProperty("Energy", s.energy);
      fields.addProperty("Happiness", s.happiness);
      fields.addProperty("Biomass", s.biomass);
      fields.addProperty("Growth", s.maturity);
      fields.addProperty(
          "Current behavior",
          a != null && a.paused() ? "Paused" : MindProvider.human(s.activity()));
      if (s.kind == SessileOrganism.Kind.CORAL) {
        fields.addProperty("Symbiont Health", s.symbiontHealth);
        fields.addProperty("Bleaching State", s.bleachingState());
      } else
        fields.addProperty(
            "Photosynthesis",
            a != null && a.paused()
                ? "Paused"
                : !s.attachmentValid
                    ? "Support lost"
                    : s.producerFlux.growth > 0
                        ? "Photosynthesizing"
                        : s.energy <= .18 ? "Resting" : "Respiration without photosynthetic gain");
    } else if (o instanceof PlanktonColony c) {
      var b = c.behavior();
      fields.addProperty("Biomass", c.mass());
      fields.addProperty("Progress", CellResources.normalize(c.mass()));
      fields.addProperty("Hunger", b.hunger);
      fields.addProperty("Energy", b.energy);
      fields.addProperty("Happiness", b.happiness);
      fields.addProperty("Current behavior", MindProvider.human(b.activity.name()));
      fields.addProperty("Representation", "Cell population");
    } else if (o instanceof PorousBody b) {
      fields.addProperty("Mode", MindProvider.human(b.cycle.mode.name()));
      fields.addProperty("Health", 1 - b.cycle.stress / 2400.);
      fields.addProperty("Hunger", b.cycleHunger() / 1000.);
      fields.addProperty("Energy", b.cycleEnergy() / 1000.);
      fields.addProperty("Happiness", b.cycleHappiness() / 1000.);
      fields.addProperty("Growth", b.stage() / 12.);
      fields.addProperty("Biomass", b.cycle.biomass);
      fields.addProperty("Host shell", b.cycle.host == null ? "None" : "Physical shell");
    }
    if (o instanceof EggClutchEntity egg) {
      fields.addProperty(
          "Life form",
          egg.getType() == com.taremon.shores.ShoreContent.FAUNA_LARVA.get()
              ? "Larvae"
              : "Egg clutch");
      fields.addProperty("Development", egg.progress());
      fields.addProperty("Eggs", egg.eggs());
      if (egg.brood != null) fields.addProperty("Biomass", egg.brood.mass);
    } else if (o instanceof CarcassEntity c) {
      fields.addProperty("State", c.skeleton() ? "Skeletal remains" : "Carcass");
      fields.addProperty(
          "Tissue remaining",
          com.taremon.anchorlib.stats.Normalized.score(c.mass(), c.initialMass()));
    } else if (o instanceof GullNestEntity n) {
      fields.addProperty("State", n.brood == null ? "Empty nest" : "Active nest");
      if (n.brood != null) {
        fields.addProperty("Eggs", n.brood.eggs - n.brood.hatched);
        fields.addProperty("Chicks", n.brood.children.size());
        fields.addProperty("Incubation", n.brood.incubation / 2400.);
      }
    } else if (o instanceof ShellEntity shell) {
      fields.addProperty("Construction", (double) shell.step() / Math.max(1, shell.total()));
      fields.addProperty(
          "Integrity",
          (double) shell.voxels.presentCount(shell.step()) / Math.max(1, shell.step()));
    }
    if (o instanceof com.taremon.shores.fauna.MetabolicBody n)
      for (var entry : n.inspectFields().entrySet()) fields.add(entry.getKey(), entry.getValue());
    if (o instanceof FlightBody g)
      for (var entry :
          g.familyColony.inspect(a == null ? l.getGameTime() : a.clock.now()).entrySet())
        fields.add(entry.getKey(), entry.getValue());
    else if (o instanceof ArticulatedBody c && c.morph().shrimp())
      for (var entry :
          c.familyColony.inspect(a == null ? l.getGameTime() : a.clock.now()).entrySet())
        fields.add(entry.getKey(), entry.getValue());
    if (o instanceof BiologicalOrganism organism
        && o instanceof net.minecraft.world.entity.Entity entity
        && a != null)
      fields.addProperty(
          "Current",
          FlowPresentation.summary(
              com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
                  entity, a.environment(l), organism.currentLocomotionMode()),
              entity.getYRot()));
    if (o instanceof com.taremon.shores.fauna.MetabolicBody) {
      fields.addProperty(
          "Handling progress",
          com.taremon.anchorlib.stats.Normalized.score(fields.get("Handling").getAsDouble(), 200));
      for (String key :
          List.of(
              "Handling",
              "Sensor passes",
              "Route travel",
              "Visited waypoints",
              "Prey target",
              "Destination",
              "Interaction")) fields.remove(key);
    }
    InspectorPresentation.normalize(fields);
    root.add("fields", fields);
    root.add("scoreFields", InspectorPresentation.scoreFields(fields));
    return root;
  }

  public static JsonObject anchorOverview(ServerLevel l, EcosystemData.Anchor a) {
    try (var operation = new IntensiveStatisticsOperation(l, a)) {
      return anchorOverviewInOperation(l, a);
    }
  }

  private static JsonObject anchorOverviewInOperation(ServerLevel l, EcosystemData.Anchor a) {
    var out = new JsonObject();
    var fields = new JsonObject();
    fields.addProperty("Scope", "Entire Anchor");
    fields.addProperty(
        "Date",
        SimulationCalendar.format(a.clock.now(), a.solar() == null ? 5600 : a.solar().dayLength()));
    fields.addProperty("Simulation", a.paused() ? "Paused" : a.clock.speed() + "×");
    fields.addProperty("Pause", a.paused());
    fields.addProperty("Simulation Speed", a.clock.speed());
    fields.addProperty("Local Sun", a.solar() == null ? "Legacy environment" : "Active");
    var climate =
        com.taremon.anchorlib.environmentmodule.EnvironmentInspection.fields(
            l,
            a,
            a.grid(l.dimension().location().toString())
                .cellAt(a.pos.getX() + .5, a.pos.getY() + .5, a.pos.getZ() + .5));
    for (var entry : climate.entrySet())
      if (!Set.of(
              "Grid work",
              "Overlay bytes sent",
              "Grid cell size",
              "Environmental work/tick",
              "Environmental sweeps",
              "thermal",
              "AirFlow",
              "FluidFlow")
          .contains(entry.getKey())) fields.add(entry.getKey(), entry.getValue());
    for (var g : List.of(ShoreGuilds.CRAB, ShoreGuilds.ECHINODERM, ShoreGuilds.SYNGNATHID)) {
      String label =
          g == ShoreGuilds.CRAB
              ? "Crab guild"
              : g == ShoreGuilds.ECHINODERM ? "Echinoderm guild" : "Syngnathid guild";
      fields.addProperty(label + " population", a.counts.getOrDefault(g, 0));
      fields.addProperty(label + " band", EcologyMath.band(g, a.counts.getOrDefault(g, 0)).name());
    }
    var metrics = ShoreObservations.metrics(l, a);
    metrics.forEach((k, v) -> fields.addProperty(k, v));
    for (String metric : List.of("Temperature", "Moisture", "Depth", "Light", "Salinity")) {
      var stats = intensive(l, a, metric);
      if (stats != null) {
        fields.addProperty(metric, stats[0]);
        fields.addProperty(metric + " minimum", stats[1]);
        fields.addProperty(metric + " maximum", stats[2]);
      }
    }
    out.add("fields", fields);
    InspectorPresentation.anchor(fields, a.biology.cells().size());
    out.add("scoreFields", InspectorPresentation.scoreFields(fields));
    out.add("dashboard", EcosystemDashboard.capture(l, a));
    out.addProperty("scope", "ENTIRE_ANCHOR");
    return out;
  }

  public static double[] intensive(ServerLevel l, EcosystemData.Anchor a, String metric) {
    return IntensiveStatisticsOperation.sample(l, a, metric, () -> intensiveUncached(l, a, metric));
  }

  private static double[] intensiveUncached(ServerLevel l, EcosystemData.Anchor a, String metric) {
    double sum = 0, min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY, n = 0;
    for (var entry : a.biology.cells().entrySet()) {
      long k = entry.getKey();
      double v = Double.NaN;
      if (metric.equals("Salinity") && entry.getValue().known && entry.getValue().aquatic)
        v = entry.getValue().salinity;
      else if (metric.equals("Salinity")) continue;
      else if (metric.equals("Depth-Light") || metric.equals("Depth")) {
        var s = a.environment(l).cachedDepth(k);
        if (s.available()) v = s.value();
      } else if (metric.equals("Light")) {
        var light = a.environment(l).cachedLight(k);
        if (light.available()) v = light.value();
      } else {
        var c = a.environment(l).cached(k);
        var s = metric.equals("Temperature") ? c.temperature() : c.moisture();
        if (s.available()) v = s.value();
      }
      if (Double.isFinite(v)) {
        sum += v;
        min = Math.min(min, v);
        max = Math.max(max, v);
        n++;
      }
    }
    return n > 0 ? new double[] {sum / n, min, max, n} : null;
  }

  public static JsonArray relations(ServerLevel l, EcosystemData.Anchor a, Object o) {
    var rows = new JsonArray();
    if (o instanceof ArticulatedBody c) {
      related(l, a, rows, "Mother", c.motherId);
      related(l, a, rows, "Father", c.fatherId);
      related(l, a, rows, "Partner", c.reproduction.mate);
    }
    if (o instanceof com.taremon.shores.fauna.MetabolicBody n) {
      related(l, a, rows, "Mother", n.motherId);
      related(l, a, rows, "Father", n.fatherId);
      related(l, a, rows, "Partner", n.reproduction.mate);
    }
    if (o instanceof FlightBody g) {
      related(l, a, rows, "Mother", g.mother);
      related(l, a, rows, "Father", g.father);
      related(l, a, rows, "Partner", g.reproduction.mate);
      var e = g.nestId == null ? null : l.getEntity(g.nestId);
      if (e instanceof GullNestEntity n && n.brood != null)
        for (var id : n.brood.children) related(l, a, rows, "Chick", id);
    }
    if (o instanceof FlightBody g)
      familyCards(rows, g.getUUID(), g.familyColony, a == null ? 0 : a.clock.now());
    if (o instanceof ArticulatedBody c && c.morph().shrimp())
      familyCards(rows, c.getUUID(), c.familyColony, a == null ? 0 : a.clock.now());
    if (o instanceof FlightBody g)
      for (var id : g.familyColony.knownMembers()) related(l, a, rows, "Family colony", id);
    if (o instanceof ArticulatedBody c && c.morph().shrimp())
      for (var id : c.familyColony.knownMembers()) related(l, a, rows, "Family colony", id);
    if (o instanceof SessileOrganism s) related(l, a, rows, "Parent", s.parentId);
    return rows;
  }

  private static void familyCards(JsonArray rows, UUID id, FamilyColonyState colony, long now) {
    if (colony.site == null) return;
    var summary = colony.inspect(now);
    for (String key : List.of("Meeting site", "Next reunion (ticks)", "Nearby family")) {
      var card = new JsonObject();
      card.addProperty("uuid", id.toString());
      card.addProperty("role", key);
      card.addProperty("name", summary.get(key).getAsString());
      card.addProperty("loaded", true);
      rows.add(card);
    }
  }

  private static void related(
      ServerLevel l, EcosystemData.Anchor a, JsonArray rows, String role, UUID id) {
    if (id == null || a == null || a.observations.subjects.get(id) == null) return;
    var row = new JsonObject();
    row.addProperty("role", role);
    row.addProperty("name", name(a, id));
    row.addProperty("uuid", id.toString());
    row.addProperty("alive", a.observations.subjects.get(id).alive());
    rows.add(row);
  }

  public static InspectorProtocol.Document section(
      ServerLevel l,
      EcosystemData.Anchor a,
      UUID id,
      boolean anchor,
      String section,
      int page,
      long now,
      String filter,
      String search,
      long window,
      List<String> series) {
    var out = new JsonObject();
    var fields = new JsonObject();
    boolean next = false;
    Object o = anchor ? a : subject(l, a, id);
    if (o == null)
      return InspectorProtocol.error(
          InspectorProtocol.document(id, section, page, now, false, out), "INVALID_TARGET");
    switch (section) {
      case "overview" -> out = anchor ? anchorOverview(l, a) : overview(l, a, id);
      case "weather" -> out = ClimateObservatory.snapshot(l, a, window, series);
      case "individuals" -> {
        var list =
            a.observations.subjects.search(filter.startsWith("chart:") ? "All" : filter, search);
        if (filter.startsWith("chart:"))
          list =
              list.stream()
                  .filter(
                      s ->
                          s.kind() != InspectableSubject.Kind.BIOMASS_ORGANISM
                              && EcosystemDashboard.matches(l, a, s, filter))
                  .toList();
        var rows = InspectorPages.of(list, page, 32);
        var cards = new JsonArray();
        for (var s : rows.rows()) {
          var row = new JsonObject();
          row.addProperty("uuid", s.id().toString());
          row.addProperty("name", s.displayId());
          if (s.kind()
              == com.taremon.anchorlib.inspection.workspace.InspectableSubject.Kind
                  .BIOMASS_ORGANISM) {
            long key =
                a.grid(l.dimension().location().toString()).layout().keyAt(s.x(), s.y(), s.z());
            row.addProperty("name", s.displayId() + " · Cell " + a.geometry.index(key));
          }
          row.addProperty("kind", s.kind().name());
          row.addProperty("loaded", s.loaded());
          cards.add(row);
        }
        out.add("cards", cards);
        out.addProperty("total", rows.total());
        next = rows.hasNext();
      }
      case "mind" -> {
        if (o instanceof BiologicalOrganism b)
          out.add("mind", MindProvider.snapshot(b, t -> target(a, t)));
        else if (o instanceof com.taremon.anchorlib.biology.organism.DecisionAgent c) {
          var mind = new JsonObject();
          var influences = new JsonObject();
          influences.addProperty("Hunger", c.hungerScore());
          influences.addProperty("Energy", c.energyScore());
          mind.add("influences", influences);
          mind.add("options", new JsonArray());
          mind.addProperty("selected", c.decisionState().commitment.action());
          mind.addProperty("execution", c.decisionState().brain.phase().name());
          mind.addProperty("target", "Local water");
          var learning = c.decisionState().adaptation.diagnostics((long) c.ecologicalTime());
          learning.addProperty(
              "Interpretation", "Non-neural physiological feedback; cognition not asserted");
          mind.add("learning", learning);
          out.add("mind", mind);
        }
      }
      case "biology" -> {
        String guideKey = com.taremon.shores.guide.GuideCatalog.key(o);
        if (!guideKey.isEmpty()) {
          out.add("guideEntry", com.taremon.shores.guide.GuideCatalog.reference(guideKey));
          var guide = com.taremon.shores.guide.GuideCatalog.article(guideKey, java.util.Set.of());
          guide.remove("paragraphs");
          guide.remove("phenotypes");
          guide.remove("observed");
          out.add("guideSummary", guide);
        }
        var overview = overview(l, a, id);
        fields = overview.getAsJsonObject("fields");
        if (a != null)
          for (var event : a.observations.history(id).newest())
            if (event.type().equals("BORN") || event.type().equals("MATURED"))
              fields.addProperty(
                  event.type().equals("BORN") ? "Born" : "Reached adulthood",
                  SimulationCalendar.format(
                      event.tick(), a.solar() == null ? 5600 : a.solar().dayLength()));
        if (o instanceof BiologicalOrganism b) {
          BiologicalInspectorProvider.playerBiology(b, fields);

          if (o instanceof com.taremon.shores.reef.ReefSymbiontEntity sym)
            fields.add("Symbiotic population", sym.inspectFields());
          if (o instanceof com.taremon.shores.reef.ReefEchinodermEntity reef)
            fields.add("Reef biology", reef.inspectFields());
          fields.addProperty(
              "Age",
              SimulationCalendar.duration(
                  b.ecologicalAge(),
                  a == null || a.solar() == null ? 5600 : a.solar().dayLength()));
        } else if (o instanceof SessileOrganism s) {
          fields.addProperty(
              "Age",
              SimulationCalendar.duration(s.age, a.solar() == null ? 5600 : a.solar().dayLength()));
          fields.addProperty(
              "Reproduction",
              s.reproductivePhase());
          fields.addProperty("Attachment", s.attachmentValid ? "Attached" : "Lost");
        } else if (o instanceof PorousBody b)
          fields.addProperty(
              "Age",
              SimulationCalendar.duration(
                  b.ecologicalAge(), a.solar() == null ? 5600 : a.solar().dayLength()));
        if (o instanceof SessileOrganism s) {
          producerFields(fields, s, a);
        } else if (o instanceof PlanktonColony c) {
          fields.addProperty("Oxygen", c.resources().oxygen);
          fields.addProperty("AbioticMass", c.resources().abiotic);
          fields.addProperty("Threat", c.behavior().pressure);
          fields.add(
              "Population genetics",
              (c.zoo() ? c.resources().zooGenetics : c.resources().phytoGenetics).inspect());
          if (!c.zoo()) c.resources().phytoFlux.inspect(fields);
        }
        if (o instanceof ArticulatedBody c) {
          if (c.shell() != null) {
            var shell = c.shell();
            fields.addProperty("Shell type", MindProvider.human(shell.kind()));
            fields.addProperty("Construction", (double) shell.step() / shell.total());
            fields.addProperty(
                "Integrity",
                (double) shell.voxels.presentCount(shell.step()) / Math.max(1, shell.step()));
            fields.addProperty("Shell variant", shell.phenotype());
            if (c.morph() == ShoreMorph.HERMIT_CRAB) {
              fields.addProperty("Coverage", Math.min(1, (double) shell.step() / shell.total()));
              fields.addProperty("Fit", shell.protectsHermit(c) ? 1. : 0.);
            }
          }
          if (c.morph() == ShoreMorph.OYSTER) fields.addProperty("Pearl", c.pearl() / 8400.);
          if (c.morph().bivalve()) {
            fields.addProperty("Burial", c.burial());
            fields.addProperty("Settlement", c.larvalDiet() ? "Pelagic larva" : "Settled");
          }
          if (c.morph().shrimp()) {
            fields.addProperty("Territory strength", c.territory.strength);
            fields.addProperty("Brood", c.reproduction.brood == null ? "None" : "Persistent brood");
          }
        }
        if (o instanceof FlightBody g
            && g.nestId != null
            && l.getEntity(g.nestId) instanceof GullNestEntity n
            && n.brood != null) {
          fields.addProperty("Eggs", n.brood.eggs - n.brood.hatched);
          fields.addProperty("Chicks", n.brood.children.size());
          fields.addProperty("Incubation", Math.min(1, n.brood.incubation / 2400.));
        }
        out.add("fields", fields);
      }
      case "genome" -> {
        var g = genetic(o);
        if (g == null)
          return InspectorProtocol.error(
              InspectorProtocol.document(id, section, page, now, false, out), "UNKNOWN_SECTION");
        out.add(
            "genomeCompact",
            GenomeInspectorCodec.compact(g.genome(), EnumSet.allOf(Genome17.Locus.class)));
        out.add("genomeChoices", GenomeInspectorCodec.choices());
        out.addProperty("genomeIntroduction","[[genetics|17 inherited traits]] · Biology of [[taremon|Taremon]]");
      }
      case "relations" -> {
        out.add("cards", relations(l, a, o));
        if (o instanceof FlightBody g)
          out.add("fields", g.familyColony.inspect(a == null ? l.getGameTime() : a.clock.now()));
        else if (o instanceof ArticulatedBody c && c.morph().shrimp())
          out.add("fields", c.familyColony.inspect(a == null ? l.getGameTime() : a.clock.now()));
      }
      case "shell" -> {
        if (o instanceof ArticulatedBody c && c.shell() != null) {
          var shell = c.shell();
          out.addProperty("shellEntity", shell.getId());
          out.addProperty(
              "shellRevision",
              shell.step()
                  + 31L * shell.voxels.synchronizedMask().hashCode()
                  + shell.phenotype().hashCode()
                  + 1009L * (c.pearl() >= 8400 ? 1 : 0)
                  + (c.babyVisual() ? 2003 : 0));
          fields.addProperty("Shell", MindProvider.human(shell.kind()));
          fields.addProperty("Construction", (double) shell.step() / shell.total());
          fields.addProperty(
              "Integrity",
              (double) shell.voxels.presentCount(shell.step()) / Math.max(1, shell.step()));
          out.add("fields", fields);
        }
      }
      case "history" -> {
        var rows = new JsonArray();
        if (anchor) {
          var events = InspectorPages.of(a.observations.anchorHistory.newest(), page, 32);
          for (var g : events.rows()) {
            var row = new JsonObject();
            row.addProperty(
                "date",
                SimulationCalendar.format(
                    g.event.tick(), a.solar() == null ? 5600 : a.solar().dayLength()));
            row.addProperty("event", MindProvider.human(g.event.type()));
            row.addProperty("kind",g.event.type());
            row.addProperty("detail",g.count()+" recorded observations");
            rows.add(row);
          }
          next = events.hasNext();
        } else {
          var events = InspectorPages.of(a.observations.history(id).newest(), page, 32);
          for (var e : events.rows()) {
            var row = new JsonObject();
            row.addProperty(
                "date",
                SimulationCalendar.format(
                    e.tick(), a.solar() == null ? 5600 : a.solar().dayLength()));
            row.addProperty("event", MindProvider.human(e.type()));
            row.addProperty("kind",e.type());
            row.addProperty("detail", e.detail());
            rows.add(row);
          }
          next = events.hasNext();
        }
        out.add("historyRows", rows);
      }
      case "trends" -> {
        var points = a.observations.trends.window(a.clock.now(), window, 32);
        var items = new JsonArray();
        var available = ShoreObservations.metrics(l, a);
        for (String key : series.stream().filter(available::containsKey).limit(6).toList()) {
          var s = new JsonObject();
          s.addProperty("name", key);
          var values = new JsonArray();
          for (var pt : points) {
            if (!pt.values().containsKey(key)) continue;
            var row = new JsonObject();
            row.addProperty("tick", pt.tick());
            row.addProperty("value", pt.values().getOrDefault(key, 0.));
            values.add(row);
          }
          s.add("points", values);
          items.add(s);
        }
        out.add("series", items);
        var names = new JsonArray();
        available.keySet().forEach(names::add);
        out.add("availableSeries", names);
      }
      case "debug.actions" -> {
        var actions = new JsonArray();
        var availableActions = ShoreDebug.actions(new ShoreDebug.Context(l, a, o, id));
        var actionPage = InspectorPages.of(availableActions, anchor ? page : 0, anchor ? 8 : 32);
        for (var action : actionPage.rows()) actions.add(action.inspect());
        next = actionPage.hasNext();
        out.add("actions", actions);
      }
      case "debug.ai" -> {
        if (o instanceof BiologicalOrganism b) {
          var doc = new BiologicalInspectorProvider().section(b, "utility", page, now);
          out = doc.ui();
          next = doc.hasNext();
        } else fields.addProperty("AI", "No animal Utility provider");
      }
      case "debug.identity" -> {
        fields.addProperty("UUID", id.toString());
        if (a != null) fields.addProperty("Anchor UUID", a.id.toString());
        if (o instanceof Entity e) {
          fields.addProperty("Position", e.position().toString());
          fields.addProperty("Entity ID", e.getId());
        }
      }
      case "debug.movement" -> {
        if (o instanceof BiologicalOrganism b) out.add("diagnostics", b.movementDiagnostics());
      }
      case "debug.biology" -> {
        if (o instanceof ModularBody c) out = c.inspection();
        else if (o instanceof BiologicalOrganism b) {
          out = BiologicalInspectorProvider.overview(b);
          if (o instanceof com.taremon.shores.fauna.MetabolicBody n)
            out.add("Raw physiology", n.inspectFields());
        } else if (o instanceof SessileOrganism s)
          out = com.taremon.shores.biology.BiologyInspection.summary(s);
        else if (o instanceof PorousBody b) out = ShoreInspectorSections.summary(b);
      }
      case "debug.environment" -> {
        if (a != null) {
          fields.addProperty("Scope", anchor ? "Entire Anchor" : "Subject cell");
          if (anchor) {
            out = anchorOverview(l, a);
            var debugFields = out.getAsJsonObject("fields");
            debugFields.addProperty("Weather/Light override active", a.solar() != null);
            debugFields.addProperty("Weather override", a.debugEnvironment.weather.name());
            debugFields.addProperty("Light multiplier", a.debugEnvironment.lightMultiplier);
            debugFields.addProperty("Temperature offset", a.debugEnvironment.temperatureOffset);
          } else if (o instanceof Entity e) {
            long key =
                a.grid(l.dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
            out = ShoreInspectorSections.cachedEnvironment(l, a, key);
            fields.addProperty("Cell key", key);
          }
        }
      }
      case "debug.network" -> {
        fields.addProperty("Protocol", "Bounded typed base/section v2");
        fields.addProperty("Base target/hard", "16/32 KiB");
        fields.addProperty("Section target/hard", "24/64 KiB");
        fields.addProperty("Emergency cap", "96 KiB");
      }
      case "debug.telemetry" -> {
        fields.addProperty("Simulation tick", a == null ? 0 : a.clock.now());
        fields.addProperty("Server game time", now);
        if (a != null) {
          fields.addProperty("Trend samples", a.observations.trends.size());
          fields.addProperty("Participants", a.participants.size());
        }
        if (o instanceof BiologicalOrganism b) {
          fields.addProperty("Decision passes", b.decisionState().decisions);
          out.add("actionTrace", new JsonArray());
        }
      }
      case "debug.rendering" -> {
        if (o instanceof ArticulatedBody c) {
          fields.addProperty("Animation", c.animation());
          fields.addProperty("Visual animation", c.visualAnimation());
          fields.addProperty("Phenotype override", c.debugPhenotypeOverride);
        }
      }
      default -> {
        return InspectorProtocol.error(
            InspectorProtocol.document(id, section, page, now, false, out), "UNKNOWN_SECTION");
      }
    }
    if (!section.startsWith("debug.")) {
      if (out.has("fields")) InspectorPresentation.normalize(out.getAsJsonObject("fields"));
      else InspectorPresentation.normalize(fields);
    }
    if (!fields.isEmpty() && !out.has("fields")) out.add("fields", fields);
    out.addProperty("workspaceSection", section);
    return InspectorProtocol.document(id, section, page, now / 5, next, out);
  }

  public static void producerFields(JsonObject fields, SessileOrganism s, EcosystemData.Anchor a) {
    s.producerFlux.inspect(fields);
    if (a != null && a.biology.cached(s.cellKey) != null) {
      fields.addProperty("AbioticMass", a.biology.cached(s.cellKey).abiotic);
      fields.addProperty("Oxygen", a.biology.cached(s.cellKey).oxygen);
    }
    fields.addProperty("Maturity", s.maturity);
    fields.addProperty("Settlement Suitability", s.settlementSuitability());
    fields.addProperty(
        "Reproduction Progress", s.reproductivePhase());
    if (s.kind == SessileOrganism.Kind.CORAL) {
      fields.addProperty("Symbiont Health", s.symbiontHealth);
      fields.addProperty("Bleaching State", s.bleachingState());
      fields.addProperty("Temperature Stress", s.temperatureStress);
      double dt = s.producerFlux.ticks > 0 ? s.producerFlux.ticks : 1;
      fields.addProperty("Zooplankton Capture /t", s.producerFlux.captured / dt);
      fields.addProperty("Heterotrophic Assimilation /t", s.producerFlux.assimilated / dt);
      double structure = a == null ? 0 : a.biology.coralStructure(s.cellKey);
      fields.addProperty("Coral Structure", structure);
      for (var trait : com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.values())
        if (trait != com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.GRANULAR
            && trait != com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.MUDDY)
          fields.addProperty(
              "Structure bonus " + trait.name(),
              com.taremon.shores.environment.CoralSubstrate.bonus(trait, structure));
    }
  }

  private ShoreWorkspace() {}
}
