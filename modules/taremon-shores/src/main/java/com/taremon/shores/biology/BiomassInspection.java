package com.taremon.shores.biology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.google.gson.*;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.network.InspectorNetwork;
import com.taremon.anchorlib.environment.CellKey3D;
import net.minecraft.server.level.*;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Read-only biomass menus, independent of debug overlay selection. */
public final class BiomassInspection {
  private record Menu(UUID anchor, long cell, int page) {
    Menu(UUID anchor, long cell) {
      this(anchor, cell, 0);
    }
  }

  private static final Map<UUID, Menu> menus = new HashMap<>();

  public static boolean held(ServerPlayer p, net.minecraft.world.item.Item item) {
    return p.getMainHandItem().is(item) || p.getOffhandItem().is(item);
  }

  // Weak anchor keys prevent client/server sessions from holding orphaned world identities.
  // The two primitive-key maps store only identifiers; no mutable organism/genome state.
  private static final Map<UUID, PopulationIds> IDENTIFIERS = new WeakHashMap<>();

  private static final class PopulationIds {
    final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<UUID> phyto =
        new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<UUID> zoo =
        new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
  }

  public static synchronized UUID aggregateId(UUID anchor, long key, boolean zoo) {
    var cached = IDENTIFIERS.computeIfAbsent(anchor, ignored -> new PopulationIds());
    var ids = zoo ? cached.zoo : cached.phyto;
    UUID id = ids.get(key);
    if (id == null) {
      // Retain the original name-based UUID algorithm byte-for-byte for old save IDs.
      id = UUID.nameUUIDFromBytes(
          (anchor + ":" + key + ":" + zoo)
              .getBytes(java.nio.charset.StandardCharsets.UTF_8));
      ids.put(key, id);
    }
    return id;
  }

  public static JsonObject aggregateSummary(UUID anchor, long key, CellResources c, boolean zoo) {
    var o = new JsonObject();
    UUID id = aggregateId(anchor, key, zoo);
    var b = zoo ? c.zooBehavior : c.phytoBehavior;
    o.addProperty("uuid", id.toString());
    o.addProperty(
        "name",
        (zoo ? "Zooplankton" : "Phytoplankton")
            + " · cell "
            + "("
            + CellKey3D.x(key)
            + ", "
            + CellKey3D.y(key)
            + ", "
            + CellKey3D.z(key)
            + ")");
    o.addProperty("morph", zoo ? "ZOOPLANKTON" : "PHYTOPLANKTON");
    o.addProperty("biological", true);
    o.addProperty("biomass", zoo ? c.zoo : c.phyto);
    o.addProperty("progress", CellResources.normalize(zoo ? c.zoo : c.phyto));
    o.addProperty("hunger", b.hunger);
    o.addProperty("energy", b.energy);
    o.addProperty("happiness", b.happiness);
    o.addProperty("threat", b.pressure);
    o.addProperty("state", b.activity.name());
    o.addProperty("oxygen", c.oxygen);
    o.addProperty("cell", key);
    o.addProperty(
        "reason", "Aggregated living biomass; no independent HP pool or entity per particle.");
    return o;
  }

  public static JsonObject aggregate(UUID anchor, long key, CellResources c, boolean zoo) {
    UUID id = aggregateId(anchor, key, zoo);
    var b = zoo ? c.zooBehavior : c.phytoBehavior;
    var genes = zoo ? c.zooGenetics : c.phytoGenetics;
    var habitat = new JsonObject();
    habitat.addProperty("score", c.aquatic && c.oxygenKnown ? OxygenEcology.aerobic(c.oxygen) : 0);
    habitat.addProperty(
        "hardGate", !c.aquatic ? "no aquatic habitat" : !c.oxygenKnown ? "oxygen unavailable" : "");
    var o =
        com.taremon.anchorlib.biology.inspection.BiologyDiagnostics.snapshot(
            new com.taremon.anchorlib.biology.inspection.BiologyDiagnostics.State(
                id,
                (zoo ? "Zooplankton" : "Phytoplankton")
                    + " · cell "
                    + "("
                    + CellKey3D.x(key)
                    + ", "
                    + CellKey3D.y(key)
                    + ", "
                    + CellKey3D.z(key)
                    + ")",
                zoo ? "ZOOPLANKTON" : "PHYTOPLANKTON",
                null,
                Double.NaN,
                Double.NaN,
                b.hunger,
                b.energy,
                b.happiness,
                b.activity.name(),
                b.activity.name(),
                "AQUATIC",
                b.mayMove() && b.migrationTarget != key ? Long.toString(b.migrationTarget) : "",
                "COHORT DIVISION",
                genes.inspect(),
                genes.utilityDebug(),
                habitat));
    o.addProperty("biomass", zoo ? c.zoo : c.phyto);
    o.addProperty("progress", CellResources.normalize(zoo ? c.zoo : c.phyto));
    o.addProperty("hunger", b.hunger);
    o.addProperty("energy", b.energy);
    o.addProperty("happiness", b.happiness);
    o.addProperty("threat", b.pressure);
    o.addProperty("state", b.activity.name());
    o.addProperty("oxygen", c.oxygen);
    o.addProperty("cell", key);
    o.addProperty(
        "reason", "Aggregated living biomass; no independent HP pool or entity per particle.");
    o.addProperty(
        "lifecycleRepresentation",
        "weighted dividing population; no fabricated individual age/stage");
    com.taremon.anchorlib.biology.extension.BiologyExtensions.inspect(id, 0, o);
    return o;
  }

