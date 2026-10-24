package com.taremon.shores.biology;

import net.minecraft.world.phys.Vec3;

/** Physical shell load; independent of species, animation names and phenotype. */
public final class ShellLocomotion {
  public static boolean effort(
      boolean quiet, boolean blocked, Vec3 input, boolean commanded, float speed) {
    return !quiet && !blocked && (input.lengthSqr() > 1e-10 || commanded && speed > 1e-5f);
  }

  /** A completed shell adds ten percent; construction/damage proportionally reduce its load. */
  public static double movementCost(double baseline, double constructedFraction) {
    return baseline * (1 + .10 * Math.max(0, Math.min(1, constructedFraction)));
  }

  public static int quantizedCost(double cost, long pulse) {
    double whole = Math.floor(cost);
    return Math.max(
        1, (int) whole + (Math.floorMod(pulse, 100) < Math.round((cost - whole) * 100) ? 1 : 0));
  }

  private ShellLocomotion() {}
}
