package com.taremon.shores.biology;

/** Finite paid body material: damage removes tissue; it never creates a second death pool. */
public final class OrganicTissue {
  private OrganicTissue() {}

  public static double removed(double body, double damage, double healthBefore) {
    if (!Double.isFinite(body + damage + healthBefore)
        || body <= 0
        || damage <= 0
        || healthBefore <= 0) return 0;
    return Math.min(body, body * Math.min(1, damage / healthBefore));
  }
}
