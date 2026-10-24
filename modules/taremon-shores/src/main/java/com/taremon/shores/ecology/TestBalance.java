package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

/** Alpha test assumptions where the design leaves numerical decisions open. See BUILD_AUDIT. */
public final class TestBalance {
  private TestBalance() {}

  public static final int SENSOR_TICKS = 40, HUNT_HUNGER = 500, EXTREME_HUNGER = 950;

  /** Mechanical transition windows are deliberately independent of clip length. Clips may finish earlier and hold their final pose. */
  public static final int BURROW_TRANSITION_TICKS = 24,
      RETRACT_TRANSITION_TICKS = 14,
      EMERGE_TRANSITION_TICKS = 18;

  public static final int SHELL_HIDE_TRANSITION_TICKS = 16, SHELL_EMERGE_TRANSITION_TICKS = 20;

  /** Behavioral event durations: these describe the action, not the animation file duration. */
  public static final int CURIOUS_OPEN_BEHAVIOR_TICKS = 80,
      SHELL_NESTLE_BEHAVIOR_TICKS = 60,
      TERRITORIAL_DISPLAY_BEHAVIOR_TICKS = 32;

  public static final int TERRITORIAL_STRIKE_INTERVAL = 20,
      TERRITORIAL_EXPULSION_TICKS = 2400,
      TERRITORIAL_CONFLICT_COOLDOWN = 600;
  public static final double TERRITORIAL_SURRENDER_HEALTH_RATIO = .35,
      TERRITORIAL_SURRENDER_CHANCE = .85;
  public static final int SHORT_EVENT_BEHAVIOR_TICKS = 20, SHELL_SWITCH_BEHAVIOR_TICKS = 12;
  public static final int EMERSION_MAX = 1000,
      EMERSION_RECOVERY_PER_SECOND = 12,
      EMERSION_DAMAGE_INTERVAL = 40;
  public static final double THREAT_EXIT = 0.20, THREAT_DIRECT = 1.00, THREAT_PREDATOR = 0.80;
  public static final int BEHAVIOR_COMMIT_MIN_TICKS = 20,
      BEHAVIOR_COMMIT_PATROL_TICKS = 60,
      BEHAVIOR_COMMIT_FORAGE_TICKS = 40;
  public static final int URCHIN_COOLDOWN = 40, NATURAL_DECLINE_TICKS = 800;
  public static final double RAZOR_HOLDFAST_DAMAGE_MULTIPLIER = .60;
  public static final int GROWTH_HUNGER = 500, GROWTH_ENERGY = 300;
  public static final double HUNGER_UNITS_PER_FILTER_FOOD = 100;
  public static final double THREAT_DISTANCE_SQUARED = 9,
      RESOURCE_RADIUS_SQUARED = 64,
      BOND_RETURN_DISTANCE_SQUARED = 36;
}
