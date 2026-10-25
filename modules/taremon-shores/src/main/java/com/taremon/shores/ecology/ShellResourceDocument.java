package com.taremon.shores.ecology;

import com.google.gson.*;
import java.io.Reader;

/** Shared structural validation; never transforms coordinates or changes canonical voxel indices. */
final class ShellResourceDocument {
  static JsonArray read(Reader reader, String resource) {
    var document = JsonParser.parseReader(reader);
    if (!document.isJsonObject()) throw invalid(resource, "Expected shell geometry object");
    var rows = document.getAsJsonObject().get("voxels");
    if (rows == null || !rows.isJsonArray()) throw invalid(resource, "Expected shell voxels array");
    var voxels = rows.getAsJsonArray();
    for (int i = 0; i < voxels.size(); i++) {
      String at = resource + "#voxels[" + i + "]";
      if (!voxels.get(i).isJsonObject()) throw invalid(at, "Expected voxel object");
      var voxel = voxels.get(i).getAsJsonObject();
      for (String field : new String[] {"from", "to", "pivot", "rotation"}) vector(voxel, field, at);
    }
    return voxels;
  }

  static JsonArray vector(JsonObject voxel, String field, String resource) {
    var value = voxel.get(field);
    if (value == null || !value.isJsonArray() || value.getAsJsonArray().size() != 3)
      throw invalid(resource + "." + field, "Expected three shell coordinates");
    var array = value.getAsJsonArray();
    for (int i = 0; i < 3; i++) {
      try {
        if (!array.get(i).isJsonPrimitive() || !Double.isFinite(array.get(i).getAsDouble()))
          throw invalid(resource + "." + field + "[" + i + "]", "Non-finite or non-numeric shell coordinate");
      } catch (NumberFormatException ex) {
        throw invalid(resource + "." + field + "[" + i + "]", "Non-numeric shell coordinate");
      }
    }
    return array;
  }

  private static IllegalArgumentException invalid(String path, String detail) {
    return new IllegalArgumentException(detail + ": " + path);
  }

  private ShellResourceDocument() {}
}
