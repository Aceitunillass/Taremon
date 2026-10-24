package com.taremon.shores.expansion;

import com.taremon.shores.biology.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FaunaHotfix3267Test {
  @Test
  void noReserveMeansNoNewBarnacleTissueOrMaturity() {
    var c = new ModularFeeding();
    c.colony.nodes.clear();
    c.colony.nodes.add(new CnidarianColonyShape.PolypNode(0, 0, 0, 0, 0));
    c.metabolism.reserve = 0;
    double body = c.body;
    SettlementFilterFeeding.growPaid(c, 56000);
    assertEquals(0, c.colony.nodes.getFirst().maturity());
    assertEquals(body, c.body);
  }

  @Test
  void reserveFundsMaturationExactlyAndCannotBeOverdrawn() {
    var c = new ModularFeeding();
    c.colony.nodes.clear();
    c.colony.nodes.add(new CnidarianColonyShape.PolypNode(0, 0, 0, 0, 0));
    c.metabolism.reserve = .015;
    double before = c.mass();
    SettlementFilterFeeding.growPaid(c, 5600);
    assertEquals(.25, c.colony.nodes.getFirst().maturity(), 1e-12);
    assertEquals(0, c.metabolism.reserve, 1e-12);
    assertEquals(before, c.mass(), 1e-12);
    SettlementFilterFeeding.growPaid(c, 56000);
    assertEquals(.25, c.colony.nodes.getFirst().maturity(), 1e-12);
  }

  @Test
  void eitherAuthorizedFoodFeedsAloneAndWastePreservesMatter() {
    for (boolean phyto : new boolean[] {false, true}) {
      var c = new CellResources(0);
      c.known = c.aquatic = c.oxygenKnown = true;
      c.oxygen = .8;
      if (phyto) c.phyto = 1;
      else c.detritus = 1;
      var b = new ModularFeeding();
      b.metabolism.reserve = 0;
      b.hunger = 1;
      double before = b.mass() + c.mass();
      double paid = SettlementFilterFeeding.filter(b, c, 20, false);
      assertTrue(paid > 0);
      assertEquals(paid * (phyto ? .8 : .45), b.metabolism.reserve, 1e-12);
      assertEquals(before, b.mass() + c.mass(), 1e-12);
      assertEquals(0, c.zoo);
    }
  }

  @Test
  void fullReserveReturnsEveryConsumedExcessInsteadOfLosingIt() {
    var c = new CellResources(0);
    c.aquatic = c.oxygenKnown = true;
    c.oxygen = .8;
    c.phyto = 1;
    var b = new ModularFeeding();
    b.metabolism.reserve = 4;
    double before = b.mass() + c.mass();
    assertTrue(SettlementFilterFeeding.filter(b, c, 20, false) > 0);
    assertEquals(4, b.metabolism.reserve);
    assertEquals(before, b.mass() + c.mass(), 1e-12);
    assertTrue(c.detritus > 0 && c.abiotic > 0);
  }

  @Test
  void identicalCoplanarBackFacesAreNotEmittedTwiceForNoCull() throws Exception {
    var root = java.nio.file.Path.of("src/main/resources/assets/taremon_shores/geo");
    for (String model :
        java.util.List.of(
            "barnacle_colony_p0",
            "barnacle_baby_p0",
            "cnidarian_jellyfish_v0",
            "zooid_copepod_p0",
            "remains/blue_whale")) {
      var geometry =
          com.google.gson.JsonParser.parseString(
                  java.nio.file.Files.readString(root.resolve(model + ".geo.json")))
              .getAsJsonObject()
              .getAsJsonArray("minecraft:geometry")
              .get(0)
              .getAsJsonObject();
      for (var raw : geometry.getAsJsonArray("bones")) {
        var bone = raw.getAsJsonObject();
        if (!bone.has("cubes")) continue;
        for (var rawCube : bone.getAsJsonArray("cubes")) {
          var cube = rawCube.getAsJsonObject();
          if (!cube.get("uv").isJsonObject()) continue;
          var uv = cube.getAsJsonObject("uv");
          var size = cube.getAsJsonArray("size");
          for (int axis = 0; axis < 3; axis++)
            if (size.get(axis).getAsDouble() == 0) {
              var pair =
                  new String[][] {{"east", "west"}, {"up", "down"}, {"north", "south"}}[axis];
              assertFalse(
                  uv.has(pair[0]) && uv.has(pair[1]) && uv.get(pair[0]).equals(uv.get(pair[1])),
                  model);
            }
        }
      }
    }
  }
}
