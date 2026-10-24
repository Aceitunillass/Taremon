package com.taremon.anchorlib.ecology;

import com.taremon.anchorlib.environment.*;
import net.minecraft.nbt.CompoundTag;

/** Persistence and wire adapter; spatial indexing stays independent of Minecraft. */
public final class AnchorGeometryCodec {
  public static void write(AnchorGeometry g, net.minecraft.network.FriendlyByteBuf b) {
    b.writeByte(g.shape().ordinal());
    b.writeByte(g.halfExtentCells());
  }

  public static AnchorGeometry read(net.minecraft.network.FriendlyByteBuf b) {
    int shape = b.readUnsignedByte(), half = b.readUnsignedByte();
    if (shape >= AnchorShape.values().length)
      throw new IllegalArgumentException("Invalid geometry shape");
    return new AnchorGeometry(AnchorShape.values()[shape], 3, half);
  }

  public static CompoundTag save(AnchorGeometry g) {
    var t = new CompoundTag();
    t.putInt("Version", 1);
    t.putString("Shape", g.shape().name());
    t.putInt("CellSize", g.cellSize());
    t.putInt("HalfExtentCells", g.halfExtentCells());
    return t;
  }

  public static AnchorGeometry load(CompoundTag t) {
    if (t.isEmpty()) return AnchorGeometry.LEGACY;
    if (t.getInt("Version") != 1) throw new IllegalArgumentException("Unknown geometry version");
    return new AnchorGeometry(
        AnchorShape.valueOf(t.getString("Shape")),
        t.getInt("CellSize"),
        t.getInt("HalfExtentCells"));
  }

  private AnchorGeometryCodec() {}
}
