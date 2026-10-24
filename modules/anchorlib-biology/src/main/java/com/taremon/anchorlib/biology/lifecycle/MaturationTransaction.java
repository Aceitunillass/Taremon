package com.taremon.anchorlib.biology.lifecycle;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** A physical attachment must resolve and detach before lifecycle commits. Never manufactures it. */
public final class MaturationTransaction {
  public interface Attachment {
    UUID identity();

    boolean resolved();

    boolean owned();

    void detach();
  }

  private UUID abandoned;
  private boolean committed;

  public boolean committed() {
    return committed;
  }

  public UUID abandoned() {
    return abandoned;
  }

  public boolean prepare(Attachment attachment, boolean alive) {
    if (!alive || committed) return false;
    if (attachment != null) {
      if (!attachment.resolved()) return false;
      UUID identity = attachment.identity();
      if (attachment.owned()) attachment.detach();
      if (attachment.owned()) return false;
      abandoned = identity;
    }
    committed = true;
    return true;
  }

  public void save(CompoundTag t) {
    var data = new CompoundTag();
    data.putInt("Version", 1);
    data.putBoolean("Committed", committed);
    if (abandoned != null) data.putUUID("AbandonedShell", abandoned);
    t.put("MaturationTransaction", data);
  }

  public void load(CompoundTag t) {
    var data = t.getCompound("MaturationTransaction");
    committed = data.getBoolean("Committed");
    abandoned = data.hasUUID("AbandonedShell") ? data.getUUID("AbandonedShell") : null;
  }
}
