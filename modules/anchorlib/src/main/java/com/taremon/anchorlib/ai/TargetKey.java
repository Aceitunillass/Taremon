package com.taremon.anchorlib.ai;

import java.util.*;
import net.minecraft.core.BlockPos;

/** Stable identities contain no live world/entity references. */
public sealed interface TargetKey
    permits TargetKey.NoTarget,
        TargetKey.EntityTarget,
        TargetKey.BlockTarget,
        TargetKey.CellTarget,
        TargetKey.SemanticTarget {
  String encoded();

  record NoTarget() implements TargetKey {
    public String encoded() {
      return "";
    }
  }

  record EntityTarget(UUID id) implements TargetKey {
    public EntityTarget {
      Objects.requireNonNull(id);
    }

    public String encoded() {
      return id.toString();
    }
  }

  record BlockTarget(long position) implements TargetKey {
    public BlockTarget(BlockPos p) {
      this(p.asLong());
    }

    public String encoded() {
      return "block:" + position;
    }
  }

  record CellTarget(long id) implements TargetKey {
    public String encoded() {
      return "cell:" + id;
    }
  }

  record SemanticTarget(String id) implements TargetKey {
    public SemanticTarget {
      Objects.requireNonNull(id);
    }

    public String encoded() {
      return id;
    }
  }

  static TargetKey parse(String value) {
    if (value == null || value.isEmpty()) return new NoTarget();
    try {
      if (value.startsWith("block:")) return new BlockTarget(Long.parseLong(value.substring(6)));
      if (value.startsWith("cell:")) return new CellTarget(Long.parseLong(value.substring(5)));
      return new EntityTarget(UUID.fromString(value));
    } catch (IllegalArgumentException e) {
      return new SemanticTarget(value);
    }
  }
}
