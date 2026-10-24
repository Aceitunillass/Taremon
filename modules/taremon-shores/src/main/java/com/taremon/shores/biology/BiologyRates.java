package com.taremon.shores.biology;

import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import java.util.*;

/** Rates are per simulation tick; quantities are abstract conserved mass units. */
public final class BiologyRates {
  public static final int SCAN_BUDGET = 8,
      UPDATE_BUDGET = 64,
      MAX_INDIVIDUALS_PER_CELL = 8,
      MAX_INDIVIDUALS = 1024;
  public static final Map<String, Double> DEFAULTS =
      Map.ofEntries(
          Map.entry("zoo_crowding_mass", 1.0),
          Map.entry("zoo_detritus_half_sat", 2.0),
          Map.entry("zoo_phyto_half_sat", 12.0),
          Map.entry("passive_dispersion", 0.003),
          Map.entry("initial_detritus", 8.0),
          Map.entry("initial_abiotic", 40.0),
          Map.entry("anemone_zoo_capture_per_polyp", .00008),
          Map.entry("jelly_polyp_zoo_capture", .00005),
          Map.entry("jelly_medusa_zoo_capture", .00018),
          Map.entry("cnidarian_bud_mass", .08),
          Map.entry("cnidarian_planula_mass", .08),
          Map.entry("egg_development_ticks", 6000.0),
          Map.entry("propagule_mass", 0.5),
          Map.entry("macroalgae_propagule_mass", .125),
          Map.entry("macroalgae_reproduction_period", 2400.0),
          Map.entry("macroalgae_maturity_period", 2800.0),
          Map.entry("macroalgae_reproduction_min_health", .55),
          Map.entry("macroalgae_reproduction_min_energy", .35),
          Map.entry("macroalgae_reproduction_min_happiness", .25),
          Map.entry("macroalgae_nutrient_half_sat", 10.0),
          Map.entry("propagule_period", 6000.0),
          Map.entry("propagule_lifespan", 2400.0),
          Map.entry("propagule_delay", 160.0),
          Map.entry("propagule_speed", 0.008),
          Map.entry("algae_temperature_min", 0.05),
          Map.entry("algae_temperature_max", 0.95),
          Map.entry("algae_salinity_min", 0.02),
          Map.entry("algae_salinity_max", 0.98),
          Map.entry("algae_oxygen_min", 0.08),
          Map.entry("coral_temperature_min", 0.2),
          Map.entry("coral_temperature_max", 0.9),
          Map.entry("coral_salinity_min", 0.2),
          Map.entry("coral_salinity_max", 0.95),
          Map.entry("coral_oxygen_min", 0.2),
          Map.entry("animal_detritus_fraction", 0.35),
          Map.entry("animal_abiotic_fraction", 0.45),
          Map.entry("animal_respiration", 1e-05),
          Map.entry("animal_ingestion_scale", 0.1),
          Map.entry("animal_death_mass_per_hp", .5),
          Map.entry("remineralization", 0.00015),
          Map.entry("initial_oxygen", 0.85),
          Map.entry("oxygen_reaeration", 0.0005),
          Map.entry("oxygen_exchange", .0004),
          Map.entry("photosynthetic_oxygen", 0.20),
          Map.entry("respiratory_oxygen", .05),
          Map.entry("producer_respiration", 2e-05),
          Map.entry("zoo_respiration", 2.25e-05),
          Map.entry("zoo_detritus_grazing", 0.0006),
          Map.entry("phyto_growth", 0.008),
          Map.entry("phyto_mortality", 1.5e-05),
          Map.entry("zoo_grazing", 0.003),
          Map.entry("zoo_mortality", 2e-05),
          Map.entry("sessile_growth", .00012),
          Map.entry("macroalgae_growth", 0.0001),
          Map.entry("salt_source_dissolution", .003),
          Map.entry("macroalgae_stress_damage", 0.000008),
          Map.entry("coral_growth", 6e-05),
          Map.entry("phyto_abiotic_cost_per_biomass", 1.0),
          Map.entry("macroalgae_abiotic_cost_per_biomass", 0.15),
          Map.entry("coral_abiotic_cost_per_biomass", 0.25),
          Map.entry("coral_temperature_optimal_min", 0.35),
          Map.entry("coral_temperature_optimal_max", 0.7),
          Map.entry("coral_symbiont_stress_rate", 2e-05),
          Map.entry("coral_symbiont_recovery_rate", 1.5e-05),
          Map.entry("tissue_loss", .000005),
          Map.entry("visual_relaxation", .002),
          Map.entry("salinity_relaxation", .003),
          Map.entry("resource_scale", 20.0),
          Map.entry("spawn_phytoplankton", 20.0),
          Map.entry("spawn_zooplankton", 8.0),
          Map.entry("spawn_detritus", 20.0),
          Map.entry("spawn_abiotic", 20.0),
          Map.entry("sponge_death_mass_per_stage", 1.0),
          Map.entry("plankton_hunger", 2e-05),
          Map.entry("plankton_activity_cost", 3e-05),
          Map.entry("plankton_rest_recovery", 0.00045),
          Map.entry("plankton_move_cost", 0.25),
          Map.entry("plankton_starvation", 0.0001),
          Map.entry("plankton_recovery", 0.0001),
          Map.entry("plankton_threat_decay", 0.001));

  public static int scanBudget(com.taremon.anchorlib.environment.AnchorGeometry geometry) {
    return com.taremon.anchorlib.environment.GridWorkConfig.biologyScans(geometry);
  }

  public static int updateBudget(com.taremon.anchorlib.environment.AnchorGeometry geometry) {
    return com.taremon.anchorlib.environment.GridWorkConfig.biologyUpdates(geometry);
  }

  private static volatile Map<String, Double> rates = DEFAULTS;

  private BiologyRates() {}

  public static double get(String key) {
    return rates.get(key);
  }

  public static void reload(ResourceManager manager) {
    var resource =
        manager.getResource(
            ResourceLocation.fromNamespaceAndPath(
                "taremon_shores", "environment/biology_rates.json"));
    if (resource.isEmpty()) {
      rates = DEFAULTS;
      return;
    }
    var next = new HashMap<>(DEFAULTS);
    try (var reader = resource.get().openAsReader()) {
      for (var e : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
        if (!DEFAULTS.containsKey(e.getKey()))
          throw new IllegalArgumentException("Unknown biology rate: " + e.getKey());
        double v = e.getValue().getAsDouble();
        if (!Double.isFinite(v)
            || v < 0
            || v > 100000
            || e.getKey().startsWith("macroalgae_reproduction_min_") && v > 1
            || (e.getKey().equals("resource_scale")
                    || e.getKey().equals("macroalgae_nutrient_half_sat")
                    || e.getKey().equals("macroalgae_reproduction_period")
                    || e.getKey().equals("macroalgae_maturity_period")
                    || e.getKey().endsWith("abiotic_cost_per_biomass"))
                && v == 0) throw new IllegalArgumentException("Invalid biology rate");
        next.put(e.getKey(), v);
      }
    } catch (java.io.IOException e) {
      throw new IllegalStateException(e);
    }
    rates = Map.copyOf(next);
  }
}
