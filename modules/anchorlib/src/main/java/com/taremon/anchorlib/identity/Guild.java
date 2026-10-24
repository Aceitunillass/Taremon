package com.taremon.anchorlib.identity;

import java.util.*;

/** A world/gameplay lineage. No assumed taxonomy, habitat or population limits. */
public record Guild(String id) {
  public Guild {
    EcologyRegistry.validateId(id);
  }

  public String name() {
    return id.substring(id.indexOf(':') + 1).toUpperCase(Locale.ROOT);
  }

  @Override
  public String toString() {
    return name();
  }
}
