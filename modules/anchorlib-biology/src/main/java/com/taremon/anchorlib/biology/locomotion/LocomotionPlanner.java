package com.taremon.anchorlib.biology.locomotion;

import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Selects a physically eligible capability. Execution and collision queries belong to adapters. */
public final class LocomotionPlanner {
  public enum Intent {
    MOVE_TO,
    PATROL,
    ESCAPE,
    FORAGE,
    HOLD
  }

  public record Option(
      LocomotionMode mode, Vec3 target, boolean available, double cost, String reason) {}

  public record Evaluation(Option option, boolean accepted, String rejection) {}

  public record Plan(Intent intent, Option chosen, List<Evaluation> trace) {}

  public Plan select(Set<LocomotionMode> capabilities, Intent intent, List<Option> options) {
    var trace = new ArrayList<Evaluation>();
    Option chosen = null;
    for (var option : options) {
      String rejection =
          !capabilities.contains(option.mode())
              ? "capability absent"
              : !option.available()
                  ? option.reason()
                  : option.target() == null
                          || !Double.isFinite(
                              option.target().x + option.target().y + option.target().z)
                          || !Double.isFinite(option.cost())
                      ? "invalid route"
                      : "";
      boolean accepted = rejection.isEmpty();
      trace.add(new Evaluation(option, accepted, rejection));
      if (accepted && (chosen == null || option.cost() < chosen.cost())) chosen = option;
    }
    return new Plan(intent, chosen, List.copyOf(trace));
  }
}
