package com.taremon.shores.biology;

import com.taremon.shores.entity.ModularBody;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.*;
import java.util.*;

/** Loaded, per-module clearance, including crown/tentacle reach and future adult growth. No chunk loads. */
public final class CnidarianSpace {
  private CnidarianSpace() {}

  public static AABB bounds(Vec3 origin, int face, CnidarianColonyShape.PolypNode n) {
    return bounds(origin, face, n, 0);
  }

  public static AABB bounds(Vec3 origin, int face, CnidarianColonyShape.PolypNode n, int size) {
    Vec3
        low =
            new Vec3(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY),
        high =
            new Vec3(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY);
    for (double x : new double[] {-.25 - size * .125, .25 + size * .125})
      for (double y : new double[] {.002, .75 + size * .375})
        for (double z : new double[] {-.25 - size * .125, .25 + size * .125}) {
          var v =
              CnidarianColonyShape.rotatePoint(
                      face, x + n.dx16() / 16., y + n.dy16() / 16., z + n.dz16() / 16.)
                  .add(origin);
          low = new Vec3(Math.min(low.x, v.x), Math.min(low.y, v.y), Math.min(low.z, v.z));
          high = new Vec3(Math.max(high.x, v.x), Math.max(high.y, v.y), Math.max(high.z, v.z));
        }
    return new AABB(low, high);
  }

  public static boolean free(
      ServerLevel l,
      ModularBody self,
      Vec3 origin,
      int face,
      CnidarianColonyShape.PolypNode node,
      boolean own) {
    var box = bounds(origin, face, node, self.anemoneSize());
    var anchor = com.taremon.shores.ecology.EcosystemData.get(l).anchors.get(self.anchorId());
    if (anchor != null && !SessileClearance.free(l, anchor, box, self.getUUID())) return false;
    if (own)
      for (var n : self.cycle.colony.nodes)
        if (bounds(self.position(), self.supportFace(), n, self.anemoneSize()).intersects(box))
          return false;
    for (var other : l.getEntitiesOfClass(ModularBody.class, box.inflate(2))) {
      if (other == self || other.isRemoved() || other.mobile()) continue;
      for (var n : other.cycle.colony.nodes)
        if (bounds(other.position(), other.supportFace(), n, other.anemoneSize()).intersects(box))
          return false;
    }
    return true;
  }

  public static boolean freeEntity(ServerLevel l, ModularBody e) {
    for (var n : e.cycle.colony.nodes)
      if (!free(l, e, e.position(), e.supportFace(), n, false)) return false;
    return true;
  }

  /** Legacy overlapping placed colonies move to a nearby valid loaded support; never delete paid biomass. */
  public static void repair(
      ServerLevel l, ModularBody e, com.taremon.shores.ecology.EcosystemData.Anchor a) {
    if (e.mobile() || e.hosted() || e.supportFace() != net.minecraft.core.Direction.UP.ordinal())
      return;
    boolean nodesMoved = false;
    for (int index = 1; index < e.cycle.colony.nodes.size(); index++) {
      var original = e.cycle.colony.nodes.get(index);
      var box = bounds(e.position(), e.supportFace(), original, e.anemoneSize());
      boolean overlap = false;
      for (int before = 0; before < index; before++)
        overlap |=
            box.intersects(
                bounds(
                    e.position(),
                    e.supportFace(),
                    e.cycle.colony.nodes.get(before),
                    e.anemoneSize()));
      if (!overlap) continue;
      search:
      for (int radius = 8; radius <= 28; radius += 4)
        for (int step = 0; step < 16; step++) {
          double angle = step * Math.PI / 8;
          var n =
              new CnidarianColonyShape.PolypNode(
                  (int) Math.round(Math.cos(angle) * radius),
                  original.dy16(),
                  (int) Math.round(Math.sin(angle) * radius),
                  original.yawQuarter(),
                  original.maturity());
          var floor =
              net.minecraft.core.BlockPos.containing(
                  e.position().add(n.dx16() / 16., n.dy16() / 16. - .01, n.dz16() / 16.));
          var candidate = bounds(e.position(), e.supportFace(), n, e.anemoneSize());
          if (!a.contains(candidate.minX, candidate.minY, candidate.minZ)
              || !a.contains(candidate.maxX, candidate.maxY, candidate.maxZ)
              || !l.hasChunkAt(floor)
              || CnidarianHabitat.support(
                      e.morph(),
                      com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(
                          l.getBlockState(floor)))
                  <= 0
              || !l.noCollision(e, candidate)
              || !free(l, e, e.position(), e.supportFace(), n, true)) continue;
          e.cycle.colony.nodes.set(index, n);
          nodesMoved = true;
          break search;
        }
    }
    if (nodesMoved) {
      e.cycle.buildRoots(e, l);
      e.refreshVisualState();
      e.record("NODE_PLACEMENT_REPAIR retained node count/maturity/matter");
    }
    if (freeEntity(l, e)) return;
    for (int ring = 1; ring <= 4; ring++)
      for (int x = -ring; x <= ring; x++)
        for (int z = -ring; z <= ring; z++) {
          if (Math.max(Math.abs(x), Math.abs(z)) != ring) continue;
          var origin = e.position().add(x * .5, 0, z * .5);
          boolean valid = true;
          for (var n : e.cycle.colony.nodes) {
            var box = bounds(origin, e.supportFace(), n, e.anemoneSize());
            var floor =
                net.minecraft.core.BlockPos.containing(
                    origin.add(n.dx16() / 16., n.dy16() / 16. - .01, n.dz16() / 16.));
            if (!a.contains(box.minX, box.minY, box.minZ)
                || !a.contains(box.maxX, box.maxY, box.maxZ)
                || !l.hasChunkAt(floor)
                || CnidarianHabitat.support(
                        e.morph(),
                        com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(
                            l.getBlockState(floor)))
                    <= 0
                || !l.noCollision(e, box)
                || !free(l, e, origin, e.supportFace(), n, false)) {
              valid = false;
              break;
            }
          }
          if (valid) {
            e.setPos(origin);
            e.attachment()
                .substrate(net.minecraft.core.BlockPos.containing(origin.add(0, -.01, 0)).asLong());
            e.cycle.buildRoots(e, l);
            e.refreshVisualState();
            e.record("PLACEMENT_REPAIR retained colony/matter at free support");
            return;
          }
        }
  }
}
