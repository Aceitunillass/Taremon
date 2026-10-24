package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.shores.ecology.*;
import com.taremon.shores.genetics.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import java.util.*;

/** Real local food pools with distinct nutrition, handling time and physical energy cost. */
public final class LocalFeeding {
  private LocalFeeding() {}

  public enum Food {
    MACROALGAE,
    PHYTOPLANKTON,
    DETRITUS,
    ZOOPLANKTON
  }

  private static final Food[] FOODS = Food.values();

  public record Plan(
      Food food,
      int handlingTicks,
      int energyCost,
      double nutrition,
      double preference,
      double efficiency) {
    public Plan(Food food, int ticks, int cost, double nutrition) {
      this(food, ticks, cost, nutrition, 1, .2);
    }
  }

  public record Meal(double mass, double satiation, int energyCost) {}

  public static Plan plan(ShoreMorph morph, boolean baby, Food food) {
    if (baby) {
      if (morph.bivalve())
        return food == Food.PHYTOPLANKTON
            ? new Plan(food, 30, 1, 1)
            : food == Food.DETRITUS ? new Plan(food, 45, 1, .6) : null;
      if (morph.guild == ShoreGuilds.GASTROPOD)
        return food == Food.DETRITUS ? new Plan(food, 40, 2, 1) : null;
      if (morph == ShoreMorph.HERMIT_CRAB)
        return switch (food) {
          case DETRITUS -> new Plan(food, 40, 2, 1);
          case MACROALGAE -> new Plan(food, 60, 4, 1);
          case PHYTOPLANKTON -> new Plan(food, 20, 1, .25);
          default -> null;
        };
      if (morph.shrimp())
        return switch (food) {
          case DETRITUS -> new Plan(food, 40, 2, .5);
          case ZOOPLANKTON -> new Plan(food, 30, 3, 1);
          default -> null;
        };
      return null;
    }
    double preference = preference(morph, food);
    if (preference == 0) return null;
    return new Plan(
        food,
        food == Food.MACROALGAE
            ? (morph == ShoreMorph.HERMIT_CRAB ? 100 : 40)
            : food == Food.DETRITUS ? 45 : 30,
        food == Food.MACROALGAE ? 3 : 1,
        nutrition(morph, food),
        preference,
        efficiency(morph, food));
  }

  public static double preference(ShoreMorph m, Food f) {
    return switch (m) {
      case CLAM, MUSSEL, OYSTER -> f == Food.PHYTOPLANKTON ? .8 : f == Food.DETRITUS ? .2 : 0;
      case SEA_SLUG -> f == Food.MACROALGAE ? .7 : f == Food.ZOOPLANKTON ? .3 : 0;
      case URCHIN, TURBAN_SNAIL -> f == Food.MACROALGAE ? .9 : f == Food.DETRITUS ? .1 : 0;
      case RAZOR_LIMPET -> f == Food.DETRITUS ? .7 : f == Food.PHYTOPLANKTON ? .3 : 0;
      case HERMIT_CRAB -> f == Food.DETRITUS ? .4 : f == Food.MACROALGAE ? .3 : 0;
      case CHONKY_SHRIMP, MANTIS_SHRIMP -> f == Food.DETRITUS ? .4 : 0;
      case PRAWN ->
          f == Food.DETRITUS ? .6 : f == Food.ZOOPLANKTON ? .25 : f == Food.MACROALGAE ? .15 : 0;
      case CRAYFISH -> f == Food.DETRITUS ? .5 : f == Food.MACROALGAE ? .35 : 0;
      case MUREX -> 0;
    };
  }

  public static double preyPreference(ShoreMorph m) {
    return switch (m) {
      case MUREX -> 1;
      case HERMIT_CRAB -> .3;
      case CHONKY_SHRIMP, MANTIS_SHRIMP -> .6;
      case CRAYFISH -> .15;
      default -> 0;
    };
  }

  public static double preyEfficiency(ShoreMorph m) {
    return switch (m) {
      case MUREX -> .85;
      case HERMIT_CRAB -> .75;
      case CHONKY_SHRIMP, MANTIS_SHRIMP, CRAYFISH -> .8;
      default -> 0;
    };
  }

