package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Physical ownership is granted only after the final entry, never on discovery/partial entry. */
public final class ShellInspection {
  public enum Phase {
    APPROACH,
    TOUCH,
    MANIPULATE,
    CIRCLE,
    PARTIAL_ENTRY,
    EXIT,
    EVALUATE,
    ENTER
  }

  public UUID candidate, rejected;
  public long started, rejectUntil;
  public Phase phase = Phase.APPROACH;

  public void begin(UUID id, long now) {
    candidate = id;
    phase = Phase.APPROACH;
    started = now;
  }

  public void advance(long now) {
    phase = Phase.values()[Math.min(Phase.values().length - 1, phase.ordinal() + 1)];
    started = now;
  }

  public void reject(long now) {
    rejected = candidate;
    rejectUntil = now + 600;
    candidate = null;
    phase = Phase.APPROACH;
  }

  public void save(CompoundTag tag) {
    var t = new CompoundTag();
    if (candidate != null) t.putUUID("Candidate", candidate);
    if (rejected != null) t.putUUID("Rejected", rejected);
    t.putString("Phase", phase.name());
    t.putLong("Started", started);
    t.putLong("RejectUntil", rejectUntil);
    tag.put("ShellInspection", t);
  }

  public void load(CompoundTag tag) {
    var t = tag.getCompound("ShellInspection");
    candidate = t.hasUUID("Candidate") ? t.getUUID("Candidate") : null;
    rejected = t.hasUUID("Rejected") ? t.getUUID("Rejected") : null;
    try {
      phase = Phase.valueOf(t.getString("Phase"));
    } catch (IllegalArgumentException ex) {
      phase = Phase.APPROACH;
    }
    started = t.getLong("Started");
    rejectUntil = t.getLong("RejectUntil");
  }
}
