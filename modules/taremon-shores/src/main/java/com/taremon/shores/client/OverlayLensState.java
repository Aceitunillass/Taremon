package com.taremon.shores.client;

import com.taremon.shores.ShoreContent;
import net.minecraft.client.Minecraft;

/** Shores owns which item grants visual access; AnchorLib owns persistence/HUD/lifecycle. */
public final class OverlayLensState {
  private OverlayLensState() {}

  public static boolean holdingInspector(Minecraft mc) {
    return mc.player != null
        && (mc.player.getMainHandItem().is(ShoreContent.FAUNA_INSPECTOR.get())
            || mc.player.getOffhandItem().is(ShoreContent.FAUNA_INSPECTOR.get()));
  }

  public static void reassertIfActive() {
    ShoreOverlayClient.binding().reassert();
  }
}
