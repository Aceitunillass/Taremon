package com.taremon.shores.client;

import com.google.gson.*;
import com.taremon.shores.network.InspectorNetwork;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CreatureInspectorScreen
    extends com.taremon.anchorlib.inspection.client.InspectorWorkspaceScreen {
  public static JsonObject snapshot = new JsonObject();

  public CreatureInspectorScreen() {
    super(
        true,
        () -> snapshot,
        InspectorClientData::available,
        InspectorClientData::show,
        InspectorClientData::turn,
        CreatureInspectorScreen::send);
    preview(new ShellInspectorPreview());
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
      if (mc.screen instanceof CreatureInspectorScreen) mc.setScreen(null);
      return;
    }
    snapshot = incoming;
    if (incoming.has("open") && incoming.get("open").getAsBoolean())
      mc.setScreen(new CreatureInspectorScreen());
  }
}
