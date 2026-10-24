package com.taremon.shores.client;

import com.taremon.anchorlib.overlay.client.*;
import com.taremon.anchorlib.overlay.*;
import com.taremon.shores.overlay.ShoreOverlays;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.UUID;

/** Only the consumer's item/Inspector/anchor integration; mechanics live in AnchorLib. */
public final class ShoreOverlayClient {
  private static final OverlayClientBinding BINDING =
      new OverlayClientBinding(
          ShoreOverlays.REGISTRY,
          OverlayLensState::holdingInspector,
          mc -> mc.screen instanceof InspectorScreen || mc.screen instanceof OverlaySelectionScreen,
          ShoreOverlayClient::anchor,
          () ->
              InspectorScreen.snapshot.has("id")
                  ? InspectorScreen.snapshot.get("id").getAsString()
                  : "Anchor",
          () -> InspectorScreen.send("ping"),
          selection -> PacketDistributor.sendToServer(new OverlayNetwork.Select(selection)));

  private ShoreOverlayClient() {}

  private static UUID anchor() {
    try {
      return InspectorScreen.snapshot.has("anchorUuid")
          ? UUID.fromString(InspectorScreen.snapshot.get("anchorUuid").getAsString())
          : null;
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  public static OverlayClientBinding binding() {
    return BINDING;
  }

  public static String metric() {
    return BINDING.cache().selection().metric();
  }

  public static void install() {
    SpatialOverlayClient.install(BINDING);
  }

  public static void sync() {
    BINDING.syncContext(Minecraft.getInstance());
  }
}
