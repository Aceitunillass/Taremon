package com.taremon.shores.network;

import com.google.gson.*;
import com.taremon.anchorlib.inspection.protocol.*;
import com.taremon.anchorlib.biology.inspection.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/** Shores supplies species descriptions; Core owns budgets and Biology owns genetic schemas. */
public final class ShoreInspectorSections {
  public static JsonObject summary(PorousBody b) {
    var o = new JsonObject();
    o.addProperty("uuid", b.getUUID().toString());
    o.addProperty("name", b.readableLabel());
    o.addProperty("morph", "BORING_SPONGE");
    o.addProperty("state", b.cycle.mode.name());
    o.addProperty("hunger", b.cycleHunger());
    o.addProperty("energy", b.cycleEnergy());
    o.addProperty("happiness", b.cycleHappiness());
    o.addProperty("growth", b.stage());
    o.addProperty("total", 12);
    o.addProperty("age", b.ecologicalAge());
    o.addProperty("biomass", b.cycle.biomass);
    o.addProperty("stress", b.cycle.stress);
    o.addProperty("paused", b.paused());
    o.addProperty("debugPaused", b.debugPaused);
    o.addProperty("shellUUID", Objects.toString(b.cycle.host, "none"));
    return o;
  }

  private static PopulationGenetics population(EcosystemData.Anchor a, long cell, int kind) {
    var resources = a == null ? null : a.biology.cached(cell);
    return resources == null || kind < 0
        ? null
        : kind == 1 ? resources.zooGenetics : resources.phytoGenetics;
  }

  public static Map<String, Long> revisions(
      ServerLevel level, UUID anchor, UUID id, long cell, int kind, long now) {
    var map = new LinkedHashMap<String, Long>();
    map.put("biology", now / 20);
    map.put("ecology", now / 20);
    var e = level.getEntity(id);
    if (e instanceof ArticulatedBody || e instanceof FlightBody || e instanceof PorousBody)
      map.put("history", now / 20);
    if (e instanceof ArticulatedBody) {
      map.put("shell", now / 20);
      map.put("family", now / 20);
      map.put("territory", now / 20);
    }
    var a = EcosystemData.get(level).anchors.get(anchor);
    var pop = population(a, cell, kind);
    if (pop != null) {
      map.put("genome", pop.inspectionRevision());
      map.put("utility", now / 20);
      map.put("movement", now / 10);
    } else if (e instanceof PorousBody b) map.put("genome", (long) b.genetics.genome().hashCode());
    else if (a != null && a.biology.get(id) != null)
      map.put("genome", (long) a.biology.get(id).genetics.genome().hashCode());
    else if (e instanceof EggClutchEntity
        || e instanceof GullNestEntity
        || a != null && a.biology.bivalveBrood(id) != null) map.put("genome", now / 20);
    return map;
  }

  private static JsonObject row(UUID id, String name, String state) {
    var o = new JsonObject();
    o.addProperty("uuid", id.toString());
    o.addProperty("name", InspectorProtocol.clean(name, 256));
    o.addProperty("state", InspectorProtocol.clean(state, 128));
    o.addProperty("active", true);
    return o;
  }

