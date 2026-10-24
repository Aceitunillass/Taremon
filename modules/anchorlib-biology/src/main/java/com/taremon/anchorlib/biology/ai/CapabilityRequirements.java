package com.taremon.anchorlib.biology.ai;

import com.taremon.anchorlib.biology.organism.CreatureCapabilities;
import static com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.*;

/** Mechanical eligibility is independent of species, implementation class and learned reward. */
public final class CapabilityRequirements {
  public static NormalizedUtility.Candidate apply(
      NormalizedUtility.Candidate c, CreatureCapabilities tags) {
    var required =
        switch (c.action()) {
          case "BURROW_MAINTENANCE" -> DIG;
          case "BURY" -> BURROW;
          case "ANCHOR_TAIL" -> TAIL_ANCHOR;
          case "FLOAT_REST" -> FLOAT;
          default -> null;
        };
    return c.allowed() && required != null && !tags.has(required)
        ? c.gate(false, "Missing capability: " + required.name())
        : c;
  }

  private CapabilityRequirements() {}
}
