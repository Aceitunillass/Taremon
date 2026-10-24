package com.taremon.anchorlib.attachment;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Physical relation only, distinct from ownership, feeding, reproduction and infection. */
public final class AttachmentState {
  public enum Mode {
    DETACHED,
    ENTITY,
    SUBSTRATE
  }

  private Mode mode = Mode.DETACHED;
  private UUID target;
  private long substrate;
  private double dx, dy, dz;

  public Mode mode() {
    return mode;
  }

  public UUID target() {
    return target;
  }

  public long substrate() {
    return substrate;
  }

  public double dx() {
    return dx;
  }

  public double dy() {
    return dy;
  }

  public double dz() {
    return dz;
  }

  public void attach(UUID target, double x, double y, double z) {
    if (target == null) throw new IllegalArgumentException("null target");
    this.mode = Mode.ENTITY;
    this.target = target;
    dx = x;
    dy = y;
    dz = z;
  }

  public void substrate(long packed) {
    mode = Mode.SUBSTRATE;
    target = null;
    substrate = packed;
    dx = dy = dz = 0;
  }

  public void detach() {
    mode = Mode.DETACHED;
    target = null;
    dx = dy = dz = 0;
  }

  public void save(CompoundTag tag) {
    var t = new CompoundTag();
    t.putString("Mode", mode.name());
    if (target != null) t.putUUID("Target", target);
    t.putLong("Substrate", substrate);
    t.putDouble("X", dx);
    t.putDouble("Y", dy);
    t.putDouble("Z", dz);
    tag.put("Attachment", t);
  }

  public void load(CompoundTag tag) {
    detach();
    if (!tag.contains("Attachment")) return;
    var t = tag.getCompound("Attachment");
    try {
      mode = Mode.valueOf(t.getString("Mode"));
    } catch (IllegalArgumentException e) {
      return;
    }
    if (mode == Mode.ENTITY) {
      if (!t.hasUUID("Target")) {
        detach();
        return;
      }
      attach(t.getUUID("Target"), t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z"));
    } else if (mode == Mode.SUBSTRATE) substrate(t.getLong("Substrate"));
  }
}
