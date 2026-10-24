package com.taremon.shores.ecology;

import static org.junit.jupiter.api.Assertions.*;

import java.io.StringReader;
import org.junit.jupiter.api.Test;

class ShellGeometryDocument227Test {
  @Test
  void missingOrWrongVoxelArrayHasAnExplicitDiagnosticInsteadOfANullPointer() {
    for (String json :
        java.util.List.of("null", "[]", "{}", "{\"voxels\":null}", "{\"voxels\":{}}")) {
      var error =
          assertThrows(
              IllegalArgumentException.class,
              () -> ShellGeometry.parse(new StringReader(json)),
              json);
      assertTrue(
          error.getMessage().contains("geometry object")
              || error.getMessage().contains("voxels array"));
    }
  }

  @Test
  void validCoordinatesIndicesAndPearlClassificationRemainExact() {
    var values =
        ShellGeometry.parse(
            new StringReader(
                "{\"voxels\":[{\"from\":[0,0,0],\"to\":[2,2,2],\"pivot\":[0,0,0],\"rotation\":[0,0,0],\"pearl\":true}]}"));
    assertEquals(
        java.util.List.of(new ShellGeometry.Voxel(0, -.4375, .0625, -.4375, true)), values);
    assertThrows(UnsupportedOperationException.class, () -> values.add(values.getFirst()));
  }
}
