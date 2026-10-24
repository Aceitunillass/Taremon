package com.taremon.anchorlib.biology.locomotion;

import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import java.util.*;

/** Reusable local 3-D flight. The consumer supplies loaded collision/region queries and moves. */
public final class AerialController {
  public enum Stage {
    TAKEOFF,
    ASCEND,
    CRUISE,
    APPROACH,
    DESCEND,
    LAND
  }

  public record Profile(
      double speed,
      double turning,
      double acceleration,
      double climbRate,
      double normalAltitude,
      double clearance,
      boolean waterSurface,
      double maximumCruiseAltitude,
      double landingTolerance) {
    public Profile(
        double speed,
        double turning,
        double acceleration,
        double climbRate,
        double normalAltitude,
        double clearance,
        boolean waterSurface) {
      this(
          speed,
          turning,
          acceleration,
          climbRate,
          normalAltitude,
          clearance,
          waterSurface,
          normalAltitude + 3,
          .18);
    }

    public Profile {
      if (speed <= 0
          || turning <= 0
          || acceleration <= 0
          || climbRate <= 0
          || normalAltitude < 0
          || clearance < 0
          || maximumCruiseAltitude < normalAltitude
          || landingTolerance <= 0) throw new IllegalArgumentException("Invalid aerial profile");
    }
  }

  public interface Environment {
    boolean clear(Vec3 position);

    boolean inside(Vec3 position);

    double supportHeight(Vec3 position);

    default boolean surfaceContact(Vec3 position) {
      return false;
    }

    default boolean clear(Vec3 position, double clearance) {
      return clear(position) && clear(position.add(0, clearance, 0));
    }
  }

  public record Step(
      Vec3 motion, Stage stage, boolean arrived, boolean blocked, double desiredAltitude) {}

  private Stage stage = Stage.TAKEOFF;
  private Vec3 velocity = Vec3.ZERO, target, progressTarget;
  private int blockedSamples;
  private double bestDistance = Double.POSITIVE_INFINITY, stalledTicks;

  public void target(Vec3 next) {
    if (target == null || target.distanceToSqr(next) > .01) {
      if (target == null) stage = Stage.TAKEOFF;
      target = next;
      // Minor moving-prey/wave corrections must not cancel recovery indefinitely.
      if(progressTarget==null||progressTarget.distanceToSqr(next)>1) {
        progressTarget=next;blockedSamples=0;bestDistance=Double.POSITIVE_INFINITY;stalledTicks=0;
      }
    }
  }

  public Stage stage() {
    return stage;
  }

  public Vec3 target() {
    return target;
  }

  public int blockedSamples() {
    return blockedSamples;
  }

  public void clear() {
    target = null;
    progressTarget = null;
    velocity = Vec3.ZERO;
    blockedSamples = 0;
    stage = Stage.LAND;
    bestDistance = Double.POSITIVE_INFINITY;
    stalledTicks = 0;
  }

