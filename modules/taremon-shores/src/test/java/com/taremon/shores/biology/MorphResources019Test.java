package com.taremon.shores.biology;

import com.taremon.shores.fauna.FaunaMorph;
import com.taremon.shores.ecology.ShoreMorph;
import com.google.gson.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import javax.imageio.ImageIO;

class MorphResources019Test {
  @Test
  void everyRegisteredMorphHasARealUntintedNativeEggAndTranslations() throws Exception {
    var names = new TreeSet<String>();
    for (var m : ShoreMorph.values()) names.add(m.name().toLowerCase(Locale.ROOT));
    for (var m : FaunaMorph.values()) names.add(m.key());
    for (var n : names) {
      String root = "/assets/taremon_shores/";
      try (var in = getClass().getResourceAsStream(root + "models/item/" + n + "_spawn_egg.json")) {
        assertNotNull(in, n + " item model");
        var model = JsonParser.parseReader(new java.io.InputStreamReader(in)).getAsJsonObject();
        assertEquals("minecraft:item/generated", model.get("parent").getAsString(), n);
        assertEquals(
            "taremon_shores:item/" + n + "_spawn_egg",
            model.getAsJsonObject("textures").get("layer0").getAsString());
      }
      try (var in =
          getClass().getResourceAsStream(root + "textures/item/" + n + "_spawn_egg.png")) {
        assertNotNull(in, n + " sprite");
        var im = ImageIO.read(in);
        assertEquals(16, im.getWidth());
        assertEquals(16, im.getHeight());
        int painted = 0;
        for (int y = 0; y < 16; y++)
          for (int x = 0; x < 16; x++) {
            int a = im.getRGB(x, y) >>> 24;
            assertTrue(a == 0 || a == 255, n);
            if (a != 0) painted++;
          }
        assertTrue(painted > 70, n);
      }
      for (var language : List.of("en_us", "es_es"))
        try (var in = getClass().getResourceAsStream(root + "lang/" + language + ".json")) {
          var d = JsonParser.parseReader(new java.io.InputStreamReader(in)).getAsJsonObject();
          assertTrue(d.has("item.taremon_shores." + n + "_spawn_egg"), n + language);
          assertTrue(d.has("entity.taremon_shores." + n), n + language);
        }
    }
  }

  @Test
  void shrimpBlinkAndSleepAlwaysResolveARealAtlasWithSpeciesSpecificEyes() throws Exception {
    for (var morph : List.of("chonky_shrimp", "mantis_shrimp", "prawn", "crayfish"))
      for (var prefix : List.of("", "baby/")) {
        String root = "/assets/taremon_shores/";
        var open =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                "taremon_shores", "textures/entity/" + prefix + morph + ".png");
        for (String state : List.of("IDLE", "WALK", "REST", "RECOVER", "ATTACK", "FLEE"))
          for (int t = 0; t < 230; t++) {
            var texture = com.taremon.shores.client.Blink.texture(open, state, t, 0);
            assertNotNull(getClass().getResource(root + texture.getPath()), texture.toString());
          }
        try (var in =
            getClass().getResourceAsStream(root + "geo/" + prefix + morph + ".geo.json")) {
          var bones =
              JsonParser.parseReader(new java.io.InputStreamReader(in))
                  .getAsJsonObject()
                  .getAsJsonArray("minecraft:geometry")
                  .get(0)
                  .getAsJsonObject()
                  .getAsJsonArray("bones");
          for (var raw : bones) {
            var b = raw.getAsJsonObject();
            String name = b.get("name").getAsString();
            if (name.contains("eye") && morph.equals("crayfish") && prefix.isEmpty())
              assertTrue(
                  !b.has("cubes") || b.getAsJsonArray("cubes").isEmpty(),
                  morph + " compound eyes painted into carapace");
            if (name.contains("leg") && b.has("cubes"))
              for (var c : b.getAsJsonArray("cubes"))
                assertEquals(
                    0,
                    c.getAsJsonObject().getAsJsonArray("size").get(2).getAsDouble(),
                    morph + " planar leg");
          }
        }
      }
  }
}
