package com.taremon.shores.biology;

public final class SettlementHabitat {
  public enum AgeStage {
    BABY,
    ADULT
  }

  public enum Context {
    BABY,
    ADULT,
    HATCHING,
    SETTLEMENT
  }

  private static double band(double v, double low, double high) {
    return !Double.isFinite(v) || v <= low || v >= high
        ? 0
        : Math.min(1, Math.min(v - low, high - v) / ((high - low) * .2));
  }

  public static double score(
      SessileOrganism.Kind kind,
      boolean wet,
      boolean support,
      double temperature,
      double depth,
      double salt,
      double oxygen,
      double minerals) {
    return score(
        kind,
        wet,
        support,
        temperature,
        depth,
        salt,
        oxygen,
        minerals,
        PlanktonBehavior.light(depth));
  }

  public static double score(
      SessileOrganism.Kind kind,
      boolean wet,
      boolean support,
      double temperature,
      double depth,
      double salt,
      double oxygen,
      double minerals,
      double light) {
    return score(
        kind, AlgalMorph.ULVA, wet, support, temperature, depth, salt, oxygen, minerals, light);
  }

  public static double score(
      SessileOrganism.Kind kind,
      AlgalMorph morph,
      boolean wet,
      boolean support,
      double temperature,
      double depth,
      double salt,
      double oxygen,
      double minerals,
      double light) {
    if (!wet || !support) return 0;
    var niche = kind == SessileOrganism.Kind.CORAL ? coralNiche() : morph.niche;
    return Math.min(
        Math.min(niche.temperature(temperature, 1), niche.salt(salt, 1)),
        Math.min(
            CellResources.clamp(
                (oxygen
                        - BiologyRates.get(
                            kind == SessileOrganism.Kind.CORAL
                                ? "coral_oxygen_min"
                                : "algae_oxygen_min"))
                    / .25),
            Math.min(
                kind == SessileOrganism.Kind.CORAL
                    ? CellResources.clamp(light / .18)
                    : morph.light(light),
                kind == SessileOrganism.Kind.MACROALGAE
                    ? AlgalPhysiology.nutrient(minerals) : CellResources.normalize(minerals))));
  }

  public static double physicalScore(
      SessileOrganism.Kind kind,
      AlgalMorph morph,
      boolean wet,
      boolean support,
      double temperature,
      double metres,
      double salt,
      double oxygen,
      double minerals,
      double light) {
    return Math.min(
        score(kind, morph, wet, support, temperature, 0, salt, oxygen, minerals, light),
        (kind == SessileOrganism.Kind.CORAL ? coralNiche() : morph.niche).depth(metres, 1));
  }

  private static final com.taremon.shores.ecology.EnvironmentalNiche.Profile CORAL_NICHE =
      new com.taremon.shores.ecology.EnvironmentalNiche.Profile(
          com.taremon.shores.ecology.EnvironmentalNiche.range(14, 23, 29, 34),
          com.taremon.shores.ecology.EnvironmentalNiche.MARINE,
          com.taremon.shores.ecology.EnvironmentalNiche.range(0, 0, 30, 80));

  public static com.taremon.shores.ecology.EnvironmentalNiche.Profile coralNiche() {
    return CORAL_NICHE;
  }

  public static int weighted(double[] w, double random) {
    double total = 0;
    for (double v : w) if (Double.isFinite(v) && v > 0) total += v;
    if (!(total > 0)) return -1;
    double r = Math.min(Math.nextDown(1d), Math.max(0, random)) * total;
    for (int i = 0; i < w.length; i++)
      if (Double.isFinite(w[i]) && w[i] > 0) {
        r -= w[i];
        if (r < 0) return i;
      }
    return -1;
  }
}
