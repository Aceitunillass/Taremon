package com.taremon.shores.biology;

import com.taremon.shores.ecology.EcosystemData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** A finite air compartment of existing cells. Open exterior air is an explicit boundary reservoir. */
public final class AtmosphericOxygen {
  public static final double CAPACITY_PER_BLOCK = 100, INITIAL = .99;

  public record Sample(CellResources cell, boolean external) {
    public double oxygen() {
      return external ? 1 : cell != null && cell.airKnown ? cell.airOxygen : Double.NaN;
    }

    public double take(double requested) {
      if (!(requested > 0) || !Double.isFinite(requested)) return 0;
      if (external) return requested;
      if (cell == null || !cell.airKnown || cell.airVolume <= 0) return 0;
      double capacity = cell.airVolume * CAPACITY_PER_BLOCK,
          paid = Math.min(requested, cell.airOxygen * capacity);
      cell.airOxygen = CellResources.clamp(cell.airOxygen - paid / capacity);
      if (paid > 0) cell.revision++;
      return paid;
    }
  }

  private AtmosphericOxygen() {}

  public static boolean exposed(ServerLevel l, EcosystemData.Anchor a, Vec3 point) {
    var p = BlockPos.containing(point);
    if (!l.hasChunkAt(p)
        || l.getBlockState(p).getCollisionShape(l, p).toAabbs().stream()
            .anyMatch(b -> b.move(p).contains(point))) return false;
    if (a != null && a.oceanEnabled()) {
      var surface = EcosystemWater.near(l, a, point);
      if (surface != null) return point.y >= surface.top();
    }
    return a == null ? !EcosystemWater.water(l, point) : !EcosystemWater.water(l, a, point);
  }

  public static Sample sample(ServerLevel l, EcosystemData.Anchor a, Vec3 mouth) {
    if (a == null) return new Sample(null, true);
    if (!exposed(l, a, mouth)) return new Sample(null, false);
    var origin = BlockPos.containing(mouth);
    // The heightmap is a loaded-column lookup, not a scan of the Anchor. An open
    // atmosphere is a boundary reservoir even when its first sampled cell is depleted.
    if (l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
        origin.getX(), origin.getZ()) <= origin.getY()) return new Sample(null, true);
    CellResources local = null;
    for (int dy = 0; dy <= 6; dy++) {
      var p = origin.above(dy);
      if (!l.hasChunkAt(p)) break;
      var state = l.getBlockState(p);
      if (!state.getCollisionShape(l, p).isEmpty()) break;
      var point = dy == 0 ? mouth : Vec3.atCenterOf(p);
      if (!exposed(l, a, point)) break;
      if (!a.contains(point.x, point.y, point.z)) return new Sample(null, true);
      long key = a.grid(l.dimension().location().toString()).cellAt(point.x, point.y, point.z);
      var in = a.spatial(l).request(key);
      var c = a.biology.cached(key);
      if (local == null && c != null && in != null && in.loaded && !in.dirty
          && c.airKnown && c.airVolume > 0) local = c;
    }
    return new Sample(local, false);
  }

  public static double inhale(ServerLevel l, EcosystemData.Anchor a, Vec3 mouth, double wanted) {
    return sample(l, a, mouth).take(wanted);
  }

  public static double oxidize(
      Sample air, CellResources destination, AnimalMetabolism metabolism, double size, double dt) {
    double
        wanted =
            Math.min(
                metabolism.reserve,
                Math.max(0, size * dt) * BiologyRates.get("animal_respiration")),
        ratio = BiologyRates.get("respiratory_oxygen");
    double paid = ratio > 0 ? air.take(wanted * ratio) / ratio : 0;
    metabolism.reserve = Math.max(0, metabolism.reserve - paid);
    destination.add(CellResources.Resource.ABIOTIC, paid);
    return paid;
  }
}
