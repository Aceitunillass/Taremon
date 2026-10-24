package com.taremon.shores.inspection;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.anchorlib.identity.*;

class Inspector062Test {
  @Test
  void fieldClockUsesExistingVanillaModelsAndExactPhaseThresholds() throws Exception {
    var path =
        java.nio.file.Path.of(
            "src/main/resources/assets/taremon_shores/models/item/field_clock.json");
    var clock = JsonParser.parseString(java.nio.file.Files.readString(path)).getAsJsonObject();
    try (var jar = new java.util.zip.ZipFile(System.getProperty("taremon.clientResources"))) {
      var vanilla =
          JsonParser.parseString(
                  new String(
                      jar.getInputStream(jar.getEntry("assets/minecraft/models/item/clock.json"))
                          .readAllBytes(),
                      java.nio.charset.StandardCharsets.UTF_8))
              .getAsJsonObject();
      var expected = vanilla.getAsJsonArray("overrides");
      var actual = clock.getAsJsonArray("overrides");
      assertEquals(expected.size(), actual.size());
      for (int n = 0; n < actual.size(); n++) {
        var row = actual.get(n).getAsJsonObject();
        var original = expected.get(n).getAsJsonObject();
        assertEquals(original.get("predicate"), row.get("predicate"));
        String model = row.get("model").getAsString();
        assertEquals("minecraft:" + original.get("model").getAsString(), model);
        assertNotNull(
            jar.getEntry(
                "assets/minecraft/models/" + model.substring("minecraft:".length()) + ".json"),
            model);
      }
      assertNotNull(jar.getEntry("assets/minecraft/textures/item/clock_00.png"));
    }
  }

  @Test
  void presentationIsFiniteAndIdempotentWithoutChangingCountsOrSignedRates() {
    var f = new JsonObject();
    f.addProperty("Health", -.5);
    f.addProperty("Growth", 5);
    f.addProperty("Hunger", Double.NaN);
    f.addProperty("Biomass", 400);
    f.addProperty("Eggs", 200);
    f.addProperty("Next reunion (ticks)", 800);
    f.addProperty("Net O2 contribution /t", -.001);
    InspectorPresentation.normalize(f);
    var first = f.deepCopy();
    InspectorPresentation.normalize(f);
    assertEquals(first, f);
    assertEquals(0, f.get("Health").getAsDouble());
    assertEquals(1, f.get("Growth").getAsDouble());
    assertEquals(0, f.get("Hunger").getAsDouble());
    assertTrue(f.get("Biomass availability").getAsDouble() < 1);
    assertEquals(200, f.get("Eggs").getAsInt());
    assertEquals(800, f.get("Next reunion (ticks)").getAsInt());
    assertEquals(-.001, f.get("Net O2 contribution /t").getAsDouble());
  }

  @Test
  void availabilityUsesTheSameScaleWhenAnchorVolumeIsDuplicated() {
    var a = new JsonObject();
    a.addProperty("Phytoplankton", 20);
    InspectorPresentation.anchor(a, 2);
    var b = new JsonObject();
    b.addProperty("Phytoplankton", 40);
    InspectorPresentation.anchor(b, 4);
    assertEquals(a, b);
  }

  @Test
  void aSingleEggIsNotAFullScoreBar() {
    var f = new JsonObject();
    f.addProperty("Eggs", 1);
    f.addProperty("Hunger", .4);
    f.addProperty("Biomass", 20);
    InspectorPresentation.normalize(f);
    var keys = InspectorPresentation.scoreFields(f);
    assertFalse(keys.toString().contains("Eggs"));
    assertTrue(keys.toString().contains("Hunger"));
    assertTrue(keys.toString().contains("Biomass availability"));
  }

  @Test
  void sharedCapabilityClassifiesWithoutInventingAdultAges() {
    Creature c =
        new Creature() {
          public Morph morph() {
            return new Morph() {
              public String id() {
                return "test:filter";
              }

              public Guild guild() {
                return new Guild("test:filters");
              }

              public String displayName() {
                return "Filter";
              }
            };
          }

          public CreatureCapabilities capabilities() {
            return CreatureCapabilities.of(CreatureCapabilities.Tag.SESSILE);
          }
        };
    var row = EcosystemDashboard.classify(c);
    assertEquals("test:filters", row.guild());
    assertEquals("Sessile", row.mobility());
    assertEquals("Not age-classified", row.age());
  }

  @Test
  void unobservedTraitsAreNeverInventedAsMobileAdults() {
    var c = EcosystemDashboard.classify(null);
    assertEquals("Unobserved", c.age());
    assertEquals("Unobserved", c.mobility());
  }
}
