package com.taremon.shores.biology;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.*;
import com.taremon.anchorlib.environment.FlowVector;
import com.taremon.shores.client.GullPose;
import com.taremon.shores.ecology.ShelteredRest;
import com.taremon.shores.fauna.FaunaMorph;
import com.taremon.shores.reef.*;
import java.util.*;
import net.minecraft.world.phys.*;
import org.junit.jupiter.api.Test;

class Prerelease01Test {
  @Test
  void nativeSolidFacesAndTheirAtlasCoordinatesAreNeverDeleted() throws Exception {
    try (var r =
        new java.io.InputStreamReader(
            getClass().getResourceAsStream("/pr01/native-solid-faces.json"))) {
      var baseline = JsonParser.parseReader(r).getAsJsonObject();
      for (var entry : baseline.entrySet()) {
        try (var actual =
            new java.io.InputStreamReader(
                getClass().getResourceAsStream("/assets/taremon_shores/" + entry.getKey()))) {
          var data = JsonParser.parseReader(actual).getAsJsonObject();
          var faces = new JsonArray();
          for (var g : data.getAsJsonArray("minecraft:geometry"))
            for (var b : g.getAsJsonObject().getAsJsonArray("bones")) {
              var bone = b.getAsJsonObject();
              if (!bone.has("cubes")) continue;
              for (var raw : bone.getAsJsonArray("cubes")) {
                var c = raw.getAsJsonObject();
                boolean solid = true;
                for (var s : c.getAsJsonArray("size")) solid &= s.getAsDouble() > 0;
                if (!solid) continue;
                var face = new JsonObject();
                face.add("bone", bone.get("name"));
                face.add("size", c.get("size"));
                face.add("uv", c.get("uv"));
                faces.add(face);
              }
            }
          String key = entry.getKey();
          String living = "gull|forager_fish|hagfish|deep_hagfish|blue_whale|stingray";
          String dead =
              living
                  + "|sea_star|sea_cucumber|deep_sea_cucumber|shore_crab|seahorse|reef_echinoderm|zooid_copepod|zooid_ostracod|zooid_krill|zooid_sea_butterfly|chonky_shrimp|mantis_shrimp|prawn|crayfish";
          boolean authored =
              key.matches("geo/(" + living + ")(?:_.*)?\\.geo\\.json")
                  || key.matches(
                      "geo/(?:carcass|remains)/(?:baby/)?(" + dead + ")(?:_.*)?\\.geo\\.json");
          if (authored) {
            try {
              CarcassAnatomyAssertions.nativePixels(data);
            } catch (AssertionError e) {
              throw new AssertionError(key, e);
            }
          } else if (key.startsWith("geo/cnidarian_jellyfish")) {
            var expected = entry.getValue().getAsJsonArray();
            assertEquals(expected.size(), faces.size());
            for (int i = 0; i < faces.size(); i++) {
              var old = expected.get(i).getAsJsonObject();
              var now = faces.get(i).getAsJsonObject();
              assertEquals(old.get("size"), now.get("size"));
              for (var f : now.getAsJsonObject("uv").entrySet()) {
                var uv = f.getValue().getAsJsonObject().getAsJsonArray("uv_size");
                var size = now.getAsJsonArray("size");
                int first = f.getKey().equals("east") || f.getKey().equals("west") ? 2 : 0;
                int second = f.getKey().equals("up") || f.getKey().equals("down") ? 2 : 1;
                assertEquals(size.get(first), uv.get(0));
                assertEquals(size.get(second), uv.get(1));
              }
            }
          } else {
            // The contract is "native faces are never deleted or modified";
            // later morphs may add plates after the original prefix.
            var originalFaces = entry.getValue().getAsJsonArray();
            assertTrue(faces.size() >= originalFaces.size(), key + " lost native faces");
            // New plates may be inserted before, between or after original cubes.
            // Every authored face must remain identical and in its prior relative order.
            int preserved = 0;
            for (var face : faces) {
              if (preserved < originalFaces.size()
                  && originalFaces.get(preserved).equals(face)) preserved++;
            }
            assertEquals(originalFaces.size(), preserved, key + " modified a native face");
          }
        }
      }
    }
  }

  @Test
  void nativeEggsAreActuallySixteenPixelsAndHaveNoSecondTintLayer() throws Exception {
    try (var r =
        new java.io.InputStreamReader(
            getClass()
                .getResourceAsStream(
                    "/assets/taremon_shores/models/item/blue_whale_spawn_egg.json"))) {
      assertEquals(
          "minecraft:item/generated",
          JsonParser.parseReader(r).getAsJsonObject().get("parent").getAsString());
    }
    for (String egg :
        List.of(
            "blue_whale",
            "stingray",
            "barnacle_colony",
            "clam",
            "mussel",
            "oyster",
            "hermit_crab",
            "shore_crab",
            "gull",
            "anemone",
            "reef_echinoderm",
            "reef_symbiont",
            "hagfish",
            "forager_fish",
            "sea_star",
            "sea_cucumber",
            "sea_slug",
            "turban_snail",
            "murex",
            "chonky_shrimp",
            "urchin",
            "seahorse",
            "zooid_copepod",
            "zooid_krill",
            "zooid_ostracod",
            "zooid_sea_butterfly")) {
      var im =
          javax.imageio.ImageIO.read(
              getClass()
                  .getResourceAsStream(
                      "/assets/taremon_shores/textures/item/" + egg + "_spawn_egg.png"));
      assertEquals(16, im.getWidth());
      assertEquals(16, im.getHeight());
      for (int y = 0; y < 16; y++)
        for (int x = 0; x < 16; x++)
          assertTrue((im.getRGB(x, y) >>> 24) == 0 || (im.getRGB(x, y) >>> 24) == 255);
    }
  }

