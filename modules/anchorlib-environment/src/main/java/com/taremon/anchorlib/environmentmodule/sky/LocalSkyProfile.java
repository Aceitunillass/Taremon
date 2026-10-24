package com.taremon.anchorlib.environmentmodule.sky;

/** Pure visual data; no environmental scalars, ecological clock or light engine access. */
public record LocalSkyProfile(
    long sunPosition,
    double centerX,
    double centerZ,
    double radius,
    double transitionRadius,
    int localDayLengthTicks,
    long epoch,
    long offset,
    boolean anchorBound,
    com.taremon.anchorlib.environment.AnchorGeometry geometry) {
  public LocalSkyProfile(
      long sunPosition,
      double centerX,
      double centerZ,
      double radius,
      double transitionRadius,
      int length,
      long epoch,
      long offset,
      boolean bound) {
    this(
        sunPosition,
        centerX,
        centerZ,
        radius,
        transitionRadius,
        length,
        epoch,
        offset,
        bound,
        com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
  }

  public LocalSkyProfile(
      long sunPosition,
      double centerX,
      double centerZ,
      double radius,
      double transitionRadius,
      int length,
      long epoch,
      long offset) {
    this(sunPosition, centerX, centerZ, radius, transitionRadius, length, epoch, offset, false);
  }

  public LocalSkyProfile {
    java.util.Objects.requireNonNull(geometry);
    if (!Double.isFinite(centerX + centerZ + radius + transitionRadius)
        || radius < 1
        || transitionRadius < 1
        || localDayLengthTicks < 20)
      throw new IllegalArgumentException("Invalid local sky profile");
  }

  public double blend(double x, double z) {
    double t =
        Math.max(
            0,
            Math.min(
                1,
                (anchorBound
                        ? AnchorSkyBoundary.outsideDistance(geometry, x - centerX, z - centerZ)
                        : Math.max(0, Math.hypot(x - centerX, z - centerZ) - radius))
                    / transitionRadius));
    return 1 - t * t * (3 - 2 * t);
  }

  public double phase(long gameTime, float partialTick) {
    return (Math.floorMod(gameTime - epoch + offset, (long) localDayLengthTicks)
            + (double) partialTick)
        / localDayLengthTicks
        % 1;
  }

  /** Vanilla-style celestial angle: 0=noon, .5=midnight. */
  public double angle(long gameTime, float partialTick) {
    double f = (phase(gameTime, partialTick) + .75) % 1;
    return f + (1 - (Math.cos(f * Math.PI) + 1) / 2 - f) / 3;
  }

  public static double daylight(double angle) {
    return Math.max(0, Math.min(1, Math.cos(angle * Math.PI * 2) * 2 + .5));
  }

  public static double stars(double angle) {
    double f = Math.max(0, Math.min(1, 1 - (Math.cos(angle * Math.PI * 2) * 2 + .25)));
    return f * f * .5;
  }

  public static double[] sky(double angle) {
    double d = daylight(angle), twilight = Math.pow(1 - Math.abs(2 * d - 1), 3);
    return new double[] {
      .018 * (1 - d) + .36 * d + .21 * twilight,
      .025 * (1 - d) + .62 * d + .045 * twilight,
      .065 * (1 - d) + .96 * d
    };
  }
}