  public static InspectorProtocol.Document section(
      ServerLevel level,
      UUID anchor,
      UUID target,
      long cell,
      int kind,
      String section,
      int page,
      long now,
      boolean anchorMode) {
    var a = EcosystemData.get(level).anchors.get(anchor);
    var loaded = level.getEntity(target);
    if (a != null && loaded != null && a.contains(loaded.getX(), loaded.getY(), loaded.getZ()))
      cell =
          a.grid(level.dimension().location().toString())
              .cellAt(loaded.getX(), loaded.getY(), loaded.getZ());
    var out = new JsonObject();
    boolean next = false;
    long revision = now / 20;
    if (anchorMode) {
      if (a == null) return error(target, section, page, "INVALID_TARGET");
      switch (section) {
        case "overview" -> {
          out.addProperty("filters", a.activeFilters);
          out.addProperty("debit", a.lastConsumption);
        }
        case "population" -> {
          var morphs = new JsonObject();
          var counts = new EnumMap<ShoreMorph, Integer>(ShoreMorph.class);
          for (var c : a.members)
            if (c.isAlive() && a.contains(c)) counts.merge(c.morph(), 1, Integer::sum);
          for (var m : ShoreMorph.values()) morphs.addProperty(m.name(), counts.getOrDefault(m, 0));
          out.add("morphs", morphs);
        }
        case "individuals" -> { // Skip rows before serializing: page changes never construct every
          // genome/individual.
          var iterator =
              java.util.stream.Stream.concat(
                      a.participants.values().stream()
                          .filter(
                              p ->
                                  p instanceof net.minecraft.world.entity.Entity e
                                      && !e.isRemoved())
                          .map(
                              p -> {
                                var e = (net.minecraft.world.entity.Entity) p;
                                return row(
                                    e.getUUID(),
                                    p
                                            instanceof
                                            com.taremon.anchorlib.biology.organism
                                                        .EcologicalOrganism
                                                    b
                                        ? b.readableLabel()
                                        : e.getType().toShortString(),
                                    e instanceof ArticulatedBody c
                                        ? c.state()
                                        : e instanceof FlightBody g ? g.action() : "ALIVE");
                              }),
                      java.util.stream.Stream.concat(
                          a.biology.organisms().stream()
                              .map(s -> row(s.id, s.kind + " #" + s.number, "SESSILE")),
                          a.biology.bivalveBroods().stream()
                              .map(
                                  b ->
                                      row(
                                          b.brood.id,
                                          "Bivalve egg biomass",
                                          b.brood.state().name()))))
                  .iterator();
          var aggregateIterator =
              a.biology.cells().entrySet().stream()
                  .flatMap(
                      entry ->
                          java.util.stream.Stream.of(false, true)
                              .filter(
                                  zoo -> (zoo ? entry.getValue().zoo : entry.getValue().phyto) > 0)
                              .map(
                                  zoo ->
                                      BiomassInspection.aggregateSummary(
                                          a.id, entry.getKey(), entry.getValue(), zoo)))
                  .iterator();
          var combined =
              java.util.stream.Stream.concat(
                      java.util.stream.StreamSupport.stream(
                          Spliterators.spliteratorUnknownSize(iterator, 0), false),
                      java.util.stream.StreamSupport.stream(
                          Spliterators.spliteratorUnknownSize(aggregateIterator, 0), false))
                  .iterator();
          var rows = InspectorPages.of(combined, page, 16);
          var list = new JsonArray();
          rows.rows().forEach(list::add);
          out.add("individuals", list);
          out.addProperty("populationPage", page);
          out.addProperty("populationPages", page + (rows.hasNext() ? 2 : 1));
          next = rows.hasNext();
        }
        case "events" -> {
          var rows = InspectorPages.of(a.events.iterator(), page, 32);
          var list = new JsonArray();
          for (String event : rows.rows())
            list.add(
                InspectorProtocol.clean(
                    com.taremon.anchorlib.identity.ReadableIds.get(level).humanize(event), 1024));
          out.add("events", list);
          next = rows.hasNext();
        }
        case "ecology" -> {
          out.add("environment", cachedEnvironment(level, a, cell));
          out.addProperty("filters", a.activeFilters);
          out.addProperty("debit", a.lastConsumption);
        }
        default -> {
          return error(target, section, page, "UNKNOWN_SECTION");
        }
      }
    } else {
      var e = level.getEntity(target);
      switch (section) {
        case "utility" -> {
          var pop = population(a, cell, kind);
          if (pop == null) return error(target, section, page, "UNKNOWN_SECTION");
          return PopulationGeneticsInspectorProvider.utility(target, pop, page, now);
        }
        case "movement" -> {
          var resources = a == null ? null : a.biology.cached(cell);
          if (resources != null && kind >= 0) {
            var b = kind == 1 ? resources.zooBehavior : resources.phytoBehavior;
            var m = new LinkedHashMap<String, InspectorProtocol.Value>();
            m.put("mode", new InspectorProtocol.Text("AQUATIC"));
            m.put("state", new InspectorProtocol.Text(b.activity.name()));
            m.put(
                "target",
                new InspectorProtocol.Target(
                    new com.taremon.anchorlib.ai.TargetKey.CellTarget(b.migrationTarget)));
            return new InspectorProtocol.Document(
                target,
                section,
                page,
                now / 10,
                false,
                false,
                "",
                new InspectorProtocol.Fields(
                    Map.of("movementDiagnostics", new InspectorProtocol.Fields(m))),
                Map.of());
          }
          return error(target, section, page, "INVALID_TARGET");
        }
        case "shell" -> {
          if (e instanceof ArticulatedBody c) {
            var shell = c.shell();
            out.addProperty("shell", shell == null ? "none" : shell.kind());
            out.addProperty("shellUUID", Objects.toString(c.shellId, "none"));
            out.addProperty("growth", shell == null ? 0 : shell.step());
            out.addProperty("total", shell == null ? 0 : shell.total());
            out.addProperty("quality", shell == null ? 0 : shell.quality());
            out.addProperty("shellFit", shell == null ? "none" : shell.fitStatus());
            out.addProperty("construction", c.growthStatus());
          }
        }
        case "family" -> {
          if (e instanceof ArticulatedBody c) {
            out.addProperty("mother", Objects.toString(c.motherId, "none"));
            out.addProperty("father", Objects.toString(c.fatherId, "none"));
            out.addProperty("birthBrood", Objects.toString(c.birthBroodId, "none"));
          }
        }
        case "territory" -> {
          if (e instanceof ArticulatedBody c) {
            var t = c.territory;
            out.addProperty("owner", t.owner.toString());
            out.addProperty("strength", t.strength);
            out.addProperty("radius", t.radius);
            out.addProperty("commitment", t.commitment);
            out.addProperty("broodRisk", t.broodRisk);
          }
        }
        case "biology" -> {
          if (e instanceof ModularBody c) out = c.inspection();
          else if (e instanceof PorousBody b) out = summary(b);
          else if (a != null && a.biology.get(target) != null)
            out = BiologyInspection.summary(a.biology.get(target));
          else if (a != null && population(a, cell, kind) != null) {
            out = BiomassInspection.aggregateSummary(a.id, cell, a.biology.cached(cell), kind == 1);
            for (String stat : List.of("hunger", "energy", "happiness"))
              out.addProperty(stat, out.get(stat).getAsDouble() * 1000);
          } else if (e != null) {
            var summary = BroodInspection.entitySummary(e);
            if (summary != null) out = summary;
          }
          out.add("environment", cachedEnvironment(level, a, cell));
        }
        case "ecology" -> out.add("environment", cachedEnvironment(level, a, cell));
        case "history" -> {
          List<String> history =
              e instanceof ArticulatedBody c
                  ? c.inspectionHistory()
                  : e instanceof FlightBody g
                      ? g.inspectionHistory()
                      : e instanceof PorousBody b ? b.inspectionHistory() : List.of();
          var rows = InspectorPages.of(history, page, 32);
          var list = new JsonArray();
          for (String event : rows.rows())
            list.add(
                InspectorProtocol.clean(
                    com.taremon.anchorlib.identity.ReadableIds.get(level).humanize(event), 1024));
          out.add("history", list);
          next = rows.hasNext();
        }
        case "genome" -> {
          if (e instanceof ModularBody c) {
            out.add(
                "genomeCompact",
                GenomeInspectorCodec.compact(
                    c.genetics.genome(), EnumSet.allOf(Genome17.Locus.class)));
            return InspectorProtocol.document(target, section, page, revision, false, out);
          }
          var pop = population(a, cell, kind);
          if (pop != null) return PopulationGeneticsInspectorProvider.genome(target, pop, page);
          Genome17 genome = null;
          if (e instanceof PorousBody b) genome = b.genetics.genome();
          else if (a != null && a.biology.get(target) != null)
            genome = a.biology.get(target).genetics.genome();
          if (genome != null) {
            out.add(
                "genomeCompact",
                GenomeInspectorCodec.compact(genome, EnumSet.allOf(Genome17.Locus.class)));
            revision = genome.hashCode();
          } else if (e instanceof GullNestEntity nest && nest.brood != null)
            out.add(
                "parentGenomes",
                BroodInspection.compactParents(nest.brood.maternal, nest.brood.paternal));
          else if (e instanceof EggClutchEntity egg && egg.brood != null)
            out.add(
                "parentGenomes",
                BroodInspection.compactParents(egg.brood.maternal, egg.brood.paternal));
          else if (a != null && a.biology.bivalveBrood(target) != null) {
            var brood = a.biology.bivalveBrood(target).brood;
            out.add(
                "parentGenomes", BroodInspection.compactParents(brood.maternal, brood.paternal));
          } else return error(target, section, page, "UNKNOWN_SECTION");
        }
        default -> {
          return error(target, section, page, "UNKNOWN_SECTION");
        }
      }
    }
    return InspectorProtocol.document(target, section, page, revision, next, out);
  }