  @Test
  void autonomousSymbiontProducesNetOxygenInLightAndConsumesItInDarkness() {
    var c = new CellResources(1);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.oxygen = .2;
    c.abiotic = 10;
    var s = new ReefSymbiosis();
    double total = c.mass() + s.mass;
    s.advance(c, 1, .5, 1, 100);
    assertTrue(s.flux.oxygenProduced > s.flux.oxygenConsumed);
    assertEquals(total, c.mass() + s.mass, 1e-12);
    double before = c.oxygen;
    s.advance(c, 0, .5, 1, 100);
    assertEquals(0, s.flux.oxygenProduced);
    assertTrue(c.oxygen < before);
  }

  @Test
  void currentAidAndResistanceChangeEffortAndPassiveDriftIsFree() {
    var flow = new FlowVector(.1, 0, 0);
    assertEquals(0, CurrentDrift.effort(Vec3.ZERO, flow, 1));
    assertTrue(
        CurrentDrift.effort(new Vec3(.03, 0, 0), flow, 1)
            < CurrentDrift.effort(new Vec3(-.03, 0, 0), flow, 1));
    assertEquals(1, AquaticEffort.multiplier(FaunaMorph.BLUE_WHALE, false));
    assertEquals(1, AquaticEffort.multiplier(FaunaMorph.STINGRAY, false));
  }

  @Test
  void floatingGullFoldsBothLegsAndLooksIntoWater() {
    var p = GullPose.at("FLOAT_REST", 30, false, false);
    assertTrue(p.get("left_leg").x() > 1);
    assertEquals(p.get("left_leg").x(), p.get("right_leg").x());
    assertTrue(p.get("head").x() < -.2);
    assertTrue(ShelteredRest.recovers("FLOAT_REST", "FLOAT_REST"));
  }

  @Test
  void thinNativeRemainsKeepTheirOriginWhileYawRotatesTheirBounds() {
    var shape =
        new RemainsGeometry.Shape(
            new AABB(-.5, .7, -1.5, .5, .75, 1.5), 1, new double[] {0, 0, 0, 0});
    var p = new Vec3(4, 7, 9);
    var b = shape.at(p, 0);
    assertEquals(p.y, b.minY);
    assertEquals(p.x, b.getCenter().x);
    assertEquals(1, b.getXsize());
    assertEquals(3, b.getZsize());
    assertEquals(.0625, b.getYsize());
    assertEquals(3, shape.at(p, 90).getXsize(), 1e-12);
    assertEquals(-.7, shape.normalization().y);
  }

  @Test
  void oralFlowIsFrontalFiniteAndStopsAtZeroTime() {
    var m = Vec3.ZERO;
    var f = new Vec3(0, 0, 1);
    var at = new Vec3(0, 0, 1);
    var v = WhaleInflow.motion(m, f, at, 3, 1);
    assertTrue(v.z < 0 && v.length() < .055);
    assertEquals(Vec3.ZERO, WhaleInflow.motion(m, f, new Vec3(0, 0, -1), 3, 1));
    assertEquals(Vec3.ZERO, WhaleInflow.motion(m, f, new Vec3(0, 0, 4), 3, 1));
    assertEquals(Vec3.ZERO, WhaleInflow.motion(m, f, at, 3, 0));
    assertEquals(v.scale(3), WhaleInflow.motion(m, f, at, 3, 3));
  }

  @Test
  void hostedAlgaeIndexReloadAndReleaseKeepIdentityAndMatter() {
    var store = new BiologyStore(UUID.randomUUID());
    long k = 0;
    var o = store.spawn(k, SessileOrganism.Kind.MACROALGAE);
    o.x = o.y = o.z = 0;
    var host = UUID.randomUUID();
    store.attachSkin(o, host, "dorsal_0_1");
    assertEquals(List.of(o), store.hosted(host));
    assertEquals(List.of(o), store.mobileSkin());
    var copy =
        new BiologyStore(store.geometry() == null ? UUID.randomUUID() : host, store.geometry());
    copy.load(store.save(), 0);
    var loaded = copy.get(o.id);
    assertNotNull(loaded);
    assertEquals(o.biomass, loaded.biomass);
    assertEquals(host, loaded.skinHost);
    assertEquals(1, copy.hosted(host).size());
    copy.attachSkin(loaded, null, "");
    assertTrue(copy.hosted(host).isEmpty());
    assertTrue(loaded.falling);
    copy.skinLanded(loaded);
    assertTrue(copy.mobileSkin().isEmpty());
  }
}
