package com.taremon.shores.biology;

import com.taremon.anchorlib.environment.CellKey3D;
import java.util.*;

/** Ephemeral broad phase for a synchronous, read-only settlement search. Never retained across ticks. */
final class SessileQuery {
  private record Entry(SessileOrganism organism, int order) {}

  private final Collection<SessileOrganism> organisms;
  private final Map<Long, List<Entry>> buckets = new HashMap<>();
  private final IdentityHashMap<SessileOrganism, List<BiologyLayout.Bounds>> bounds =
      new IdentityHashMap<>();
  private boolean indexed, finite = true;
  long indexedOrganisms, candidateVisits, shapeBuilds;

  SessileQuery(Collection<SessileOrganism> organisms) {
    this.organisms = organisms;
  }

  private static int bucket(double value) {
    return (int) Math.floor(value / 4);
  }

  private void index() {
    if (indexed) return;
    indexed = true;
    int order = 0;
    for (var o : organisms) {
      indexedOrganisms++;
      if (!Double.isFinite(o.x + o.y + o.z)) {
        finite = false;
        continue;
      }
      int x = bucket(o.x), y = bucket(o.y), z = bucket(o.z);
      if (x < CellKey3D.MIN
          || x > CellKey3D.MAX
          || y < CellKey3D.MIN
          || y > CellKey3D.MAX
          || z < CellKey3D.MIN
          || z > CellKey3D.MAX) {
        finite = false;
        continue;
      }
      buckets
          .computeIfAbsent(CellKey3D.pack(x, y, z), k -> new ArrayList<>())
          .add(new Entry(o, order++));
    }
  }

  Collection<SessileOrganism> candidates(BiologyLayout.Bounds body) {
    index();
    double x = (body.x0() + body.x1()) * .5,
        y = (body.y0() + body.y1()) * .5,
        z = (body.z0() + body.z1()) * .5;
    if (!finite
        || !Double.isFinite(x + y + z)
        || Math.abs(x) > 1000000
        || Math.abs(y) > 1000000
        || Math.abs(z) > 1000000) {
      candidateVisits += organisms.size();
      return organisms;
    }
    var found = new ArrayList<Entry>();
    for (int X = bucket(x - 4); X <= bucket(x + 4); X++)
      for (int Y = bucket(y - 4); Y <= bucket(y + 4); Y++)
        for (int Z = bucket(z - 4); Z <= bucket(z + 4); Z++) {
          var list = buckets.get(CellKey3D.pack(X, Y, Z));
          if (list != null) found.addAll(list);
        }
    found.sort(Comparator.comparingInt(Entry::order));
    candidateVisits += found.size();
    return found.stream().map(Entry::organism).toList();
  }

  List<BiologyLayout.Bounds> bounds(
      SessileOrganism o, com.taremon.anchorlib.environment.AnchorGeometry geometry) {
    return bounds.computeIfAbsent(
        o,
        k -> {
          shapeBuilds++;
          var visual =
              new BiologyNetwork.Individual(
                  o.id,
                  (byte) 1,
                  o.visualSeed,
                  (float) o.x,
                  (float) o.y,
                  (float) o.z,
                  (byte) o.face,
                  (float) o.biomass,
                  1);
          var cell =
              new BiologyNetwork.Cell(
                      geometry.index(o.cellKey),
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      List.of(visual))
                  .inGeometry(geometry);
          return BiologyLayout.solid(cell, List::of);
        });
  }
}
