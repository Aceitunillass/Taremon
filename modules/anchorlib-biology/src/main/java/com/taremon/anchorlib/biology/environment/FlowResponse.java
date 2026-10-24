package com.taremon.anchorlib.biology.environment;

import com.taremon.anchorlib.environment.FlowVector;

/** Generic aerial/aquatic locomotion, independent of species, Utility goals or Psychology. */
public final class FlowResponse {
  public record Traits(double susceptibility, double useSkill, double compensation) {
    public Traits {
      if (!Double.isFinite(susceptibility + useSkill + compensation))
        throw new IllegalArgumentException();
      susceptibility = unit(susceptibility);
      useSkill = unit(useSkill);
      compensation = unit(compensation);
    }
  }

  public record Effect(
      double alignment, double speed, double energy, double driftX, double driftY, double driftZ) {}

  public static final Effect NEUTRAL = new Effect(0, 1, 1, 0, 0, 0);

  public static Effect evaluate(Traits traits, double dx, double dy, double dz, FlowVector flow) {
    if (traits.susceptibility() == 0 || flow.strength() == 0) return NEUTRAL;
    double strength = Math.min(1, flow.strength()),
        len = Math.sqrt(dx * dx + dy * dy + dz * dz),
        raw = flow.strength();
    double alignment =
        len == 0 || raw == 0 ? 0 : (dx * flow.x() + dy * flow.y() + dz * flow.z()) / (len * raw);
    double weight = strength * traits.susceptibility, skill = .25 + .75 * traits.useSkill;
    double speed = 1 + (alignment >= 0 ? .30 * alignment * skill : .25 * alignment) * weight,
        energy = 1 + (alignment >= 0 ? -.25 * alignment * skill : -.30 * alignment) * weight;
    double drift = .025 * traits.susceptibility * (1 - traits.compensation);
    return new Effect(
        alignment, speed, energy, flow.x() * drift, flow.y() * drift, flow.z() * drift);
  }

  public static double routeBonus(Traits traits, double dx, double dy, double dz, FlowVector flow) {
    double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
    return len <= 0
        ? 0
        : (dx * flow.x() + dy * flow.y() + dz * flow.z())
            / len
            * traits.useSkill
            * traits.susceptibility;
  }

  private static double unit(double v) {
    return Math.max(0, Math.min(1, v));
  }

  private FlowResponse() {}
}
