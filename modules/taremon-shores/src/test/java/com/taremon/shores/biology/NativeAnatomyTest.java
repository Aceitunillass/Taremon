package com.taremon.shores.biology;

import com.google.gson.*;
import com.taremon.shores.ecology.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeAnatomyTest {
  private JsonObject geo(String key) throws Exception {
    try (var r =
        new java.io.InputStreamReader(
            Objects.requireNonNull(
                getClass()
                    .getResourceAsStream("/assets/taremon_shores/geo/" + key + ".geo.json")))) {
      return JsonParser.parseReader(r)
          .getAsJsonObject()
          .getAsJsonArray("minecraft:geometry")
          .get(0)
          .getAsJsonObject();
    }
  }

  private Map<String, JsonObject> bones(String key) throws Exception {
    var out = new HashMap<String, JsonObject>();
    for (var b : geo(key).getAsJsonArray("bones")) {
      var v = b.getAsJsonObject();
      out.put(v.get("name").getAsString(), v);
    }
    return out;
  }

  @Test
  void everyCoastalBodyUsesNativeRenderScaleOne() {
    for (var m : ShoreMorph.values()) assertEquals(1, MorphFit.bodyScale(m));
  }

  @Test
  void bivalveFaceHasItsOwnFrontRowAndFootDoesNotShareTheUnderside() throws Exception {
    var b = bones("bivalve_body");
    var body = b.get("body").getAsJsonArray("cubes").get(0).getAsJsonObject();
    var face = b.get("face").getAsJsonArray("cubes").get(0).getAsJsonObject();
    var foot = b.get("foot").getAsJsonArray("cubes").get(0).getAsJsonObject();
    assertEquals(
        body.getAsJsonArray("origin").get(2).getAsDouble(),
        face.getAsJsonArray("origin").get(2).getAsDouble()
            + face.getAsJsonArray("size").get(2).getAsDouble(),
        1e-8);
    assertEquals(0, foot.getAsJsonArray("size").get(1).getAsDouble(), "Foot has no thickness");
    assertTrue(
        foot.getAsJsonArray("origin").get(1).getAsDouble()
            > body.getAsJsonArray("origin").get(1).getAsDouble(),
        "Foot sheet is inside the shell floor, not below it");
  }

  @Test
  void prawnEyesAreOnlyFlatLateralHeadAttachmentsWithVisibleClosedLids() throws Exception {
    for (String prefix : List.of("", "baby/")) {
      int eyes = 0;
      for (var b : bones(prefix + "prawn").values())
        if (b.get("name").getAsString().contains("eye") && b.has("cubes"))
          for (var raw : b.getAsJsonArray("cubes")) {
            eyes++;
            var c = raw.getAsJsonObject();
            assertEquals("head", b.get("parent").getAsString());
            assertEquals(0, c.getAsJsonArray("size").get(0).getAsDouble());
            assertEquals(1, c.getAsJsonObject("uv").size());
            var f =
                c.getAsJsonObject("uv").entrySet().iterator().next().getValue().getAsJsonObject();
            var uv = f.getAsJsonArray("uv");
            int x = uv.get(0).getAsInt(), y = uv.get(1).getAsInt();
            try (var in =
                getClass()
                    .getResourceAsStream(
                        "/assets/taremon_shores/textures/entity/" + prefix + "prawn_closed.png")) {
              var im = ImageIO.read(in);
              assertNotEquals(im.getRGB(x, y), im.getRGB(x, y + 1));
            }
          }
      assertEquals(2, eyes);
    }
  }

  @Test
  void restNamesAreIndependentOfPassiveWorldVelocity() {
    for (String s : List.of("REST", "FLOAT_REST", "BABY_REST", "SLEEP", "RECOVER"))
      assertTrue(RestingMotion.quiet(s));
    for (String s : List.of("FLEE", "EXPLORE", "FORAGE", "SWIM"))
      assertFalse(RestingMotion.quiet(s));
  }

  @Test
  void renderCullingContainsNativeFinsAndLuminousCrestsBeyondTheSolidBody() throws Exception {
    for (var m :
        List.of(
            com.taremon.shores.fauna.FaunaMorph.BLUE_WHALE,
            com.taremon.shores.fauna.FaunaMorph.DEEP_HAGFISH))
      for (boolean baby : List.of(false, true)) {
        var solid =
            m == com.taremon.shores.fauna.FaunaMorph.BLUE_WHALE
                ? com.taremon.shores.fauna.WhaleBodyBounds.at(
                    net.minecraft.world.phys.Vec3.ZERO, baby, 0)
                : com.taremon.shores.fauna.HagfishBodyBounds.at(
                    net.minecraft.world.phys.Vec3.ZERO, baby, 0, true);
        var envelope = solid.inflate(NativeFaunaAnatomy.renderMargin(m, baby));
        String key = m.key() + (baby ? "_baby" : "_p0");
        for (var b : bones(key).values())
          if (b.has("cubes"))
            for (var raw : b.getAsJsonArray("cubes")) {
              var c = raw.getAsJsonObject();
              var o = c.getAsJsonArray("origin");
              var z = c.getAsJsonArray("size");
              for (int i = 0; i < 8; i++) {
                double
                    x =
                        -(o.get(0).getAsDouble() + ((i & 1) == 0 ? 0 : z.get(0).getAsDouble()))
                            / 16,
                    y = (o.get(1).getAsDouble() + ((i & 2) == 0 ? 0 : z.get(1).getAsDouble())) / 16,
                    zz =
                        (o.get(2).getAsDouble() + ((i & 4) == 0 ? 0 : z.get(2).getAsDouble())) / 16;
                assertTrue(envelope.contains(x, y, zz), key + " " + b.get("name"));
              }
            }
      }
  }

  @Test
  void anatomicalEnlargementRetainsOnePixelEyesAndUsesMoreBodySegments() throws Exception {
    for (var key : List.of("blue_whale_p0", "forager_fish_p0")) {
      var b = bones(key);
      for (var n : List.of("eye_-1", "eye_1")) {
        var c = b.get(n).getAsJsonArray("cubes").get(0).getAsJsonObject();
        var size = c.getAsJsonArray("size");
        assertEquals(0, size.get(0).getAsDouble());
        assertEquals(1, size.get(1).getAsDouble());
        assertEquals(key.startsWith("blue_whale") ? 2 : 1, size.get(2).getAsDouble());
      }
    }
    for (var key : List.of("hagfish_p0", "deep_hagfish_p0"))
      assertEquals(8, bones(key).keySet().stream().filter(n -> n.startsWith("segment_")).count());
  }

  @Test
  void deadAnatomyExposesTissueInsteadOfOnlyChangingItsColor() throws Exception {
    for (var key :
        List.of(
            "blue_whale_p0",
            "forager_fish_p0",
            "hagfish_p0",
            "deep_hagfish_p0",
            "prawn",
            "crayfish",
            "mantis_shrimp",
            "sea_cucumber",
            "deep_sea_cucumber"))
      assertTrue(bones("carcass/" + key).containsKey("exposed_tissue"), key);
    for (var key :
        List.of("blue_whale", "deep_hagfish", "prawn", "baby/prawn", "deep_sea_cucumber")) {
      assertTrue(NativeFaunaAnatomy.hasOwnRemainsAtlas(key));
      var b = bones("remains/" + key);
      assertTrue(b.containsKey("part_0"));
    }
  }

  @Test
  void whaleRidingAndColonyContactsFollowTheAuthoredDorsalSurface() throws Exception {
    for (boolean baby : List.of(false, true)) {
      var body =
          bones(baby ? "blue_whale_baby" : "blue_whale_p0").get("body").getAsJsonArray("cubes");
      for (double z : baby ? List.of(-.3, .2) : List.of(-.65, .4, -.15)) {
        double top = -1;
        for (var raw : body) {
          var c = raw.getAsJsonObject();
          var o = c.getAsJsonArray("origin");
          var size = c.getAsJsonArray("size");
          if (z * 16 >= o.get(2).getAsDouble()
              && z * 16 < o.get(2).getAsDouble() + size.get(2).getAsDouble())
            top = Math.max(top, o.get(1).getAsDouble() + size.get(1).getAsDouble());
        }
        assertEquals(top / 16. + 1 / 256., NativeFaunaAnatomy.whaleDorsalHeight(baby, z), 1e-9);
      }
    }
  }
}
