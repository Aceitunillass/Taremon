package com.taremon.shores.client;

import com.taremon.shores.entity.ModularBody;
import net.minecraft.client.multiplayer.ClientLevel;
import java.util.*;

/** Derived client-only render lookup. Rebuilt on tick or attachment/entity metadata change, never ecological state. */
final class AttachedColonyRenderIndex {
  private static ClientLevel level;
  private static long tick = Long.MIN_VALUE, revision = Long.MIN_VALUE;
  private static boolean dirty = true;
  private static final Map<Integer, List<ModularBody>> hosts = new HashMap<>();

  /** An entity entered or left the client level. Neither event changes ecological state. */
  static void entityJoined(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
    if (event.getLevel() instanceof ClientLevel) dirty = true;
  }

  static void entityLeft(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
    if (event.getLevel() instanceof ClientLevel) dirty = true;
  }

  static void clear() {
    level = null;
    tick = revision = Long.MIN_VALUE;
    dirty = true;
    hosts.clear();
  }

  static List<ModularBody> get(ClientLevel current, int host) {
    long next = ModularBody.clientAttachmentRevision();
    // Attachment metadata changes synchronously increment the revision. Entity events
    // invalidate membership. A rare safety scan covers loaders that bypass those events.
    if (current != level || dirty || revision != next
        || current.getGameTime() < tick || current.getGameTime() - tick >= 200) {
      level = current;
      tick = current.getGameTime();
      revision = next;
      dirty = false;
      hosts.clear();
      for (var e : current.entitiesForRendering())
        if (e instanceof ModularBody c && !c.isRemoved() && c.hosted() && c.hostEntityId() >= 0)
          hosts.computeIfAbsent(c.hostEntityId(), k -> new ArrayList<>()).add(c);
      hosts.replaceAll((k, v) -> List.copyOf(v));
    }
    return hosts.getOrDefault(host, List.of());
  }

  private AttachedColonyRenderIndex() {}
}
