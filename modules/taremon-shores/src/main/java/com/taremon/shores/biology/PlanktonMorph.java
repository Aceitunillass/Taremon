package com.taremon.shores.biology;

import com.taremon.anchorlib.identity.*;
import com.taremon.anchorlib.biology.organism.CreatureCapabilities;
import static com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.*;
import com.taremon.shores.ecology.ShoreGuilds;

/** Representation metadata for existing scalar populations, not new organisms or mass pools. */
public enum PlanktonMorph implements Morph {
  PHYTOPLANKTON(true),
  ZOOPLANKTON(false);
  private final boolean photosynthetic;
  private final CreatureCapabilities traits;

  PlanktonMorph(boolean producer) {
    photosynthetic = producer;
    traits =
        producer
            ? CreatureCapabilities.of(COLLECTIVE, FLOAT, PHOTOSYNTHETIC)
            : CreatureCapabilities.of(COLLECTIVE, FLOAT);
  }

  public String id() {
    return "taremon_shores:" + name().toLowerCase(java.util.Locale.ROOT);
  }

  public Guild guild() {
    return photosynthetic ? ShoreGuilds.PHYTOPLANKTON : ShoreGuilds.ZOOPLANKTON;
  }

  public String displayName() {
    return photosynthetic ? "Phytoplankton" : "Zooplankton";
  }

  public long capabilities() {
    return traits.bits();
  }

  public CreatureCapabilities traits() {
    return traits;
  }
}
