package com.taremon.anchorlib.environmentmodule.client;

/** Same swash arithmetic, shared by origins with exactly equal border fade. No interpolation or reduced cadence. */
final class CoastWaveFrame {
  static final class Motion {
    double fade;
    int reach;
    final double[] heights = new double[17];
  }

  private final Motion[] rows = new Motion[16];
  private int count;
  private double time = Double.NaN, tide, amplitude;

  CoastWaveFrame() {
    for (int i = 0; i < rows.length; i++) rows[i] = new Motion();
  }

  Motion at(double time, double tide, double amplitude, double fade) {
    if (time != this.time || tide != this.tide || amplitude != this.amplitude) {
      count = 0;
      this.time = time;
      this.tide = tide;
      this.amplitude = amplitude;
    }
    for (int i = 0; i < count; i++)
      if (Double.doubleToLongBits(rows[i].fade) == Double.doubleToLongBits(fade)) return rows[i];
    var row = rows[count < rows.length ? count++ : 0];
    row.fade = fade;
    double envelope = Math.max(0, (tide + amplitude * WaveWashMotion.swash(time, 0)) * fade);
    row.reach = (int) Math.ceil(WaveWashMotion.reach(envelope));
    for (int d = 1; d <= row.reach; d++)
      row.heights[d] = WaveWashMotion.shoreHeight(tide * fade, amplitude * fade, time, d);
    return row;
  }
}
