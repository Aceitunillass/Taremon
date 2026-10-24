package com.taremon.anchorlib.biology.inspection;

import com.taremon.anchorlib.inspection.workspace.*;
import java.util.*;

/** Biological condition transition taxonomy; no per-meal or ordinary action logging. */
public final class BiologicalHistory {
  public enum DeathCause {
    HYPOXIA,
    STARVATION,
    PREDATION,
    TRAUMA,
    VENOM,
    ENVIRONMENTAL_FAILURE,
    UNKNOWN
  }

  public static void condition(
      ObservationStore store, UUID id, long tick, String name, int stage, int x, int y, int z) {
    String old = store.previous(id, name, Integer.toString(stage));
    int before = old == null ? 0 : Integer.parseInt(old);
    if (before == stage) return;
    String type = name + (stage == 0 ? "_RECOVERED" : stage == 2 ? "_SEVERE" : "_STARTED");
    store.event(
        new HistoryLog.Event(tick, type, id, store.subjects.label(id), "", stage, false, x, y, z),
        stage > 0);
  }

  private BiologicalHistory() {}
}
