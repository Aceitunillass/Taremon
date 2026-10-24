package com.taremon.shores.biology;

import net.minecraft.nbt.*;

/** Authoritative mass pools. Oxygen is a scalar, not food or a third mass pool. */
public final class CellResources {
  /** Historical compatibility constant; no longer enforced as a population ceiling. */
  @Deprecated public static final double MAX_MASS = 2e9;

  public enum Resource {
    PHYTOPLANKTON,
    ZOOPLANKTON,
    DETRITUS,
    ABIOTIC
  }

  public final ProducerFlux phytoFlux = new ProducerFlux();
  public double phyto,
      zoo,
      detritus,
      abiotic,
      zooCondition = .7,
      zooPotential,
      zooComposition,
      phytoVisualCondition = 1;
  public final com.taremon.anchorlib.environmentmodule.ocean.WaterInventory hydrology =
      new com.taremon.anchorlib.environmentmodule.ocean.WaterInventory();
  public boolean restoredSalinity;
  public double salinity = .5,
      oxygen = CellResources.clamp(BiologyRates.get("initial_oxygen")),
      waterVolume = 27;
  public boolean oxygenKnown, aquatic, known;
  public boolean initialResourcesApplied, airKnown;
  private boolean initialAirApplied;
  public double airOxygen = AtmosphericOxygen.INITIAL, airVolume;
  public final long visualSeed;
  public final PlanktonBehavior phytoBehavior = new PlanktonBehavior(false),
      zooBehavior = new PlanktonBehavior(true);
  public final com.taremon.anchorlib.biology.genetics.PopulationGenetics phytoGenetics, zooGenetics;
  public long revision = 1, lastUnits, lastMigrationUnits;

  public CellResources(long seed) { this(seed,null); }
  public CellResources(long seed, com.taremon.anchorlib.biology.genetics.PopulationGenomeRegistry registry) {
    visualSeed = seed;
    phytoGenetics = new com.taremon.anchorlib.biology.genetics.PopulationGenetics(seed,registry);
    zooGenetics = new com.taremon.anchorlib.biology.genetics.PopulationGenetics(~seed,registry);
    zooComposition = ((seed >>> 16) & 65535) / 65535.0;
  }

  public static double safe(double value) {
    return Double.isFinite(value) ? Math.max(0, value) : 0;
  }

  public static double clamp(double value) {
    return Double.isFinite(value) ? Math.max(0, Math.min(1, value)) : 0;
  }

  public static double normalize(double value) {
    return safe(value) / (safe(value) + BiologyRates.get("resource_scale"));
  }

  public double amount(Resource r) {
    return switch (r) {
      case PHYTOPLANKTON -> phyto;
      case ZOOPLANKTON -> zoo;
      case DETRITUS -> detritus;
      case ABIOTIC -> abiotic;
    };
  }

  public void set(Resource r, double value) {
    value = safe(value);
    if (value > 0 && amount(r) == 0) {
      if (r == Resource.PHYTOPLANKTON) phytoBehavior.reset();
      if (r == Resource.ZOOPLANKTON) zooBehavior.reset();
    }
    switch (r) {
      case PHYTOPLANKTON -> phyto = value;
      case ZOOPLANKTON -> zoo = value;
      case DETRITUS -> detritus = value;
      case ABIOTIC -> abiotic = value;
    }
    revision++;
  }

  public void add(Resource r, double amount) {
    if (!Double.isFinite(amount)) throw new IllegalArgumentException();
    set(r, amount(r) + amount);
  }

  public double take(Resource r, double requested) {
    double paid = Math.min(safe(requested), amount(r));
    if (paid > 0) set(r, amount(r) - paid);
    return paid;
  }

  public double consume(Resource r, double requested) {
    double before = amount(r), paid = take(r, requested);
    if (r == Resource.PHYTOPLANKTON) phytoBehavior.consumed(paid, before);
    if (r == Resource.ZOOPLANKTON) zooBehavior.consumed(paid, before);
    return paid;
  }

  public void initializeWater(double volume) {
    initializeWater(volume, true);
  }

  public void initializeWater(double volume, boolean firstObservation) {
    waterVolume = Math.max(1, volume);
    if (initialResourcesApplied) return;
    initialResourcesApplied = true;
    if (firstObservation) {
      oxygen = clamp(BiologyRates.get("initial_oxygen"));
      abiotic += BiologyRates.get("initial_abiotic") * volume / 27;
      detritus += BiologyRates.get("initial_detritus") * volume / 27;
      revision++;
    }
  }

