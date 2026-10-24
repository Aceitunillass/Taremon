package com.taremon.anchorlib.ai;

/** Generic self-preservation policy; the consumer supplies its limits and action family. */
public final class ActionBudget {
  public record Limits(
      float absoluteHealthLoss,
      float healthLossRatio,
      float criticalHealthRatio,
      int minimumEnergy,
      int spentEnergy,
      int hungerGate,
      int criticalHunger,
      int gainedHunger) {}

  private ActionBudget() {}

  public static String reason(
      Limits limits,
      int startEnergy,
      int energy,
      int startHunger,
      int hunger,
      float startHealth,
      float health,
      float maxHealth,
      long elapsed,
      long duration) {
    if (health < startHealth
        && ((startHealth - health)
                >= Math.max(limits.absoluteHealthLoss(), maxHealth * limits.healthLossRatio())
            || health <= maxHealth * limits.criticalHealthRatio())) return "health loss";
    if (energy <= limits.minimumEnergy() || startEnergy - energy >= limits.spentEnergy())
      return "energy budget exceeded";
    if (startHunger < limits.hungerGate() && hunger >= limits.criticalHunger()
        || hunger - startHunger >= limits.gainedHunger()) return "hunger budget exceeded";
    return elapsed >= duration ? "action time limit exceeded" : "";
  }
}
