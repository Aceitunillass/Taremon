package com.taremon.anchorlib.identity;

import java.util.*;

/** Registered capabilities use primitive masks in hot paths. Masks are setup-local, not persisted numbers. */
public final class EcologicalCapability {
  private static final Map<String, EcologicalCapability> REGISTRY = new LinkedHashMap<>();
  public static final EcologicalCapability INFLUENCEABLE = register("anchorlib:influenceable"),
      SOCIAL = register("anchorlib:social");
  private final String id;
  private final long mask;

  private EcologicalCapability(String id, long mask) {
    this.id = id;
    this.mask = mask;
  }

  public String id() {
    return id;
  }

  public long mask() {
    return mask;
  }

  public static synchronized EcologicalCapability register(String id) {
    EcologyRegistry.validateId(id);
    var old = REGISTRY.get(id);
    if (old != null) return old;
    if (REGISTRY.size() >= 64) throw new IllegalStateException("Capability mask exhausted");
    var flag = new EcologicalCapability(id, 1L << REGISTRY.size());
    REGISTRY.put(id, flag);
    return flag;
  }
}
