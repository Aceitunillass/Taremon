package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.identity.Guild;
import static com.taremon.shores.ecology.ShoreGuilds.*;

public enum ShoreMorph implements com.taremon.anchorlib.identity.Morph {
  CLAM(ShoreGuilds.BIVALVE, "bivalve_body", "clam_shell", 2),
  MUSSEL(ShoreGuilds.BIVALVE, "bivalve_body", "mussel_shell", 1),
  OYSTER(ShoreGuilds.BIVALVE, "oyster_body", "oyster_shell", 4),
  URCHIN(ShoreGuilds.BIVALVE, "urchin_body", "sea_urchin", 3),
  RAZOR_LIMPET(ShoreGuilds.BIVALVE, "razor_limpet_body", "razor_limpet_shell", 1),
  TURBAN_SNAIL(ShoreGuilds.GASTROPOD, "turban_snail_body", "turban_snail_shell", 0),
  MUREX(ShoreGuilds.GASTROPOD, "soft_gastropod_body", "murex_shell", 0),
  HERMIT_CRAB(ShoreGuilds.HERMIT_CRAB, "hermit_crab_body", "", 0),
  CHONKY_SHRIMP(ShoreGuilds.CHONKY_SHRIMP, "chonky_shrimp", "", 0),
  SEA_SLUG(ShoreGuilds.GASTROPOD, "sea_slug_body", "", 0),
  MANTIS_SHRIMP(ShoreGuilds.CHONKY_SHRIMP, "mantis_shrimp", "", 0),
  PRAWN(ShoreGuilds.CHONKY_SHRIMP, "prawn", "", 0),
  CRAYFISH(ShoreGuilds.CHONKY_SHRIMP, "crayfish", "", 0);
  public final Guild guild;
  public final String model, shell;
  public final int food;

  ShoreMorph(Guild g, String model, String shell, int food) {
    this.guild = g;
    this.model = model;
    this.shell = shell;
    this.food = food;
  }

  public long capabilities() {
    return com.taremon.shores.biology.CreatureProfiles.of(this).bits();
  }

  public String id() {
    return "taremon_shores:" + name().toLowerCase(java.util.Locale.ROOT);
  }

  public Guild guild() {
    return guild;
  }

  public String displayName() {
    return switch (this) {
      case TURBAN_SNAIL -> "Sea Snail";
      case SEA_SLUG -> "Sea Slug";
      case HERMIT_CRAB -> "Hermit";
      case CHONKY_SHRIMP -> "Chonky";
      default ->
          name().charAt(0)
              + name().substring(1).toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
    };
  }

  public boolean shrimp() {
    return guild == ShoreGuilds.CHONKY_SHRIMP;
  }

  public boolean predatoryShrimp() {
    return this == CHONKY_SHRIMP || this == MANTIS_SHRIMP || this == CRAYFISH;
  }

  public boolean territorialShrimp() {
    return this == CHONKY_SHRIMP || this == MANTIS_SHRIMP;
  }

  public boolean sameBreedingMorph(ShoreMorph other) {
    return guild == other.guild && (!shrimp() || this == other);
  }

  public boolean dispersiveLarva() {
    return this != CRAYFISH;
  }

  public boolean bivalve() {
    return guild == ShoreGuilds.BIVALVE;
  }

  public boolean muricid() {
    return this == MUREX;
  }

  public static ShoreMorph fromSaved(String name) {
    return name.equals("MOLLUSK") ? TURBAN_SNAIL : valueOf(name);
  }

  public int drillTicks() {
    return this == MUSSEL ? 140 : this == CLAM ? 200 : 400;
  }

  @Deprecated
  public String substrate() {
    return switch (this) {
      case CLAM -> "clam_burrow_substrates";
      case MUSSEL -> "mussel_attachment_substrates";
      case OYSTER -> "oyster_attachment_substrates";
      case RAZOR_LIMPET -> "razor_limpet_attachment_substrates";
      default -> "urchin_settlement_substrates";
    };
  }
}
