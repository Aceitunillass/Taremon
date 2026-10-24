package com.taremon.shores.reef;

import com.taremon.anchorlib.identity.*;
import com.taremon.shores.ecology.ShoreGuilds;

public enum ReefSymbiontMorph implements Morph {
  REEF_SYMBIONT;

  public long capabilities() {
    return com.taremon.shores.biology.PlanktonMorph.PHYTOPLANKTON.capabilities();
  }

  public String id() {
    return "taremon_shores:reef_symbiont";
  }

  public Guild guild() {
    return ShoreGuilds.PHYTOPLANKTON;
  }

  public String displayName() {
    return "Reef Symbiont";
  }
}
