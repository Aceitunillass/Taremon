package com.taremon.shores.client;

import java.util.function.*;

/** MultiBufferSource may finish its shared builder when another material is requested. */
public final class ShellMaterialPasses {
  private ShellMaterialPasses() {}

  public static <T> void draw(
      boolean hasLiving, Function<Boolean, T> acquire, BiConsumer<Boolean, T> draw) {
    draw.accept(false, acquire.apply(false));
    if (hasLiving) draw.accept(true, acquire.apply(true));
  }
}
