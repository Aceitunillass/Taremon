package com.taremon.shores.ecology;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.*;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

class ShellResourceValidation100Test {
  static final String VALID = "{\"from\":[0,0,0],\"to\":[2,2,2],\"pivot\":[0,0,0],\"rotation\":[0,0,0]}";

  @Test void allPackagedShellCoordinatesAndSupportIndicesMatchThePreviousImplementation() throws Exception {
    var folder = java.nio.file.Path.of("src/main/resources/assets/taremon_shores/shell_growth");
    int checked = 0;
    try (var files = java.nio.file.Files.list(folder)) {
      for (var file : files.filter(p -> p.toString().endsWith(".json"))
          // These two files are audit reports, not shell geometries.
          .filter(p -> !java.util.Set.of("CHIBI_FIDELITY_REPORT.json", "ENTITY_GRID_REPORT.json").contains(p.getFileName().toString()))
          .sorted().toList()) {
        var source = java.nio.file.Files.readString(file);
        var expected = ReferenceShellGeometry100.parse(new StringReader(source));
        var actual = ShellGeometry.parse(new StringReader(source));
        assertEquals(expected.size(), actual.size(), file.toString());
        String kind = file.getFileName().toString().replace(".json", "");
        for (int i = 0; i < expected.size(); i++) {
          var before = expected.get(i);var after = actual.get(i);
          assertEquals(before.index(), after.index());assertEquals(before.pearl(), after.pearl());
          assertEquals(before.x(), after.x());assertEquals(before.y(), after.y());assertEquals(before.z(), after.z());
          int parent = ShellSupports.parent(kind, i);
          assertTrue(parent >= -1 && parent < actual.size());
        }
        checked++;
      }
    }
    assertTrue(checked > 10, "Check real packaged geometries, not a synthetic subset");
  }

  @Test void drillingNeverStartsOnPearlsAndOrdinarySurfaceBoresStayExact() throws Exception {
    int pearls = 0, ordinary = 0;
    var folder = java.nio.file.Path.of("src/main/resources/assets/taremon_shores/shell_growth");
    try (var files = java.nio.file.Files.list(folder)) {
      for (var file : files.filter(p -> p.toString().endsWith(".json"))
          // These two files are audit reports, not shell geometries.
          .filter(p -> !java.util.Set.of("CHIBI_FIDELITY_REPORT.json", "ENTITY_GRID_REPORT.json").contains(p.getFileName().toString()))
          .sorted().toList()) {
        String kind = file.getFileName().toString().replace(".json", "");
        var geometry = ShellGeometry.voxels(kind);
        for (var voxel : geometry) {
          if (voxel.pearl()) {
            assertTrue(ShellGeometry.bore(kind, voxel.index()).isEmpty());
            pearls++;
          } else if (voxel.index() % 127 == 0) {
            assertEquals(ReferenceShellGeometry100.bore(kind, voxel.index()), ShellGeometry.bore(kind, voxel.index()));
            ordinary++;
          }
        }
      }
    }
    assertTrue(pearls > 0);assertTrue(ordinary > 10);
  }

  @Test void voxelTypeErrorsIncludeResourceAndIndex() {
    for (String bad : new String[] {"null", "true", "[]", "1", "\"voxel\""}) {
      var ex = assertThrows(IllegalArgumentException.class, () -> ShellResourceDocument.read(
          new StringReader("{\"voxels\":[" + VALID + "," + bad + "]}"), "fixture.json"));
      assertTrue(ex.getMessage().contains("fixture.json#voxels[1]"));
    }
  }

  @Test void malformedVectorsAreRejectedWithTheirFieldAndLocation() {
    for (String bad : new String[] {"null", "{}", "[0,0]", "[0,0,0,0]", "[0,null,0]", "[0,\"NaN\",0]", "[0,\"Infinity\",0]", "[0,true,0]"}) {
      String voxel = VALID.replace("\"from\":[0,0,0]", "\"from\":" + bad);
      var ex = assertThrows(IllegalArgumentException.class, () -> ShellResourceDocument.read(
          new StringReader("{\"voxels\":[" + voxel + "]}"), "fixture.json"));
      assertTrue(ex.getMessage().contains("fixture.json#voxels[0].from"));
    }
  }

  @Test void validationPreservesOriginalCoordinateValuesAndOrder() {
    var rows = ShellResourceDocument.read(new StringReader("{\"voxels\":[" + VALID + "," + VALID + "]}"), "valid.json");
    assertEquals(2, rows.size());
    assertEquals(JsonParser.parseString(VALID), rows.get(0));
    assertEquals(rows.get(0), rows.get(1));
  }

  @Test void ordinaryHistoricalConversionKeepsExactArithmeticAndNoMetadataKeepsOne() {
    assertEquals(1, LegacyShellScale.read(new JsonObject(), "old.json"));
    for (int count : new int[] {0, 1, 17, 256, 10000}) {
      for (int removed : new int[] {1, 7, 1024}) {
        var d = new JsonObject();d.addProperty("count", count);d.addProperty("removed_interior_voxels", removed);
        assertEquals((double) count / (count + removed), LegacyShellScale.read(d, "old.json"));
      }
    }
  }

  @Test void historicalCountsRejectInvalidDenominatorsAndAvoidIntegerOverflow() {
    for (String counts : new String[] {"0,0", "-1,2", "1,-2", "1.5,2", "\"NaN\",2", "1,null"}) {
      String[] v = counts.split(",");
      var d = JsonParser.parseString("{\"count\":" + v[0] + ",\"removed_interior_voxels\":" + v[1] + "}").getAsJsonObject();
      assertThrows(IllegalArgumentException.class, () -> LegacyShellScale.read(d, "legacy.json"));
    }
    var d = new JsonObject();d.addProperty("count", Integer.MAX_VALUE);d.addProperty("removed_interior_voxels", Integer.MAX_VALUE);
    assertEquals(.5, LegacyShellScale.read(d, "large.json"));
  }
}
