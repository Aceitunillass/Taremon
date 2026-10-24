package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.inspection.InspectorSchema;

public final class ShoreInspection {
  public static final InspectorSchema SCHEMA =
      new InspectorSchema()
          .score("hungerScore", 1)
          .score("energyScore", 1)
          .score("happinessScore", 1)
          .score("hunger", 1000)
          .score("energy", 1000)
          .score("happiness", 1000)
          .score("quality", 1000)
          .score("emersionStress", 1000)
          .score("threat", 1)
          .score("threatLevel", 1)
          .score("burial", 1)
          .score("socialDrive", 1)
          .score("foodInterest", 1)
          .score("shellInterest", 1)
          .score("playDrive", 1)
          .score("territorialDrive", 1);

  private ShoreInspection() {}
}
