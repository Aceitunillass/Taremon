package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;

/** Asset-derived clearance/entry and protective geometry for the current hermit abdomen. */
public record ShellFit(boolean room, boolean entry, int minimumStep, int flipX, String reason) {
  public boolean possible(int total) {
    return room && entry && minimumStep <= total;
  }

  public boolean accepts(int step, int total) {
    return step > 0 && possible(total) && step >= minimumStep;
  }
}
