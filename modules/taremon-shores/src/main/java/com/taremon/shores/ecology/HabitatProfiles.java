package com.taremon.shores.ecology;

import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.environmentmodule.field.SubstrateTraits;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import java.util.*;
import com.google.gson.*;

/** Limiting-factor suitability, evaluated from cached scalar/cell inputs. */
public final class HabitatProfiles {
  public enum Context {
    BABY,
    ADULT,
    HATCHING,
    SETTLEMENT,
    LARVAL
  }

  public record Inputs(
      boolean available,
      double temperature,
      double moisture,
      double depthLight,
      double salinity,
      double oxygen,
      long substrate,
      double phyto,
      double macroalgae,
      double detritus,
      double abiotic,
      double prey,
      double light,
      double coralStructure,
      double anemoneStructure,
      double waterDepthMetres) {
    public Inputs(
        boolean available,
        double temperature,
        double moisture,
        double depthLight,
        double salinity,
        double oxygen,
        long substrate,
        double phyto,
        double macroalgae,
        double detritus,
        double abiotic,
        double prey,
        double light,
        double coralStructure,
        double anemoneStructure) {
      this(
          available,
          temperature,
          moisture,
          depthLight,
          salinity,
          oxygen,
          substrate,
          phyto,
          macroalgae,
          detritus,
          abiotic,
          prey,
          light,
          coralStructure,
          anemoneStructure,
          Double.NaN);
    }

    public Inputs inEnvironment(MarineEnvironment env, long key) {
      var d = env.cachedWaterDepthMetres(key);
      return new Inputs(
          available && d.available(),
          temperature,
          moisture,
          depthLight,
          salinity,
          oxygen,
          substrate,
          phyto,
          macroalgae,
          detritus,
          abiotic,
          prey,
          light,
          coralStructure,
          anemoneStructure,
          d.available() ? d.value() : Double.NaN);
    }

    public Inputs(
        boolean available,
        double temperature,
        double moisture,
        double depthLight,
        double salinity,
        double oxygen,
        long substrate,
        double phyto,
        double macroalgae,
        double detritus,
        double abiotic,
        double prey,
        double light,
        double coralStructure) {
      this(
          available,
          temperature,
          moisture,
          depthLight,
          salinity,
          oxygen,
          substrate,
          phyto,
          macroalgae,
          detritus,
          abiotic,
          prey,
          light,
          coralStructure,
          0);
    }

    public Inputs(
        boolean available,
        double temperature,
        double moisture,
        double depthLight,
        double salinity,
        double oxygen,
        long substrate,
        double phyto,
        double macroalgae,
        double detritus,
        double abiotic,
        double prey,
        double light) {
      this(
          available,
          temperature,
          moisture,
          depthLight,
          salinity,
          oxygen,
          substrate,
          phyto,
          macroalgae,
          detritus,
          abiotic,
          prey,
          light,
          0);
    }

    public Inputs(
        boolean available,
        double temperature,
        double moisture,
        double depthLight,
        double salinity,
        double oxygen,
        long substrate,
        double phyto,
        double macroalgae,
        double detritus,
        double abiotic,
        double prey) {
      this(
          available,
          temperature,
          moisture,
          depthLight,
          salinity,
          oxygen,
          substrate,
          phyto,
          macroalgae,
          detritus,
          abiotic,
          prey,
          Double.NaN);
    }
  }

  public record Result(
      double score, String limiting, String hardGate, Map<String, Double> factors) {
    public JsonObject inspect() {
      var out = new JsonObject();
      out.addProperty("score", score);
      out.addProperty("limitingFactor", limiting);
      out.addProperty("hardGate", hardGate);
      var values = new JsonObject();
      factors.forEach(values::addProperty);
      out.add("factors", values);
      return out;
    }
  }

  private static double unit(double x) {
    return com.taremon.anchorlib.biology.suitability.SuitabilityEngine.unit(x);
  }

  private static double abundance(double x) {
    return com.taremon.anchorlib.biology.suitability.SuitabilityEngine.abundance(x, 2);
  }

