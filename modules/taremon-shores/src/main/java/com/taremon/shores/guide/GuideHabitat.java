package com.taremon.shores.guide;

import com.google.gson.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Cached, local reference assessment. Never requests cells or changes simulation state. */
public final class GuideHabitat {
  public static JsonObject sample(ServerPlayer p, JsonObject query) {
    var out = new JsonObject();
    var matches = new JsonArray();
    out.add("matches", matches);
    out.addProperty("status", "No cached habitat data");
    out.addProperty("note", "Reference fit, not presence or guaranteed body clearance / routes");
    if (!numeric(query,"x") || !numeric(query,"y") || !numeric(query,"z")) return out;
    double x = query.get("x").getAsDouble(),
        y = query.get("y").getAsDouble(),
        z = query.get("z").getAsDouble();
    if (!Double.isFinite(x + y + z) || p.distanceToSqr(x, y, z) > 64) return out;
    var pos = BlockPos.containing(x, y, z);
    var level = p.serverLevel();
    if (!level.hasChunkAt(pos)) return out;
    EcosystemData.Anchor anchor = null;
    for (var a : EcosystemData.get(level).anchors.values())
      if (a.contains(x, y, z)) {
        anchor = a;
        break;
      }
    if (anchor == null) return out;
    var grid = anchor.grid(level.dimension().location().toString());
    long key = grid.cellAt(x, y, z);
    var c = anchor.biology.cached(key);
    var env = anchor.environment(level);
    var field = env.cached(key);
    var depth = env.cachedWaterDepthMetres(key);
    var light = env.cachedLight(key);
    // Availability is per profile: a bird on land does not need an aquatic depth cache.
    double t = field.temperature().available() ? field.temperature().value() : Double.NaN;
    double wet = field.moisture().available() ? field.moisture().value() : Double.NaN;
    double metres = depth.available() ? depth.value() : Double.NaN;
    double illumination = light.available() ? light.value() : Double.NaN;
    boolean known = c != null && c.known;
    boolean oxygenKnown = known && c.oxygenKnown;
    var point = new net.minecraft.world.phys.Vec3(x,y,z);
    boolean water = EcosystemWater.water(level,anchor,point);
    if (water) wet = 1;
    var below = pos.below();
    long substrate = level.hasChunkAt(below)
        ? com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(level.getBlockState(below)) : 0;
    boolean support = level.hasChunkAt(below) && level.getBlockState(below)
        .isFaceSturdy(level,below,net.minecraft.core.Direction.UP);
    var living = anchor.livingHabitat.cached(level,key);
    var legacyDepth = env.cachedHabitatDepth(key);
    var input = new HabitatProfiles.Inputs(known,t,wet,
        legacyDepth.available()?legacyDepth.value():0,
        known?c.salinity:Double.NaN,oxygenKnown?c.oxygen:Double.NaN,substrate,
        known?c.phyto:Double.NaN,known?anchor.biology.macroalgaeMass(key):Double.NaN,
        known?c.detritus:Double.NaN,known?c.abiotic:Double.NaN,known?c.zoo:Double.NaN,
        illumination,known?anchor.biology.coralStructure(key):Double.NaN,
        living.orElse(Double.NaN),metres);
    double immersion = water && depth.available()
        ? Math.max(0,metres/com.taremon.anchorlib.environmentmodule.ocean.Seawater.METRES_PER_BLOCK
            +grid.layout().centerY(key)-y) : water?Double.NaN:0;
    var surface = water?EcosystemWater.near(level,anchor,point):null;
    if(surface!=null) immersion=Math.max(0,surface.top()-y);
    boolean clearance=level.noCollision(com.taremon.shores.ShoreContent.GULL.get()
        .getDimensions().makeBoundingBox(point));
    // Accessible prey requires organism-specific sensing/handling, not a fabricated zoo proxy.
    var local = new GuideHabitatAssessment.Local(input,water,support,oxygenKnown,clearance,
        immersion,Double.NaN,Double.NaN);
    var genes = GeneticProfile.of(Genome17.baseline());
    var rows = new ArrayList<JsonObject>();
    var unassessed = new JsonArray();
    int assessed = 0;
    for (var e : GuideCatalog.ENTRIES.values()) if (!e.young()) {
      var assessment = GuideHabitatAssessment.evaluate(e.morph(),local,genes);
      var row = GuideCatalog.reference(e.key());
      if (!assessment.complete()) {
        var missing = new JsonArray();
        assessment.missing().forEach(missing::add);
        row.add("missing",missing);
        row.addProperty("complete",false);
        unassessed.add(row);
        continue;
      }
      assessed++;
      var result=assessment.result();
      if (!Double.isFinite(result.score()) || result.score()<=0) continue;
      row.addProperty("score",Math.max(0,Math.min(1,result.score())));
      row.addProperty("complete",true);
      row.addProperty("basis","Adult reference / baseline genes; existing biological profile");
      row.add("assessment",result.inspect());
      rows.add(row);
    }
    out.add("unassessed",unassessed);
    out.addProperty("assessed",assessed);
    rows.sort(
        Comparator.comparingDouble((JsonObject row) -> row.get("score").getAsDouble()).reversed());
    for (int i = 0; i < Math.min(12, rows.size()); i++) matches.add(rows.get(i));
    out.addProperty("status", "Habitat · " + assessed + " assessed / " + unassessed.size() + " incomplete");
    out.addProperty("note","Adult baseline · ? incomplete · routes not assessed");
    out.addProperty("x", grid.layout().minX(key) + grid.layout().size() / 2.0);
    out.addProperty("y", grid.layout().centerY(key));
    out.addProperty("z", grid.layout().minZ(key) + grid.layout().size() / 2.0);
    return out;
  }
  private static boolean numeric(JsonObject query,String key) {
    return query!=null && query.has(key) && query.get(key).isJsonPrimitive()
        && query.getAsJsonPrimitive(key).isNumber();
  }

}
