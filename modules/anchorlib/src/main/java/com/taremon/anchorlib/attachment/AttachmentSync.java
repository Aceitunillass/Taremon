package com.taremon.anchorlib.attachment;

import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;

public final class AttachmentSync {
  private AttachmentSync() {}

  /** Missing/unloaded target stays unresolved, never silently destroys or replaces the relation. */
  public static boolean follow(Entity entity, AttachmentState state) {
    if (state.mode() != AttachmentState.Mode.ENTITY
        || !(entity.level() instanceof ServerLevel level)) return false;
    var target = level.getEntity(state.target());
    if (target == null || target.isRemoved()) return false;
    entity.setPos(
        target.getX() + state.dx(), target.getY() + state.dy(), target.getZ() + state.dz());
    entity.setYRot(target.getYRot());
    entity.setDeltaMovement(0, 0, 0);
    return true;
  }
}
