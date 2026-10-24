package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.identity.*;

public final class ShoreGuilds {
  public static final EcologyRegistry REGISTRY = new EcologyRegistry();
  public static final Guild BIVALVE = REGISTRY.registerGuild("taremon_shores:bivalve"),
      GASTROPOD = REGISTRY.registerGuild("taremon_shores:gastropod"),
      HERMIT_CRAB = REGISTRY.registerGuild("taremon_shores:hermit_crab"),
      CHONKY_SHRIMP = REGISTRY.registerGuild("taremon_shores:chonky_shrimp"),
      SPONGE = REGISTRY.registerGuild("taremon_shores:sponge"),
      GULL = REGISTRY.registerGuild("taremon_shores:gull");
  public static final Guild FORAGER_FISH = REGISTRY.registerGuild("taremon_shores:forager_fish"),
      HAGFISH = REGISTRY.registerGuild("taremon_shores:hagfish"),
      ZOOID = REGISTRY.registerGuild("taremon_shores:zooid"),
      BLUE_WHALE = REGISTRY.registerGuild("taremon_shores:blue_whale"),
      STINGRAY = REGISTRY.registerGuild("taremon_shores:stingray");
  public static final Guild PHYTOPLANKTON = REGISTRY.registerGuild("taremon_shores:phytoplankton");
  public static final Guild MACROALGAE = REGISTRY.registerGuild("taremon_shores:macroalgae"),
      CORAL = REGISTRY.registerGuild("taremon_shores:coral"),
      ZOOPLANKTON = REGISTRY.registerGuild("taremon_shores:zooplankton");
  public static final com.taremon.anchorlib.identity.Morph CORAL_MORPH =
      new com.taremon.anchorlib.identity.Morph() {
        public String id() {
          return "taremon_shores:branching_coral_prototype";
        }

        public Guild guild() {
          return CORAL;
        }

        public String displayName() {
          return "Branching coral";
        }

        public long capabilities() {
          return com.taremon.shores.biology.SessileOrganism.coralCapabilities().bits();
        }
      };
  public static final Guild CNIDARIAN = REGISTRY.registerGuild("taremon_shores:cnidarian");
  public static final Morph GULL_MORPH =
      new Morph() {
        public String id() {
          return "taremon_shores:gull";
        }

        public long capabilities() {
          return com.taremon.shores.biology.CreatureProfiles.of(this).bits();
        }

        public Guild guild() {
          return GULL;
        }

        public String displayName() {
          return "Gull";
        }
      };
  public static final Morph BORING_SPONGE =
      new Morph() {
        public String id() {
          return "taremon_shores:boring_sponge";
        }

        public long capabilities() {
          return com.taremon.shores.biology.CreatureProfiles.of(this).bits();
        }

        public Guild guild() {
          return SPONGE;
        }

        public String displayName() {
          return "Boring Sponge";
        }
      };
  public static final Guild CRAB = HERMIT_CRAB,
      ECHINODERM = REGISTRY.registerGuild("taremon_shores:echinoderm"),
      SYNGNATHID = REGISTRY.registerGuild("taremon_shores:syngnathid");
  private static final Guild[] MARINE = {
    BIVALVE, GASTROPOD, HERMIT_CRAB, CHONKY_SHRIMP, ECHINODERM, SYNGNATHID
  };

  public static Guild[] values() {
    return MARINE;
  } // Existing population/decline policy excludes colonies.

  private static boolean bootstrapped;

  public static synchronized void bootstrap() {
    if (bootstrapped) return;
    bootstrapped = true;
    for (ShoreMorph m : ShoreMorph.values()) REGISTRY.registerMorph(m);
    REGISTRY.registerMorph(BORING_SPONGE);
    REGISTRY.registerMorph(GULL_MORPH);
    for (var m : CnidarianMorph.values()) REGISTRY.registerMorph(m);
    for (var m : com.taremon.shores.fauna.FaunaMorph.values()) REGISTRY.registerMorph(m);
    REGISTRY.registerMorph(com.taremon.shores.reef.ReefSymbiontMorph.REEF_SYMBIONT);
    for (var m : com.taremon.shores.biology.AlgalMorph.values()) REGISTRY.registerMorph(m);
    for (var m : com.taremon.shores.biology.PlanktonMorph.values()) REGISTRY.registerMorph(m);
    REGISTRY.registerMorph(CORAL_MORPH);
    REGISTRY.freeze();
  }

  private ShoreGuilds() {}
}