  public static void open(ServerPlayer p) {
    if (!held(p, ShoreContent.FAUNA_INSPECTOR.get())) return;
    for (var a : EcosystemData.get(p.serverLevel()).anchors.values())
      for (double d = 0; d <= 6; d += .5) {
        var point = p.getEyePosition().add(p.getLookAngle().scale(d));
        if (!a.contains(point.x, point.y, point.z)) continue;
        long key =
            a.grid(p.serverLevel().dimension().location().toString())
                .cellAt(point.x, point.y, point.z);
        var c = a.biology.cached(key);
        if (c == null
            || c.phyto + c.zoo <= 0
                && a.biology.at(key).isEmpty()
                && a.biology.bivalveBroodsAt(key).isEmpty()) continue;
        menus.put(p.getUUID(), new Menu(a.id, key));
        send(p, a, key, true);
        return;
      }
  }

  public static boolean openDetailed(ServerPlayer p, UUID selected) {
    var menu = menus.get(p.getUUID());
    if (menu == null || !held(p, ShoreContent.FAUNA_INSPECTOR.get())) return false;
    var a = EcosystemData.get(p.serverLevel()).anchors.get(menu.anchor);
    if (a == null) return false;
    var c = a.biology.cached(menu.cell);
    if (c != null)
      for (boolean zoo : new boolean[] {false, true})
        if (aggregateSummary(a.id, menu.cell, c, zoo)
            .get("uuid")
            .getAsString()
            .equals(selected.toString())) {
          InspectorNetwork.openBiologySheet(p, a.id, selected, menu.cell, zoo ? 1 : 0, false);
          menus.remove(p.getUUID());
          return true;
        }
    var brood = a.biology.bivalveBrood(selected);
    if (brood != null && brood.cell == menu.cell) {
      InspectorNetwork.openBiologySheet(p, a.id, selected, menu.cell, -1, false);
      menus.remove(p.getUUID());
      return true;
    }
    var organism = a.biology.get(selected);
    if (organism != null && organism.cellKey == menu.cell) {
      InspectorNetwork.openBiologySheet(p, a.id, selected, menu.cell, -1, false);
      menus.remove(p.getUUID());
      return true;
    }
    return false;
  }

  public static void page(ServerPlayer p, int page) {
    var menu = menus.get(p.getUUID());
    if (menu == null || !held(p, ShoreContent.FAUNA_INSPECTOR.get())) return;
    var a = EcosystemData.get(p.serverLevel()).anchors.get(menu.anchor);
    if (a == null) return;
    menus.put(p.getUUID(), new Menu(menu.anchor, menu.cell, Math.max(0, Math.min(100000, page))));
    send(p, a, menu.cell, false);
  }

  public static void close(UUID id) {
    menus.remove(id);
  }

  public static void clear() {
    menus.clear();
  }

  private static void send(ServerPlayer p, EcosystemData.Anchor a, long key, boolean open) {
    var result = new JsonObject();
    result.addProperty("biomassInspector", true);
    result.addProperty("open", open);
    int page = menus.get(p.getUUID()).page;
    var c = a.biology.cached(key);
    var aggregates = new ArrayList<Boolean>();
    if (c != null) {
      if (c.phyto > 0) aggregates.add(false);
      if (c.zoo > 0) aggregates.add(true);
    }
    var iterator =
        java.util.stream.Stream.concat(
                aggregates.stream().map(zoo -> aggregateSummary(a.id, key, c, zoo)),
                java.util.stream.Stream.concat(
                    a.biology.at(key).stream()
                        .map(
                            o -> {
                              var v = BiologyInspection.summary(o);
                              v.addProperty("hunger", 1 - o.energy);
                              v.addProperty("energy", o.energy);
                              v.addProperty("happiness", o.happiness);
                              v.addProperty("progress", CellResources.normalize(o.biomass));
                              return v;
                            }),
                    a.biology.bivalveBroodsAt(key).stream()
                        .map(egg -> BroodInspection.summary(egg.brood))))
            .iterator();
    var rows = com.taremon.anchorlib.inspection.protocol.InspectorPages.of(iterator, page, 16);
    var list = new JsonArray();
    rows.rows()
        .forEach(
            row -> {
              var shown = row.deepCopy();
              if (shown.has("cell"))
                shown.addProperty("cellIndex", a.geometry.index(shown.get("cell").getAsLong()));
              list.add(shown);
            });
    result.add("individuals", list);
    result.addProperty("page", page);
    result.addProperty("hasNext", rows.hasNext());
    InspectorNetwork.sendSmall(p, result);
  }

  public static void tick(ServerLevel level) {
    if (level.getGameTime() % 20 != 0) return;
    for (var player : level.players()) {
      var menu = menus.get(player.getUUID());
      if (menu == null) continue;
      var anchor = EcosystemData.get(level).anchors.get(menu.anchor);
      if (anchor == null
          || !held(player, ShoreContent.FAUNA_INSPECTOR.get())
          || player.distanceToSqr(
                  anchor.pos.getX() + CellKey3D.x(menu.cell) * 3 + .5,
                  anchor.pos.getY() + CellKey3D.y(menu.cell) * 3 + .5,
                  anchor.pos.getZ() + CellKey3D.z(menu.cell) * 3 + .5)
              > 100) menus.remove(player.getUUID());
      else send(player, anchor, menu.cell, false);
    }
  }
}
