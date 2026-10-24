package com.taremon.anchorlib.identity;

/** A developmental or phenotypic form within a Guild, not necessarily a species. */
public interface Morph {
  String id();

  Guild guild();

  String displayName();

  default long capabilities() {
    return 0L;
  }

  default boolean has(EcologicalCapability capability) {
    return (capabilities() & capability.mask()) != 0;
  }
}
