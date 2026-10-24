package com.taremon.shores.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Mob;
import com.taremon.shores.biology.OrganismObstacles;
import net.minecraft.world.phys.*;
import java.util.*;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.*;

/** Water plants with an empty collision shape are water nodes; solid waterlogged obstacles remain solid. */
final class CoastalPathNavigation extends AmphibiousPathNavigation {
  CoastalPathNavigation(Mob mob, Level level) {
    super(mob, level);
  }

  @Override
  protected PathFinder createPathFinder(int visited) {
    nodeEvaluator =
        new AmphibiousNodeEvaluator(false) {
          private List<AABB> bodies = List.of();

          @Override
          public void prepare(net.minecraft.world.level.PathNavigationRegion region, Mob mob) {
            super.prepare(region, mob);
            bodies =
                OrganismObstacles.nearby(
                    mob,
                    mob.getBoundingBox()
                        .inflate(
                            mob.getAttributeValue(
                                    net.minecraft.world.entity.ai.attributes.Attributes
                                        .FOLLOW_RANGE)
                                + 2));
          }

          @Override
          public void done() {
            bodies = List.of();
            super.done();
          }

          @Override
          public PathType getPathTypeOfMob(
              PathfindingContext context, int x, int y, int z, Mob mob) {
            var at = new Vec3(x + .5, y, z + .5);
            var box = mob.getBoundingBox().move(at.subtract(mob.position())).deflate(1e-5);
            for (var b : bodies)
              if (box.intersects(b)
                  && OrganismObstacles.overlap(box, b)
                      > OrganismObstacles.overlap(mob.getBoundingBox(), b) + 1e-10)
                return PathType.BLOCKED;
            return super.getPathTypeOfMob(context, x, y, z, mob);
          }

          @Override
          public PathType getPathType(PathfindingContext context, int x, int y, int z) {
            BlockPos p = new BlockPos(x, y, z);
            var state = context.getBlockState(p);
            if ((state.getFluidState().is(FluidTags.WATER)
                    || com.taremon.shores.biology.EcosystemWater.water(
                        CoastalPathNavigation.this.level,
                        net.minecraft.world.phys.Vec3.atBottomCenterOf(p).add(0, .05, 0)))
                && state.getCollisionShape(context.level(), p).isEmpty()) return PathType.WATER;
            return super.getPathType(context, x, y, z);
          }
        };
    nodeEvaluator.setCanPassDoors(true);
    return new PathFinder(nodeEvaluator, visited);
  }
}
