package com.taremon.shores.visual;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.client.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import java.util.*;
import javax.imageio.ImageIO;

final class Presentation3263Test {
  private JsonObject json(String path) throws Exception {
    try (var in = getClass().getResourceAsStream("/assets/taremon_shores/" + path)) {
      assertNotNull(in, path);
      return JsonParser.parseString(
              new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))
          .getAsJsonObject();
    }
  }

  private JsonArray bones(String model) throws Exception {
    return json("geo/" + model + ".geo.json")
        .getAsJsonArray("minecraft:geometry")
        .get(0)
        .getAsJsonObject()
        .getAsJsonArray("bones");
  }

  @Test
  void allAnimalMorphsHaveTwoNamedContextualExpressions() {
    var catalog = ExpressivePose.catalog();
    for (var morph : ShoreMorph.values()) assertEquals(2, catalog.get(morph.name()).size());
    for (var morph : FaunaMorph.values()) assertEquals(2, catalog.get(morph.name()).size());
    for (String morph : List.of("GULL", "ANEMONE", "JELLYFISH", "BARNACLE_COLONY"))
      assertEquals(2, catalog.get(morph).size());
    assertEquals(ShoreMorph.values().length + FaunaMorph.values().length + 4, catalog.size());
  }

  @Test
  void everyExpressionActuallyMovesAndHasARealTrigger() {
    var names = new HashSet<String>();
    for (var pair : ExpressivePose.catalog().values())
      for (var e : pair) {
        assertTrue(names.add(e.name()), e.name());
        assertTrue(ExpressivePose.matches(e, e.actions().split(",")[0]));
        double max = 0;
        for (int t = 0; t < 240; t++)
          max = Math.max(max, Math.abs(ExpressivePose.wave(e, t, 0, 13)));
        assertTrue(max > .08, e.name());
      }
  }

  @Test
  void presentationDoesNotReplaceProtectedActions() {
    for (String state :
        List.of(
            "REST",
            "BABY_REST",
            "SLEEP",
            "RETRACTED",
            "BURIED_REST",
            "DEATH",
            "COURT",
            "BROADCAST_SPAWN",
            "STRANDED")) assertTrue(ExpressivePose.blocked(state), state);
    assertFalse(ExpressivePose.blocked("FEED"));
  }

  @Test
  void individualPhasesAreDeterministicAndDifferent() {
    var e = ExpressivePose.catalog().get("GULL").getFirst();
    assertEquals(ExpressivePose.wave(e, 12.25, 0, 12), ExpressivePose.wave(e, 12.25, 0, 12));
    assertNotEquals(ExpressivePose.wave(e, 12.25, 0, 12), ExpressivePose.wave(e, 12.25, 0, 29));
    assertNotEquals(ExpressivePose.wave(e, 12, 0, 12), ExpressivePose.wave(e, 12.5, 0, 12));
  }

  @Test
  void sleepClosesEyesAndAwakeBlinksAreBrief() {
    for (int seed : new int[] {0, 1, 9, 99}) {
      assertTrue(Blink.closed("REST", 124.25, seed));
      assertTrue(Blink.closed("BABY_REST", 0, seed));
      int closed = 0;
      for (int i = 0; i < 2000; i++) if (Blink.closed("EXPLORE", i * .5, seed)) closed++;
      assertTrue(closed > 0 && closed < 160);
      assertEquals(Blink.closed("EXPLORE", 30.5, seed), Blink.closed("EXPLORE", 30.5, seed));
    }
  }

  @Test
  void baleenIsInvisibleAtClosureRegardlessOfFeedingClip() {
    for (String clip : List.of("idle", "filter", "mouth_open", "lunge_feed")) {
      assertFalse(MouthPresentation.baleenVisible(0, clip));
      assertFalse(MouthPresentation.baleenVisible(.05, clip));
      assertTrue(MouthPresentation.baleenVisible(.25, clip));
    }
    assertFalse(MouthPresentation.baleenVisible(.3, "death"));
  }

  @Test
  void zooidBodiesAreSingleCompleteCuboidsNotCulledVoxelShells() throws Exception {
    for (String form : List.of("copepod", "ostracod", "krill", "sea_butterfly"))
      for (int allele = 0; allele < 26; allele++) {
        var b = bones("zooid_" + form + "_p" + allele);
        var body =
            b.asList().stream()
                .map(JsonElement::getAsJsonObject)
                .filter(x -> x.get("name").getAsString().equals("body"))
                .findFirst()
                .orElseThrow();
        var cube = body.getAsJsonArray("cubes").get(0).getAsJsonObject();
        assertTrue(cube.get("uv").isJsonArray(), "Native box UV retains all six faces");
        for (var s : cube.getAsJsonArray("size")) assertTrue(s.getAsInt() > 0);
      }
  }

  @Test
  void butterflyVisceraHaveTheSameAlphaAsEnvelope() throws Exception {
    for (int a = 0; a < 26; a++) {
      try (var in =
          getClass()
              .getResourceAsStream(
                  "/assets/taremon_shores/textures/entity/zooid_sea_butterfly_p" + a + ".png")) {
        var im = ImageIO.read(in);
        for (int y = 0; y < im.getHeight(); y++)
          for (int x = 0; x < im.getWidth(); x++) {
            int p = im.getRGB(x, y);
            if ((p >>> 24) > 0) assertEquals(160, p >>> 24);
          }
      }
    }
  }

  @Test
  void everySelectedCrabAndJellyPhenotypeResourceExists() throws Exception {
    for (int a = 0; a < 26; a++) {
      for (String model :
          List.of("shore_crab_p" + a, "hermit_crab_body_p" + a, "cnidarian_jellyfish_v" + a)) {
        bones(model);
        bones("carcass/" + model);
        try (var in =
            getClass()
                .getResourceAsStream("/assets/taremon_shores/textures/entity/" + model + ".png")) {
          assertNotNull(in, model);
          assertNotNull(ImageIO.read(in));
        }
      }
      assertTrue(
          CnidarianAppearance.texture("cnidarian_jellyfish", true, false, a).contains("_v" + a));
    }
  }

  @Test
  void jellyNativeSizesBeltsAndCurledArmsReallyVary() throws Exception {
    var shapes = new HashSet<String>();
    boolean allBelts = true, wideBelt = false, curled = false;
    for (int a = 0; a < 26; a++) {
      var all = bones("cnidarian_jellyfish_v" + a);
      shapes.add(all.toString());
      int solids = 0;
      boolean belt = false;
      for (var item : all) {
        var b = item.getAsJsonObject();
        String n = b.get("name").getAsString();
        if (n.equals("belt")) {
          belt = true;
          for (var c : b.getAsJsonArray("cubes"))
            wideBelt |= c.getAsJsonObject().getAsJsonArray("size").get(1).getAsInt() == 2;
        }
        curled |= n.contains("_curl_");
        if (b.has("cubes"))
          for (var q : b.getAsJsonArray("cubes")) {
            var c = q.getAsJsonObject();
            for (var size : c.getAsJsonArray("size")) {
              double v = size.getAsDouble();
              assertEquals(Math.rint(v), v);
              assertTrue(v >= 0);
            }
            if (c.getAsJsonArray("size").get(0).getAsDouble() > 0
                && c.getAsJsonArray("size").get(2).getAsDouble() > 0) solids++;
          }
      }
      allBelts &= belt;
      assertTrue(solids >= 1);
    }
    assertTrue(allBelts && wideBelt && curled);
    assertTrue(shapes.size() >= 13);
  }

  @Test
  void closedSkinsExistForAllRuntimeEyeBearingVariants() throws Exception {
    for (String rig :
        List.of(
            "gull",
            "gull_baby",
            "blue_whale",
            "blue_whale_baby",
            "forager_fish",
            "shore_crab",
            "shore_crab_baby",
            "hermit_crab_body",
            "zooid_copepod",
            "zooid_krill"))
      for (int a = 0; a < 26; a++) {
        String name = rig.startsWith("gull") ? rig : rig + "_p" + a;
        try (var in =
            getClass()
                .getResourceAsStream(
                    "/assets/taremon_shores/textures/entity/" + name + "_closed.png")) {
          assertNotNull(in, name);
        }
      }
  }

  @Test
  void coralAndSpongeAreIncludedInTheManifest() throws Exception {
    var manifest = json("biology/visual_expressions.json");
    assertEquals(ShoreMorph.values().length + FaunaMorph.values().length + 6, manifest.size());
    assertEquals(2, manifest.getAsJsonArray("CORAL").size());
    assertEquals(2, manifest.getAsJsonArray("BORING_SPONGE").size());
  }

  @Test
  void exportActualPresentationCurvesForAssetPreviews() throws Exception {
    var root = new JsonObject();
    for (var entry : ExpressivePose.catalog().entrySet()) {
      var pair = new JsonArray();
      for (var e : entry.getValue()) {
        var item = new JsonObject();
        item.addProperty("name", e.name());
        item.addProperty("bones", e.bones());
        item.addProperty("axis", e.axis());
        item.addProperty("action", e.actions().split(",")[0]);
        var frames = new JsonArray();
        for (int f = 0; f < 48; f++) {
          var angles = new JsonArray();
          for (int organ = 0; organ < 80; organ++)
            angles.add(ExpressivePose.wave(e, f * 2, organ, 13));
          frames.add(angles);
        }
        item.add("frames", frames);
        pair.add(item);
      }
      root.add(entry.getKey(), pair);
    }
    var out = java.nio.file.Path.of("build/validation/beta3263/expression_curves.json");
    java.nio.file.Files.createDirectories(out.getParent());
    java.nio.file.Files.writeString(out, new Gson().toJson(root));
  }
}
