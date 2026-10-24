package com.taremon.shores.biology;

import com.google.gson.JsonObject;

/** Ephemeral current-update flux ledger, never a cell resource or saved state.
 * Organic fixation includes external carbon/water implicit in this aggregate model.
 * Closed recycling is conservative; total stocks change by externalFixation only. */
public final class ProducerFlux {
  public double ticks,
      light,
      readiness = 1,
      abiotic,
      nutrient,
      potential,
      growth,
      cost,
      respiration,
      oxygenProduced,
      oxygenConsumed,
      externalFixation,
      captured,
      assimilated;

  public void reset(double light, double readiness, double abiotic) {
    ticks =
        potential =
            growth =
                cost =
                    respiration =
                        oxygenProduced =
                            oxygenConsumed = externalFixation = captured = assimilated = 0;
    this.light = light;
    this.readiness = readiness;
    this.abiotic = abiotic;
    nutrient = CellResources.normalize(abiotic);
  }

  public void photosynthesis(CellResources cell, double desired, double costPerBiomass) {
    potential += desired;
    double paid =
        cell.take(
            CellResources.Resource.ABIOTIC,
            Math.min(desired, cell.abiotic / costPerBiomass) * costPerBiomass);
    double made = paid / costPerBiomass;
    growth += made;
    cost += paid;
    externalFixation += made - paid;
  }

  public void produce(CellResources cell, double made) {
    double before = cell.oxygen;
    OxygenEcology.produce(cell, made);
    oxygenProduced += (cell.oxygen - before) * cell.waterVolume;
  }

  public void respired(CellResources cell, double burned, double before) {
    respiration += burned;
    oxygenConsumed += (before - cell.oxygen) * cell.waterVolume;
  }

  public void inspect(JsonObject fields) {
    fields.addProperty("Flux simulation ticks", ticks);
    fields.addProperty("Effective Light", light);
    fields.addProperty("Circadian Photosynthesis Readiness", readiness);
    fields.addProperty("Photosynthetic Light", light * readiness);
    fields.addProperty("AbioticMass available (cycle start)", abiotic);
    fields.addProperty("Nutrient Factor", nutrient);
    double dt = ticks > 0 ? ticks : 1;
    fields.addProperty("Growth Potential /t", potential / dt);
    fields.addProperty("Photosynthetic Growth /t", growth / dt);
    fields.addProperty("Abiotic Cost /t", cost / dt);
    fields.addProperty("Respiration /t", respiration / dt);
    fields.addProperty("Oxygen Produced /t", oxygenProduced / dt);
    fields.addProperty("Oxygen Consumed /t", oxygenConsumed / dt);
    fields.addProperty("Net O2 contribution /t", (oxygenProduced - oxygenConsumed) / dt);
    fields.addProperty("External photosynthetic fixation /t", externalFixation / dt);
  }
}
