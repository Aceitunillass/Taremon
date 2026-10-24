package com.taremon.shores.biology;

public final class BroodAttachment {
  public record Offset(double y, double z) {}

  public static Offset offset(int kind, net.minecraft.world.entity.Entity carrier) {
    if (kind == 2
        && carrier instanceof com.taremon.shores.fauna.MetabolicBody n
        && n.morph() == com.taremon.shores.fauna.FaunaMorph.SEAHORSE)
      return new Offset(3. / 16 - .002, 0);
    return kind == 2 && carrier instanceof com.taremon.shores.fauna.MetabolicBody
        ? new Offset(1. / 16 - .002, 0)
        : offset(kind);
  }

  public static Offset offset(int kind) {
    return kind == 3 ? new Offset(.06, .32) : new Offset(.02, -.28);
  }
}
