package com.taremon.shores.fauna;

import com.taremon.anchorlib.identity.*;
import com.taremon.shores.ecology.ShoreGuilds;

public enum FaunaMorph implements Morph {
  SEA_STAR(ShoreGuilds.ECHINODERM, .80, .45, .40, .65, 32000, 960000, .014),
  SEA_CUCUMBER(ShoreGuilds.ECHINODERM, .90, .58, .45, .60, 36000, 1200000, .010),
  SHORE_CRAB(ShoreGuilds.CRAB, .55, .50, .30, .65, 28000, 720000, .045),
  SEAHORSE(ShoreGuilds.SYNGNATHID, .90, .58, .35, .55, 36000, 960000, .025),
  FORAGER_FISH(ShoreGuilds.FORAGER_FISH, .9, .52, .4, .65, 28000, 1120000, .035),
  HAGFISH(ShoreGuilds.HAGFISH, .9, .52, .4, .65, 36000, 1400000, .018),
  ZOOID_COPEPOD(ShoreGuilds.ZOOID, .9, .52, .4, .65, 11200, 168000, .028),
  ZOOID_OSTRACOD(ShoreGuilds.ZOOID, .9, .52, .4, .65, 14000, 224000, .013),
  ZOOID_KRILL(ShoreGuilds.ZOOID, .9, .52, .4, .65, 14000, 196000, .024),
  ZOOID_SEA_BUTTERFLY(ShoreGuilds.ZOOID, .9, .52, .4, .65, 16800, 224000, .016),
  BLUE_WHALE(ShoreGuilds.BLUE_WHALE, .9, .52, .4, .65, 56000, 2800000, .028),
  STINGRAY(ShoreGuilds.STINGRAY, .9, .52, .4, .65, 36000, 1400000, .045),
  REEF_ECHINODERM(ShoreGuilds.ECHINODERM, .85, .5, .4, .7, 28000, 1800000, .012),
  DEEP_HAGFISH(ShoreGuilds.HAGFISH, .9, .16, .8, .3, 48000, 1800000, .014),
  DEEP_SEA_CUCUMBER(ShoreGuilds.ECHINODERM, .95, .12, .9, .3, 48000, 1600000, .008);
  public final Guild guild;
  public final double moisture, temperature, depth, width, speed;
  public final long maturation, lifespan;

  FaunaMorph(Guild g, double m, double t, double d, double w, long a, long l, double s) {
    guild = g;
    moisture = m;
    temperature = t;
    depth = d;
    width = w;
    maturation = a;
    lifespan = l;
    speed = s;
  }

  public boolean pelagicForaging() {
    return switch (this) {
      case FORAGER_FISH,
              HAGFISH,
              ZOOID_COPEPOD,
              ZOOID_OSTRACOD,
              ZOOID_KRILL,
              ZOOID_SEA_BUTTERFLY,
              BLUE_WHALE,
              STINGRAY,
              DEEP_HAGFISH ->
          true;
      default -> false;
    };
  }

  public boolean deep() {
    return this == DEEP_HAGFISH || this == DEEP_SEA_CUCUMBER;
  }

  public boolean cucumber() {
    return this == SEA_CUCUMBER || this == DEEP_SEA_CUCUMBER;
  }

  public boolean hagfish() {
    return this == HAGFISH || this == DEEP_HAGFISH;
  }

  public boolean zooid() {
    return guild == ShoreGuilds.ZOOID;
  }

  public boolean freeSwimming() {
    return this == SEAHORSE || pelagicForaging();
  }

  public String key() {
    return name().toLowerCase(java.util.Locale.ROOT);
  }

  public long capabilities() {
    return com.taremon.shores.biology.CreatureProfiles.of(this).bits();
  }

  public String id() {
    return "taremon_shores:" + key();
  }

  public Guild guild() {
    return guild;
  }

  public String displayName() {
    return switch (this) {
      case SEA_STAR -> "Sea Star";
      case SEA_CUCUMBER -> "Sea Cucumber";
      case SHORE_CRAB -> "Shore Crab";
      case SEAHORSE -> "Seahorse";
      case FORAGER_FISH -> "Forager Fish";
      case HAGFISH -> "Hagfish";
      case ZOOID_COPEPOD -> "Copepod";
      case ZOOID_OSTRACOD -> "Seed Shrimp";
      case ZOOID_KRILL -> "Krill";
      case ZOOID_SEA_BUTTERFLY -> "Sea Butterfly";
      case BLUE_WHALE -> "Blue Whale";
      case STINGRAY -> "Stingray";
      case REEF_ECHINODERM -> "Reef Echinoderm";
      case DEEP_HAGFISH -> "Deep Hagfish";
      case DEEP_SEA_CUCUMBER -> "Deep-sea Cucumber";
    };
  }
}
