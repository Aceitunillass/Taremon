package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.identity.*;

/** Capabilities only; identity, physiology and AI belong to the common guild cycle. */
public enum CnidarianMorph implements Morph {
  ANEMONE,
  JELLYFISH,
  BARNACLE_COLONY;

  public long capabilities() {
    return com.taremon.shores.biology.CreatureProfiles.of(this).bits();
  }

  public String id() {
    return "taremon_shores:" + name().toLowerCase(java.util.Locale.ROOT);
  }

  public Guild guild() {
    return ShoreGuilds.CNIDARIAN;
  }

  public String displayName() {
    return this == ANEMONE ? "Anemone" : this == JELLYFISH ? "Jellyfish" : "Barnacle Colony";
  }

  public double capture(boolean medusa, int polyps) {
    return com.taremon.shores.biology.BiologyRates.get(
            this == ANEMONE
                ? "anemone_zoo_capture_per_polyp"
                : medusa ? "jelly_medusa_zoo_capture" : "jelly_polyp_zoo_capture")
        * (this == ANEMONE ? polyps : 1);
  }

  public double respiratorySize(boolean medusa, int polyps) {
    return this == ANEMONE ? Math.min(.72, .12 + .06 * polyps) : medusa ? .25 : .08;
  }
}