  public static double efficiency(ShoreMorph m, Food f) {
    return switch (m) {
      case CLAM, MUSSEL, OYSTER -> f == Food.PHYTOPLANKTON ? .8 : .45;
      case URCHIN -> f == Food.MACROALGAE ? .65 : .35;
      case TURBAN_SNAIL -> f == Food.MACROALGAE ? .7 : .35;
      case SEA_SLUG -> f == Food.MACROALGAE ? .7 : .75;
      case RAZOR_LIMPET -> f == Food.PHYTOPLANKTON ? .6 : .45;
      case HERMIT_CRAB -> f == Food.MACROALGAE ? .55 : .4;
      case CHONKY_SHRIMP, MANTIS_SHRIMP, PRAWN, CRAYFISH -> .45;
      case MUREX -> 0;
    };
  }

  public static double nutrition(ShoreMorph m, Food f) {
    return f == Food.DETRITUS ? .5 : f == Food.ZOOPLANKTON ? 1 : 1;
  }

  /** Preference changes utility, never permission to eat another authorized available food. */
  public static double benefit(Plan p) {
    return .65 + .35 * p.preference();
  }

  public static double foodValue(
      ShoreMorph m, double phyto, double algae, double detritus, double prey) {
    return foodValue(m, phyto, algae, detritus, prey, 0);
  }

  public static double foodValue(
      ShoreMorph m, double phyto, double algae, double detritus, double prey, double zoo) {
    return preference(m, Food.ZOOPLANKTON)
            * efficiency(m, Food.ZOOPLANKTON)
            * CellResources.safe(zoo)
        + preference(m, Food.PHYTOPLANKTON)
            * efficiency(m, Food.PHYTOPLANKTON)
            * CellResources.safe(phyto)
        + preference(m, Food.MACROALGAE)
            * efficiency(m, Food.MACROALGAE)
            * CellResources.safe(algae)
        + preference(m, Food.DETRITUS) * efficiency(m, Food.DETRITUS) * CellResources.safe(detritus)
        + preyPreference(m) * preyEfficiency(m) * CellResources.safe(prey);
  }

  public record FilterRequest(ShoreMorph morph, boolean larval, double demand) {}

  public record FilterMeal(double mass, double nutrition, double assimilable) {}

  /** Bounded proportional allocation per food, then redistribute unmet demands to authorized alternatives.
   * All mass is debited before any caller digests, preventing same-window recycling/double accounting. */
  public static List<FilterMeal> filterMeals(
      BiologyStore store, long key, List<FilterRequest> requests) {
    int n = requests.size(), foods = FOODS.length;
    double[] remaining = new double[n],
        mass = new double[n],
        nutrition = new double[n],
        assimilable = new double[n];
    for (int i = 0; i < n; i++) remaining[i] = CellResources.safe(requests.get(i).demand());
    Plan[][] plans = new Plan[n][foods];
    for (int i = 0; i < n; i++) {
      var req = requests.get(i);
      for (var food : FOODS) plans[i][food.ordinal()] = plan(req.morph(), req.larval(), food);
    }
    for (int round = 0; round < foods; round++) {
      double[][] wanted = new double[n][foods];
      double[] totals = new double[foods];
      for (int i = 0; i < n; i++) {
        var req = requests.get(i);
        double weight = 0;
        for (var food : FOODS) {
          var plan = plans[i][food.ordinal()];
          if (plan != null && amount(store, key, food) > 0)
            weight += req.larval() ? amount(store, key, food) : plan.preference();
        }
        if (weight <= 0) continue;
        for (var food : FOODS) {
          var plan = plans[i][food.ordinal()];
          double available = amount(store, key, food);
          if (plan == null || available <= 0) continue;
          double w = req.larval() ? available : plan.preference();
          wanted[i][food.ordinal()] = remaining[i] * w / weight;
          totals[food.ordinal()] += wanted[i][food.ordinal()];
        }
      }
      double consumed = 0;
      for (var food : FOODS) {
        int f = food.ordinal();
        if (totals[f] <= 0) continue;
        double paid = eat(store, key, new Plan(food, 0, 0, 1), totals[f]).mass();
        consumed += paid;
        double ratio = paid / totals[f];
        for (int i = 0; i < n; i++) {
          double part = wanted[i][f] * ratio;
          if (part <= 0) continue;
          var req = requests.get(i);
          var plan = plans[i][food.ordinal()];
          remaining[i] = Math.max(0, remaining[i] - part);
          mass[i] += part;
          nutrition[i] += part * (req.larval() ? 1 : plan.nutrition());
          assimilable[i] += part * (req.larval() ? .2 : plan.efficiency());
        }
      }
      if (consumed <= 0) break;
    }
    var result = new ArrayList<FilterMeal>();
    for (int i = 0; i < n; i++) result.add(new FilterMeal(mass[i], nutrition[i], assimilable[i]));
    return result;
  }

