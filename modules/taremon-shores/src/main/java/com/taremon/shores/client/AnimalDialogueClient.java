package com.taremon.shores.client;

import com.taremon.shores.audio.*;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import java.util.*;

/** Small rolling caption feed, independent of chat history and simulation state. */
@EventBusSubscriber(modid = "taremon_shores", value = Dist.CLIENT)
public final class AnimalDialogueClient {
  public static final net.minecraft.client.KeyMapping TOGGLE =
      new net.minecraft.client.KeyMapping(
          "key.taremon_shores.animal_subtitles",
          com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM,
          org.lwjgl.glfw.GLFW.GLFW_KEY_K,
          "key.categories.taremon_shores");

  private static final class Line {
    final String text;
    final long when;
    int width = -1;
    java.util.List<net.minecraft.util.FormattedCharSequence> wrapped = java.util.List.of();

    Line(String text, long when) {
      this.text = text;
      this.when = when;
    }

    long when() {
      return when;
    }

    java.util.List<net.minecraft.util.FormattedCharSequence> wrap(
        net.minecraft.client.gui.Font font, int available) {
      if (width != available) {
        width = available;
        wrapped = font.split(net.minecraft.network.chat.Component.literal(text), available);
      }
      return wrapped;
    }
  }

  private static final ArrayDeque<Line> lines = new ArrayDeque<>();
  private static Object world;

  private static void reset() {
    var mc = Minecraft.getInstance();
    if (world != mc.level) {
      world = mc.level;
      lines.clear();
    }
  }

  public static void add(String label, String message) {
    add(label, AnimalCaptions.sound(message));
  }

  public static void add(String label, AnimalCaptions.Caption caption) {
    reset();
    if (!ShoreAudioConfig.animalDialogue()) return;
    while (lines.size() >= 8) lines.removeFirst();
    lines.addLast(new Line(caption.line(label), net.minecraft.Util.getMillis()));
  }

  public static void receive(AnimalSpeechNetwork.Speech p) {
    reset();
    var mc = Minecraft.getInstance();
    if (mc.level == null
        || mc.player == null
        || !mc.level.dimension().location().toString().equals(p.dimension())
        || Math.abs(mc.level.getGameTime() - p.issued()) > 40
        || mc.player.distanceToSqr(p.x(), p.y(), p.z()) > p.radius() * p.radius()) return;
    var source = mc.level.getEntity(p.entity());
    if (source == null || !source.isAlive() || !source.getUUID().equals(p.source())) return;
    add(p.label(), p.message());
  }

  @SubscribeEvent
  public static void tick(ClientTickEvent.Post ignored) {
    reset();
    var mc = Minecraft.getInstance();
    while (TOGGLE.consumeClick())
      if (mc.player != null && ShoreAudioConfig.SPEC.isLoaded()) {
        boolean enabled = !ShoreAudioConfig.animalDialogue();
        ShoreAudioConfig.ANIMAL_DIALOGUE.set(enabled);
        ShoreAudioConfig.SPEC.save();
        mc.player.displayClientMessage(
            net.minecraft.network.chat.Component.literal(
                "Animal subtitles: " + (enabled ? "ON" : "OFF")),
            true);
      }
    if (!ShoreAudioConfig.animalDialogue()) lines.clear();
    long now = net.minecraft.Util.getMillis();
    while (!lines.isEmpty() && now - lines.peekFirst().when() > 14000) lines.removeFirst();
  }

  @SubscribeEvent
  public static void hud(RenderGuiEvent.Post event) {
    var mc = Minecraft.getInstance();
    if (mc.level == null
        || mc.player == null
        || mc.options.hideGui
        || !ShoreAudioConfig.animalDialogue()
        || mc.getDebugOverlay().showDebugScreen()) return;
    var gui = event.getGuiGraphics();
    int width = Math.min(260, gui.guiWidth() / 2 - 12), x = gui.guiWidth() - width - 8, y = 36;
    for (var line : lines) {
      var wrapped = line.wrap(mc.font, width - 8);
      int h = wrapped.size() * 10 + 4;
      gui.fill(x, y, x + width, y + h, 0x9c101820);
      for (var text : wrapped) {
        gui.drawString(mc.font, text, x + 4, y + 2, 0xffd0f3ef, false);
        y += 10;
      }
      y += 4;
    }
  }

  private AnimalDialogueClient() {}
}
