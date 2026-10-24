package com.taremon.shores.ecology;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.*;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class BarnaclePhenotype077Test {
  @Test
  void allCosmeticVariantsKeepNativeTexelsConnectedRigAndTheirOwnDiscoveryTile() throws Exception {
    var names = new HashSet<String>();
    var portraits = new HashSet<Integer>();
    var atlas =
        ImageIO.read(
            getClass()
                .getResourceAsStream("/assets/taremon_shores/textures/gui/guide/phenotypes.png"));
    for (int v = 0; v < 26; v++) {
      assertTrue(names.add(BarnacleAppearance.description(v)));
      var geometry =
          JsonParser.parseReader(
                  new InputStreamReader(
                      getClass()
                          .getResourceAsStream(
                              "/assets/taremon_shores/geo/barnacle_colony_p" + v + ".geo.json")))
              .getAsJsonObject()
              .getAsJsonArray("minecraft:geometry")
              .get(0)
              .getAsJsonObject();
      var rig = new HashSet<String>();
      for (var raw : geometry.getAsJsonArray("bones")) {
        var bone = raw.getAsJsonObject();
        rig.add(bone.get("name").getAsString());
        if (bone.has("parent"))
          assertTrue(rig.contains(bone.get("parent").getAsString()), "Connected hierarchy");
        if (!bone.has("cubes")) continue;
        for (var c : bone.getAsJsonArray("cubes")) {
          var cube = c.getAsJsonObject();
          var size = cube.getAsJsonArray("size");
          int zeros = 0;
          for (var n : size) {
            float length = n.getAsFloat();
            assertEquals(Math.rint(length), length, 1e-6, "Native pixel dimensions");
            if (length == 0) zeros++;
          }
          assertTrue(zeros <= 1);
          for (var entry : cube.getAsJsonObject("uv").entrySet()) {
            int[] axes =
                switch (entry.getKey()) {
                  case "north", "south" -> new int[] {0, 1};
                  case "up", "down" -> new int[] {0, 2};
                  default -> new int[] {2, 1};
                };
            var face = entry.getValue().getAsJsonObject();
            var uv = face.getAsJsonArray("uv");
            var wh = face.getAsJsonArray("uv_size");
            for (int axis = 0; axis < 2; axis++) {
              assertEquals(
                  size.get(axes[axis]).getAsDouble(),
                  Math.abs(wh.get(axis).getAsDouble()),
                  1e-8,
                  "One native texel per model pixel");
              assertTrue(
                  uv.get(axis).getAsDouble() >= 0
                      && uv.get(axis).getAsDouble() + wh.get(axis).getAsDouble() <= 256,
                  "UV stays inside texture");
            }
          }
          if (zeros == 1)
            assertEquals(
                1,
                cube.getAsJsonObject("uv").size(),
                "One surface per zero-thickness sheet in NO_CULL pass");
        }
      }
      for (String name :
          new String[] {
            "root", "body", "plate_-1", "plate_1", "cirrus_0", "cirrus_1", "cirrus_2", "cirrus_3"
          }) assertTrue(rig.contains(name), name);
      int i = 525 + v;
      int[] pixels = atlas.getRGB(i % 32 * 32, i / 32 * 32, 32, 32, null, 0, 32);
      assertTrue(
          portraits.add(Arrays.hashCode(pixels)), "Each variant has a distinct native portrait");
    }
  }
}
