package com.taremon.shores.biology;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import javax.imageio.ImageIO;

class AlgalGeometry050Test {
  private List<VisualFixture.Face> faces(UUID id, byte morph, byte variant) {
    var out = new ArrayList<VisualFixture.Face>();
    AlgalGeometry.emit(
        new BiologyNetwork.Individual(id, (byte) 0, 7, 0, 0, 0, (byte) 1, 1, 1, variant, 1, morph, 1 << (int)(id.getLeastSignificantBits()%16)),
        (g, c, t, m, x, u) -> out.add(new VisualFixture.Face(g, c, t, m, x, u)));
    return out;
  }

  @Test
  void allMorphMasksHaveNativeTexelSizeAndShadedTissue() throws Exception {
    for (byte m = 0; m < AlgalMorph.count(); m++)
      for (byte v = 0; v < 26; v++) {
        var f = faces(new UUID(1, 2), m, v);
        assertEquals(m==AlgalMorph.CLADOPHORA.ordinal()?1:3, f.size());
        var path =
            "/assets/taremon_shores/textures/" + f.getFirst().texture().split(":")[1] + ".png";
        try (var in = getClass().getResourceAsStream(path)) {
          assertNotNull(in, path);
          var image = ImageIO.read(in);
          assertEquals(16, image.getWidth());
          assertEquals(16, image.getHeight());
          Set<Integer> shades = new HashSet<>();
          int tissue = 0, clear = 0;
          for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
              int pixel = image.getRGB(x, y);
              if ((pixel >>> 24) == 0) clear++;
              else {
                shades.add(pixel & 0xffffff);
                tissue++;
              }
            }
          assertTrue(shades.size() >= 8 && tissue > 20 && clear > 10, path);
        }
      }
  }

  @Test
  void coplacedIndividualsDoNotShareCoplanarFrondFaces() {
    var a = faces(new UUID(1, 2), (byte) 1, (byte) 0);
    var b = faces(new UUID(1, 3), (byte) 2, (byte) 0);
    assertFalse(Arrays.equals(a.getFirst().xyz(), b.getFirst().xyz()));

  }
}
