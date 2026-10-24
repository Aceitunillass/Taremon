package com.taremon.shores.client;

import com.taremon.anchorlib.inspection.client.InspectionTheme;
import com.taremon.anchorlib.overlay.client.OverlayInspectorControls;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class OverlaySelectionScreen extends Screen {
  private final Screen parent;
  private final OverlayInspectorControls controls =
      new OverlayInspectorControls(ShoreOverlayClient.binding());
  private int scroll, max;

  public OverlaySelectionScreen(Screen parent) {
    super(Component.literal("Spatial overlays"));
    this.parent = parent;
  }

  protected void init() {
    addRenderableWidget(InspectorScreen.boundaryButton(8, 32, width - 16, this::rebuildWidgets));
    addRenderableWidget(
        InspectionTheme.button(
            8,
            54,
            width - 16,
            "Habitat field guide " + (GuideClient.habitatEnabled ? "ON" : "OFF"),
            () -> {
              GuideClient.habitatEnabled = !GuideClient.habitatEnabled;
              rebuildWidgets();
            },
            () -> GuideClient.habitatEnabled));
    int end =
        controls.add(
            b -> {
              b.visible = b.getY() >= 76 && b.getY() + 18 <= height - 30;
              addRenderableWidget(b);
            },
            8,
            76 - scroll,
            width - 16,
            this::rebuildWidgets);
    max = Math.max(0, end + scroll - height + 30);
    addRenderableWidget(InspectionTheme.button(width - 76, height - 24, 68, "Back", this::onClose));
  }

  public boolean mouseScrolled(double x, double y, double dx, double dy) {
    scroll = Math.max(0, Math.min(max, scroll - (int) (dy * 20)));
    rebuildWidgets();
    return true;
  }

  public void renderBackground(GuiGraphics g, int x, int y, float p) {}

  public void render(GuiGraphics g, int x, int y, float p) {
    InspectionTheme.background(g, width, height, "Spatial overlays");
    super.render(g, x, y, p);
  }

  public void tick() {
    if (minecraft.level != null && minecraft.level.getGameTime() % 40 == 0)
      InspectorScreen.send("ping");
  }

  public boolean isPauseScreen() {
    return false;
  }

  public void onClose() {
    minecraft.setScreen(parent);
  }
}
