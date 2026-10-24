package com.taremon.shores.biology;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import com.taremon.anchorlib.environment.CellKey3D;
import com.taremon.anchorlib.environment.MarineCellGrid;
import net.minecraft.nbt.*;

class BiologyCorrectionTest {
  private CellResources wet(long seed) {
    var c = new CellResources(seed);
    c.known = c.aquatic = true;
    return c;
  }

  @Test
  void bothPlanktonReallyTransferToAnotherCellAndConserveMass() {
    var a = wet(1);
    var b = wet(2);
    a.phyto = 100;
    a.zoo = 20;
    a.zooCondition = .8;
    a.zooComposition = .25;
    a.phytoVisualCondition = .4;
    double mass = a.mass() + b.mass();
    assertEquals(12, PlanktonMigration.transfer(a, b, false, .12));
    assertEquals(2.4, PlanktonMigration.transfer(a, b, true, .12));
    assertEquals(mass, a.mass() + b.mass(), 1e-12);
    assertEquals(.4, b.phytoVisualCondition);
    assertEquals(.8, b.zooCondition);
    assertEquals(.25, b.zooComposition);
    assertNotEquals(a.visualSeed, b.visualSeed);
  }

  @Test
  void transfersCannotMoveToDryUnknownOrSameCell() {
    var a = wet(1);
    var b = wet(2);
    a.phyto = a.zoo = 10;
    b.aquatic = false;
    assertEquals(0, PlanktonMigration.transfer(a, b, true, .12));
    b.aquatic = true;
    b.known = false;
    assertEquals(0, PlanktonMigration.transfer(a, b, false, .12));
    assertEquals(0, PlanktonMigration.transfer(a, a, true, .12));
    assertEquals(20, a.mass());
  }

  @Test
  void retiredDestinationCeilingCannotBlockMassTransfer() {
    var a = wet(1);
    var b = wet(2);
    a.phyto = 100;
    b.phyto = CellResources.MAX_MASS - 1;
    double before = a.mass() + b.mass();
    assertEquals(12, PlanktonMigration.transfer(a, b, false, .12));
    assertEquals(before, a.mass() + b.mass(), 1e-8);
    assertEquals(CellResources.MAX_MASS + 11, b.phyto);
  }

  @Test
  void migrationNeverMovesSessileIdsOrAnchors() {
    var store = new BiologyStore(UUID.randomUUID());
    long other = CellKey3D.neighbor(0, 0, 1);
    var a = store.cell(0);
    var b = store.cell(other);
    a.known = a.aquatic = b.known = b.aquatic = true;
    var alga = store.spawn(0, SessileOrganism.Kind.MACROALGAE);
    var coral = store.spawn(0, SessileOrganism.Kind.CORAL);
    var savedAlga = alga.save();
    var savedCoral = coral.save();
    a.phyto = a.zoo = 20;
    PlanktonMigration.transfer(a, b, false, .12);
    PlanktonMigration.transfer(a, b, true, .12);
    assertEquals(savedAlga, alga.save());
    assertEquals(savedCoral, coral.save());
    assertEquals(2, store.at(0).size());
    assertTrue(store.at(other).isEmpty());
  }

  @Test
  void movedMassAndPigmentSurviveSaveLoadWithoutSchemaMigration() {
    UUID id = UUID.randomUUID();
    var s = new BiologyStore(id);
    var a = s.cell(0);
    var b = s.cell(CellKey3D.neighbor(0, 2, 1));
    a.known = a.aquatic = b.known = b.aquatic = true;
    a.phyto = 40;
    a.zoo = 10;
    a.phytoVisualCondition = .25;
    PlanktonMigration.transfer(a, b, false, .12);
    PlanktonMigration.transfer(a, b, true, .12);
    var copy = new BiologyStore(id);
    copy.load(s.save(), 500);
    assertEquals(s.save(), copy.save());
    var legacy = a.save();
    legacy.remove("PhytoVisualCondition");
    assertEquals(1, CellResources.load(legacy).phytoVisualCondition);
  }

