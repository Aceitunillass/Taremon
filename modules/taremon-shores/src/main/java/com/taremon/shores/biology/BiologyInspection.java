package com.taremon.shores.biology;

import com.google.gson.*;
import com.taremon.shores.ecology.EcosystemData;
import net.minecraft.server.level.ServerLevel;

public final class BiologyInspection {
  private BiologyInspection() {}

  public static JsonObject summary(SessileOrganism o) {
    var v = new JsonObject();
    v.addProperty("uuid", o.id.toString());
    v.addProperty("name", o.label());
    v.addProperty("morph", o.species());
    v.addProperty("biological", true);
    v.addProperty("state", o.activity());
    v.addProperty("cell", o.cellKey);
    v.addProperty("age", o.age);
    v.addProperty("health", o.health);
    v.addProperty("hunger", (1 - o.energy) * 1000);
    v.addProperty("energy", o.energy * 1000);
    v.addProperty("happiness", o.happiness * 1000);
    v.addProperty("biomass", o.biomass);
    v.addProperty("maturity", o.maturity);
    v.addProperty("ageStage", o.maturity >= 1 ? "ADULT" : "BABY");
    v.addProperty("reproductionProgress", o.reproductionProgress);
    v.addProperty("reproductivePhase", o.reproductivePhase());
    v.addProperty("parent", o.parentId == null ? "none" : o.parentId.toString());
    v.addProperty("visualCondition", o.visualCondition);
    v.addProperty("symbiontHealth", o.symbiontHealth);
    v.addProperty("bleachingState", o.bleachingState());
    v.addProperty("temperatureStress", o.temperatureStress);
    var flux = new JsonObject();
    o.producerFlux.inspect(flux);
    v.add("producerFlux", flux);
    v.addProperty("attachment", net.minecraft.core.BlockPos.of(o.support) + " face " + o.face);
    return v;
  }

  public static JsonObject individual(SessileOrganism o) {
    var v =
        com.taremon.anchorlib.biology.inspection.BiologyDiagnostics.snapshot(
            o.biologyDiagnostics());
    com.taremon.anchorlib.biology.extension.BiologyExtensions.inspect(o.id, (long) o.age, v);
    v.addProperty("uuid", o.id.toString());
    v.addProperty("name", o.label());
    v.addProperty("morph", o.species());
    v.addProperty("state", o.activity());
    v.addProperty("reason", o.kind == SessileOrganism.Kind.MACROALGAE
        ? o.physiologyReason : "Persistent sessile individual; paid local propagule reproduction");
    if (o.kind == SessileOrganism.Kind.MACROALGAE) v.addProperty("hydration", o.hydration);
    v.addProperty("cell", o.cellKey);
    v.addProperty("age", o.age);
    v.addProperty("health", o.health);
    v.addProperty("energy", o.energy * 1000);
    v.addProperty("happiness", o.happiness * 1000);
    v.addProperty("biomass", o.biomass);
    v.addProperty("maturity", o.maturity);
    v.addProperty("ageStage", o.maturity >= 1 ? "ADULT" : "BABY");
    v.addProperty("reproductionProgress", o.reproductionProgress);
    v.addProperty("reproductivePhase", o.reproductivePhase());
    v.addProperty("parent", o.parentId == null ? "none" : o.parentId.toString());
    v.addProperty("visualCondition", o.visualCondition);
    v.addProperty("targetCondition", o.targetCondition);
    v.addProperty("symbiontHealth", o.symbiontHealth);
    v.addProperty("bleachingState", o.bleachingState());
    v.addProperty("temperatureStress", o.temperatureStress);
    var flux = new JsonObject();
    o.producerFlux.inspect(flux);
    v.add("producerFlux", flux);
    v.addProperty("attachment", net.minecraft.core.BlockPos.of(o.support) + " face " + o.face);
    v.addProperty("visualSeed", o.visualSeed);
    v.add(
        "genome",
        o.genetics
            .genome()
            .inspect(
                o.kind == SessileOrganism.Kind.CORAL
                    ? java.util.EnumSet.of(
                        com.taremon.anchorlib.biology.genetics.Genome17.Locus.PHENOTYPIC_VARIANT)
                    : java.util.EnumSet.noneOf(
                        com.taremon.anchorlib.biology.genetics.Genome17.Locus.class)));
    return v;
  }

  private static JsonObject behavior(PlanktonBehavior b) {
    var o = new JsonObject();
    o.addProperty("state", b.activity.name());
    o.addProperty("hunger", b.hunger);
    o.addProperty("energy", b.energy);
    o.addProperty("happiness", b.happiness);
    o.addProperty("predationPressure", b.pressure);
    o.addProperty("resting", b.resting);
    return o;
  }

  public static void values(
      JsonObject o, ServerLevel level, EcosystemData.Anchor anchor, double x, double y, double z) {
    for (String name :
        new String[] {
          "salinity",
          "phytoplankton",
          "zooplankton",
          "zooCondition",
          "detritus",
          "abiotic",
          "oxygen",
          "atmosphericOxygen"
        }) o.add(name, JsonNull.INSTANCE);
    if (anchor == null || !anchor.contains(x, y, z)) return;
    long key = anchor.grid(level.dimension().location().toString()).cellAt(x, y, z);
    var in = anchor.spatial(level).request(key);
    var c = anchor.biology.cached(key);
    if (c == null || in == null || in.dirty || !in.loaded) return;
    if (c.airKnown) o.addProperty("atmosphericOxygen", c.airOxygen);
    if (!in.aquatic) return;
    o.addProperty("salinity", c.salinity);
    o.addProperty("oxygen", c.oxygen);
    o.addProperty("maropynma", c.oxygen);
    o.addProperty("phytoplankton", c.phyto);
    o.addProperty("zooplankton", c.zoo);
    o.addProperty("zooCondition", c.zooCondition);
    o.addProperty("detritus", c.detritus);
    o.addProperty("abiotic", c.abiotic);
    o.add("phytoBehavior", behavior(c.phytoBehavior));
    o.add("zooBehavior", behavior(c.zooBehavior));
    var progress = new JsonObject();
    for (var r : CellResources.Resource.values())
      progress.addProperty(
          r.name().toLowerCase(java.util.Locale.ROOT), CellResources.normalize(c.amount(r)));
    double algae = anchor.biology.macroalgaeMass(key),
        coral =
            anchor.biology.at(key).stream()
                .filter(v -> v.kind == SessileOrganism.Kind.CORAL)
                .mapToDouble(v -> v.biomass)
                .sum();
    o.addProperty("macroalgae", algae);
    o.addProperty("coral", coral);
    progress.addProperty("macroalgae", CellResources.normalize(algae));
    progress.addProperty("coral", CellResources.normalize(coral));
    o.add("biomassProgress", progress);
  }
}
