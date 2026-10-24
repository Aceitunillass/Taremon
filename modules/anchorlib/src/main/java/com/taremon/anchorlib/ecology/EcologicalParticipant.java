package com.taremon.anchorlib.ecology;

import java.util.UUID;

/** May be an Entity, a patch or an aggregate. No Minecraft mob/navigation dependency. */
public interface EcologicalParticipant {
  UUID ecologicalId();

  UUID anchorId();

  double ecologicalX();

  double ecologicalY();

  double ecologicalZ();

  boolean ecologicallyActive();
}