  @Test
  void aquaticNeighborsMustShareAnOpenWaterBoundary() {
    for (int axis = 0; axis < 3; axis++)
      for (int sign : new int[] {-1, 1}) {
        assertTrue(PlanktonMigration.connected(0x7ffffff, 0x7ffffff, axis, sign));
        assertFalse(PlanktonMigration.connected(1 << 13, 1 << 13, axis, sign));
        assertFalse(PlanktonMigration.connected(0x7ffffff, 0, axis, sign));
      }
    for (int i = 0; i < MarineCellGrid.cellCount(); i++) {
      long k = MarineCellGrid.keyAtIndex(i);
      for (int axis = 0; axis < 3; axis++) {
        int coordinate = axis == 0 ? CellKey3D.x(k) : axis == 1 ? CellKey3D.y(k) : CellKey3D.z(k);
        if (coordinate == 10)
          assertEquals(-1, MarineCellGrid.index(CellKey3D.neighbor(k, axis, 1)));
      }
    }
  }

  @Test
  void pigmentIsContinuousPausedAndSharedWithMacroalgae() {
    var c = wet(1);
    c.phyto = 10;
    c.abiotic = 10;
    double original = c.phytoVisualCondition;
    c.advance(0, true, 1, .5);
    assertEquals(original, c.phytoVisualCondition);
    c.advance(20, true, 1, .5);
    assertTrue(c.phytoVisualCondition > 0 && c.phytoVisualCondition < original);
    for (int i = 0; i <= 1000; i++) {
      double condition = i / 1000.0;
      var phyto = VisualFixture.cell(VisualFixture.visual(2000, 0, (float) condition));
      var macro = VisualFixture.organism(false, 1, (float) condition, 591);
      assertEquals(BiologyVisuals.vegetation((float) condition), macro.get(0).color() & 0xffffff);
      assertTrue(
          phyto.stream().allMatch(f -> f.texture().equals("taremon_shores:block/biomass_haze")));
    }
    assertNotEquals(BiologyVisuals.vegetation(0), BiologyVisuals.vegetation(1));
  }

  @Test
  void lowSourceCountsCannotSaturateScalarOrPalette() {
    assertEquals(.5, SalinityResponse.target(0, 0));
    double one = SalinityResponse.target(.85, 0),
        two = SalinityResponse.target(1.7, 0),
        many = SalinityResponse.target(22.95, 0);
    assertTrue(one > .5 && one < .56);
    assertTrue(two > one && two < .60);
    assertTrue(many > .95 && many < 1);
    assertEquals(0x087F87, BiologyVisuals.salinityColor(1));
    assertNotEquals(BiologyVisuals.salinityColor(1), BiologyVisuals.salinityColor(two));
  }

  @Test
  void salinityProgressionIsContinuousAndEndpointRemainsTurquoise() {
    int last = BiologyVisuals.salinityColor(0);
    double lumaLast = 0;
    for (int i = 0; i <= 1000; i++) {
      int c = BiologyVisuals.salinityColor(i / 1000.0);
      for (int shift : new int[] {16, 8, 0})
        assertTrue(Math.abs((c >> shift & 255) - (last >> shift & 255)) <= 1);
      double luma = .2126 * (c >> 16 & 255) + .7152 * (c >> 8 & 255) + .0722 * (c & 255);
      assertTrue(luma >= lumaLast - .3);
      lumaLast = luma;
      last = c;
    }
  }

