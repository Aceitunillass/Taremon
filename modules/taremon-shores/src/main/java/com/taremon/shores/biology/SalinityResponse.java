package com.taremon.shores.biology;

/** Same local sources/relaxation/exchange, with headroom instead of early clamping. */
public final class SalinityResponse {
  private SalinityResponse() {}

  public static double target(double salt, double fresh) {
    double net = CellResources.safe(salt) - CellResources.safe(fresh);
    return .5 + Math.copySign(.5 * -Math.expm1(-Math.abs(net) / 8), net);
  }
}
