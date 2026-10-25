package com.taremon.shores.biology;

import com.taremon.shores.ecology.EcosystemData;
import com.taremon.shores.entity.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.*;
import net.minecraft.core.*;
import java.util.*;

/** Clearance over existing organisms and physical bodies; no extra ecological registry. */
public final class SessileClearance {
  private record Active(EcosystemData.Anchor anchor, SessileQuery query, PropaguleQuery propagules) {}

  private static final ThreadLocal<Active> ACTIVE = new ThreadLocal<>();

  public static final class Operation implements AutoCloseable {
    private final Active previous;

    private Operation(Active previous) {
      this.previous = previous;
    }

    public void close() {
      if (previous == null) ACTIVE.remove();
      else ACTIVE.set(previous);
    }
  }

  /** Caller must not move/grow/consume/release organisms or propagules until this lexical operation closes. */
  public static Operation operation(EcosystemData.Anchor anchor) {
    var previous = ACTIVE.get();
    if (previous == null || previous.anchor != anchor)
      ACTIVE.set(new Active(anchor, new SessileQuery(anchor.biology.organisms()),
          new PropaguleQuery(anchor.biology.propagules(), anchor.pos)));
    return new Operation(previous);
  }

  public static boolean free(ServerLevel level, EcosystemData.Anchor a, AABB world, UUID ignore) {
    return free(level, a, world, ignore, false);
  }

  public static boolean free(
      ServerLevel level, EcosystemData.Anchor a, AABB world, UUID ignore, boolean algalFronds) {
    if (!level
        .getEntities(
            (net.minecraft.world.entity.Entity) null,
            world,
            e ->
                !e.isRemoved()
                    && !e.getUUID().equals(ignore)
                    && (e instanceof PorousBody s && s.lifeMode() != 2
                        || e instanceof ModularBody c && !c.hosted()
                        || e instanceof CarcassEntity
                        || e instanceof com.taremon.shores.reef.ReefEchinodermEntity))
        .isEmpty()) return false;
    var active = ACTIVE.get();
    if (active != null && active.anchor == a) {
      if (active.propagules.intersects(world, ignore)) return false;
    } else {
      for (var propagule : a.biology.propagules())
        if (!propagule.id.equals(ignore)
            && world.intersects(
                new AABB(
                    a.pos.getX() + propagule.x - .25,
                    a.pos.getY() + propagule.y - .25,
                    a.pos.getZ() + propagule.z - .25,
                    a.pos.getX() + propagule.x + .25,
                    a.pos.getY() + propagule.y + .25,
                    a.pos.getZ() + propagule.z + .25))) return false;
    }
    var body =
        new BiologyLayout.Bounds(
            world.minX - a.pos.getX(),
            world.minY - a.pos.getY(),
            world.minZ - a.pos.getZ(),
            world.maxX - a.pos.getX(),
            world.maxY - a.pos.getY(),
            world.maxZ - a.pos.getZ());
    var query = active != null && active.anchor == a ? active.query : null;
    for (var o : query == null ? a.biology.organisms() : query.candidates(body)) {
      if (o.id.equals(ignore)
          || Math.abs(o.x - (body.x0() + body.x1()) * .5) > 4
          || Math.abs(o.y - (body.y0() + body.y1()) * .5) > 4
          || Math.abs(o.z - (body.z0() + body.z1()) * .5) > 4) continue;
      if (o.kind == SessileOrganism.Kind.MACROALGAE) {
        // A new attached body displaces flexible fronds; the local plot allocator reserves its flesh.
        continue;
      } else {
        if (query != null) {
          if (query.bounds(o, a.geometry).stream().anyMatch(body::intersects)) return false;
        } else {
          var visual =
              new BiologyNetwork.Individual(
                  o.id,
                  (byte) 1,
                  o.visualSeed,
                  (float) o.x,
                  (float) o.y,
                  (float) o.z,
                  (byte) o.face,
                  (float) o.biomass,
                  1);
          var cell =
              new BiologyNetwork.Cell(
                      a.geometry.index(o.cellKey),
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      0,
                      List.of(visual))
                  .inGeometry(a.geometry);
          if (BiologyLayout.solid(cell, List::of).stream().anyMatch(body::intersects)) return false;
        }
      }
    }
    return true;
  }

  public static AABB placement(
      EcosystemData.Anchor a, SpatialEcosystem.Support support, SessileOrganism.Kind kind) {
    float r = kind == SessileOrganism.Kind.CORAL ? .65f : .5f;
    var b =
        BiologyLayout.Bounds.of(
            BiologyVisuals.orient(
                new float[] {-r, .002f, -r, r, 1, r},
                support.face(),
                (float) support.x(),
                (float) support.y(),
                (float) support.z()));
    return new AABB(
        b.x0() + a.pos.getX(),
        b.y0() + a.pos.getY(),
        b.z0() + a.pos.getZ(),
        b.x1() + a.pos.getX(),
        b.y1() + a.pos.getY(),
        b.z1() + a.pos.getZ());
  }

  /** Repair legacy duplicates only on a real nearby loaded support, retaining UUID and matter. */
  public static void repairSponge(ServerLevel level, EcosystemData.Anchor a, PorousBody sponge) {
    try (var operation = operation(a)) {
      repairSpongeInOperation(level, a, sponge);
    }
  }

  private static void repairSpongeInOperation(
      ServerLevel level, EcosystemData.Anchor a, PorousBody sponge) {
    if (sponge.lifeMode() != 0 || free(level, a, sponge.getBoundingBox(), sponge.getUUID())) return;
    for (int ring = 1; ring <= 2; ring++)
      for (int x = -ring; x <= ring; x++)
        for (int z = -ring; z <= ring; z++) {
          if (Math.max(Math.abs(x), Math.abs(z)) != ring) continue;
          var point = sponge.position().add(x * .5, 0, z * .5);
          var floor = BlockPos.containing(point.add(0, -.01, 0));
          var shape = level.getBlockState(floor).getCollisionShape(level, floor);
          if (!level.hasChunkAt(floor)
              || shape.isEmpty()
              || !level
                  .getFluidState(BlockPos.containing(point))
                  .is(net.minecraft.tags.FluidTags.WATER)
              || !a.contains(point.x, point.y, point.z)) continue;
          var box = sponge.getBoundingBox().move(point.subtract(sponge.position()));
          if (!level.noCollision(sponge, box) || !free(level, a, box, sponge.getUUID())) continue;
          sponge.setPos(point);
          sponge.attachment().substrate(floor.asLong());
          sponge.cycleRecord("PLACEMENT_REPAIR free loaded support; identity and biomass retained");
          return;
        }
  }

  private SessileClearance() {}
}
