package com.taremon.shores.reef;

import com.taremon.shores.biology.*;
import net.minecraft.nbt.CompoundTag;

/** Population state belongs to an independently identified PHYTOPLANKTON organism, never its host. */
public final class ReefSymbiosis {
  public final PlanktonBehavior behavior = new PlanktonBehavior();
  public double mass = .12, health = 1, pigment = 1, transferred, totalFixed;
  private double paidGrowth;
  public final ProducerFlux flux = new ProducerFlux();

  public void advance(
      CellResources c, double light, double temperature, double readiness, double dt) {
    advance(c, light, temperature, readiness, dt, .8);
  }

  public void advance(
      CellResources c,
      double light,
      double temperature,
      double readiness,
      double dt,
      double capacity) {
    if (!(dt > 0) || !Double.isFinite(dt)) return;
    light = c.aquatic ? CellResources.clamp(light) : 0;
    readiness = CellResources.clamp(readiness);
    flux.reset(light, readiness, c.abiotic);
    paidGrowth = 0;
    double stress =
        Math.max(
            SessileOrganism.coralTemperatureStress(temperature),
            Math.max(c.aquatic ? 0 : 1, CellResources.clamp((.1 - c.oxygen) / .1)));
    health = CellResources.clamp(health + dt * (stress > .2 ? -.00016 * stress : .000045));
    double effective = CellResources.clamp(light * 1.25);
    boolean recovering = behavior.energy <= .18 && effective * readiness >= .12 && c.abiotic > 0;
    if (recovering) behavior.resting = false;
    double desired =
        Math.min(
            Math.max(0, capacity - mass),
            (behavior.resting && !recovering ? 0 : mass)
                * Math.expm1(
                    Math.min(
                        2,
                        BiologyRates.get("phyto_growth")
                            * 1.1
                            * effective
                            * readiness
                            * Math.max(.18, behavior.energy)
                            * (.3 + .7 * behavior.happiness)
                            * health
                            * CellResources.normalize(c.abiotic)
                            * dt)));
    flux.photosynthesis(c, desired, 1);
    mass += flux.growth;
    totalFixed += flux.growth;
    flux.produce(c, flux.growth);
    double before = c.oxygen,
        burned = c.respire(mass, BiologyRates.get("producer_respiration"), dt);
    mass = Math.max(0, mass - burned);
    c.add(CellResources.Resource.ABIOTIC, burned);
    flux.respired(c, burned, before);
    flux.ticks = dt;
    double loss = mass * (-Math.expm1(-.00002 * (1 - health) * dt));
    mass -= loss;
    c.add(CellResources.Resource.DETRITUS, loss);
    behavior.advance(
        false,
        dt,
        c.aquatic,
        effective,
        flux.growth * .5,
        mass,
        mass > 0 ? burned / mass * 5 : 0,
        OxygenEcology.aerobic(c.oxygen));
    double starving =
        mass * (-Math.expm1(-BiologyRates.get("plankton_starvation") * behavior.starvingTicks));
    mass -= starving;
    c.add(CellResources.Resource.DETRITUS, starving);
    double target = health * CellResources.clamp(mass / .08);
    pigment += (target - pigment) * (-Math.expm1(-.0008 * dt));
    pigment = CellResources.clamp(pigment);
  }

  public double transfer(AnimalMetabolism host) {
    double paid =
        Math.min(
            Math.max(0, flux.growth * .35 - paidGrowth),
            Math.min(mass, Math.max(0, 4 - host.reserve)));
    mass -= paid;
    paidGrowth += paid;
    host.reserve += paid;
    transferred += paid;
    return paid;
  }

  public void save(CompoundTag t) {
    t.put("SymbiontBehavior", behavior.save());
    t.putDouble("SymbiontMass", mass);
    t.putDouble("SymbiontHealth", health);
    t.putDouble("SymbiontPigment", pigment);
    t.putDouble("PhotosynthateTransferred", transferred);
    t.putDouble("PhotosyntheticFixation", totalFixed);
  }

  public void load(CompoundTag t) {
    if (t.contains("SymbiontBehavior")) behavior.load(t.getCompound("SymbiontBehavior"));
    mass = CellResources.safe(t.getDouble("SymbiontMass"));
    health = CellResources.clamp(t.getDouble("SymbiontHealth"));
    pigment = CellResources.clamp(t.getDouble("SymbiontPigment"));
    transferred = CellResources.safe(t.getDouble("PhotosynthateTransferred"));
    totalFixed = CellResources.safe(t.getDouble("PhotosyntheticFixation"));
  }

  public static int color(int allele) {
    return new int[] {
          0x38aaa1, 0x4aab75, 0x5e8fc9, 0x9a71bd, 0xd788a0, 0xc7ad58, 0xd68c52, 0xb77a60
        }
        [Math.floorMod(allele, 8)];
  }

  /** Continuous contribution, retaining the native structural palette and light/shadow texture. */
  public static int modulation(int allele, double amount) {
    int c = color(allele);
    double a = CellResources.clamp(amount) * .7;
    int r = (int) Math.round(255 * (1 - a) + ((c >> 16) & 255) * a),
        g = (int) Math.round(255 * (1 - a) + ((c >> 8) & 255) * a),
        b = (int) Math.round(255 * (1 - a) + (c & 255) * a);
    return 0xff000000 | r << 16 | g << 8 | b;
  }
}