  public void initializeAir(double volume) {
    airVolume = Math.max(0, volume);
    airKnown = airVolume > 0;
    if (airKnown && !initialAirApplied) {
      airOxygen = AtmosphericOxygen.INITIAL;
      initialAirApplied = true;
      revision++;
    }
  }

  public void refillInitial() {
    if (aquatic) {
      abiotic = Math.max(abiotic, BiologyRates.get("initial_abiotic") * waterVolume / 27);
      detritus = Math.max(detritus, BiologyRates.get("initial_detritus") * waterVolume / 27);
      oxygen = Math.max(oxygen, clamp(BiologyRates.get("initial_oxygen")));
      initialResourcesApplied = true;
    }
    if (airKnown) {
      airOxygen = Math.max(airOxygen, AtmosphericOxygen.INITIAL);
      initialAirApplied = true;
    }
    revision++;
  }

  public double food() {
    return phyto + detritus;
  }

  /** Bivalves filter local phyto and organic detritus, never zoo or minerals. */
  public double filter(double demand) {
    double total = food(), paid = Math.min(safe(demand), total);
    if (paid > 0) {
      double f = paid / total;
      consume(Resource.PHYTOPLANKTON, phyto * f);
      take(Resource.DETRITUS, detritus * f);
    }
    return paid;
  }

  public double mass() {
    return phyto + zoo + detritus + abiotic;
  }

  private static double fraction(String rate, double ticks) {
    return -Math.expm1(-BiologyRates.get(rate) * ticks);
  }

  public void advance(double ticks, boolean wet, double depth, double saltTarget) {
    advance(ticks, wet, depth, saltTarget, PlanktonBehavior.light(depth));
  }

  public void advance(
      double ticks, boolean wet, double depth, double saltTarget, double effectiveLight) {
    advance(ticks, wet, depth, saltTarget, effectiveLight, null);
  }

  public void advance(
      double ticks,
      boolean wet,
      double depth,
      double saltTarget,
      double effectiveLight,
      com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase phase) {
    phytoBehavior.circadianPhase = phase;
    zooBehavior.circadianPhase = phase;
    if (!(ticks > 0) || !Double.isFinite(ticks)) return;
    phytoFlux.reset(wet ? clamp(effectiveLight) : 0, CircadianProfiles.readiness(phase), abiotic);
    // Bounded numerical work. World scans are never repeated for substeps or faster clocks.
    int steps = Math.min(64, Math.max(1, (int) Math.ceil(ticks / 20)));
    double dt = ticks / steps;
    for (int i = 0; i < steps; i++) step(dt, wet, depth, saltTarget, effectiveLight);
    revision++;
  }

