package com.taremon.shores.biology;

/** Finite reserves are a partition of existing biomass, never an extra organic stock. */
public final class AlgalPhysiology {
  private AlgalPhysiology() {}
  public static double nutrient(double abiotic) {
    double available = CellResources.safe(abiotic);
    return available / (available + BiologyRates.get("macroalgae_nutrient_half_sat"));
  }
  public static double stored(AlgalMorph morph, double biomass, double energy) {
    return Math.max(0, biomass) * morph.reserveFraction() * CellResources.clamp(energy);
  }
  public static double assimilate(AlgalMorph morph, double reserve, double totalMass, double made) {
    return Math.min(totalMass * morph.reserveFraction(), reserve + Math.max(0, made));
  }
  public static double energy(AlgalMorph morph, double reserve, double remainingMass) {
    return remainingMass > 0
        ? CellResources.clamp(Math.max(0,reserve) / (remainingMass * morph.reserveFraction())) : 0;
  }
  public static double hydration(AlgalMorph morph, double previous, boolean wet,
      double daylight, double temperature, double ticks) {
    if (wet) return CellResources.clamp(1 - (1-previous)*Math.exp(-.002*ticks));
    double evaporation = .00018 * (.25+.75*CellResources.clamp(daylight))
        * (.5+CellResources.clamp(temperature)) / morph.moistureRetention();
    return CellResources.clamp(previous-evaporation*ticks);
  }
  public static double maintenance(double energy) {
    return .35 + .65 * CellResources.clamp(energy/.18);
  }
}
