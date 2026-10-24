package com.taremon.shores.biology;

import com.taremon.shores.ecology.EcosystemData;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.anchorlib.environmentmodule.sky.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.Vec3;

/** Loaded terrain + the existing deterministic tidal surface, shared by biological locomotion and breathing.
 * No water blocks, matter, clock, waves or render geometry are changed. Queries never force chunks.
 */
public final class EcosystemWater {
  public record Surface(BlockPos source, double base, double top) {}

  public static boolean wet(Entity e) {
    if (!(e.level() instanceof ServerLevel l) || !(e instanceof BiologicalOrganism b)) return false;
    var a = EcosystemData.get(l).anchors.get(b.anchorId());
    return a != null && water(l, a, e.position().add(0, Math.min(.12, e.getBbHeight() * .5), 0));
  }

  public static boolean water(Level l, Vec3 point) {
    var p = BlockPos.containing(point);
    if (!l.hasChunkAt(p)) return false;
    var f = l.getFluidState(p);
    if (f.is(FluidTags.WATER) && point.y < p.getY() + f.getHeight(l, p)) return true;
    if (!(l instanceof ServerLevel server)) return false;
    for (var a : EcosystemData.get(server).anchors.values())
      if (a.contains(point.x, point.y, point.z)) return water(server, a, point);
    return false;
  }

  public static boolean water(ServerLevel l, EcosystemData.Anchor a, Vec3 point) {
    var p = BlockPos.containing(point);
    if (!l.hasChunkAt(p) || !a.contains(point.x, point.y, point.z)) return false;
    var shape = l.getBlockState(p).getCollisionShape(l, p);
    if (!shape.isEmpty() && shape.toAabbs().stream().anyMatch(b -> b.move(p).contains(point)))
      return false;
    var fluid = l.getFluidState(p);
    if (fluid.is(FluidTags.WATER) && point.y < p.getY() + fluid.getHeight(l, p)) return true;
    if (!a.oceanEnabled()) return false;
    var surface = near(l, a, point);
    if (surface == null || point.y < surface.source.getY() || point.y >= surface.top) return false;
    for (int y = surface.source.getY() + 1; y <= p.getY(); y++) {
      var at = new BlockPos(p.getX(), y, p.getZ());
      if (!l.hasChunkAt(at) || !l.getBlockState(at).getCollisionShape(l, at).isEmpty())
        return false;
    }
    return true;
  }

  public static Surface near(ServerLevel l, EcosystemData.Anchor a, Vec3 point) {
    var at = BlockPos.containing(point);
    for (int y = at.getY() + 2; y >= at.getY() - 3; y--) {
      var p = new BlockPos(at.getX(), y, at.getZ());
      if (!l.hasChunkAt(p) || !a.contains(p.getX() + .5, y + .5, p.getZ() + .5)) continue;
      if (l.getFluidState(p).is(FluidTags.WATER) && !l.getFluidState(p.above()).is(FluidTags.WATER))
        return surface(l, a, p);
    }
    return null;
  }

