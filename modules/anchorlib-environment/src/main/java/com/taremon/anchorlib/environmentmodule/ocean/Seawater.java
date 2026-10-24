package com.taremon.anchorlib.environmentmodule.ocean;

/** EOS-80 at surface pressure. Density is derived scratch data, never an environmental scalar. */
public final class Seawater {
  private Seawater() {}

  public static final double SALINITY_SCALE = 70,
      METRES_PER_BLOCK = 9.5 / 12.,
      GRAVITY = 9.81 / (400 * METRES_PER_BLOCK);

  public static double celsius(double temperature) {
    return -2 + 42 * temperature;
  }

  public static double density(double temperature, double salinity) {
    double t = celsius(temperature), s = salinity * SALINITY_SCALE;
    double fresh =
        999.842594
            + t
                * (.06793952
                    + t
                        * (-.00909529
                            + t * (.0001001685 + t * (-.000001120083 + t * .000000006536332))));
    double a =
        .824493 + t * (-.0040899 + t * (.000076438 + t * (-.00000082467 + t * .0000000053875)));
    double b = -.00572466 + t * (.00010227 - t * .0000016546);
    return fresh + a * s + b * s * Math.sqrt(Math.max(0, s)) + .00048314 * s * s;
  }

  public enum Kind {
    FRESH,
    BRACKISH,
    MARINE,
    HYPERSALINE
  }

  public static Kind classify(double normalized, Kind previous) {
    double s = normalized * SALINITY_SCALE;
    if (previous != null
        && switch (previous) {
          case FRESH -> s <= .6;
          case BRACKISH -> s >= .4 && s <= 31;
          case MARINE -> s >= 29 && s <= 51;
          case HYPERSALINE -> s >= 49;
        }) return previous;
    return s < .5 ? Kind.FRESH : s < 30 ? Kind.BRACKISH : s <= 50 ? Kind.MARINE : Kind.HYPERSALINE;
  }
}
