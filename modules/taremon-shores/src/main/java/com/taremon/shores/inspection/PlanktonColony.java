package com.taremon.shores.inspection;

import java.util.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.EcosystemData;
import com.taremon.anchorlib.inspection.workspace.*;
import net.minecraft.server.level.ServerLevel;

/** Read-only view of an existing cellular population, never another organism or mass pool. */
public record PlanktonColony(long cell, boolean zoo, CellResources resources)
    implements com.taremon.anchorlib.biology.organism.Creature {
  public com.taremon.anchorlib.identity.Morph morph() {
    return behavior().morph();
  }

  public com.taremon.anchorlib.biology.organism.CreatureCapabilities capabilities() {
    return behavior().capabilities();
  }

  public double mass() {
    return zoo ? resources.zoo : resources.phyto;
  }

  public PlanktonBehavior behavior() {
    return zoo ? resources.zooBehavior : resources.phytoBehavior;
  }

  public String type() {
    return zoo ? "Zooplankton" : "Phytoplankton";
  }

  public static PlanktonColony find(EcosystemData.Anchor a, UUID id) {
    if (a == null) return null;
    var registered = a.observations.subjects.get(id);
    if (registered != null
        && (registered.type().equals("Phytoplankton") || registered.type().equals("Zooplankton"))) {
      long key =
          com.taremon.anchorlib.environment.CellKey3D.pack(
              (int) Math.floor((registered.x() - a.pos.getX() + 1) / 3),
              (int) Math.floor((registered.y() - a.pos.getY() + 1) / 3),
              (int) Math.floor((registered.z() - a.pos.getZ() + 1) / 3));
      var c = a.biology.cached(key);
      boolean zoo = registered.type().equals("Zooplankton");
      if (c != null && BiomassInspection.aggregateId(a.id, key, zoo).equals(id))
        return new PlanktonColony(key, zoo, c);
    }
    for (var e : a.biology.cells().entrySet())
      for (boolean zoo : new boolean[] {false, true})
        if ((zoo ? e.getValue().zoo : e.getValue().phyto) > 0
            && BiomassInspection.aggregateId(a.id, e.getKey(), zoo).equals(id))
          return new PlanktonColony(e.getKey(), zoo, e.getValue());
    return null;
  }

  public static void observe(ServerLevel level, EcosystemData.Anchor a) {
    var grid = a.grid(level.dimension().location().toString());
    for (var subject : a.observations.subjects.allLiving()) {
      if (!subject.type().equals("Phytoplankton") && !subject.type().equals("Zooplankton"))
        continue;
      boolean zoo = subject.type().equals("Zooplankton");
      long key = grid.layout().keyAt(subject.x(), subject.y(), subject.z());
      var c = a.biology.cached(key);
      if (c == null
          || (zoo ? c.zoo : c.phyto) <= 0
          || !BiomassInspection.aggregateId(a.id, key, zoo).equals(subject.id()))
        a.observations.subjects.update(
            subject.id(),
            subject.type(),
            subject.kind(),
            false,
            false,
            subject.x(),
            subject.y(),
            subject.z(),
            a.clock.now());
    }
    for (var e : a.biology.cells().entrySet())
      for (boolean zoo : new boolean[] {false, true}) {
        double mass = zoo ? e.getValue().zoo : e.getValue().phyto;
        var id = BiomassInspection.aggregateId(a.id, e.getKey(), zoo);
        if (mass <= 0 && a.observations.subjects.get(id) == null) continue;
        var layout = grid.layout();
        a.observations.subjects.update(
            id,
            zoo ? "Zooplankton" : "Phytoplankton",
            InspectableSubject.Kind.BIOMASS_ORGANISM,
            mass > 0,
            a.spatial(level).loaded(e.getKey()),
            layout.minX(e.getKey()) + 1.5,
            layout.centerY(e.getKey()),
            layout.minZ(e.getKey()) + 1.5,
            a.clock.now());
      }
  }
}
