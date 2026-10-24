package com.taremon.anchorlib.environmentmodule.client;

import com.taremon.anchorlib.environmentmodule.sky.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Camera-only blend, independent of the lens and environmental snapshots. */
public final class LocalSkyController {
  private static java.util.Map<Long, EnvironmentView> environments = java.util.Map.of();

  public static EnvironmentView environment(long sun) {
    return environments.get(sun);
  }

  private static String dimension = "";
  private static List<LocalSkyProfile> profiles = List.of();
  private static List<LocalSkyProfile> cachedProfiles;
  private static Frame cachedFrame;
  private static long cachedTime;
  private static float cachedPartial;
  private static double cachedX, cachedY, cachedZ;
  private static java.util.Map<Long, LocalClimateView> climates = java.util.Map.of();
  private static long receivedAt;

  public record Influence(
      LocalSkyProfile profile,
      double weight,
      double angle,
      LocalClimateView climate,
      double elapsed) {
    public Influence(LocalSkyProfile p, double weight, double angle) {
      this(p, weight, angle, null, 0);
    }

    public double daylight() {
      return climate == null ? LocalSkyProfile.daylight(angle) : climate.daylight(elapsed);
    }

    public double cloudiness() {
      return climate == null
          ? 0
          : CloudMotion.coverage(climate.cloudiness(), climate.rain(elapsed));
    }

    public double progress() {
      return climate == null ? (angle + .5) % 1 : climate.progress(elapsed);
    }
  }

  public record Frame(double blend, List<Influence> suns) {
    public float climateBlend() {
      return (float)
          suns.stream().filter(s -> s.climate != null).mapToDouble(Influence::weight).sum();
    }

    public Vec3 sky(Vec3 vanilla) {
      double r = vanilla.x * (1 - blend), g = vanilla.y * (1 - blend), b = vanilla.z * (1 - blend);
      for (var sun : suns) {
        var c = LocalSkyProfile.sky(sun.angle);
        double gray = 1 - .35 * sun.cloudiness();
        var mc = Minecraft.getInstance();
        var camera = mc == null || mc.gameRenderer == null ? null : mc.gameRenderer.getMainCamera();
        var position = net.minecraft.core.BlockPos.of(sun.profile.sunPosition());
        var direction =
            new Vec3(position.getX() + .5, position.getY() + .5, position.getZ() + .5)
                .subtract(camera == null ? Vec3.ZERO : camera.getPosition())
                .normalize();
        var look = camera == null ? new org.joml.Vector3f(0, 0, 1) : camera.getLookVector();
        double cosine =
            Math.max(
                -1,
                Math.min(
                    1, direction.x * look.x() + direction.y * look.y() + direction.z * look.z()));
        var warm = SunCentricColor.angular(Math.toDegrees(Math.acos(cosine)));
        double twilight =
            Math.pow(1 - Math.abs(2 * sun.daylight() - 1), 3) * .20 * (1 - .9 * sun.cloudiness());
        for (int j = 0; j < 3; j++) c[j] += warm[j] * twilight;
        c[0] *= gray;
        c[1] *= gray;
        c[2] *= gray;
        r += c[0] * sun.weight;
        g += c[1] * sun.weight;
        b += c[2] * sun.weight;
      }
      return new Vec3(r, g, b);
    }

    public float daylight(float vanilla) {
      double value = vanilla * (1 - blend);
      for (var s : suns) value += s.daylight() * s.weight;
      return (float) value;
    }

    public float ambient(float vanilla, float rain, float thunder) {
      double value = vanilla * (1 - blend);
      for (var s : suns)
        value +=
            (s.climate == null
                    ? ambientAt(s.angle, rain, thunder)
                    : (.2 + .8 * s.daylight()) * (1 - .35 * s.cloudiness()))
                * s.weight;
      return (float) Math.min(1, value + flash() * .65);
    }

    public float rain(float vanilla) {
      double value = vanilla * (1 - blend);
      for (var s : suns) if (s.climate != null) value += s.climate.rain(s.elapsed) * s.weight;
      return (float) value;
    }

    public float thunder(float vanilla) {
      double thunder = vanilla * (1 - blend);
      for (var s : suns) {
        var e = environment(s.profile.sunPosition());
        if (e != null && e.weather() == 3) thunder += s.weight;
      }
      return (float) thunder;
    }

    public float flash() {
      double light = 0;
      for (var s : suns) {
        var e = environment(s.profile.sunPosition());
        if (e != null) light = Math.max(light, e.strike(s.elapsed()).flash() * s.weight);
      }
      return (float) light;
    }

    public Vec3 clouds(Vec3 vanilla) {
      var c = vanilla.scale(1 - blend);
      for (var s : suns) {
        double d = s.daylight();
        c =
            c.add(
                (.12 + .86 * d) * s.weight, (.14 + .85 * d) * s.weight, (.20 + .80 * d) * s.weight);
      }
      return c;
    }
  }

  public static double ambientAt(double angle, float rain, float thunder) {
    double d = Math.max(0, Math.min(1, Math.cos(angle * Math.PI * 2) * 2 + .2));
    return .2 + .8 * d * (1 - rain * 5.0 / 16) * (1 - thunder * 5.0 / 16);
  }