  private static double band(double value, double optimum, double width) {
    return com.taremon.anchorlib.biology.suitability.SuitabilityEngine.band(value, optimum, width);
  }

  /** Air-breathing coastal bird: aquatic salinity/oxygen do not enter this profile. */
  public record GullInputs(
      boolean available,
      double temperature,
      boolean dry,
      boolean stableSupport,
      boolean space,
      double foragingAccess,
      double threat,
      double waterDepth,
      long immersedTicks,
      boolean airOverWater) {
    public GullInputs(
        boolean available,
        double temperature,
        boolean dry,
        boolean stableSupport,
        boolean space,
        double foragingAccess,
        double threat) {
      this(
          available,
          temperature,
          dry,
          stableSupport,
          space,
          foragingAccess,
          threat,
          dry ? 0 : 2,
          0,
          false);
    }
  }

  public static Result gull(Context context, GullInputs in, GeneticProfile genes) {
    if (!in.available())
      return new Result(0, "unavailable", "loaded local environment unavailable", Map.of());
    if (!in.dry()
        && (context != Context.ADULT || in.waterDepth() > .55 || in.immersedTicks() > 200))
      return new Result(0, "water", "deep/prolonged submersion or chick in water", Map.of());
    if (!in.space()) return new Result(0, "space", "body/nest clearance blocked", Map.of());
    if (context != Context.ADULT && !in.stableSupport())
      return new Result(
          0, "support", "chick/hatching/settlement requires stable dry support", Map.of());
    var factors = new LinkedHashMap<String, Double>();
    factors.put(
        "temperature",
        EnvironmentalNiche.of("GULL").temperature(in.temperature(), genes.plasticity()));
    factors.put("foragingAccess", in.foragingAccess() > 0 ? unit(in.foragingAccess()) : .35);
    if (!in.dry()) factors.put("surfaceContact", Math.max(.25, 1 - in.immersedTicks() / 240.));
    factors.put("safety", 1 - unit(in.threat()));
    var result = com.taremon.anchorlib.biology.suitability.SuitabilityEngine.fromScores(factors);
    return new Result(result.score(), result.limiting(), result.hardGate(), result.factors());
  }

