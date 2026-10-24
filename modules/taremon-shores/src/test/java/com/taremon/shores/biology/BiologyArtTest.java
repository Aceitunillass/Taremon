package com.taremon.shores.biology;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class BiologyArtTest {
  @Test
  void fourMicrofaunaKeepSolidBodiesSmallEyesAndDistinctSilhouettes() {
    var shapes = new HashSet<String>();
    for (int v = 0; v < 4; v++) {
      var f = VisualFixture.zoo(v);
      assertTrue(f.size() > 70 && f.size() < 240);
      assertTrue(f.stream().anyMatch(a -> (a.motion().type() - 8) % 20 / 4 == 0));
      assertTrue(f.stream().anyMatch(a -> (a.motion().type() - 8) % 20 / 4 > 0));
      assertEquals(
          2,
          f.stream()
              .filter(
                  a ->
                      (a.color() >> 16 & 255) < 80
                          && java.util.stream.IntStream.range(0, 4)
                              .allMatch(i -> a.xyz()[i * 3 + 2] == -3f / 16))
              .count());
      assertTrue(f.stream().allMatch(a -> a.color() >>> 24 == 212));
      shapes.add(f.stream().map(a -> Arrays.toString(a.xyz())).toList().toString());
    }
    assertEquals(4, shapes.size());
  }

  @Test
  void solidZooAndPhytoFacesRemainOneMinecraftPixel() {
    for (int v = 0; v < 4; v++)
      for (var f : VisualFixture.zoo(v)) {
        int part = (f.motion().type() - 8) % 20 / 4;
        if (part != 0 && part != 3) continue;
        for (int i = 0; i < 4; i++) {
          double length = 0;
          for (int a = 0; a < 3; a++)
            length += Math.pow(f.xyz()[i * 3 + a] - f.xyz()[((i + 1) % 4) * 3 + a], 2);
          assertEquals(1.0 / 256, length, 1e-9);
        }
      }
  }

  @Test
  void adjacentTranslucentPixelsStillRemoveInternalFaces() {
    var p =
        List.of(
            new BiologyMesh.Pixel(2, 0, 0, 0, 0xc0ffffff, false),
            new BiologyMesh.Pixel(2, 1f / 16, 0, 0, 0xc0ffffff, false));
    int[] count = {0};
    BiologyMesh.build(p, (g, c, xyz) -> count[0]++);
    assertEquals(10, count[0]);
  }

  @Test
  void coralUsesConnectedSpongeScaleUnitsWithMonotonicGrowth() {
    var seen = new HashSet<String>();
    for (var p : BiologyVisuals.coralUnits()) {
      if (!seen.isEmpty())
        assertTrue(
            Arrays.stream(
                    new int[][] {
                      {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}
                    })
                .anyMatch(
                    d -> seen.contains((p[0] + d[0]) + ":" + (p[1] + d[1]) + ":" + (p[2] + d[2]))));
      seen.add(p[0] + ":" + p[1] + ":" + p[2]);
    }
    assertEquals(.25, BiologyVisuals.CORAL_UNIT);
    assertTrue(
        VisualFixture.organism(true, 12, 1, 77).size()
            > VisualFixture.organism(true, 1, 1, 77).size());
  }

  @Test
  void algaeConditionKeepsItsNativePlotGeometry() {
    var healthy = VisualFixture.organism(false, 2, 1, 591);
    var stressed = VisualFixture.organism(false, 2, .2f, 591);
    assertEquals(6, healthy.size());
    for (int i = 0; i < healthy.size(); i++) {
      assertArrayEquals(healthy.get(i).xyz(), stressed.get(i).xyz());
      assertTrue(healthy.get(i).texture().contains("block/algae/"));
    }
    for (int i = 1; i <= 1000; i++)
      for (int shift : new int[] {16, 8, 0})
        assertTrue(
            Math.abs(
                    (BiologyVisuals.vegetation((i - 1) / 1000.0) >> shift & 255)
                        - (BiologyVisuals.vegetation(i / 1000.0) >> shift & 255))
                <= 1);
  }

  @Test
  void algalMassAddsNativePlotsInsteadOfScalingTheirTexels() {
    var a = VisualFixture.organism(false, .5f, 1, 42);
    var b = VisualFixture.organism(false, 4, 1, 42);
    assertEquals(3, a.size());
    assertTrue(b.size() > a.size() && b.size() <= 12);
    assertEquals(255, a.getFirst().color() >>> 24);
    assertEquals(255, b.getFirst().color() >>> 24);
    assertEquals(
        1,
        b.stream()
            .flatMapToDouble(
                f -> java.util.stream.IntStream.range(0, 4).mapToDouble(i -> f.xyz()[i * 3 + 1]))
            .max()
            .orElseThrow());
  }

  @Test
  void faceShadingPreservesAlpha() {
    var colors = new HashSet<Integer>();
    BiologyMesh.build(
        List.of(new BiologyMesh.Pixel(0, 0, 0, 0, 0xc8c8c8c8, false)),
        (g, c, xyz) -> {
          assertEquals(200, c >>> 24);
          colors.add(c);
        });
    assertEquals(6, colors.size());
  }

  @Test
  void animatedPlanktonStaysInsideItsAquaticCell() {
    for (var f : VisualFixture.cell(BiologyTest.visual(100, 100)))
      for (int t = 0; t < 200; t += 7)
        for (int i = 0; i < 4; i++) {
          var pos =
              BiologyMotion.position(
                  f.xyz()[i * 3], f.xyz()[i * 3 + 1], f.xyz()[i * 3 + 2], f.motion(), t);
          for (double a : pos) assertTrue(a >= -1 && a <= 2, "animated coordinate " + a);
        }
  }

  @Test
  void fineDetailsAreZeroThicknessQuadsAndSeaButterflyFlaps() {
    var f = VisualFixture.zoo(3);
    for (var q : f) {
      int part = (q.motion().type() - 8) % 20 / 4;
      if (part != 1 && part != 2 && part != 4) continue;
      assertTrue(flat(q.xyz()));
    }
    assertTrue(
        f.stream()
            .filter(q -> (q.motion().type() - 8) % 20 / 4 == 2)
            .anyMatch(
                q ->
                    !Arrays.equals(
                        BiologyMotion.position(q.xyz()[0], q.xyz()[1], q.xyz()[2], q.motion(), 0),
                        BiologyMotion.position(
                            q.xyz()[0], q.xyz()[1], q.xyz()[2], q.motion(), 5))));
  }

  private boolean flat(float[] xyz) {
    for (int a = 0; a < 3; a++) {
      boolean same = true;
      for (int v = 1; v < 4; v++) same &= xyz[a] == xyz[v * 3 + a];
      if (same) return true;
    }
    return false;
  }

  @Test
  void fullAquaticCellsKeepSixMicrofaunaSeparatedThroughoutMotion() {
    var c = BiologyTest.visual(0, Float.MAX_VALUE);
    for (long seed = 0; seed < 32; seed++) {
      var cell =
          new BiologyNetwork.Cell(
              c.index(),
              c.revision(),
              c.waterMask(),
              seed,
              c.salinity(),
              c.oxygen(),
              c.phyto(),
              c.zoo(),
              c.detritus(),
              c.abiotic(),
              c.condition(),
              c.potential(),
              c.composition(),
              c.individuals());
      var faces = VisualFixture.cell(cell);
      var bodies = new LinkedHashMap<Integer, List<VisualFixture.Face>>();
      for (var f : faces) bodies.computeIfAbsent(f.motion().pivot(), k -> new ArrayList<>()).add(f);
      assertEquals(
          3, bodies.size(), "Extreme zooplankton uses three separated macroscopic aggregates");
      for (int t = 0; t < 240; t += 5) {
        var bounds = new ArrayList<double[]>();
        for (var body : bodies.values()) {
          double[] b = {
            Double.POSITIVE_INFINITY,
            Double.POSITIVE_INFINITY,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
            Double.NEGATIVE_INFINITY
          };
          for (var f : body)
            for (int v = 0; v < 4; v++) {
              var pos =
                  BiologyMotion.position(
                      f.xyz()[v * 3], f.xyz()[v * 3 + 1], f.xyz()[v * 3 + 2], f.motion(), t);
              for (int a = 0; a < 3; a++) {
                b[a] = Math.min(b[a], pos[a]);
                b[a + 3] = Math.max(b[a + 3], pos[a]);
              }
            }
          bounds.add(b);
        }
        for (int a = 0; a < bounds.size(); a++)
          for (int b = a + 1; b < bounds.size(); b++) {
            var x = bounds.get(a);
            var y = bounds.get(b);
            boolean apart = false;
            for (int axis = 0; axis < 3; axis++)
              apart |= x[axis + 3] <= y[axis] || y[axis + 3] <= x[axis];
            assertTrue(apart, "seed=" + seed + ", time=" + t + ", pair=" + a + "," + b);
          }
      }
    }
  }

  @Test
  void exportProductionFacesForArtReview() throws Exception {
    var scenes = new LinkedHashMap<String, List<VisualFixture.Face>>();
    for (int v = 0; v < 4; v++) scenes.put("zoo_" + v, VisualFixture.zoo(v));
    for (int i = 0; i < 5; i++)
      scenes.put("algae_" + i, VisualFixture.organism(false, 1, 1 - i * .25f, 591));
    for (int i = 0; i < 3; i++)
      scenes.put("coral_" + i, VisualFixture.organism(true, new float[] {1, 5, 12}[i], 1, 591));
    for (int i = 0; i < 5; i++)
      scenes.put("coral_palette_" + i, VisualFixture.organism(true, 12, 1, 590 + i));
    for (int mass : new int[] {1, 100})
      for (float condition : new float[] {0, 1})
        scenes.put(
            "phyto_" + mass + "_" + (int) condition,
            VisualFixture.cell(VisualFixture.visual(mass, 0, condition)));
    scenes.put("zoo_density", VisualFixture.cell(BiologyTest.visual(0, 100)));
    for (int stage : new int[] {1, 5, 12})
      scenes.put("sponge_" + stage, SpongeCapture.stage(stage));
    var root = new JsonObject();
    for (var e : scenes.entrySet()) {
      var faces = new JsonArray();
      for (var f : e.getValue()) {
        var q = new JsonObject();
        q.addProperty("group", f.group());
        q.addProperty("color", Integer.toUnsignedLong(f.color()));
        q.addProperty("texture", f.texture());
        q.add("motion", new Gson().toJsonTree(f.motion()));
        q.add("xyz", new Gson().toJsonTree(f.xyz()));
        q.add("uv", new Gson().toJsonTree(f.uv()));
        faces.add(q);
      }
      root.add(e.getKey(), faces);
    }
    var path = Path.of("build/validation/art-faces.json");
    Files.createDirectories(path.getParent());
    Files.writeString(path, new Gson().toJson(root));
  }
}
