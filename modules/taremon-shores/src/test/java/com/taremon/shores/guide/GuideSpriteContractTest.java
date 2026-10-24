package com.taremon.shores.guide;

import static org.junit.jupiter.api.Assertions.*;

import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class GuideSpriteContractTest {
  @Test
  void everyMorphHasAnExactRgba32PixelSpriteAndMatchingAtlasSlot() throws Exception {
    var atlas =
        ImageIO.read(
            getClass()
                .getResourceAsStream("/assets/taremon_shores/textures/gui/guide/sprites.png"));
    assertEquals(512, atlas.getWidth());
    assertEquals(512, atlas.getHeight());
    for (var e : GuideCatalog.ENTRIES.values()) {
      var image =
          ImageIO.read(
              getClass()
                  .getResourceAsStream(
                      "/assets/taremon_shores/textures/gui/guide/"
                          + e.key().replace('/', '_')
                          + ".png"));
      assertEquals(32, image.getWidth(), e.key());
      assertEquals(32, image.getHeight(), e.key());
      assertTrue(image.getColorModel().hasAlpha(), e.key());
      int visible = 0, clear = 0;
      for (int y = 0; y < 32; y++)
        for (int x = 0; x < 32; x++) {
          int pixel = image.getRGB(x, y);
          if ((pixel >>> 24) > 0) visible++;
          else clear++;
          assertEquals(
              pixel, atlas.getRGB(e.sprite() % 16 * 32 + x, e.sprite() / 16 * 32 + y), e.key());
        }
      assertTrue(visible > 0 && clear > 0, e.key());
    }
  }
  @Test void discoveryAtlasCoversEveryPhenotypeWithoutEmptySlots() throws Exception {
    var atlas=ImageIO.read(getClass().getResourceAsStream("/assets/taremon_shores/textures/gui/guide/phenotypes.png"));
    assertEquals(1024,atlas.getWidth());assertEquals(1024,atlas.getHeight());
    var slots=new java.util.HashSet<Integer>();
    for(var entry:GuideCatalog.ENTRIES.values())if(!entry.young()) {
      var article=GuideCatalog.article(entry.key(),java.util.Set.of());
      for(var raw:article.getAsJsonArray("phenotypes")) {
        int slot=raw.getAsJsonObject().get("phenotypeSprite").getAsInt();assertTrue(slots.add(slot),entry.key());
        int visible=0;for(int y=0;y<32;y++)for(int x=0;x<32;x++)if((atlas.getRGB(slot%32*32+x,slot/32*32+y)>>>24)>0)visible++;
        assertTrue(visible>0&&visible<1024,entry.key()+" "+slot);
      }
    }
    assertEquals(792,slots.size());
  }
}
