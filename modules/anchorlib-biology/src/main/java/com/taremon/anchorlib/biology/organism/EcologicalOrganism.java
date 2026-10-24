package com.taremon.anchorlib.biology.organism;

import com.taremon.anchorlib.identity.Morph;
import com.taremon.anchorlib.ecology.EcologicalParticipant;

/** Needs and time contract shared by mobile and sessile organisms. */
public interface EcologicalOrganism extends EcologicalParticipant {
  Morph morph();

  long ecologicalAge();

  double ecologicalTime();

  double ecologicalRate();

  boolean mobile();

  double hungerScore();

  double energyScore();

  double happinessScore();

  String readableLabel();
}
