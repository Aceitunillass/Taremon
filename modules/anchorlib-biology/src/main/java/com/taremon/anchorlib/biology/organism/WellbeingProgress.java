package com.taremon.anchorlib.biology.organism;

/** Positive feedback from real changes; fractional credits survive integer stat rounding.
 * The returned happiness is the next baseline, so the bonus cannot reward itself. */
public final class WellbeingProgress {
  private boolean initialized, habitatKnown;
  private double hunger, energy, happiness, fear, bestHabitat, fraction, comfortFraction;
  private long contactAfter;

  private static double unit(double v) {
    return Double.isFinite(v) ? Math.max(0, Math.min(1, v)) : 0;
  }

  public int sample(int h, int e, int p, double f, double habitat) {
    double nh = unit(h / 1000.), ne = unit(e / 1000.), np = unit(p / 1000.), nf = unit(f);
    if (!initialized) {
      initialized = true;
      hunger = nh;
      energy = ne;
      happiness = np;
      fear = nf;
      bestHabitat = unit(habitat);
      habitatKnown = Double.isFinite(habitat) && habitat >= 0;
      return p;
    }
    double gain =
        Math.max(0, hunger - nh) * 200
            + Math.max(0, ne - energy) * 10
            + Math.max(0, fear - nf) * 15
            + Math.max(0, np - happiness) * 10;
    if (Double.isFinite(habitat) && habitat >= 0) {
      double hs = unit(habitat);
      if (!habitatKnown) {
        habitatKnown = true;
        bestHabitat = hs;
      }
      gain += Math.max(0, hs - bestHabitat) * 100;
      bestHabitat = Math.max(bestHabitat, hs);
    }
    int result = credit(p, gain);
    hunger = nh;
    energy = ne;
    happiness = result / 1000.;
    fear = nf;
    return result;
  }

  public double sample(double h, double e, double p, double f, double habitat) {
    double nh = unit(h), ne = unit(e), np = unit(p), nf = unit(f);
    if (!initialized) {
      initialized = true;
      hunger = nh;
      energy = ne;
      happiness = np;
      fear = nf;
      bestHabitat = unit(habitat);
      habitatKnown = Double.isFinite(habitat) && habitat >= 0;
      return p;
    }
    double gain =
        Math.max(0, hunger - nh) * 200
            + Math.max(0, ne - energy) * 10
            + Math.max(0, fear - nf) * 15
            + Math.max(0, np - happiness) * 10;
    if (Double.isFinite(habitat) && habitat >= 0) {
      double hs = unit(habitat);
      if (!habitatKnown) {
        habitatKnown = true;
        bestHabitat = hs;
      }
      gain += Math.max(0, hs - bestHabitat) * 100;
      bestHabitat = Math.max(bestHabitat, hs);
    }
    double result = unit(p + gain / 1000.);
    hunger = nh;
    energy = ne;
    happiness = result;
    fear = nf;
    return result;
  }


  /** Comfort relaxes over one local day; food availability is not a mood/death switch. */
  public double comfort(double p, double h, double e, double environment, double elapsed, double day) {
    if (!(elapsed > 0) || !(day > 0) || !Double.isFinite(environment)) return p;
    double target = .45 * (1-unit(h)) + .25 * unit(e) + .30 * unit(environment);
    return unit(p + (target-p) * (-Math.expm1(-elapsed/day)));
  }

  public int comfort(int p, int h, int e, double environment, double elapsed, double day) {
    double wanted = (comfort(p/1000., h/1000., e/1000., environment, elapsed, day)*1000-p)
        + comfortFraction;
    int whole = (int) wanted;
    comfortFraction = wanted-whole;
    return Math.max(0, Math.min(1000, p+whole));
  }

  public int event(int p, double points) {
    int result = credit(p, Math.max(0, points) * 1.01);
    if (initialized) happiness = result / 1000.;
    return result;
  }

  public int contact(int p, long now, double points) {
    if (now < contactAfter) return p;
    contactAfter = now + 100;
    return event(p, points);
  }

  private int credit(int p, double points) {
    fraction += Double.isFinite(points) ? points : 0;
    int whole = (int) Math.floor(fraction + 1e-9);
    fraction = Math.max(0, fraction - whole);
    if (p >= 1000) {
      fraction = 0;
      return 1000;
    }
    return Math.max(0, Math.min(1000, p + whole));
  }

  public void save(net.minecraft.nbt.CompoundTag root) {
    var t = new net.minecraft.nbt.CompoundTag();
    t.putBoolean("Initialized", initialized);
    t.putBoolean("HabitatKnown", habitatKnown);
    t.putDouble("Hunger", hunger);
    t.putDouble("Energy", energy);
    t.putDouble("Happiness", happiness);
    t.putDouble("Fear", fear);
    t.putDouble("BestHabitat", bestHabitat);
    t.putDouble("Fraction", fraction);
    t.putDouble("ComfortFraction", comfortFraction);
    t.putLong("ContactAfter", contactAfter);
    root.put("WellbeingProgress", t);
  }

  public void load(net.minecraft.nbt.CompoundTag root) {
    var t = root.getCompound("WellbeingProgress");
    initialized = t.getBoolean("Initialized");
    habitatKnown = t.getBoolean("HabitatKnown");
    hunger = unit(t.getDouble("Hunger"));
    energy = unit(t.getDouble("Energy"));
    happiness = unit(t.getDouble("Happiness"));
    fear = unit(t.getDouble("Fear"));
    bestHabitat = unit(t.getDouble("BestHabitat"));
    fraction = unit(t.getDouble("Fraction"));
    double cf = t.getDouble("ComfortFraction");
    comfortFraction = Double.isFinite(cf) ? Math.max(-1, Math.min(1, cf)) : 0;
    contactAfter = Math.max(0, t.getLong("ContactAfter"));
  }
}