  private void step(
      double ticks, boolean wet, double depth, double saltTarget, double effectiveLight) {
    if (wet) salinity += (clamp(saltTarget) - salinity) * fraction("salinity_relaxation", ticks);
    double requestedRecycling = detritus * fraction("remineralization", ticks);
    double ratio = BiologyRates.get("respiratory_oxygen");
    double recycled =
        wet
            ? (ratio > 0 ? OxygenEcology.consume(this, requestedRecycling * ratio) / ratio : 0)
            : requestedRecycling;
    detritus -= recycled;
    abiotic += recycled;
    phytoBehavior.relaxThreat(ticks);
    zooBehavior.relaxThreat(ticks);
    double light = wet ? clamp(effectiveLight) : 0,
        aerobic = wet ? OxygenEcology.aerobic(oxygen) : 0;
    double nutrient = normalize(abiotic), readiness = phytoFlux.readiness;
    // A light-fed producer can wake from exhaustion; otherwise REST would disable its
    // only source of assimilated energy forever when respiration runs out of oxygen.
    boolean lightRecovery = phytoBehavior.energy <= .18 && light * readiness >= .12 && abiotic > 0;
    if (lightRecovery) phytoBehavior.resting = false;
    double desired =
        (phytoBehavior.resting || phytoBehavior.energy <= .18 && !lightRecovery ? 0 : active(phyto))
            * Math.expm1(
                Math.min(
                    2,
                    BiologyRates.get("phyto_growth")
                        * light
                        * readiness
                        * Math.max(.18, phytoBehavior.energy)
                        * (.3 + .7 * phytoBehavior.happiness)
                        * nutrient
                        * ticks));
    // Photosynthesis is limited by actual nutrients, never a population quota.
    double beforeGrowth = phytoFlux.growth;
    phytoFlux.photosynthesis(this, desired, BiologyRates.get("phyto_abiotic_cost_per_biomass"));
    double growth = phytoFlux.growth - beforeGrowth;
    phyto += growth;
    phytoGenetics.grow(growth, phyto);
    phytoFlux.produce(this, growth);
    phytoFlux.ticks += ticks;
    // Respiratory reserves are actual organic biomass; their oxidation returns minerals.
    double oxygenBefore = oxygen;
    double pBurn = respire(phyto, wet ? BiologyRates.get("producer_respiration") : 0, ticks);
    phytoFlux.respired(this, pBurn, oxygenBefore);
    phyto -= pBurn;
    abiotic += pBurn;
    double half = BiologyRates.get("zoo_phyto_half_sat");
    double grazing =
        wet && !zooBehavior.resting
            ? phyto
                * (-Math.expm1(
                    -active(zoo)
                        * BiologyRates.get("zoo_grazing")
                        * ticks
                        * aerobic
                        * zooBehavior.activityFactor(true)
                        * (zooBehavior.activity == PlanktonBehavior.Activity.FLEE ? .35 : 1)
                        * phyto
                        / (phyto * phyto + half * half)))
            : 0;
    consume(Resource.PHYTOPLANKTON, grazing);
    double detrital =
        wet && !zooBehavior.resting && grazing < zoo * BiologyRates.get("zoo_grazing") * ticks * .1
            ? take(
                Resource.DETRITUS,
                detritus
                    * (-Math.expm1(
                        -active(zoo)
                            * BiologyRates.get("zoo_detritus_grazing")
                            * ticks
                            * aerobic
                            * zooBehavior.activityFactor(true)
                            / (detritus + BiologyRates.get("zoo_detritus_half_sat")))))
            : 0;
    double assimilated = grazing * .6 + detrital * .15;
    zoo += assimilated;
    zooGenetics.grow(assimilated, zoo);
    detritus += grazing * .4 + detrital * .85;
    double zBurn = respire(zoo, wet ? BiologyRates.get("zoo_respiration") : 0, ticks);
    zoo -= zBurn;
    abiotic += zBurn;
    phytoBehavior.advance(
        false, ticks, wet, light, growth, phyto, phyto > 0 ? pBurn / phyto * 5 : 0, aerobic);
    zooBehavior.advance(
        true, ticks, wet, light, assimilated, zoo, zoo > 0 ? zBurn / zoo * 5 : 0, aerobic);
    double starvingPhyto =
        phyto
            * (-Math.expm1(-BiologyRates.get("plankton_starvation") * phytoBehavior.starvingTicks));
    double starvingZoo =
        zoo * (-Math.expm1(-BiologyRates.get("plankton_starvation") * zooBehavior.starvingTicks));
    phyto -= starvingPhyto;
    zoo -= starvingZoo;
    detritus += starvingPhyto + starvingZoo;
    double hypoxia = wet ? Math.max(0, .12 - oxygen) / .12 : 0;
    // Healthy dark maintenance is not starvation: QA showed 14% loss in one winter night.
    // Respiration is unchanged. Nutrient/energy/oxygen failure retains full basal mortality.
    double maintenance =
        wet
                && abiotic > 0
                && phytoBehavior.energy > .18
                && phytoBehavior.hunger < .9
                && oxygen >= .2
            ? .25 + .75 * clamp(light / .12)
            : 1;
    double pLoss =
        phyto
            * (-Math.expm1(
                -(wet ? BiologyRates.get("phyto_mortality") * maintenance + hypoxia * .00004 : .002)
                    * ticks));
    double zLoss =
        zoo
            * (-Math.expm1(
                -(wet ? BiologyRates.get("zoo_mortality") + hypoxia * .0001 : .002) * ticks));
    phyto -= pLoss;
    zoo -= zLoss;
    detritus += pLoss + zLoss;
    double pigmentTarget =
        wet
            ? clamp((.7 * light + .3 * normalize(abiotic)) * (.5 + .5 * phytoBehavior.happiness))
            : 0;
    phytoVisualCondition +=
        (pigmentTarget - phytoVisualCondition) * fraction("visual_relaxation", ticks);
    double target = wet ? clamp(phyto / (phyto + 2)) * (.5 + .5 * zooBehavior.happiness) : 0;
    zooCondition += (target - zooCondition) * (1 - Math.exp(-.001 * ticks));
    zooPotential = clamp(zooCondition * normalize(phyto) * aerobic);
  }