  @Test
  void seagrassBaseIsPinnedWithDistinctPhasesAndPauseIsExact() {
    var a = VisualFixture.organism(false, 1, 1, 12);
    var b = VisualFixture.organism(false, 1, 1, 99);
    assertNotEquals(a.get(0).motion().phase(), b.get(0).motion().phase());
    boolean someFlexibleVertexMoves = false;
    for (var f : a)
      for (int i = 0; i < 4; i++) {
        float x = f.xyz()[i * 3], y = f.xyz()[i * 3 + 1], z = f.xyz()[i * 3 + 2];
        assertArrayEquals(
            BiologyMotion.position(x, y, z, f.motion(), 23),
            BiologyMotion.position(x, y, z, f.motion(), 23));
        if (y == 0)
          assertArrayEquals(
              new double[] {x, y, z}, BiologyMotion.position(x, y, z, f.motion(), 123), 1e-8);
        else if (Math.abs(x) < .5 || Math.abs(z) < .5) {
          // Some interior vertices lie on a zero-amplitude/pivot boundary.
          // Only the flexible assembly, not every vertex, must animate.
          someFlexibleVertexMoves |= !Arrays.equals(
              BiologyMotion.position(x, y, z, f.motion(), 0),
              BiologyMotion.position(x, y, z, f.motion(), 7));
        } else
          assertArrayEquals(new double[] {x,y,z},
              BiologyMotion.position(x,y,z,f.motion(),123),1e-8,
              "Plot corners stay pinned rather than entering adjacent blocks");
      }
    assertTrue(someFlexibleVertexMoves, "Seagrass must sway at least at one interior vertex");
  }

  @Test
  void bloomZooPatchesHaveIndependentPhases() {
    var faces = VisualFixture.cell(BiologyTest.visual(0, 2000));
    assertEquals(12, faces.size());
    assertTrue(faces.stream().allMatch(f -> f.motion().type() == 97));
    assertTrue(faces.stream().map(f -> f.motion().phase()).distinct().count() > 1);
  }

  @Test
  void planktonShaderHasActiveBodyAndAppendageMotion() {
    for (int variant = 0; variant < 4; variant++) {
      var f = VisualFixture.zoo(variant).get(0);
      assertFalse(
          Arrays.equals(
              BiologyMotion.position(f.xyz()[0], f.xyz()[1], f.xyz()[2], f.motion(), 0),
              BiologyMotion.position(f.xyz()[0], f.xyz()[1], f.xyz()[2], f.motion(), 5)));
    }
    var f = VisualFixture.cell(BiologyTest.visual(2000, 0)).get(0);
    assertFalse(
        Arrays.equals(
            BiologyMotion.position(f.xyz()[0], f.xyz()[1], f.xyz()[2], f.motion(), 0),
            BiologyMotion.position(f.xyz()[0], f.xyz()[1], f.xyz()[2], f.motion(), 5)));
  }

