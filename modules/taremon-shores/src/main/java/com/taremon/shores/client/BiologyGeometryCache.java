package com.taremon.shores.client;

import com.taremon.shores.biology.*;
import com.taremon.anchorlib.environment.CellKey3D;
import java.util.*;

/** Exact cell inputs, not the quantized display signature. No animation time or mutable pose is cached. */
final class BiologyGeometryCache {
  record Face(int color, String texture, BiologyVisuals.Motion motion, float[] xyz, float[] uv) {
    boolean same(Face other) {
      return this == other
          || color == other.color
              && texture.equals(other.texture)
              && motion.equals(other.motion)
              && Arrays.equals(xyz, other.xyz)
              && Arrays.equals(uv, other.uv);
    }
  }

  private record Entry(
      BiologyNetwork.Cell cell,
      List<BiologyLayout.Bounds> obstacles,
      List<List<Face>> groups,
      long resourceScale,
      List<BiologyVisuals.ModelQuad> grass,
      BiomassVisibility.Appearance appearance) {}

  private final Map<Integer, Entry> entries = new HashMap<>();
  private final Map<Integer, BiomassVisibility.Appearance> optics = new HashMap<>();
  private record OpticalSample(BiologyNetwork.Cell source, BiomassVisibility.Appearance result) {}
  private record SignatureSample(BiologyNetwork.Cell source, BiomassVisibility.Appearance optical,
                                 long result) {}
  private final Map<Integer, OpticalSample> opticalSamples = new HashMap<>();
  private final Map<Integer, SignatureSample> signatures = new HashMap<>();

  BiomassVisibility.Appearance appearance(BiologyNetwork.Cell c) {
    var seen = opticalSamples.get(c.index());
    if (seen != null && seen.source == c) return seen.result;
    // Schmitt-band continuity still depends on the last visible band, not the last packet.
    var a = BiologyVisuals.appearance(c, optics.get(c.index()));
    optics.put(c.index(), a);
    opticalSamples.put(c.index(), new OpticalSample(c, a));
    return a;
  }

  long visualSignature(BiologyNetwork.Cell c) {
    var optical = appearance(c);
    var previous = signatures.get(c.index());
    if (previous != null && previous.source == c && previous.optical.equals(optical))
      return previous.result;
    long result = BiologyVisuals.visualSignature(c, optical);
    signatures.put(c.index(), new SignatureSample(c, optical, result));
    return result;
  }

  long generated, reused;
  boolean contains(int index){return entries.containsKey(index); }

  void clear() {
    entries.clear();
    optics.clear();
    opticalSamples.clear();
    signatures.clear();
  }

  void retain(Set<Integer> indices) {
    entries.keySet().retainAll(indices);
    optics.keySet().retainAll(indices);
    opticalSamples.keySet().retainAll(indices);
    signatures.keySet().retainAll(indices);
  }

  List<List<Face>> cell(
      BiologyNetwork.Cell cell,
      BiologyVisuals.Seagrass grass,
      Collection<BiologyLayout.Bounds> reservations) {
    var optical = appearance(cell);
    long key = cell.geometry().keyAtIndex(cell.index());
    float x = CellKey3D.x(key) * 3, y = CellKey3D.y(key) * 3, z = CellKey3D.z(key) * 3;
    var box = new BiologyLayout.Bounds(x - 1, y - 1, z - 1, x + 2, y + 2, z + 2);
    var obstacles = reservations.stream().filter(box::intersects).toList();
    long scale = Double.doubleToLongBits(BiologyRates.get("resource_scale"));
    var grassQuads = grass.quads();
    var old = entries.get(cell.index());
    if (old != null
        && old.appearance.equals(optical)
        && sameGeometry(old.cell, cell)
        && old.resourceScale == scale
        && old.grass == grassQuads
        && old.obstacles.equals(obstacles)) {
      reused++;
      return old.groups;
    }
    var groups = List.of(new ArrayList<Face>(), new ArrayList<Face>(), new ArrayList<Face>());
    BiologyVisuals.cell(
        cell,
        grass,
        obstacles,
        optical,
        (g, c, t, m, xyz, uv) -> {
          if ((c >>> 24) > 0) groups.get(g).add(new Face(c, t, m, xyz, uv));
        });
    var result = groups.stream().map(List::copyOf).toList();
    entries.put(cell.index(), new Entry(cell, obstacles, result, scale, grassQuads, optical));
    generated++;
    return result;
  }

  private static boolean sameGeometry(BiologyNetwork.Cell a, BiologyNetwork.Cell b) {
    return a.index() == b.index()
        && a.geometry().equals(b.geometry())
        && a.waterMask() == b.waterMask()
        && a.seed() == b.seed()
        && a.phytoState().activity() == b.phytoState().activity()
        && a.zooState().activity() == b.zooState().activity()
        && sameIndividuals(a.individuals(), b.individuals());
  }
  private static boolean sameIndividuals(List<BiologyNetwork.Individual> a,List<BiologyNetwork.Individual> b) {
    if(a.size()!=b.size())return false;
    for(int i=0;i<a.size();i++) {
      var x=a.get(i);var y=b.get(i);
      if(x.equals(y))continue;
      if(x.kind()!=0 || y.kind()!=0 || !x.id().equals(y.id()) || x.seed()!=y.seed()
          || x.x()!=y.x() || x.y()!=y.y() || x.z()!=y.z() || x.face()!=y.face()
          || x.algalMorph()!=y.algalMorph() || x.phenotype()!=y.phenotype()
          || AlgalGeometry.mask(x)!=AlgalGeometry.mask(y) || AlgalGeometry.color(x)!=AlgalGeometry.color(y))return false;
    }
    return true;
  }

}
