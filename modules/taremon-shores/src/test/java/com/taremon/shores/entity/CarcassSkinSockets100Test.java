package com.taremon.shores.entity;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class CarcassSkinSockets100Test {
  @Test void validSocketsKeepExactIdsPointsNormalsAndClearance() {
    var sockets = CarcassSkinSockets.parse("[[\"dorsal\",1,2,3,0,1,0,0.25]]");
    assertEquals(1, sockets.size());
    assertEquals("dorsal", sockets.getFirst().id());
    assertEquals(new Vec3(1,2,3), sockets.getFirst().point());
    assertEquals(new Vec3(0,1,0), sockets.getFirst().normal());
    assertEquals(.25, sockets.getFirst().clearance());
    assertThrows(UnsupportedOperationException.class, () -> sockets.clear());
    assertTrue(CarcassSkinSockets.parse("[]").isEmpty());
  }

  @Test void malformedShapesAndNonFiniteCoordinatesCannotPublishPartialSockets() {
    for (String bad : List.of("null", "{}", "[null]", "[[\"id\",0]]", "[[\"id\",0,0,0,0,1,0,null]]", "[[\"id\",0,0,0,0,1,0,\"NaN\"]]", "[[\"id\",0,0,0,0,1,0,\"Infinity\"]]"))
      assertThrows(IllegalArgumentException.class, () -> CarcassSkinSockets.parse(bad), bad);
    var previous = CarcassSkinSockets.parse("[[\"old\",1,2,3,0,1,0,0.5]]");
    assertThrows(IllegalArgumentException.class, () -> CarcassSkinSockets.parse("[[\"new\",0,0,0,0,1,0,0.5],null]"));
    assertEquals("old", previous.getFirst().id());
  }
}
