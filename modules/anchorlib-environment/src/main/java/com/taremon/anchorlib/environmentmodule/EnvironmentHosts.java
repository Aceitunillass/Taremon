package com.taremon.anchorlib.environmentmodule;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;

/** Content integrations provide their existing Anchors; no parallel Anchor registry. */
public final class EnvironmentHosts {
  public interface Provider {
    Collection<? extends EnvironmentAnchor> anchors(ServerLevel level);

    default void rebuild(ServerLevel l, EnvironmentAnchor a) {}

    default void changed(ServerLevel l, BlockPos p) {}

    default void chunk(ServerLevel l, int x, int z) {}

    default void removed(ServerLevel l, UUID id) {}

    default void unloaded(ServerLevel l) {}

    default void invalidate() {}

    default void clear() {}
  }

  private static Provider provider = l -> List.of();

  public static void install(Provider p) {
    provider = Objects.requireNonNull(p);
  }

  public static Collection<? extends EnvironmentAnchor> anchors(ServerLevel l) {
    return provider.anchors(l);
  }

  public static Provider provider() {
    return provider;
  }
}