  public double active(double mass) {
    double limit = 128 * waterVolume / 27;
    return Math.min(mass, limit);
  }

  public double respire(double mass, double rate, double ticks) {
    double requested = active(mass) * (-Math.expm1(-rate * ticks));
    double ratio = BiologyRates.get("respiratory_oxygen");
    return ratio > 0 ? OxygenEcology.consume(this, requested * ratio) / ratio : 0;
  }

  public CompoundTag save() { return save(null); }
  public CompoundTag save(com.taremon.anchorlib.biology.genetics.PopulationGenomeTable.Writer dictionary) {
    var t = new CompoundTag();
    t.putInt("ResourceVersion", 2);
    t.putBoolean("InitialResourcesApplied", initialResourcesApplied);
    t.putBoolean("InitialAirApplied", initialAirApplied);
    t.putDouble("AirOxygen", airOxygen);
    t.putLong("Seed", visualSeed);
    t.putDouble("Phyto", phyto);
    t.putDouble("Zoo", zoo);
    t.putDouble("Detritus", detritus);
    t.putDouble("Abiotic", abiotic);
    t.putDouble("Oxygen", oxygen);
    t.putDouble("ZooCondition", zooCondition);
    t.putDouble("ZooPotential", zooPotential);
    t.putDouble("Composition", zooComposition);
    t.putDouble("Salinity", salinity);
    t.put("HydrologyV1", hydrology.save());
    t.putDouble("PhytoVisualCondition", phytoVisualCondition);
    t.put("PhytoGenetics", phytoGenetics.save(dictionary));
    t.put("ZooGenetics", zooGenetics.save(dictionary));
    t.put("PhytoBehavior", phytoBehavior.save());
    t.put("ZooBehavior", zooBehavior.save());
    return t;
  }

  public static CellResources load(CompoundTag t) { return load(t,null,null); }
  public static CellResources load(CompoundTag t,
      com.taremon.anchorlib.biology.genetics.PopulationGenomeRegistry registry,
      com.taremon.anchorlib.biology.genetics.PopulationGenomeTable.Reader dictionary) {
    var c = new CellResources(t.getLong("Seed"),registry);
    c.initialResourcesApplied =
        !t.contains("InitialResourcesApplied") || t.getBoolean("InitialResourcesApplied");
    c.initialAirApplied = t.getBoolean("InitialAirApplied");
    c.airOxygen =
        t.contains("AirOxygen") ? clamp(t.getDouble("AirOxygen")) : AtmosphericOxygen.INITIAL;
    c.phyto = safe(t.getDouble("Phyto"));
    c.zoo = safe(t.getDouble("Zoo"));
    c.detritus = safe(t.getDouble("Detritus"));
    c.abiotic = safe(t.getDouble("Abiotic"));
    if (t.getInt("ResourceVersion") < 2)
      c.abiotic = safe(c.abiotic + safe(t.getDouble("Nutrients")));
    c.oxygen =
        t.contains("Oxygen", Tag.TAG_ANY_NUMERIC) && Double.isFinite(t.getDouble("Oxygen"))
            ? clamp(t.getDouble("Oxygen"))
            : .65;
    c.zooCondition = clamp(t.getDouble("ZooCondition"));
    c.zooPotential = clamp(t.getDouble("ZooPotential"));
    c.zooComposition = clamp(t.getDouble("Composition"));
    c.salinity = clamp(t.getDouble("Salinity"));
    c.restoredSalinity = t.contains("Salinity");
    c.hydrology.load(t.getCompound("HydrologyV1"));
    c.phytoVisualCondition =
        t.contains("PhytoVisualCondition", Tag.TAG_ANY_NUMERIC)
                && Double.isFinite(t.getDouble("PhytoVisualCondition"))
            ? clamp(t.getDouble("PhytoVisualCondition"))
            : 1;
    c.phytoGenetics.load(t.getCompound("PhytoGenetics"),dictionary);
    c.zooGenetics.load(t.getCompound("ZooGenetics"),dictionary);
    c.phytoBehavior.load(t.getCompound("PhytoBehavior"));
    c.zooBehavior.load(t.getCompound("ZooBehavior"));
    return c;
  }
}
