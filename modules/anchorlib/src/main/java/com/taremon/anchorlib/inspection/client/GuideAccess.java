package com.taremon.anchorlib.inspection.client;

import com.google.gson.JsonObject;
import java.util.function.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Optional guide adapter; Core never depends on a game's species registry. */
public final class GuideAccess {
  public static boolean available;
  public static Consumer<String> open = k -> {};
  public static Function<String, JsonObject> article = k -> new JsonObject();
  public static ResourceLocation atlas;

  public static java.util.function.DoubleSupplier preloadProgress=()->1;
  public static ResourceLocation phenotypeAtlas;
  public static void discoverySprite(GuiGraphics g,int base,int variant,int x,int y,int size,boolean known) {
    if(phenotypeAtlas==null || variant<0 || !known) { sprite(g,base,x,y,size,known); return; }
    g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(size/32f,size/32f,1);
    g.blit(phenotypeAtlas,0,0,(variant%32)*32,(variant/32)*32,32,32,1024,1024);
    g.pose().popPose();
  }

  public static void sprite(GuiGraphics g, int index, int x, int y, int size, boolean known) {
    if (atlas == null || index < 0) return;
    g.pose().pushPose();
    g.pose().translate(x, y, 0);
    g.pose().scale(size / 32f, size / 32f, 1);
    if (!known) g.setColor(0, 0, 0, 1);
    g.blit(atlas, 0, 0, (index % 16) * 32, (index / 16) * 32, 32, 32, 512, 512);
    g.setColor(1, 1, 1, 1);
    g.pose().popPose();
  }
}