  public Step step(
      Vec3 position, double delta, Profile profile, Environment environment, boolean landing) {
    if (target == null || !(delta > 0)) return new Step(Vec3.ZERO, stage, false, false, position.y);
    double scale = Math.max(.5, Math.min(3, delta));
    double distance = position.distanceTo(target),
        horizontal = position.subtract(target).horizontalDistance();
    if (distance < profile.landingTolerance()) {
      velocity = Vec3.ZERO;
      stage = landing ? Stage.LAND : Stage.APPROACH;
      return new Step(Vec3.ZERO, stage, true, false, target.y);
    }
    if (distance < bestDistance - .02) {
      bestDistance = distance;
      stalledTicks = 0;
    } else stalledTicks += delta;
    if (stalledTicks >= 200) {
      velocity = Vec3.ZERO;
      blockedSamples++;
      return new Step(Vec3.ZERO, stage, false, true, target.y);
    }
    double support = environment.supportHeight(position);
    double altitude =
        Double.isFinite(support)
            ? Math.max(
                target.y,
                support
                    + Math.max(
                        profile.clearance(),
                        Math.min(profile.maximumCruiseAltitude(), profile.normalAltitude())))
            : target.y;
    boolean ascending =
        (stage == Stage.TAKEOFF || stage == Stage.ASCEND) && position.y < altitude - .25;
    if (ascending) stage = stage == Stage.TAKEOFF ? Stage.TAKEOFF : Stage.ASCEND;
    else if (horizontal < 1.2) {
      stage =
          stage == Stage.CRUISE
              ? Stage.APPROACH
              : target.y < position.y - .2 ? Stage.DESCEND : Stage.APPROACH;
      altitude = target.y;
    } else if (position.y < altitude - .3) stage = Stage.ASCEND;
    else stage = Stage.CRUISE;
    Vec3 horizontalDirection = target.subtract(position).multiply(1, 0, 1).normalize();
    Vec3 aim =
        ascending
            ? position.add(horizontalDirection.scale(.3)).add(0, altitude - position.y, 0)
            : new Vec3(target.x, altitude, target.z);
    Vec3 direction = aim.subtract(position);
    double speed = Math.min(profile.speed() * scale, direction.length());
    Vec3 desired = direction.normalize().scale(speed);
    desired =
        new Vec3(
            desired.x,
            Math.max(
                -profile.climbRate() * scale, Math.min(profile.climbRate() * scale, desired.y)),
            desired.z);
    double blend = Math.min(1, profile.turning() * scale);
    Vec3 steered = velocity.lerp(desired, blend);
    Vec3 change = steered.subtract(velocity);
    if (change.length() > profile.acceleration() * scale)
      steered = velocity.add(change.normalize().scale(profile.acceleration() * scale));
    var attempts =
        List.of(
            steered,
            new Vec3(0, position.y < altitude + .5 ? profile.climbRate() * scale : 0, 0),
            new Vec3(-steered.z, steered.y, steered.x),
            new Vec3(steered.z, steered.y, -steered.x));
    for (var motion : attempts) {
      Vec3 next = position.add(motion);
      if (motion.lengthSqr() > 1e-9
          && environment.inside(next)
          && environment.clear(next, profile.clearance())
          && (profile.waterSurface() || !environment.surfaceContact(next))) {
        velocity = motion;
        blockedSamples = 0;
        if (stage == Stage.TAKEOFF) stage = Stage.ASCEND;
        return new Step(motion, stage, false, false, altitude);
      }
    }
    velocity = Vec3.ZERO;
    blockedSamples++;
    return new Step(Vec3.ZERO, stage, false, true, altitude);
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    t.putInt("Version", 1);
    t.putString("Stage", stage.name());
    t.putInt("Blocked", blockedSamples);
    t.putDouble("VX", velocity.x);
    t.putDouble("VY", velocity.y);
    t.putDouble("VZ", velocity.z);
    if (target != null) {
      t.putBoolean("HasTarget", true);
      t.putDouble("X", target.x);
      t.putDouble("Y", target.y);
      t.putDouble("Z", target.z);
    }
    return t;
  }

  public void load(CompoundTag t) {
    progressTarget = null;
    bestDistance = Double.POSITIVE_INFINITY;
    stalledTicks = 0;
    try {
      stage = Stage.valueOf(t.getString("Stage"));
    } catch (IllegalArgumentException e) {
      stage = Stage.TAKEOFF;
    }
    blockedSamples = Math.max(0, t.getInt("Blocked"));
    velocity = finite(new Vec3(t.getDouble("VX"), t.getDouble("VY"), t.getDouble("VZ")));
    target =
        t.getBoolean("HasTarget")
            ? finite(new Vec3(t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z")))
            : null;
  }

  private static Vec3 finite(Vec3 v) {
    return Double.isFinite(v.x + v.y + v.z) ? v : Vec3.ZERO;
  }
}
