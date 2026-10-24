package com.taremon.anchorlib.ecology;

import java.util.*;

/** Loaded participants only. Mutated on registration/unload, not reconstructed each tick. */
public final class ParticipantIndex {
  private final Map<UUID, EcologicalParticipant> loaded = new LinkedHashMap<>();

  public void register(EcologicalParticipant p) {
    loaded.put(p.ecologicalId(), p);
  }

  public void remove(UUID uuid) {
    loaded.remove(uuid);
  }

  public EcologicalParticipant get(UUID uuid) {
    return loaded.get(uuid);
  }

  public Collection<EcologicalParticipant> values() {
    return loaded.values();
  }

  public void prune(UUID anchor) {
    var it = loaded.values().iterator();
    while (it.hasNext()) {
      var p = it.next();
      if (!p.ecologicallyActive() || !anchor.equals(p.anchorId())) it.remove();
    }
  }

  public int size() {
    return loaded.size();
  }
}
