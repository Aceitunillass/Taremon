package com.taremon.shores.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Client presentation for non-living entities. Server position and collisions remain authoritative.
 */
public abstract class InterpolatedEntity extends Entity {
  private int interpolationSteps;
  private double targetX, targetY, targetZ;
  private float targetYaw, targetPitch;

  protected InterpolatedEntity(EntityType<?> type, Level level) {
    super(type, level);
  }

  protected boolean visualPositionPaused() {
    return false;
  }

  @Override
  public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
    if (!level().isClientSide || steps <= 0) {
      interpolationSteps = 0;
      super.lerpTo(x, y, z, yaw, pitch, steps);
      return;
    }
    targetX = x;
    targetY = y;
    targetZ = z;
    targetYaw = yaw;
    targetPitch = pitch;
    // Vanilla movement packets request three steps even for types tracked every ten ticks.
    interpolationSteps = Math.max(steps, getType().updateInterval());
  }

  @Override
  public double lerpTargetX() {
    return interpolationSteps > 0 ? targetX : getX();
  }

  @Override
  public double lerpTargetY() {
    return interpolationSteps > 0 ? targetY : getY();
  }

  @Override
  public double lerpTargetZ() {
    return interpolationSteps > 0 ? targetZ : getZ();
  }

  @Override
  public float lerpTargetYRot() {
    return interpolationSteps > 0 ? targetYaw : getYRot();
  }

  @Override
  public float lerpTargetXRot() {
    return interpolationSteps > 0 ? targetPitch : getXRot();
  }

  @Override
  public void tick() {
    super.tick();
    advanceVisualPosition();
  }

  protected final void advanceVisualPosition() {
    if (level().isClientSide && !visualPositionPaused() && interpolationSteps > 0) {
      setPos(
          interpolate(getX(), targetX, interpolationSteps),
          interpolate(getY(), targetY, interpolationSteps),
          interpolate(getZ(), targetZ, interpolationSteps));
      setYRot(getYRot() + Mth.wrapDegrees(targetYaw - getYRot()) / interpolationSteps);
      setXRot((float) interpolate(getXRot(), targetPitch, interpolationSteps));
      interpolationSteps--;
    }
  }

  public static double interpolate(double current, double target, int remaining) {
    return remaining > 0 ? current + (target - current) / remaining : current;
  }
}
