package com.taremon.anchorlib.environmentmodule.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.taremon.anchorlib.environmentmodule.sky.OrbitalMenu;

/** Vanilla panel/slot sprites, one orbital slot and the player's nine hotbar slots. */
public final class OrbitalScreen extends AbstractContainerScreen<OrbitalMenu> {
  private static final ResourceLocation
      PANEL = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png"),
      SLOT = ResourceLocation.withDefaultNamespace("container/slot");

  public OrbitalScreen(OrbitalMenu menu, Inventory inv, Component title) {
    super(menu, inv, Component.translatable("block.taremon_shores.local_sun"));
    imageHeight = 112;
  }

  protected void init() {
    super.init();
    addRenderableWidget(
        net.minecraft.client.gui.components.Button.builder(
                Component.literal("Origin"),
                b -> {
                  if (minecraft != null && minecraft.gameMode != null)
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
                })
            .bounds(leftPos + 8, topPos + 21, 64, 20)
            .build());
  }

  protected void renderBg(GuiGraphics g, float partial, int x, int y) {
    g.blit(PANEL, leftPos, topPos, 0, 0, 176, 17);
    for (int row = 17; row < 105; row++) g.blit(PANEL, leftPos, topPos + row, 0, 7, 176, 1);
    g.blit(PANEL, leftPos, topPos + 105, 0, 215, 176, 7);
    g.blitSprite(SLOT, leftPos + 79, topPos + 34, 18, 18);
    for (int i = 0; i < 9; i++) g.blitSprite(SLOT, leftPos + 7 + i * 18, topPos + 81, 18, 18);
  }

  protected void renderLabels(GuiGraphics g, int x, int y) {
    g.drawString(font, title, 8, 6, 0x404040, false);
    g.drawString(
        font,
        Component.literal(
            switch (menu.basinOrigin()) {
              case 1 -> "Marine basin";
              case 2 -> "Continental water";
              default -> "Auto: ocean connection";
            }),
        8,
        59,
        0x404040,
        false);
  }

  public void render(GuiGraphics g, int x, int y, float partial) {
    super.render(g, x, y, partial);
    renderTooltip(g, x, y);
  }
}
