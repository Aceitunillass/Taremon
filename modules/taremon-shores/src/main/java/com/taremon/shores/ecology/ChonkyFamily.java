package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.shores.entity.ArticulatedBody;

/** Compatibility hook: opportunities now belong to the individual's single shared registry. */
@Deprecated
public final class ChonkyFamily {
  private ChonkyFamily() {}

  public static boolean decide(ArticulatedBody c, EcosystemData.Anchor a, long now) {
    return c.runSharedDecision(a, now);
  }
}