  @Test
  void exportSpongeScaleMotionAndMeshingMetrics() throws Exception {
    var field =
        Class.forName("com.taremon.shores.client.PorousBodyRenderer").getDeclaredField("PIECES");
    field.setAccessible(true);
    float[][] pieces = (float[][]) field.get(null);
    assertEquals(12, pieces.length);
    for (var piece : pieces)
      for (int axis = 0; axis < 3; axis++)
        assertEquals(BiologyVisuals.CORAL_UNIT, piece[axis + 3] - piece[axis]);
    var directory = java.nio.file.Path.of("build/validation");
    java.nio.file.Files.createDirectories(directory);
    java.nio.file.Files.writeString(
        directory.resolve("sponge-reference.json"), new com.google.gson.Gson().toJson(pieces));
    var reference = new com.google.gson.JsonArray();
    var faces = new ArrayList<VisualFixture.Face>();
    for (int i = 0; i < 4; i++) faces.addAll(VisualFixture.zoo(i));
    faces.addAll(VisualFixture.organism(false, 1, 1, 123));
    faces.addAll(VisualFixture.cell(BiologyTest.visual(100, 0)));
    faces.addAll(VisualFixture.cell(BiologyTest.visual(0, 100)));
    for (int i = 0; i < faces.size(); i += 11) {
      var f = faces.get(i);
      for (int time : new int[] {0, 5, 17}) {
        var item = new com.google.gson.JsonObject();
        item.add("face", new com.google.gson.Gson().toJsonTree(f));
        item.addProperty("time", time);
        var positions = new com.google.gson.JsonArray();
        for (int v = 0; v < 4; v++)
          positions.add(
              new com.google.gson.Gson()
                  .toJsonTree(
                      BiologyMotion.position(
                          f.xyz()[v * 3],
                          f.xyz()[v * 3 + 1],
                          f.xyz()[v * 3 + 2],
                          f.motion(),
                          time)));
        item.add("expected", positions);
        reference.add(item);
      }
    }
    java.nio.file.Files.writeString(
        directory.resolve("motion-reference.json"), new com.google.gson.Gson().toJson(reference));
    long start = System.nanoTime();
    int count = 0;
    for (int n = 0; n < 200; n++) count += VisualFixture.cell(BiologyTest.visual(100, 100)).size();
    long elapsed = System.nanoTime() - start;
    var metrics = new com.google.gson.JsonObject();
    metrics.addProperty("representative_cell_faces", count / 200);
    metrics.addProperty("mean_geometry_build_ms", elapsed / 200e6);
    metrics.addProperty("samples", 200);
    metrics.addProperty("vbo_page_faces", 60000);
    metrics.addProperty(
        "draws_per_anchor", "one per nonempty material page; no camera-selected cell cap");
    metrics.addProperty("vertex_stride_bytes", 36);
    metrics.addProperty("migration_source_cells_per_tick", PlanktonMigration.WORK_BUDGET);
    java.nio.file.Files.writeString(
        directory.resolve("BENCHMARK.json"), new com.google.gson.Gson().toJson(metrics));
  }

  @Test
  void actualVboFormatHasLightmapAndMotionFieldsAtExpectedOffsets() {
    var f = com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY;
    assertEquals(36, f.getVertexSize());
    var offsets = f.getOffsetsByElement();
    assertEquals(24, offsets[com.mojang.blaze3d.vertex.VertexFormatElement.UV1.id()]);
    assertEquals(28, offsets[com.mojang.blaze3d.vertex.VertexFormatElement.UV2.id()]);
    assertEquals(32, offsets[com.mojang.blaze3d.vertex.VertexFormatElement.NORMAL.id()]);
  }

  @Test
  void animatedMicrofaunaCannotLeaveAnIsolatedWetBlock() {
    var c = BiologyTest.visual(100, 100);
    for (long seed = 0; seed < 16; seed++) {
      var single =
          new BiologyNetwork.Cell(
              c.index(),
              c.revision(),
              1 << 13,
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
      for (var f : VisualFixture.cell(single))
        for (int t = 0; t < 250; t += 5)
          for (int v = 0; v < 4; v++) {
            var pos =
                BiologyMotion.position(
                    f.xyz()[v * 3], f.xyz()[v * 3 + 1], f.xyz()[v * 3 + 2], f.motion(), t);
            for (double a : pos)
              assertTrue(
                  a >= 0 && a <= 1,
                  "seed="
                      + seed
                      + ", type="
                      + f.motion().type()
                      + ", animated wet block coordinate="
                      + a);
          }
    }
  }

  @Test
  void lightProbeCacheIsBoundedEvictsStalePositionsAndNeverDefaultsToFullbright() {
    var cache = new com.taremon.shores.client.BiologyLighting();
    cache.begin();
    var m = new BiologyVisuals.Motion(0, 0, 0, 0, 0, 0);
    for (int i = 0; i < com.taremon.shores.client.BiologyLighting.MAX_PROBES + 10; i++)
      assertEquals(-1, cache.request(i, 0, 0, m));
    cache.end();
    assertEquals(com.taremon.shores.client.BiologyLighting.MAX_PROBES, cache.size());
    cache.begin();
    cache.request(0, 0, 0, m);
    cache.end();
    assertEquals(1, cache.size());
    assertTrue(com.taremon.shores.client.BiologyLighting.SAMPLE_BUDGET <= 512);
  }
}