  public static JsonObject cachedEnvironment(ServerLevel level, EcosystemData.Anchor a, long key) {
    var out = new JsonObject();
    for (String k :
        List.of(
            "moisture",
            "temperature",
            "depth",
            "salinity",
            "phytoplankton",
            "zooplankton",
            "detritus",
            "abiotic",
            "oxygen")) out.add(k, JsonNull.INSTANCE);
    if (a == null) return out;
    out.add(
        "climate",
        com.taremon.anchorlib.environmentmodule.EnvironmentInspection.fields(level, a, key));
    out.add("resourceAdvection", a.transportDiagnostics(key));
    var cell = a.environment(level).cached(key);
    if (cell.moisture().available()) out.addProperty("moisture", cell.moisture().value());
    if (cell.temperature().available()) out.addProperty("temperature", cell.temperature().value());
    var c = a.biology.cached(key);
    if (c != null) {
      out.addProperty("salinity", c.salinity);
      out.addProperty("oxygen", c.oxygen);
      out.addProperty("phytoplankton", c.phyto);
      out.addProperty("zooplankton", c.zoo);
      out.addProperty("detritus", c.detritus);
      out.addProperty("abiotic", c.abiotic);
    }
    return out;
  }

  private static InspectorProtocol.Document error(UUID id, String section, int page, String code) {
    return InspectorProtocol.error(
        InspectorProtocol.document(id, section, page, 0, false, new JsonObject()), code);
  }

  private ShoreInspectorSections() {}
}
