package com.taremon.shores.client;

import com.google.gson.*;
import com.taremon.shores.network.InspectorNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;

public final class InspectorScreen
    extends com.taremon.anchorlib.inspection.client.InspectorWorkspaceScreen {
  public static JsonObject snapshot = new JsonObject();
  public static boolean overlay;

  public InspectorScreen() {
    super(
        false,
        () -> snapshot,
        InspectorClientData::available,
        InspectorClientData::show,
        InspectorClientData::turn,
        InspectorScreen::send);
  }

  public static net.minecraft.client.gui.components.Button boundaryButton(
      int x, int y, int width, Runnable refresh) {
    return com.taremon.anchorlib.inspection.client.InspectionTheme.button(
        x,
        y,
        width,
        "Anchor boundary " + (overlay ? "ON" : "OFF"),
        () -> {
          overlay = !overlay;
          refresh.run();
        },
        () -> overlay);
  }

  @Override
  protected void init() {
    super.init();
    if (section().equals("overview")) {
      addRenderableWidget(boundaryButton(8, height - 45, 150, this::rebuildWidgets));
      addRenderableWidget(
          com.taremon.anchorlib.inspection.client.InspectionTheme.button(
              width - 150,
              height - 45,
              140,
              "Spatial overlays",
              () -> minecraft.setScreen(new OverlaySelectionScreen(this))));
    }
  }

  public static void send(String action) {
    var o = new JsonObject();
    o.addProperty("action", action);
    send(o);
  }

  private static void send(JsonObject o) {
    if (o.has("action") && o.get("action").getAsString().equals("view"))
      InspectorClientData.invalidateView();
    PacketDistributor.sendToServer(new InspectorNetwork.Request(o.toString()));
  }

  public static void receive(String json) {
    var incoming = JsonParser.parseString(json).getAsJsonObject();
    var mc = Minecraft.getInstance();
    if (incoming.has("removed")) {
      snapshot = new JsonObject();
      if (mc.screen instanceof InspectorScreen) mc.setScreen(null);
      return;
    }
    if (incoming.has("anchorUuid")
        && snapshot.has("anchorUuid")
        && !incoming.get("anchorUuid").equals(snapshot.get("anchorUuid")))
      VolumeOverlayRenderer.clear();
    snapshot = incoming;
    ShoreOverlayClient.sync();
    if (incoming.has("open") && incoming.get("open").getAsBoolean())
      mc.setScreen(new InspectorScreen());
  }
}