  /** Same paid resource operations and nutrition for new guild morphs; preferences are alternatives. */
  public static Plan plan(com.taremon.shores.fauna.FaunaMorph m, Food food) {
    double w = preference(m, food);
    return w <= 0
        ? null
        : new Plan(
            food,
            40,
            1,
            food == Food.DETRITUS ? .5 : 1,
            w,
            food == Food.DETRITUS
                ? (m == com.taremon.shores.fauna.FaunaMorph.SEA_CUCUMBER ? .45 : .4)
                : m == com.taremon.shores.fauna.FaunaMorph.BLUE_WHALE
                    ? .7
                    : m == com.taremon.shores.fauna.FaunaMorph.REEF_ECHINODERM ? .75 : .8);
  }

  public static double preference(com.taremon.shores.fauna.FaunaMorph m, Food f) {
    return switch (m) {
      case SEAHORSE -> f == Food.ZOOPLANKTON ? .8 : 0;
      case DEEP_SEA_CUCUMBER -> f == Food.DETRITUS ? 1 : 0;
      case SEA_CUCUMBER ->
          f == Food.DETRITUS ? .7 : f == Food.PHYTOPLANKTON ? .2 : f == Food.ZOOPLANKTON ? .1 : 0;
      case SHORE_CRAB -> f == Food.DETRITUS ? .4 : f == Food.MACROALGAE ? .3 : 0;
      case SEA_STAR, STINGRAY -> 0;
      case REEF_ECHINODERM -> f == Food.ZOOPLANKTON ? 1 : 0;
      case BLUE_WHALE -> f == Food.ZOOPLANKTON ? 1 : 0;
      case FORAGER_FISH ->
          f == Food.DETRITUS ? .35 : f == Food.MACROALGAE ? .2 : f == Food.ZOOPLANKTON ? .15 : 0;
      case HAGFISH, DEEP_HAGFISH -> f == Food.DETRITUS ? .3 : 0;
      case ZOOID_COPEPOD -> f == Food.PHYTOPLANKTON ? .75 : f == Food.DETRITUS ? .25 : 0;
      case ZOOID_OSTRACOD -> f == Food.DETRITUS ? .7 : f == Food.PHYTOPLANKTON ? .3 : 0;
      case ZOOID_KRILL ->
          f == Food.PHYTOPLANKTON ? .55 : f == Food.ZOOPLANKTON ? .3 : f == Food.DETRITUS ? .15 : 0;
      case ZOOID_SEA_BUTTERFLY -> f == Food.ZOOPLANKTON ? .65 : f == Food.PHYTOPLANKTON ? .35 : 0;
    };
  }

  public static double foodValue(
      com.taremon.shores.fauna.FaunaMorph m,
      double phyto,
      double algae,
      double detritus,
      double zoo,
      double prey) {
    double sum = 0;
    for (var f : FOODS) {
      var p = plan(m, f);
      if (p != null)
        sum +=
            p.preference()
                * p.efficiency()
                * CellResources.safe(
                    switch (f) {
                      case PHYTOPLANKTON -> phyto;
                      case MACROALGAE -> algae;
                      case DETRITUS -> detritus;
                      case ZOOPLANKTON -> zoo;
                    });
    }
    if (m == com.taremon.shores.fauna.FaunaMorph.BLUE_WHALE)
      return sum + .9 * CellResources.safe(prey);
    return sum
        + (m == com.taremon.shores.fauna.FaunaMorph.SEA_STAR
                    || m == com.taremon.shores.fauna.FaunaMorph.STINGRAY
                ? 1
                : m.hagfish()
                    ? .7
                    : m == com.taremon.shores.fauna.FaunaMorph.FORAGER_FISH
                        ? .3
                        : m == com.taremon.shores.fauna.FaunaMorph.SHORE_CRAB
                            ? .3
                            : m == com.taremon.shores.fauna.FaunaMorph.SEAHORSE ? .2 : 0)
            * .8
            * CellResources.safe(prey);
  }

  public record AssimilatedMeal(double mass, double nutrition, double assimilable) {}

