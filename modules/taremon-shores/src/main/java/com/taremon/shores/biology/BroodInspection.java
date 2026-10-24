package com.taremon.shores.biology;

import com.google.gson.*;
import com.taremon.shores.entity.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.world.entity.Entity;
import java.util.*;

/** Broods expose parental genomes without pretending the aggregate is one precomputed offspring. */
public final class BroodInspection {

  private static JsonArray parents(Genome17 mother, Genome17 father) {
    var rows = new JsonArray();
    for (var pair : List.of(new Object[] {"MOTHER", mother}, new Object[] {"FATHER", father})) {
      var row = new JsonObject();
      row.addProperty("role", (String) pair[0]);
      row.add("genome", ((Genome17) pair[1]).inspect(EnumSet.noneOf(Genome17.Locus.class)));
      rows.add(row);
    }
    return rows;
  }

  public static boolean supported(Entity e) {
    return e instanceof ModularBody
        || e instanceof com.taremon.shores.fauna.MetabolicBody
        || e instanceof FlightBody
        || e instanceof EggClutchEntity
        || e instanceof GullNestEntity
        || e instanceof CarcassEntity;
  }

  public static JsonObject summary(BroodRecord b) {
    var d = new JsonObject();
    d.addProperty("uuid", b.id.toString());
    d.addProperty("name", b.kind + " brood");
    d.addProperty("morph", b.kind + "_BROOD");
    d.addProperty("biological", true);
    d.addProperty("state", b.state().name());
    d.addProperty("eggs", b.eggs - b.consumed);
    d.addProperty("biomass", b.mass);
    d.addProperty("development", b.development);
    d.addProperty("mother", Objects.toString(b.mother, "none"));
    d.addProperty("father", Objects.toString(b.father, "none"));
    return d;
  }

  public static JsonObject entitySummary(Entity e) {
    if (e instanceof ModularBody c) return c.inspection();
    if (e instanceof com.taremon.shores.fauna.MetabolicBody n)
      return com.taremon.anchorlib.biology.inspection.InspectorSnapshot.individual(n);
    if (e instanceof FlightBody g) return g.inspectionBase();
    if (e instanceof EggClutchEntity egg && egg.brood != null) return summary(egg.brood);
    if (e instanceof GullNestEntity n && n.brood != null) {
      var d = new JsonObject();
      d.addProperty("uuid", e.getUUID().toString());
      d.addProperty("name", "Gull nest / brood");
      d.addProperty("morph", "GULL_BROOD");
      d.addProperty("state", n.brood.hatched == n.brood.eggs ? "CHICKS" : "INCUBATION");
      d.addProperty("eggs", n.brood.eggs - n.brood.hatched);
      d.addProperty("development", n.brood.incubation);
      d.addProperty("mother", n.brood.mother.toString());
      d.addProperty("father", n.brood.father.toString());
      d.addProperty("biological", true);
      return d;
    }
    if (e instanceof CarcassEntity) return entity(e);
    return null;
  }

  public static JsonArray compactParents(Genome17 mother, Genome17 father) {
    var a = new JsonArray();
    for (var pair : List.of(new Object[] {"MOTHER", mother}, new Object[] {"FATHER", father})) {
      var r = new JsonObject();
      r.addProperty("role", (String) pair[0]);
      r.add(
          "genomeCompact",
          com.taremon.anchorlib.biology.inspection.GenomeInspectorCodec.compact(
              (Genome17) pair[1], EnumSet.noneOf(Genome17.Locus.class)));
      a.add(r);
    }
    return a;
  }

  public static JsonObject brood(BroodRecord b) {
    var d = new JsonObject();
    d.addProperty("uuid", b.id.toString());
    d.addProperty("name", b.kind + " brood");
    d.addProperty("morph", b.kind + "_BROOD");
    d.addProperty("biological", true);
    d.addProperty("state", b.state().name());
    d.addProperty("eggs", b.eggs - b.consumed);
    d.addProperty("biomass", b.mass);
    d.addProperty("development", b.development);
    d.addProperty("mother", Objects.toString(b.mother, "none"));
    d.addProperty("father", Objects.toString(b.father, "none"));
    d.add("parentGenomes", parents(b.maternal, b.paternal));
    return d;
  }

  public static JsonObject entity(Entity e) {
    if (e instanceof ModularBody c) return c.inspection();
    if (e instanceof com.taremon.shores.fauna.MetabolicBody n)
      return com.taremon.anchorlib.biology.inspection.InspectorSnapshot.individual(n);
    if (e instanceof FlightBody gull) return gull.inspection();
    if (e instanceof EggClutchEntity egg && egg.brood != null) return brood(egg.brood);
    if (e instanceof GullNestEntity nest && nest.brood != null) {
      var b = nest.brood;
      var d = new JsonObject();
      d.addProperty("uuid", e.getUUID().toString());
      d.addProperty("name", "Gull nest / brood");
      d.addProperty("morph", "GULL_BROOD");
      d.addProperty("biological", true);
      d.addProperty("state", b.hatched == b.eggs ? "CHICKS" : "INCUBATION");
      d.addProperty("eggs", b.eggs - b.hatched);
      d.addProperty("biomass", b.mass);
      d.addProperty("development", b.incubation);
      d.addProperty("mother", b.mother.toString());
      d.addProperty("father", b.father.toString());
      d.add("parentGenomes", parents(b.maternal, b.paternal));
      return d;
    }
    if (e instanceof CarcassEntity corpse) {
      var d = new JsonObject();
      d.addProperty("uuid", e.getUUID().toString());
      d.addProperty("name", corpse.skeleton() ? "Skeletal remains" : "Physical carcass");
      d.addProperty(
          "morph",
          !corpse.fauna().isEmpty()
              ? corpse.fauna() + "_CARCASS"
              : corpse.gull() ? "GULL_CARCASS" : corpse.morph() + "_CARCASS");
      d.addProperty("biological", true);
      d.addProperty("state", corpse.skeleton() ? "SKELETON_SPONGE_ONLY" : "FINITE_PHYSICAL_FOOD");
      d.addProperty("initialReserve", corpse.initialMass());
      d.addProperty("skeletonAge", corpse.skeletonAge());
      d.addProperty("biomass", corpse.mass());
      return d;
    }
    return null;
  }
}
