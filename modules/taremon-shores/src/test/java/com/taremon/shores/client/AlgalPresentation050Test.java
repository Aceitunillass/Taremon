package com.taremon.shores.client;

import com.taremon.shores.biology.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

class AlgalPresentation050Test {
  private BiologyNetwork.Cell cell(float x, byte morph, float sym) {
    return new BiologyNetwork.Cell(
        0,
        1,
        1,
        7,
        .5f,
        1,
        0,
        0,
        0,
        0,
        1,
        1,
        1,
        List.of(
            new BiologyNetwork.Individual(
                new UUID(1, 2), (byte) 0, 7, x, 0, 0, (byte) 1, 1, .8f, (byte) 6, sym, morph)));
  }

  @Test
  void everyIntermediateFrameRetainsMorphPhenotypeAndSymbiosis() {
    for (byte morph = 0; morph < AlgalMorph.count(); morph++) {
      var view = new BiologyClient.View();
      view.cells.put(0, cell(1, morph, .4f));
      view.beginBlend(0, cell(0, morph, .4f));
      for (double f = 0; f <= 20; f += .25) {
        var o = view.visible(0, f).individuals().getFirst();
        assertEquals(morph, o.algalMorph());
        assertEquals(6, o.phenotype());
        assertEquals(.4f, o.symbiontHealth());
        assertEquals(f / 20, o.x(), 1e-6);
      }
    }
  }

  @Test
  void onlyOpaqueVegetationUsesTheResidentGpuPage() {
    var motion = new BiologyVisuals.Motion(2, 0, 0, 0, 0, 0);
    var face =
        new BiologyGeometryCache.Face(0xff65bf79, "white", motion, new float[12], new float[8]);
    assertTrue(BiologyRenderer.residentVegetation(face));
    assertFalse(
        BiologyRenderer.residentVegetation(
            new BiologyGeometryCache.Face(
                0x8065bf79, "white", motion, new float[12], new float[8])));
    assertFalse(
        BiologyRenderer.residentVegetation(
            new BiologyGeometryCache.Face(
                0xffffffff,
                "white",
                new BiologyVisuals.Motion(7, 0, 0, 0, 0, 0),
                new float[12],
                new float[8])));
  }
  @Test void fractionalMassUpdatesReuseTheExactMeshUntilAnotherPlotIsOccupied() {
    var cache=new BiologyGeometryCache();
    BiologyVisuals.Seagrass grass=List::of;
    java.util.function.BiFunction<Float,Integer,BiologyNetwork.Cell> sample=(mass,mask)->new BiologyNetwork.Cell(
        0,1,1,7,.5f,1,0,0,0,0,1,1,1,List.of(new BiologyNetwork.Individual(
            new UUID(76,1),(byte)0,76,0,0,0,(byte)1,mass,1,(byte)2,1,(byte)3,mask)));
    var first=cache.cell(sample.apply(1.01f,3),grass,List.of());
    for(int n=0;n<100;n++)assertSame(first,cache.cell(sample.apply(1.01f+n*.001f,3),grass,List.of()));
    assertEquals(1,cache.generated);assertEquals(100,cache.reused);
    assertNotSame(first,cache.cell(sample.apply(2.01f,7),grass,List.of()));
    assertEquals(2,cache.generated);
  }

}
