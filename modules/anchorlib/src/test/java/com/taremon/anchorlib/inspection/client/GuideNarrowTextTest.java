package com.taremon.anchorlib.inspection.client;
import java.util.*;
import java.time.Duration;
import net.minecraft.client.gui.Font;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GuideNarrowTextTest {
  private static class WideFont extends Font {
    WideFont() { super(id -> null, false); }
    @Override public int width(String text) { return text.codePointCount(0, text.length()) * 8; }
    @Override public String plainSubstrByWidth(String text, int width) {
      if (width < 8) return "";
      int count = Math.min(width / 8, text.codePointCount(0, text.length()));
      return text.substring(0, text.offsetByCodePoints(0, count));
    }
  }
  @Test void glyphWiderThanTheWholeTooltipCannotHangTheRenderThread() {
    assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
      for (int width : new int[]{0, 1, 7}) {
        int end = GuideRichText.draw(null, new WideFont(), "[[term:wide|WW]]", 0, 0,
            width, 0, new ArrayList<>(), 1000, 2000);
        assertEquals(25, end);
      }
    });
  }
  @Test void unfitSupplementaryCodePointIsConsumedWhole() {
    assertTimeoutPreemptively(Duration.ofSeconds(2), () ->
        assertEquals(25, GuideRichText.draw(null, new WideFont(), "\uD83C\uDF0AW", 0, 0,
            1, 0, new ArrayList<>(), 1000, 2000)));
  }
}
