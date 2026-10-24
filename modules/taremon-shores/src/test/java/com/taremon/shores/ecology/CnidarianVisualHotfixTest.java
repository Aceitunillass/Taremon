package com.taremon.shores.ecology;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class CnidarianVisualHotfixTest {
  private final List<String> rigs =
      List.of(
          "cnidarian_anemone",
          "cnidarian_baby_polyp",
          "cnidarian_shell_attached_polyp",
          "cnidarian_jellyfish");

  private JsonArray bones(String name) throws Exception {
    try (var r =
        new java.io.InputStreamReader(
            Objects.requireNonNull(
                getClass()
                    .getResourceAsStream("/assets/taremon_shores/geo/" + name + ".geo.json")))) {
      return JsonParser.parseReader(r)
          .getAsJsonObject()
          .getAsJsonArray("minecraft:geometry")
          .get(0)
          .getAsJsonObject()
          .getAsJsonArray("bones");
    }
  }

  private boolean strand(JsonObject b) {
    return b.get("name").getAsString().matches("(tentacle|cirrus|oral)_\\d+");
  }

  @Test
  void neutralStrandsAreVerticalSinglePlanesWithNativeTexels() throws Exception {
    for (String rig : rigs) {
      int n = 0;
      for (var q : bones(rig)) {
        var b = q.getAsJsonObject();
        if (!strand(b)) continue;
        assertFalse(b.has("rotation"));
        for (var v : b.getAsJsonArray("cubes")) {
          n++;
          var c = v.getAsJsonObject();
          if (c.has("rotation")) {
            var rotation = c.getAsJsonArray("rotation");
            assertEquals(0, rotation.get(0).getAsDouble());
            assertEquals(0, rotation.get(2).getAsDouble());
            assertTrue(Math.abs(rotation.get(1).getAsDouble()) <= 35);
            assertEquals(
                b.get("pivot"), c.get("pivot"), "Fan rotates at its anatomical attachment");
          }
          var s = c.getAsJsonArray("size");
          assertTrue(s.get(1).getAsInt() > 0);
          assertTrue(s.get(0).getAsInt() == 0 || s.get(2).getAsInt() == 0);
          var uv = c.getAsJsonObject("uv");
          assertEquals(1, uv.size(), "One quad, rendered from both sides; no coincident backface");
          var f = uv.entrySet().iterator().next();
          var wh = f.getValue().getAsJsonObject().getAsJsonArray("uv_size");
          assertEquals(1, wh.get(0).getAsInt());
          assertEquals(s.get(1).getAsInt(), wh.get(1).getAsInt());
        }
      }
      assertTrue(n >= 12);
    }
  }

  @Test
  void neutralStrandsNeverShareCoplanarArea() throws Exception {
    for (String rig : rigs) {
      var cubes = new ArrayList<JsonObject>();
      for (var q : bones(rig)) {
        var b = q.getAsJsonObject();
        if (strand(b)) b.getAsJsonArray("cubes").forEach(c -> cubes.add(c.getAsJsonObject()));
      }
      for (int i = 0; i < cubes.size(); i++)
        for (int j = i + 1; j < cubes.size(); j++) {
          var a = cubes.get(i);
          var b = cubes.get(j);
          for (int plane : new int[] {0, 2}) {
            var as = a.getAsJsonArray("size");
            var bs = b.getAsJsonArray("size");
            var ao = a.getAsJsonArray("origin");
            var bo = b.getAsJsonArray("origin");
            if (as.get(plane).getAsDouble() != 0
                || bs.get(plane).getAsDouble() != 0
                || ao.get(plane).getAsDouble() != bo.get(plane).getAsDouble()) continue;
            boolean overlap = true;
            for (int axis = 0; axis < 3; axis++)
              if (axis != plane) {
                double x = ao.get(axis).getAsDouble(), y = bo.get(axis).getAsDouble();
                overlap &=
                    Math.min(x + as.get(axis).getAsDouble(), y + bs.get(axis).getAsDouble())
                            - Math.max(x, y)
                        > 1e-8;
              }
            assertFalse(overlap, rig + " overlapping strand quads " + i + "/" + j);
          }
        }
    }
  }

  @Test
  void polypAndAnemoneHaveShadedOpaqueBodyAndVariedAppendages() throws Exception {
    for (String rig : rigs) {
      if (rig.endsWith("jellyfish")) continue;
      var im =
          ImageIO.read(
              getClass()
                  .getResource("/assets/taremon_shores/textures/entity/" + rig + "_twilight.png"));
      var colors = new HashSet<Integer>();
      for (int y = 0; y < im.getHeight(); y++)
        for (int x = 0; x < im.getWidth(); x++) {
          int c = im.getRGB(x, y);
          if (c >>> 24 > 0) {
            assertEquals(255, c >>> 24);
            colors.add(c & 0xffffff);
          }
        }
      assertTrue(colors.size() > 15, rig + " retains lights/shadows and several hues");
    }
  }
}
