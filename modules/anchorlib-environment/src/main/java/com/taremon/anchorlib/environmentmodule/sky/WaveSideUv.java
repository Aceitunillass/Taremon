package com.taremon.anchorlib.environmentmodule.sky;

/** Flow sprite has 32px per frame: vanilla uses half its width per block. */
public final class WaveSideUv {
  public static double width(boolean flow) {
    return flow ? .5 : 1;
  }

  public static double height(double blocks, boolean flow) {
    return Math.max(0, Math.min(1, blocks)) * width(flow);
  }

  private WaveSideUv() {}
}
