package com.taremon.shores.fauna;

import org.junit.jupiter.api.Test;
import com.google.gson.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class FaunaReworkTest {
  private JsonObject asset(String path) throws Exception {
    try (var r =
        new java.io.InputStreamReader(
            Objects.requireNonNull(
                getClass().getResourceAsStream("/assets/taremon_shores/" + path)))) {
      return JsonParser.parseReader(r).getAsJsonObject();
    }
  }

  @Test
  void rememberedRouteAvoidsImmediateBacktracking() {
    var m = new FaunaRouteMemory();
    var p = new Vec3(0, 0, 0);
    m.visit(p, 10);
    assertTrue(m.penalty(p, 11) > m.penalty(new Vec3(6, 0, 0), 11));
    assertTrue(m.recent(p, 11));
    assertFalse(m.recent(p, 1611));
  }

  @Test
  void failedDestinationIsLocalFiniteAndReloadable() {
    var m = new FaunaRouteMemory();
    var p = new Vec3(1, 2, 3);
    m.reject(p, 40);
    assertTrue(m.blocked(p, 41));
    assertFalse(m.blocked(p.add(5, 0, 0), 41));
    var t = new CompoundTag();
    m.save(t);
    var copy = new FaunaRouteMemory();
    copy.load(t);
    assertTrue(copy.blocked(p, 41));
    assertFalse(copy.blocked(p, 841));
  }

  @Test
  void boundedPersonalMemory() {
    var m = new FaunaRouteMemory();
    for (int i = 0; i < 100; i++) m.visit(new Vec3(i, 0, 0), 100);
    assertEquals(32, m.size());
  }

  @Test
  void nativeCorpsesAndActionClipsForEveryAge() throws Exception {
    for (var m : FaunaMorph.values())
      for (String age : List.of("", "_baby")) {
        String key = m.key() + age;
        assertTrue(asset("geo/carcass/" + key + ".geo.json").has("minecraft:geometry"));
        var clips = asset("animations/" + key + ".animation.json").getAsJsonObject("animations");
        for (var name : List.of("rest", "social", "court", "death")) assertTrue(clips.has(name));
        assertFalse(clips.getAsJsonObject("death").get("loop").getAsBoolean());
        assertNotEquals(clips.get("rest"), clips.get("court"));
      }
  }

  @Test
  void crabLegsAreFlatAndNativePixelSized() throws Exception {
    var bones =
        asset("geo/shore_crab.geo.json")
            .getAsJsonArray("minecraft:geometry")
            .get(0)
            .getAsJsonObject()
            .getAsJsonArray("bones");
    for (var v : bones) {
      var b = v.getAsJsonObject();
      if (!b.get("name").getAsString().contains("leg")) continue;
      for (var e : b.getAsJsonArray("cubes")) {
        var c = e.getAsJsonObject();
        boolean plane = false;
        for (var n : c.getAsJsonArray("size")) if (n.getAsDouble() == 0) plane = true;
        assertTrue(plane, "Leg details use zero-thickness surfaces");
      }
    }
  }

  @Test
  void individualTentaclePhaseTracks() throws Exception {
    for (var key : List.of("cnidarian_anemone", "cnidarian_jellyfish", "cnidarian_baby_polyp")) {
      var bones =
          asset("animations/" + key + ".animation.json")
              .getAsJsonObject("animations")
              .getAsJsonObject("idle")
              .getAsJsonObject("bones");
      var distinct = new HashSet<String>();
      int n = 0;
      for (var entry : bones.entrySet())
        if (entry.getKey().startsWith("tentacle_")
            || entry.getKey().startsWith("oral_")
            || entry.getKey().startsWith("cirrus_")) {
          n++;
          assertTrue(distinct.add(entry.getValue().toString()), "Each appendage has its own phase");
        }
      assertTrue(n >= 8);
    }
  }

  @Test
  void jellyCollarDoesNotOverlapBellVolume() throws Exception {
    var bones =
        asset("geo/cnidarian_jellyfish.geo.json")
            .getAsJsonArray("minecraft:geometry")
            .get(0)
            .getAsJsonObject()
            .getAsJsonArray("bones");
    JsonObject bell = null;
    var ring = new ArrayList<JsonObject>();
    for (var v : bones) {
      var b = v.getAsJsonObject();
      if (b.get("name").getAsString().equals("bell"))
        bell = b.getAsJsonArray("cubes").get(0).getAsJsonObject();
      if (b.get("name").getAsString().equals("belt"))
        b.getAsJsonArray("cubes").forEach(c -> ring.add(c.getAsJsonObject()));
    }
    assertNotNull(bell);
    for (var c : ring) {
      boolean intersects = true;
      for (int i = 0; i < 3; i++) {
        double a = bell.getAsJsonArray("origin").get(i).getAsDouble(),
            b = a + bell.getAsJsonArray("size").get(i).getAsDouble(),
            x = c.getAsJsonArray("origin").get(i).getAsDouble(),
            y = x + c.getAsJsonArray("size").get(i).getAsDouble();
        intersects &= Math.min(b, y) - Math.max(a, x) > 1e-8;
      }
      assertFalse(intersects, "Collar and neck are adjacent to the bell, never embedded");
    }
  }

  @Test
  void cnidarianCorpseTextureAndModelExist() throws Exception {
    for (var key :
        List.of(
            "cnidarian_anemone",
            "cnidarian_baby_polyp",
            "cnidarian_shell_attached_polyp",
            "cnidarian_jellyfish",
            "cnidarian_planula")) {
      assertNotNull(
          getClass().getResource("/assets/taremon_shores/textures/entity/carcass/" + key + ".png"));
      assertTrue(asset("geo/carcass/" + key + ".geo.json").has("minecraft:geometry"));
    }
  }
}
