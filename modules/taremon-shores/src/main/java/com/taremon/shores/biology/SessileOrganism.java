package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.genetics.GeneticState;
import java.util.*;
import com.taremon.shores.genetics.*;
import com.taremon.anchorlib.biology.genetics.*;
import net.minecraft.nbt.*;

/** Persistent individuals; no Minecraft Entity, tracking, AI or collision. */
public final class SessileOrganism
    implements com.taremon.anchorlib.biology.inspection.BiologicallyInspectable,
        com.taremon.anchorlib.biology.organism.Creature {
  private static final com.taremon.anchorlib.biology.organism.CreatureCapabilities CORAL =
      com.taremon.anchorlib.biology.organism.CreatureCapabilities.of(
          com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.COLONIAL,
          com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.SESSILE,
          com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.FILTER_FEED,
          com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.PHOTOSYNTHETIC);

  public com.taremon.anchorlib.biology.organism.CreatureCapabilities capabilities() {
    return kind == Kind.MACROALGAE ? algalMorph.traits() : CORAL;
  }

  public static com.taremon.anchorlib.biology.organism.CreatureCapabilities coralCapabilities() {
    return CORAL;
  }

  public com.taremon.anchorlib.identity.Morph morph() {
    return kind == Kind.MACROALGAE
        ? algalMorph
        : com.taremon.shores.ecology.ShoreGuilds.CORAL_MORPH;
  }

  public enum Kind {
    MACROALGAE,
    CORAL
  }

  public AlgalMorph algalMorph = AlgalMorph.ULVA;
  public final GeneticState genetics;
  public final UUID id;
  public final long number, visualSeed;
  public long cellKey;
  public UUID skinHost;
  public String skinSocket = "";
  public boolean falling;
  public int missingHostTicks;
  public final Kind kind;
  public long support, target;
  public int face;
  public double x,
      y,
      z,
      age,
      health = 1,
      energy = .8,
      happiness = .8,
      biomass = 1,
      maturity,
      visualCondition = 1,
      targetCondition = 1;
  public double hydration = 1;
  /** Derived from the existing local support survey; never restored as stale world data. */
  public boolean waterContact = true;
  public int surfaceMask;
  /** Derived local obstruction, never saved or used to delete biomass. */
  public int blockedSurfaceMask;
  public double spaceCapacity = 16;
  public String physiologyReason = "Awaiting local environmental sample";
  public final ProducerFlux producerFlux = new ProducerFlux();
  public double symbiontHealth = 1, temperatureStress;
  private double cachedSettlementSuitability;
  public double reproductionProgress;
  public UUID parentId;
  private com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Result sensedHabitat =
      new com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Result(
          0, "unavailable", "awaiting cell sample", java.util.Map.of());
  public boolean attachmentValid = true, deathCredited;

  public SessileOrganism(UUID id, long number, long cellKey, long seed, Kind kind) {
    this.id = id;
    this.number = number;
    this.cellKey = cellKey;
    visualSeed = seed;
    this.kind = kind;
    genetics = new GeneticState(id.getMostSignificantBits() ^ seed);
  }

  public String activity() {
    return !attachmentValid
        ? "SUPPORT_LOST"
        : producerFlux.growth > 0
            ? "PHOTOSYNTHESIZE"
            : producerFlux.captured > 0 ? "FEED" : energy <= .18 ? "REST" : "RESPIRATION";
  }

  public String label() {
    return (kind == Kind.MACROALGAE ? algalMorph.label : "Branching coral") + " #" + number;
  }

  public String species() {
    return kind == Kind.MACROALGAE
        ? algalMorph.name().toLowerCase(java.util.Locale.ROOT)
        : "branching_coral_prototype";
  }

  public void advance(CellResources cell, double ticks, double depth) {
    advance(cell, ticks, depth, PlanktonBehavior.light(depth));
  }

  public void advance(CellResources cell, double ticks, double depth, double effectiveLight) {
    advance(cell, ticks, depth, effectiveLight, 1);
  }

  public void advance(
      CellResources cell, double ticks, double depth, double effectiveLight, double readiness) {
    advance(cell, ticks, depth, effectiveLight, readiness, .5);
  }

  public void advance(
      CellResources cell,
      double ticks,
      double depth,
      double effectiveLight,
      double readiness,
      double temperature) {
    advance(cell, ticks, depth, effectiveLight, readiness, temperature, Double.NaN);
  }

  public void advance(
      CellResources cell,
      double ticks,
      double depth,
      double effectiveLight,
      double readiness,
      double temperature,
      double depthMetres) {
    if (!(ticks > 0) || !Double.isFinite(ticks) || health <= 0) return;
    boolean wet = cell.aquatic && (kind != Kind.MACROALGAE || waterContact);
    double depthFitness =
        Double.isFinite(depthMetres)
            ? (kind == Kind.CORAL ? SettlementHabitat.coralNiche() : algalMorph.niche)
                .depth(depthMetres, genetics.profile().plasticity())
            : 1;
    cachedSettlementSuitability =
        depthFitness
            * SettlementHabitat.score(
                kind,
                algalMorph,
                wet,
                attachmentValid,
                temperature,
                depth,
                cell.salinity,
                cell.oxygen,
                cell.abiotic,
                effectiveLight);
    producerFlux.reset(
        wet && attachmentValid ? CellResources.clamp(effectiveLight) : 0,
        readiness,
        cell.abiotic);
    if (kind == Kind.MACROALGAE) producerFlux.nutrient = AlgalPhysiology.nutrient(cell.abiotic);
    sensedHabitat =
        com.taremon.anchorlib.biology.suitability.SuitabilityEngine.evaluate(
            java.util.List.of(
                new com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Gate(
                    "support", attachmentValid, "support lost"),
                new com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Gate(
                    "water", wet, "not aquatic")),
            java.util.List.of(
                new com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Factor(
                    "temperature",
                    temperature,
                    v ->
                        (kind == Kind.CORAL ? SettlementHabitat.coralNiche() : algalMorph.niche)
                            .temperature(v, genetics.profile().plasticity())),
                new com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Factor(
                    "salinity",
                    cell.salinity,
                    v ->
                        (kind == Kind.CORAL ? SettlementHabitat.coralNiche() : algalMorph.niche)
                            .salt(v, genetics.profile().plasticity())),
                new com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Factor(
                    "oxygen", cell.oxygen, OxygenEcology::aerobic),
                new com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Factor(
                    "light",
                    effectiveLight,
                    v ->
                        kind == Kind.MACROALGAE
                            ? algalMorph.light(v)
                            : CellResources.clamp(v / .18)),
                new com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Factor(
                    "depth_metres", depthMetres, v -> depthFitness),
                new com.taremon.anchorlib.biology.suitability.SuitabilityEngine.Factor(
                    "minerals", cell.abiotic,
                    v -> kind == Kind.MACROALGAE ? AlgalPhysiology.nutrient(v) : CellResources.normalize(v))));
    int steps = Math.min(64, Math.max(1, (int) Math.ceil(ticks / 20)));
    double dt = ticks / steps;
    for (int i = 0; i < steps && health > 0; i++)
      metabolize(cell, dt, effectiveLight * readiness * depthFitness, temperature);
  }

  private void metabolize(
      CellResources cell, double ticks, double effectiveLight, double temperature) {
    double previousEnergy = energy, previousHappiness = happiness;
    boolean macroalgae = kind == Kind.MACROALGAE;
    boolean wet = cell.aquatic && (!macroalgae || waterContact);
    double reserve = macroalgae ? AlgalPhysiology.stored(algalMorph, biomass, energy) : 0;
    if (macroalgae)
      hydration = AlgalPhysiology.hydration(algalMorph, hydration, wet,
          effectiveLight, temperature, ticks);
    age += ticks;
    double light =
        wet && attachmentValid
            ? (kind == Kind.MACROALGAE
                ? algalMorph.light(effectiveLight)
                : CellResources.clamp(effectiveLight))
            : 0;
    double aerobic = macroalgae && !wet
        ? (cell.airKnown ? OxygenEcology.aerobic(cell.airOxygen) : 0)
        : OxygenEcology.aerobic(cell.oxygen);
    double salinitySuitability =
        (kind == Kind.CORAL ? SettlementHabitat.coralNiche() : algalMorph.niche)
            .salt(cell.salinity, genetics.profile().plasticity());
    boolean recovering = kind == Kind.MACROALGAE && energy <= .18;
    boolean resting = recovering && (light < .12 || cell.abiotic <= 0);
    temperatureStress =
        kind == Kind.CORAL
            ? coralTemperatureStress(temperature)
            : 1 - algalMorph.niche.temperature(temperature, genetics.profile().plasticity());
    if (kind == Kind.CORAL)
      symbiontHealth =
          CellResources.clamp(
              symbiontHealth
                  + (temperatureStress <= .2
                          ? BiologyRates.get("coral_symbiont_recovery_rate")
                          : -BiologyRates.get("coral_symbiont_stress_rate") * temperatureStress)
                      * ticks);
    String prefix = kind == Kind.CORAL ? "coral" : "macroalgae";
    double desired =
        Math.max(
            0,
            Math.min(
                Math.max(0, (macroalgae ? spaceCapacity : 16) - biomass),
                biomass
                    * BiologyRates.get(prefix + "_growth")
                    * light
                    * (recovering && !resting ? Math.max(.18, energy) : energy)
                    * health
                    * (macroalgae ? AlgalPhysiology.nutrient(cell.abiotic) : CellResources.normalize(cell.abiotic))
                    * ticks
                    * (resting ? 0 : 1)
                    * (kind == Kind.CORAL ? symbiontHealth : 1)
                    * (1 - .8 * temperatureStress)
                    * salinitySuitability));
    double previousGrowth = producerFlux.growth;
    producerFlux.photosynthesis(
        cell, desired, BiologyRates.get(prefix + "_abiotic_cost_per_biomass"));
    double growth = producerFlux.growth - previousGrowth;
    biomass += growth;
    if (macroalgae) reserve = AlgalPhysiology.assimilate(algalMorph, reserve, biomass, growth);
    producerFlux.produce(cell, growth);
    producerFlux.ticks += ticks;
    double captured =
        kind == Kind.CORAL && cell.aquatic && attachmentValid
            ? cell.consume(
                CellResources.Resource.ZOOPLANKTON,
                biomass * .00012 * health * aerobic * ticks * (1 + (1 - symbiontHealth) * .5))
            : 0;
    double assimilated = captured * .6, stored = Math.min(Math.max(0, 16 - biomass), assimilated);
    biomass += stored;
    cell.add(CellResources.Resource.DETRITUS, captured - stored);
    producerFlux.captured += captured;
    producerFlux.assimilated += assimilated;
    double oxygenBefore = cell.oxygen;
    double respirationRate = BiologyRates.get("producer_respiration")
        * (macroalgae ? AlgalPhysiology.maintenance(energy) : 1);
    double burned;
    if (macroalgae && !wet) {
      double ratio = BiologyRates.get("respiratory_oxygen");
      double requested = biomass * (-Math.expm1(-respirationRate * hydration * ticks));
      double oxygen = ratio > 0
          ? new AtmosphericOxygen.Sample(cell, false).take(requested * ratio) : 0;
      burned = ratio > 0 ? oxygen / ratio : 0;
      producerFlux.respiration += burned;
      producerFlux.oxygenConsumed += oxygen;
    } else {
      burned = cell.respire(biomass, wet ? respirationRate : 0, ticks);
      producerFlux.respired(cell, burned, oxygenBefore);
    }
    biomass -= burned;
    cell.add(CellResources.Resource.ABIOTIC, burned);
    if (macroalgae) energy = AlgalPhysiology.energy(algalMorph, reserve-burned, biomass);
    else {
      double replenishment = biomass > 0
          ? (growth + assimilated) * .8 / biomass + burned * 5 / biomass : 0;
      energy = CellResources.clamp(energy + replenishment - .00012 * ticks);
    }
    double comfort =
        attachmentValid && (wet || macroalgae && hydration > .2)
            ? energy * (.3 + .7 * aerobic) * (1 - .5 * temperatureStress) * salinitySuitability
            : 0;
    happiness += (comfort - happiness) * (-Math.expm1(-.0005 * ticks));
    happiness =
        CellResources.clamp(
            happiness
                + Math.max(0, energy - previousEnergy) * .01
                + Math.max(0, happiness - previousHappiness) * .01);
    if (kind == Kind.CORAL) {
      health = CellResources.clamp(health + (comfort > .2 ? .000015 : -.0003) * ticks);
    } else {
      // A habitat score describes suitability, not an instant death switch. Osmotic/thermal
      // exposure, oxygen and depleted reserves act gradually; water/support loss remains severe.
      double physiologicalStress =
          Math.max(
              Math.max(criticalStress(1 - temperatureStress), criticalStress(salinitySuitability)),
              Math.max(1 - aerobic, CellResources.clamp((.2 - energy) / .2)));
      double drying = wet ? 0 : criticalStress(hydration);
      physiologicalStress = Math.max(physiologicalStress, drying);
      if (!attachmentValid || drying >= 1) health = CellResources.clamp(health - .0003 * ticks);
      else if (physiologicalStress < .2)
        health = CellResources.clamp(health + .000015 * (1 - physiologicalStress) * ticks);
      else
        health *=
            Math.exp(-BiologyRates.get("macroalgae_stress_damage") * physiologicalStress * ticks);
    }
    if (macroalgae) {
      physiologyReason = !attachmentValid ? "Attachment surface is missing"
          : !wet && hydration <= .2 ? "Drying: retained moisture is depleted"
          : !wet ? "Temporarily exposed: retaining moisture until water returns"
          : criticalStress(salinitySuitability) > .2 ? "Salinity is outside the tolerable range"
          : criticalStress(1-temperatureStress) > .2 ? "Temperature is outside the tolerable range"
          : aerobic < .8 ? "Oxygen shortage limits respiration"
          : energy < .2 ? "Stored reserves are low; maintenance is reduced"
          : light <= .001 ? "Dark maintenance: using stored reserves"
          : biomass >= spaceCapacity ? "Surface plots are occupied; expansion is space-limited"
          : growth > 0 ? "Photosynthesis is replenishing organic reserves"
          : "Growth is limited; maintaining existing tissue";
    }
    double loss =
        biomass * (-Math.expm1(-BiologyRates.get("tissue_loss") * (1 + (1 - health) * 10) * ticks));
    biomass -= loss;
    cell.add(CellResources.Resource.DETRITUS, loss);
    if (biomass < .001) health = 0;
    double adultMass = kind == Kind.MACROALGAE ? .5 + BiologyRates.get("macroalgae_propagule_mass") : 4;
    double adultTime = kind == Kind.MACROALGAE ? BiologyRates.get("macroalgae_maturity_period") : 24000;
    maturity = CellResources.clamp(Math.min(age / adultTime, biomass / adultMass));
    targetCondition =
        CellResources.clamp(
            health
                * (.7 + .2 * energy + .1 * happiness)
                * (kind == Kind.CORAL ? .40 + .60 * symbiontHealth : 1));
    visualCondition +=
        (targetCondition - visualCondition)
            * (-Math.expm1(-BiologyRates.get("visual_relaxation") * ticks));
  }

  /** Preference shoulders reduce growth/comfort. Only the critical end of a tolerance envelope
   * adds tissue injury; a merely suboptimal habitat is not continuous poisoning. */
  public static double criticalStress(double fitness) {
    return CellResources.clamp((.2 - fitness) / .2);
  }

  public static double coralTemperatureStress(double temperature) {
    return 1 - SettlementHabitat.coralNiche().temperature(temperature, 1);
  }

  public String bleachingState() {
    return symbiontHealth >= .85
        ? "HEALTHY"
        : symbiontHealth >= .60
            ? "PALE"
            : symbiontHealth >= .30
                ? "BLEACHED"
                : symbiontHealth > .01 ? "SEVERELY_BLEACHED" : "SYMBIONT_DEPLETED";
  }

  public double settlementSuitability() {
    return cachedSettlementSuitability;
  }

  /** Maturity and paid physiological reserves gate reproduction. */
  public boolean recruitmentPrepared() {
    boolean algae = kind == Kind.MACROALGAE;
    return maturity >= 1
        && health >= (algae ? BiologyRates.get("macroalgae_reproduction_min_health") : .7)
        && energy >= (algae ? BiologyRates.get("macroalgae_reproduction_min_energy") : .55)
        && happiness >= (algae ? BiologyRates.get("macroalgae_reproduction_min_happiness") : .5)
        && biomass >= (kind == Kind.MACROALGAE ? .5 + BiologyRates.get("macroalgae_propagule_mass") : 4)
        && attachmentValid;
  }

  public double reproductionPeriod() {
    return BiologyRates.get(kind == Kind.MACROALGAE
        ? "macroalgae_reproduction_period" : "propagule_period");
  }

  public double reproductivePhase() {
    return CellResources.clamp(reproductionProgress / reproductionPeriod());
  }

  public com.taremon.anchorlib.biology.inspection.BiologyDiagnostics.State biologyDiagnostics() {
    var habitat = sensedHabitat.inspect();
    return new com.taremon.anchorlib.biology.inspection.BiologyDiagnostics.State(
        id,
        label(),
        species(),
        maturity >= 1 ? "ADULT" : "BABY",
        age,
        maturity,
        1 - energy,
        energy,
        happiness,
        recruitmentPrepared() ? "RECRUITMENT_PREPARATION" : "MAINTAIN",
        activity(),
        "SESSILE",
        Long.toString(target),
        recruitmentPrepared() ? "READY" : "DEVELOPING / RESERVES",
        genetics.genome().inspect(java.util.EnumSet.allOf(Genome17.Locus.class)),
        new com.google.gson.JsonArray(),
        habitat);
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    genetics.save(t);
    t.putInt("BiologyVersion", 2);
    if (skinHost != null) t.putUUID("SkinHost", skinHost);
    t.putString("SkinSocket", skinSocket);
    t.putBoolean("Falling", falling);
    if (kind == Kind.CORAL) t.putDouble("SymbiontHealth", symbiontHealth);
    com.taremon.anchorlib.biology.extension.BiologyExtensions.save(id, t);
    t.putUUID("Id", id);
    t.putLong("Number", number);
    t.putLong("Cell", cellKey);
    t.putLong("Seed", visualSeed);
    t.putString("Kind", kind.name());
    t.putString("AlgalMorph", algalMorph.name());
    t.putLong("Support", support);
    t.putLong("Target", target);
    t.putInt("Face", face);
    t.putDouble("X", x);
    t.putDouble("Y", y);
    t.putDouble("Z", z);
    t.putDouble("Age", age);
    t.putDouble("Health", health);
    t.putDouble("Energy", energy);
    if (kind == Kind.MACROALGAE) t.putDouble("AlgalHydration", hydration);
    t.putDouble("Happiness", happiness);
    t.putDouble("Biomass", biomass);
    t.putInt("AlgalSurfaceMask", surfaceMask);
    t.putDouble("Maturity", maturity);
    t.putDouble("Visual", visualCondition);
    t.putDouble("TargetCondition", targetCondition);
    t.putBoolean("DeathCredited", deathCredited);
    t.putDouble("ReproductionProgress", reproductionProgress);
    if (parentId != null) t.putUUID("Parent", parentId);
    return t;
  }

  public static SessileOrganism load(CompoundTag t) {
    var o =
        new SessileOrganism(
            t.getUUID("Id"),
            t.getLong("Number"),
            t.getLong("Cell"),
            t.getLong("Seed"),
            Kind.valueOf(t.getString("Kind")));
    com.taremon.anchorlib.biology.extension.BiologyExtensions.load(o.id, t);
    o.genetics.load(t, o.id.getMostSignificantBits() ^ o.visualSeed);
    o.symbiontHealth =
        t.contains("SymbiontHealth", Tag.TAG_ANY_NUMERIC)
            ? CellResources.clamp(t.getDouble("SymbiontHealth"))
            : 1;
    o.algalMorph = AlgalMorph.saved(t.getString("AlgalMorph"));
    o.support = t.getLong("Support");
    o.target = t.getLong("Target");
    o.face = Math.max(0, Math.min(5, t.getInt("Face")));
    o.x = t.getDouble("X");
    o.y = t.getDouble("Y");
    o.z = t.getDouble("Z");
    o.age = CellResources.safe(t.getDouble("Age"));
    o.health = CellResources.clamp(t.getDouble("Health"));
    o.energy = CellResources.clamp(t.getDouble("Energy"));
    o.hydration = t.contains("AlgalHydration", Tag.TAG_ANY_NUMERIC)
        ? CellResources.clamp(t.getDouble("AlgalHydration")) : 1;
    o.happiness = CellResources.clamp(t.getDouble("Happiness"));
    o.biomass = CellResources.safe(t.getDouble("Biomass"));
    o.surfaceMask = t.getInt("AlgalSurfaceMask") & 65535;
    o.maturity = CellResources.clamp(t.getDouble("Maturity"));
    o.visualCondition = CellResources.clamp(t.getDouble("Visual"));
    o.targetCondition = CellResources.clamp(t.getDouble("TargetCondition"));
    o.deathCredited = t.getBoolean("DeathCredited");
    o.reproductionProgress = CellResources.safe(t.getDouble("ReproductionProgress"));
    o.parentId = t.hasUUID("Parent") ? t.getUUID("Parent") : null;
    o.skinHost = t.hasUUID("SkinHost") ? t.getUUID("SkinHost") : null;
    o.skinSocket = t.getString("SkinSocket");
    o.falling = t.getBoolean("Falling");
    return o;
  }
}