  public static Result evaluate(
      ShoreMorph morph, Context context, Inputs in, GeneticProfile genes) {
    var scores = new LinkedHashMap<String, Double>();
    if (!in.available)
      return new Result(0, "unavailable", "cached environment unavailable", Map.of());
    if (!Double.isFinite(in.temperature + in.moisture + in.depthLight + in.salinity + in.oxygen))
      return new Result(0, "invalid", "nonfinite environment", Map.of());
    boolean aquaticStage =
        context != Context.ADULT || morph.bivalve() || morph.guild == ShoreGuilds.GASTROPOD;
    if (in.moisture < (aquaticStage ? .7 : .35))
      return new Result(0, "moisture", "stage needs sufficient moisture", Map.of());
    if (in.oxygen <= .025) return new Result(0, "oxygen", "critical oxygen hard gate", Map.of());
    var niche = EnvironmentalNiche.of(morph.name());
    scores.put("temperature", niche.temperature(in.temperature, genes.plasticity()));
    scores.put(
        "moisture", unit((in.moisture - (aquaticStage ? .65 : .3)) / (aquaticStage ? .3 : .45)));
    double oxygenNeed = (morph == ShoreMorph.URCHIN ? .4 : .2) / genes.oxygenTolerance();
    scores.put("oxygen", unit((in.oxygen - .025) / (oxygenNeed - .025)));
    scores.put("salinity", niche.salt(in.salinity, genes.plasticity()));
    // Compatibility for callers supplying a legacy normalized depth. Runtime samples always use
    // metres.
    if (Double.isFinite(in.waterDepthMetres))
      scores.put("depth", niche.depth(in.waterDepthMetres, genes.plasticity()));
    else
      scores.put(
          Double.isFinite(in.light) ? "depth" : "depthLight",
          band(
              in.depthLight,
              switch (morph) {
                case CLAM -> .55;
                case OYSTER -> .2;
                case RAZOR_LIMPET -> .08;
                case URCHIN -> .25;
                default -> .4;
              },
              .7));
    if (Double.isFinite(in.light))
      scores.put(
          "light",
          band(
              in.light,
              switch (morph) {
                case CLAM -> .25;
                case OYSTER, RAZOR_LIMPET -> .6;
                case URCHIN -> .2;
                default -> .4;
              },
              1.0));
    long acceptable =
        switch (morph) {
          case CLAM -> SubstrateTraits.GRANULAR.bit | SubstrateTraits.MUDDY.bit;
          case MUSSEL, OYSTER, URCHIN ->
              SubstrateTraits.CONSOLIDATED.bit
                  | SubstrateTraits.ROUGH.bit
                  | SubstrateTraits.CALCAREOUS.bit
                  | SubstrateTraits.BIOGENIC.bit;
          case RAZOR_LIMPET ->
              SubstrateTraits.CONSOLIDATED.bit
                  | SubstrateTraits.ROUGH.bit
                  | SubstrateTraits.POROUS.bit;
          default -> -1L;
        };
    if (context == Context.SETTLEMENT || context == Context.ADULT && morph.bivalve())
      scores.put(
          "substrate",
          com.taremon.shores.biology.AnemoneHabitat.any(
              in.substrate, acceptable, in.coralStructure, in.anemoneStructure));
    if (context == Context.SETTLEMENT
        && (morph == ShoreMorph.OYSTER || morph == ShoreMorph.RAZOR_LIMPET)) {
      double
          firm =
              com.taremon.shores.environment.CoralSubstrate.value(
                  in.substrate, SubstrateTraits.CONSOLIDATED, in.coralStructure),
          rough =
              com.taremon.shores.environment.CoralSubstrate.any(
                  in.substrate,
                  SubstrateTraits.ROUGH.bit | SubstrateTraits.POROUS.bit,
                  in.coralStructure);
      scores.put("consolidated", firm);
      scores.put("rough/porous", rough);
      if (firm <= 0 || rough <= 0)
        return new Result(
            0,
            "substrate",
            "settlement requires consolidated rough/porous support",
            Collections.unmodifiableMap(scores));
    }
    if (in.anemoneStructure > 0
        && context != Context.LARVAL
        && (morph == ShoreMorph.HERMIT_CRAB || morph.shrimp()))
      scores.put("living refuge", .75 + .25 * unit(in.anemoneStructure));
    double food =
        morph == ShoreMorph.PRAWN
            ? com.taremon.shores.biology.LocalFeeding.foodValue(
                morph, in.phyto, in.macroalgae, in.detritus, 0, in.prey)
            : com.taremon.shores.biology.LocalFeeding.foodValue(
                morph, in.phyto, in.macroalgae, in.detritus, in.prey);
    if (morph == ShoreMorph.SEA_SLUG) {
      food =
          com.taremon.shores.biology.LocalFeeding.foodValue(
              morph, in.phyto, in.macroalgae, in.detritus, 0, in.prey);
      food += .65 * (in.coralStructure + in.anemoneStructure);
      scores.put("mimicry refuge", .75 + .25 * unit(in.anemoneStructure));
    }
    if (context == Context.LARVAL || context == Context.HATCHING) {
      food =
          morph.bivalve()
              ? in.phyto + in.detritus
              : morph == ShoreMorph.TURBAN_SNAIL || morph == ShoreMorph.HERMIT_CRAB
                  ? in.phyto + in.macroalgae
                  : in.prey;
      if (morph.guild == ShoreGuilds.GASTROPOD) food = in.detritus;
      else if (morph.shrimp()) food = in.prey + in.detritus;
      if (morph == ShoreMorph.HERMIT_CRAB) food += in.detritus;
    }
    scores.put("food", abundance(food));
    if (morph != ShoreMorph.SEA_SLUG
        && (context == Context.BABY
            || context == Context.HATCHING
            || context == Context.SETTLEMENT))
      scores.put("structuralMinerals", abundance(in.abiotic));
    var result = com.taremon.anchorlib.biology.suitability.SuitabilityEngine.fromScores(scores);
    return new Result(result.score(), result.limiting(), result.hardGate(), result.factors());
  }
}
