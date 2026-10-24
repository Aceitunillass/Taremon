package com.taremon.shores.biology;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import net.minecraft.world.phys.*;
class OrganismObstacleSweepTest {
 private final AABB body=new AABB(0,0,0,1,1,1);
 @Test void thinObstacleCannotBeSkippedByAFastStep(){assertTrue(OrganismObstacles.hits(body,new Vec3(4,0,0),new AABB(2,0,0,2.01,1,1)));}
 @Test void diagonalEnvelopeDoesNotBlockAClearDiagonal(){assertFalse(OrganismObstacles.hits(body,new Vec3(3,0,3),new AABB(0,0,3,1,1,4)));}
 @Test void touchingFloorDoesNotPreventHorizontalTravel(){assertFalse(OrganismObstacles.hits(body,new Vec3(3,0,0),new AABB(-5,-1,-5,5,0,5)));}
 @Test void existingOverlapCanBeEscapedButCannotBeDeepened(){var obstacle=new AABB(.8,0,0,2,1,1);assertFalse(OrganismObstacles.hits(body,new Vec3(-.1,0,0),obstacle));assertTrue(OrganismObstacles.hits(body,new Vec3(.1,0,0),obstacle));}
 @Test void negativeAndVerticalSweepsAreSymmetric(){assertTrue(OrganismObstacles.hits(body,new Vec3(-4,0,0),new AABB(-2,0,0,-1,1,1)));assertTrue(OrganismObstacles.hits(body,new Vec3(0,4,0),new AABB(0,2,0,1,2.1,1)));assertFalse(OrganismObstacles.hits(body,new Vec3(0,0,-4),new AABB(2,0,-2,3,1,-1)));}
 @Test void aSmallBodyFullyInsideALargerObstacleCanStartLeaving(){var obstacle=new AABB(-2,-2,-2,2,2,2);assertFalse(OrganismObstacles.hits(body,new Vec3(.02,0,0),obstacle));assertTrue(OrganismObstacles.hits(body,new Vec3(-.02,0,0),obstacle));}
}