  public static Surface surface(ServerLevel l, EcosystemData.Anchor a, BlockPos source) {
    if (!l.hasChunkAt(source)
        || !l.getFluidState(source).is(FluidTags.WATER)
        || l.getFluidState(source.above()).is(FluidTags.WATER)) return null;
    double base = source.getY() + baseHeight(l, source) - .001, top = base;
    if (a.oceanEnabled() && a.solar() != null) {
      var data = LocalSunData.get(l);
      var profile = data.forAnchor(l, a);
      if (profile != null) {
        var state = a.solar().state();
        var orbit = data.orbital(profile.sunPosition());
        var view =
            new EnvironmentView(
                profile.sunPosition(),
                orbit.installed,
                orbit.fade(state.simulationTicks()),
                state.simulationTicks(),
                state.speed(),
                0,
                0,
                .5,
                state.rain() > .8 && state.cloudiness() > .85
                    ? 3
                    : state.rain() > .01 ? 2 : state.cloudiness() > .5 ? 1 : 0,
                0,
                0,
                orbit.fade(state.simulationTicks() + 10 * state.speed()),
                a.debugEnvironment.tide.ordinal(),
                a.debugEnvironment.waves.ordinal(),
                a.debugEnvironment.forcedLightning);
        long key =
            a.grid(l.dimension().location().toString())
                .cellAt(source.getX() + .5, source.getY() + .5, source.getZ() + .5);
        int index = a.geometry.index(key);
        var masks = a.environment(l).tidalMasks();
        int bit =
            (source.getY() - (int) a.grid(l.dimension().location().toString()).layout().minY(key))
                    * 9
                + (source.getX()
                        - (int) a.grid(l.dimension().location().toString()).layout().minX(key))
                    * 3
                + source.getZ()
                - (int) a.grid(l.dimension().location().toString()).layout().minZ(key);
        if (index >= 0
            && index < masks.length
            && bit >= 0
            && bit < 27
            && (masks[index] & (1 << bit)) != 0) {
          double height =
              WaveModel.height(
                  profile.sunPosition(),
                  source.getX() + .5,
                  source.getZ() + .5,
                  view.clock(0),
                  view.waveAmplitude(0));
          top =
              Math.min(
                  a.pos.getY() + a.geometry.maxBlockExclusive(),
                  base
                      + layer(
                          (view.tide(0) + height)
                              * view.fade(0)
                              * edge(a, source.getX(), source.getZ())));
        }
      }
    }
    for (int y = source.getY() + 1; y < Math.ceil(top); y++) {
      var p = new BlockPos(source.getX(), y, source.getZ());
      if (!l.hasChunkAt(p) || !l.getBlockState(p).getCollisionShape(l, p).isEmpty()) {
        top = base;
        break;
      }
    }
    return new Surface(source, base, top);
  }

  public static double layer(double height) {
    return Math.max(0, Math.round(height / (2. / 16)) * (2. / 16));
  }

  private static double edge(EcosystemData.Anchor a, int x, int z) {
    double d = 3;
    for (int n = 1; n <= 3; n++)
      for (int dx = -1; dx <= 1; dx++)
        for (int dz = -1; dz <= 1; dz++)
          if ((dx != 0 || dz != 0)
              && !a.contains(x + dx * n + .5, a.pos.getY() + .5, z + dz * n + .5))
            d = Math.min(d, n - .5);
    double t = d / 3;
    return t * t * (3 - 2 * t);
  }

  private static float height(Level l, BlockPos p) {
    if (!l.hasChunkAt(p)) return -1;
    var f = l.getFluidState(p);
    return f.is(FluidTags.WATER)
        ? l.getFluidState(p.above()).is(FluidTags.WATER) ? 1 : f.getHeight(l, p)
        : l.getBlockState(p).isSolid() ? -1 : 0;
  }

  public static float corner(float center, float a, float b, float diagonal) {
    if (center >= 1 || a >= 1 || b >= 1) return 1;
    float total = 0, weight = 0;
    if (a > 0 || b > 0) {
      if (diagonal >= 1) return 1;
      if (diagonal >= .8f) {
        total += diagonal * 10;
        weight += 10;
      } else if (diagonal >= 0) {
        total += diagonal;
        weight++;
      }
    }
    if (center >= .8f) {
      total += center * 10;
      weight += 10;
    } else if (center >= 0) {
      total += center;
      weight++;
    }
    if (b >= .8f) {
      total += b * 10;
      weight += 10;
    } else if (b >= 0) {
      total += b;
      weight++;
    }
    if (a >= .8f) {
      total += a * 10;
      weight += 10;
    } else if (a >= 0) {
      total += a;
      weight++;
    }
    return total / weight;
  }

  private static double baseHeight(Level l, BlockPos p) {
    float c = height(l, p),
        n = height(l, p.north()),
        s = height(l, p.south()),
        e = height(l, p.east()),
        w = height(l, p.west());
    return Math.max(
        c,
        Math.max(
            Math.max(
                corner(c, n, e, height(l, p.north().east())),
                corner(c, n, w, height(l, p.north().west()))),
            Math.max(
                corner(c, s, w, height(l, p.south().west())),
                corner(c, s, e, height(l, p.south().east())))));
  }

  private EcosystemWater() {}
}
