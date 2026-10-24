package com.taremon.anchorlib.time;

/** Integrates playback input; repeated seek values cost no additional logical time. */
public final class SimulationPlaybackClock {
  private double last = Double.NaN, time;

  public double sample(double seek, double speed) {
    if (Double.isNaN(last)) {
      time = seek;
      last = seek;
    } else if (seek > last) {
      time += (seek - last) * Math.max(0, Math.min(3, speed));
      last = seek;
    }
    return time;
  }
}
