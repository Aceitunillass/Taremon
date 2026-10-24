package com.taremon.anchorlib.inspection.client;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Shared controls for every page in the observation workspace. */
public final class InspectionTheme {
  public static final int TEXT = 0xffdceae6, MUTED = 0xffa3bebc, GOLD = 0xffe8c991;

  public static void background(GuiGraphics g, int w, int h, String title) {
    g.fillGradient(0, 0, w, h, 0xff0d222b, 0xff18383d);
    g.fill(0, 0, w, 24, 0xff0c1c24);
    g.fill(0, 23, w, 24, 0xff79694c);
    g.drawString(Minecraft.getInstance().font, title, 9, 8, GOLD);
  }

  public static Button button(int x, int y, int w, String label, Runnable action) {
    return button(x, y, w, label, action, () -> false);
  }

  public static Button button(
      int x, int y, int w, String label, Runnable action, BooleanSupplier selected) {
    return new Button(
        x, y, Math.max(24, w), 18, Component.literal(label), b -> action.run(), s -> s.get()) {
      protected void renderWidget(GuiGraphics g, int mx, int my, float p) {
        boolean on = selected.getAsBoolean();
        var f = Minecraft.getInstance().font;
        g.fill(
            getX(),
            getY(),
            getX() + width,
            getY() + height,
            !active
                ? 0xff26373c
                : isHoveredOrFocused() ? 0xff376265 : on ? 0xff295153 : 0xff1b383f);
        g.fill(
            getX(),
            getY() + height - 1,
            getX() + width,
            getY() + height,
            on || isHoveredOrFocused() ? GOLD : 0xff456164);
        String t = f.plainSubstrByWidth(getMessage().getString(), width - 6);
        g.drawCenteredString(
            f, t, getX() + width / 2, getY() + 5, !active ? MUTED : on ? GOLD : TEXT);
      }
    };
  }

  public static Builder builder(Component label, Button.OnPress action) {
    return new Builder(label, action);
  }

  public static final class Builder {
    private final Component label;
    private final Button.OnPress action;
    private int x, y, w = 100, h = 18;

    private Builder(Component label, Button.OnPress action) {
      this.label = label;
      this.action = action;
    }

    public Builder bounds(int x, int y, int w, int h) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
      return this;
    }

    public Button build() {
      final Button[] control = {null};
      control[0] = button(x, y, w, label.getString(), () -> action.onPress(control[0]));
      control[0].setHeight(h);
      return control[0];
    }
  }
}
