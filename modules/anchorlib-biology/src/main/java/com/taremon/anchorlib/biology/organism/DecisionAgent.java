package com.taremon.anchorlib.biology.organism;

import com.taremon.anchorlib.biology.ai.BiologicalDecisionState;
import com.taremon.anchorlib.biology.inspection.BiologicallyInspectable;

/** Capability contract for an organism executing individual Utility commitments.
 * Collective scalar populations retain their existing aggregate decision policy. */
public interface DecisionAgent extends Creature, EcologicalOrganism, BiologicallyInspectable {
  BiologicalDecisionState decisionState();
}
