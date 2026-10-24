package com.taremon.shores.client;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.inspection.FieldClockItem;
import com.taremon.shores.network.InspectorNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class FieldClockClient {
  public static void properties() {
    ItemProperties.register(
        ShoreContent.FIELD_CLOCK.get(),
        ResourceLocation.withDefaultNamespace("time"),
        (stack, level, entity, seed) -> {
          var t = FieldClockItem.data(stack);
          if (!t.getBoolean("ClockReady")) return 0;
          if (level != null
              && !t.getString("ClockDimension").equals(level.dimension().location().toString()))
            return 0;
          double progress = t.getDouble("ClockProgress");
          if (level != null)
            progress +=
                Math.max(0, Math.min(40, level.getGameTime() - t.getLong("ClockWorldTick")))
                    * t.getDouble("ClockSpeed")
                    / Math.max(1, t.getInt("ClockDayLength"));
          return (float)
              com.taremon.anchorlib.environmentmodule.sky.SolarClimate.angle(
                  progress % 1, Math.max(.01, t.getDouble("ClockDayFraction")));
        });
  }

  public static void input(InputEvent.InteractionKeyMappingTriggered e) {
    var m = Minecraft.getInstance();
    if (m.screen != null || m.player == null || !e.isAttack()) return;
    if (!(m.player.getMainHandItem().getItem() instanceof FieldClockItem)
        && !(m.player.getOffhandItem().getItem() instanceof FieldClockItem)) return;
    e.setCanceled(true);
    e.setSwingHand(false);
    var o = new com.google.gson.JsonObject();
    o.addProperty("action", "field_clock_weather");
    PacketDistributor.sendToServer(new InspectorNetwork.Request(o.toString()));
  }

  private FieldClockClient() {}
}
