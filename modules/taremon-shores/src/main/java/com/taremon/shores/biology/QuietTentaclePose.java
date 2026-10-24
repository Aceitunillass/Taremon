package com.taremon.shores.biology;

/** Quiet movement also exists in a held/retracted pose; time comes from the entity simulation clock. */
public final class QuietTentaclePose {
  private QuietTentaclePose() {}

  public record Rotation(float x, float y, float z) {}

  public static boolean active(String action) {
    return action.equals("REST") || action.equals("IDLE") || action.equals("RETRACT");
  }

  public static Rotation sample(int index, double time, boolean retracted) {
    double phase = time * .065 + index * 1.73,
        amplitude = Math.toRadians(retracted ? 6 : 16),
        fold = retracted ? .78 : 0;
    return new Rotation(
        (float) (fold * Math.cos(index * .8) + amplitude * Math.sin(phase)),
        (float) (amplitude * .3 * Math.sin(phase * .83 + 1)),
        (float) (fold * Math.sin(index * .8) + amplitude * .65 * Math.cos(phase * 1.07)));
  }
}