  public static AssimilatedMeal consume(
      BiologyStore store, long key, com.taremon.shores.fauna.FaunaMorph m, double demand) {
    double left = CellResources.safe(demand), mass = 0, nutrition = 0, assimilable = 0;
    for (int round = 0; round < FOODS.length && left > 1e-12; round++) {
      double weight = 0;
      for (var f : FOODS) {
        var p = plan(m, f);
        if (p != null && amount(store, key, f) > 0) weight += p.preference();
      }
      if (weight == 0) break;
      double spent = 0;
      for (var f : FOODS) {
        var p = plan(m, f);
        if (p == null || amount(store, key, f) <= 0) continue;
        var meal = eat(store, key, p, left * p.preference() / weight);
        mass += meal.mass();
        spent += meal.mass();
        nutrition += meal.satiation();
        assimilable += meal.mass() * p.efficiency();
      }
      if (spent <= 0) break;
      left = Math.max(0, left - spent);
    }
    return new AssimilatedMeal(mass, nutrition, assimilable);
  }

  public static double amount(BiologyStore store, long key, Food food) {
    var cell = store.cached(key);
    if (cell == null || !cell.known || !cell.aquatic) return 0;
    return switch (food) {
      case MACROALGAE -> store.macroalgaeMass(key);
      case PHYTOPLANKTON -> cell.phyto;
      case DETRITUS -> cell.detritus;
      case ZOOPLANKTON -> cell.zoo;
    };
  }

  public static NormalizedUtility.Decision choose(
      BiologyStore store,
      long key,
      ShoreMorph morph,
      boolean baby,
      double hunger,
      double energy,
      GeneticProfile genes,
      String incumbent) {
    return choose(store, key, morph, baby, hunger, energy, genes, incumbent, 0);
  }

  public static NormalizedUtility.Decision choose(
      BiologyStore store,
      long key,
      ShoreMorph morph,
      boolean baby,
      double hunger,
      double energy,
      GeneticProfile genes,
      String incumbent,
      double territoryRisk) {
    var candidates = new ArrayList<NormalizedUtility.Candidate>();
    for (var food : FOODS) {
      var p = plan(morph, baby, food);
      if (p == null) continue;
      double available = amount(store, key, food);
      double benefit = benefit(p);
      boolean allowed = available > 0 && hunger > 0 && energy * 1000 >= p.energyCost();
      String gate =
          available <= 0
              ? "local food pool empty"
              : hunger <= 0
                  ? "not hungry"
                  : energy * 1000 < p.energyCost() ? "insufficient physical energy" : "";
      candidates.add(
          new NormalizedUtility.Candidate(
              "feed",
              food.name(),
              Genome17.Primary.RESOURCE,
              benefit,
              com.taremon.anchorlib.biology.ai.NeedCurves.feed(hunger),
              p.energyCost() / 20.,
              territoryRisk,
              0,
              p.handlingTicks() / 100.,
              incumbent.isEmpty() || incumbent.equals(food.name()) ? 0 : 1,
              allowed,
              gate));
    }
    return NormalizedUtility.choose(candidates, genes, "feed", incumbent);
  }

  public static Meal eat(BiologyStore store, long key, Plan plan, double demand) {
    if (plan == null) return new Meal(0, 0, 0);
    var c = store.cached(key);
    if (c == null || !c.known || !c.aquatic) return new Meal(0, 0, 0);
    double mass =
        switch (plan.food()) {
          case MACROALGAE -> store.grazeMacroalgae(key, CellResources.safe(demand));
          case PHYTOPLANKTON -> c.consume(CellResources.Resource.PHYTOPLANKTON, demand);
          case DETRITUS -> c.consume(CellResources.Resource.DETRITUS, demand);
          case ZOOPLANKTON -> c.consume(CellResources.Resource.ZOOPLANKTON, demand);
        };
    return new Meal(mass, mass * plan.nutrition(), mass > 0 ? plan.energyCost() : 0);
  }

  public static double available(BiologyStore store, long key, ShoreMorph morph) {
    double total = 0;
    for (var food : FOODS) if (plan(morph, false, food) != null) total += amount(store, key, food);
    return total;
  }

  /** Immediate material-debit hook; normal animal behavior waits the Plan's handling interval. */
  public static double take(BiologyStore store, long key, ShoreMorph morph, double demand) {
    var decision =
        choose(store, key, morph, false, 1, 1, GeneticProfile.of(Genome17.baseline()), "");
    return decision.chosen() == null
        ? 0
        : eat(
                store,
                key,
                plan(morph, false, Food.valueOf(decision.chosen().candidate().target())),
                demand)
            .mass();
  }
}
