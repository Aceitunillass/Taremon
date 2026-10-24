package com.taremon.shores.fauna;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class FaunaFamilyVisualTest {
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

  private int[] faceOrigin(JsonObject c, String face) {
    if (c.get("uv").isJsonObject()) {
      var a = c.getAsJsonObject("uv").getAsJsonObject(face).getAsJsonArray("uv");
      return new int[] {a.get(0).getAsInt(), a.get(1).getAsInt()};
    }
    var a = c.getAsJsonArray("uv");
    var size = c.getAsJsonArray("size");
    int u = a.get(0).getAsInt(),
        v = a.get(1).getAsInt(),
        x = size.get(0).getAsInt(),
        z = size.get(2).getAsInt();
    return new int[] {u + z + (face.equals("down") ? x : 0), v + (face.equals("north") ? z : 0)};
  }

  private JsonObject cube(String name, String bone) throws Exception {
    for (var e : bones(name)) {
      var b = e.getAsJsonObject();
      if (b.get("name").getAsString().equals(bone))
        return b.getAsJsonArray("cubes").get(0).getAsJsonObject();
    }
    throw new AssertionError(bone);
  }

  @Test
  void nativeTexelsNeverEnlargedToFakeDetail() throws Exception {
    for (var m : FaunaMorph.values())
      for (var age : List.of("", "_baby"))
        for (var e : bones(m.key() + age)) {
          var b = e.getAsJsonObject();
          if (!b.has("cubes")) continue;
          for (var q : b.getAsJsonArray("cubes")) {
            var c = q.getAsJsonObject();
            var size = c.getAsJsonArray("size");
            for (var n : size) {
              assertTrue(n.getAsDouble() >= 0);
              assertEquals(Math.rint(n.getAsDouble()), n.getAsDouble(), 1e-8);
            }
            if (c.get("uv").isJsonObject())
              for (var face : c.getAsJsonObject("uv").entrySet()) {
                var uv = face.getValue().getAsJsonObject().getAsJsonArray("uv_size");
                int a = face.getKey().equals("east") || face.getKey().equals("west") ? 2 : 0;
                int z = face.getKey().equals("up") || face.getKey().equals("down") ? 2 : 1;
                assertEquals(
                    size.get(a).getAsDouble(),
                    Math.abs(uv.get(0).getAsDouble()),
                    1e-8,
                    "UV matches native width");
                assertEquals(
                    size.get(z).getAsDouble(),
                    Math.abs(uv.get(1).getAsDouble()),
                    1e-8,
                    "UV matches native height");
              }
          }
        }
  }

  @Test
  void crabEyesAreFlatThreeTexelGlyphs() throws Exception {
    var eye = cube("shore_crab", "eyes");
    int black = 0, white = 0;
    double blackDistance = 0, whiteDistance = 0;
    for (var q : bones("shore_crab")) {
      var b = q.getAsJsonObject();
      if (!b.get("name").getAsString().equals("eyes")) continue;
      for (var v : b.getAsJsonArray("cubes")) {
        var c = v.getAsJsonObject();
        var size = c.getAsJsonArray("size");
        assertEquals(0, size.get(2).getAsInt());
        assertEquals(1, size.get(0).getAsInt());
        double d = Math.abs(c.getAsJsonArray("origin").get(0).getAsDouble() + .5);
        if (size.get(1).getAsInt() == 2) {
          black++;
          blackDistance += d;
        } else {
          assertEquals(1, size.get(1).getAsInt());
          white++;
          whiteDistance += d;
        }
      }
    }
    assertEquals(2, black);
    assertEquals(2, white);
    assertTrue(
        whiteDistance < blackDistance,
        "White geometry is nearer the center; cannot be reversed by UV mirroring");
  }

  @Test
  void echinodermBabiesShareBodyPaletteAndLighting() throws Exception {
    var images = new ArrayList<java.awt.image.BufferedImage>();
    for (String model : List.of("sea_star_baby", "sea_cucumber_baby"))
      images.add(
          ImageIO.read(
              getClass().getResource("/assets/taremon_shores/textures/entity/" + model + ".png")));
    var star = cube("sea_star_baby", "disc");
    var cuke = cube("sea_cucumber_baby", "body");
    for (var face : List.of("up", "north", "down")) {
      var a = faceOrigin(star, face);
      var b = faceOrigin(cuke, face);
      assertEquals(
          images.get(0).getRGB(a[0], a[1]),
          images.get(1).getRGB(b[0], b[1]),
          "Shared native face highlight/shadow " + face);
    }
  }

  @Test
  void seahorseStaysTinyWithoutRendererScalingAndEyesFlat() throws Exception {
    for (String model : List.of("seahorse", "seahorse_baby")) {
      double top = 0;
      int eyes = 0;
      for (var e : bones(model)) {
        var b = e.getAsJsonObject();
        if (!b.has("cubes")) continue;
        for (var q : b.getAsJsonArray("cubes")) {
          var c = q.getAsJsonObject();
          top =
              Math.max(
                  top,
                  c.getAsJsonArray("origin").get(1).getAsDouble()
                      + c.getAsJsonArray("size").get(1).getAsDouble());
          if (b.get("name").getAsString().endsWith("_eye")) {
            assertEquals(0, c.getAsJsonArray("size").get(0).getAsInt());
            eyes++;
          }
        }
      }
      assertTrue(top <= 11, "At most 11 native pixels tall");
      assertEquals(2, eyes);
    }
  }
}
