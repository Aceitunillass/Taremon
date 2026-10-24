package com.taremon.shores.biology;

import net.minecraft.world.phys.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BodyContactApproachTest {
  @Test void allDirectionsReachContactWithoutCrossingThePrey() {
    var body = new AABB(-1, 0, -2, 1, .5, 2);
    for (int x = -1; x <= 1; x++)
      for (int y = -1; y <= 1; y++)
        for (int z = -1; z <= 1; z++) {
          if (x == 0 && y == 0 && z == 0) continue;
          var food = new AABB(-.1, 0, -.1, .1, .2, .1).move(x * 4, y * 4, z * 4);
          var delta = BodyContactApproach.offset(body, food, .025);
          var moved = body.move(delta);
          assertFalse(moved.intersects(food));
          assertTrue(moved.inflate(.25).intersects(food));
          assertFalse(OrganismObstacles.hits(body, delta, food));
        }
  }

  @Test void overlapDoesNotRequestFurtherPenetration() {
    assertEquals(Vec3.ZERO, BodyContactApproach.offset(
        new AABB(0, 0, 0, 1, 1, 1), new AABB(.8, 0, 0, 1.5, 1, 1), .025));
  }
}