  public static void receive(LocalSunNetwork.Snapshot packet) {
    EnvironmentClient.prepareWorld();
    if (!dimension.equals(packet.dimension()) || !profiles.equals(packet.profiles())) {
      WaveRenderer.clear();
      LocalWeatherRenderer.clear();
      ClimateParticles.clear();
    }
    dimension = packet.dimension();
    profiles = packet.profiles();
    var ev = new java.util.HashMap<Long, EnvironmentView>();
    for (var v : packet.environment()) ev.put(v.sun(), v);
    environments = java.util.Map.copyOf(ev);
    var next = new java.util.HashMap<Long, LocalClimateView>();
    for (var c : packet.climates()) next.put(c.sunPosition(), c);
    climates = java.util.Map.copyOf(next);
    var mc = Minecraft.getInstance();
    receivedAt = mc.level == null ? 0 : mc.level.getGameTime();
    cachedFrame = null;
  }

  public static LocalSkyProfile profile(long sun) {
    for (var p : profiles) if (p.sunPosition() == sun) return p;
    return null;
  }

  public static java.util.List<LocalSkyProfile> profiles() {
    return profiles;
  }

  public static LocalClimateView climate(long sun) {
    return climates.get(sun);
  }

  public static LocalClimateView climateFor(LocalSkyProfile p) {
    return resolveClimate(p, profiles, climates);
  }

  private static LocalClimateView resolveClimate(
      LocalSkyProfile p, List<LocalSkyProfile> profiles, Map<Long, LocalClimateView> climates) {
    var c = climates.get(p.sunPosition());
    if (c != null) return c;
    for (var other : profiles)
      if (other.centerX() == p.centerX()
          && other.centerZ() == p.centerZ()
          && climates.containsKey(other.sunPosition())) {
        var sample = climates.get(other.sunPosition());
        var pos = net.minecraft.core.BlockPos.of(p.sunPosition());
        if (sample.contains(p, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5)) return sample;
      }
    return null;
  }

  public static double elapsed(float partialTick) {
    var mc = Minecraft.getInstance();
    return mc.level == null ? 0 : mc.level.getGameTime() - receivedAt + partialTick;
  }

  public static void clear() {
    environments = java.util.Map.of();
    dimension = "";
    profiles = List.of();
    climates = java.util.Map.of();
    cachedFrame = null;
  }

  public static Frame frame(float partialTick) {
    var mc = Minecraft.getInstance();
    var level = mc.level;
    if (level == null
        || mc.player == null
        || !level.dimension().equals(Level.OVERWORLD)
        || !dimension.equals(level.dimension().location().toString())
        || level.effects().skyType() != DimensionSpecialEffects.SkyType.NORMAL)
      return new Frame(0, List.of());
    Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
    long time = level.getGameTime();
    if (cachedFrame != null
        && cachedProfiles == profiles
        && cachedTime == time
        && cachedPartial == partialTick
        && cachedX == camera.x
        && cachedY == camera.y
        && cachedZ == camera.z) return cachedFrame;
    cachedProfiles = profiles;
    cachedTime = time;
    cachedPartial = partialTick;
    cachedX = camera.x;
    cachedY = camera.y;
    cachedZ = camera.z;
    return cachedFrame =
        evaluate(
            profiles,
            climates,
            camera.x,
            camera.y,
            camera.z,
            time,
            time - receivedAt + partialTick,
            partialTick);
  }

  /** The rendering path: never discard a registered visual sun because its ecological sample is absent. */
  public static Frame evaluate(
      List<LocalSkyProfile> profiles,
      Map<Long, LocalClimateView> climates,
      double x,
      double y,
      double z,
      long time,
      double elapsed,
      float partialTick) {
    double max = 0, sum = 0;
    var active = new ArrayList<Influence>();
    for (var p : profiles) {
      var c = resolveClimate(p, profiles, climates);
      double b = c == null ? p.blend(x, z) : c.blend(p, x, y, z);
      if (b > 0) {
        max = Math.max(max, b);
        sum += b;
        active.add(
            new Influence(
                p, b, c == null ? p.angle(time, partialTick) : c.angle(elapsed), c, elapsed));
      }
    }
    if (sum == 0) return new Frame(0, List.of());
    double scale = max / sum;
    return new Frame(
        max,
        active.stream()
            .map(i -> new Influence(i.profile, i.weight * scale, i.angle, i.climate, i.elapsed))
            .toList());
  }

  public static Frame evaluate(
      List<LocalSkyProfile> profiles, double x, double z, long time, float partialTick) {
    double max = 0, sum = 0;
    var active = new ArrayList<Influence>();
    for (var p : profiles) {
      double b = p.blend(x, z);
      if (b > 0) {
        max = Math.max(max, b);
        sum += b;
        active.add(new Influence(p, b, p.angle(time, partialTick)));
      }
    }
    if (sum == 0) return new Frame(0, List.of());
    double scale = max / sum;
    return new Frame(
        max,
        active.stream().map(i -> new Influence(i.profile, i.weight * scale, i.angle)).toList());
  }
}
