package com.taremon.shores.client;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.client.BiologyGeometryCache.Face;
class BiologyVegetationPagesTest {
  static Face face(float root,int type) {
    return new Face(0xffffffff,"white",new BiologyVisuals.Motion(type,0,0,root,0,0),
        new float[]{root,0,0,root+.25f,0,0,root+.25f,1,.25f,root,1,.25f},new float[]{0,0,1,0,1,1,0,1});
  }
  @Test void negativeTilesAreDistinctAndInsertionAndVertexOrderAreStable() {
    assertNotEquals(BiologyVegetationPages.tile(-.01f,0,0),BiologyVegetationPages.tile(0,0,0));
    var input=new ArrayList<Face>();var left=face(-12,2);var right=face(12,2);
    for(int i=0;i<600;i++)input.add(left);for(int i=0;i<600;i++)input.add(right);
    var pages=BiologyVegetationPages.partition(input);assertEquals(2,pages.size());
    assertSame(left,pages.getFirst().faces().getFirst());assertSame(right,pages.getLast().faces().getFirst());
    assertEquals(input,pages.stream().flatMap(p->p.faces().stream()).toList());
    assertEquals(pages,BiologyVegetationPages.partition(input));
  }
  @Test void boundsCoverEveryShaderSwayDirectionAndPhase() {
    for(int type=1;type<=6;type++) {
      var f=face(0,type);var box=BiologyVegetationPages.bounds(List.of(f));
      for(double t=0;t<24000;t+=173.25)for(int v=0;v<4;v++) {
        var p=BiologyMotion.position(f.xyz()[3*v],f.xyz()[3*v+1],f.xyz()[3*v+2],f.motion(),t);
        assertTrue(box.contains(p[0],p[1],p[2]));
      }
    }
  }
  @Test void excessiveTilesFallBackWithoutDroppingOrReorderingFaces() {
    var input=new ArrayList<Face>();for(int i=0;i<1100;i++)input.add(face(i*12,2));
    var pages=BiologyVegetationPages.partition(input);assertEquals(1,pages.size());assertEquals(input,pages.getFirst().faces());
  }
  @Test void aFlowingFaceNeverGetsLocalSwayOnlyCulling() {
    var f=face(0,2);var flowing=new Face(f.color(),f.texture(),f.motion().flow(0),f.xyz(),f.uv());
    assertNull(BiologyVegetationPages.bounds(List.of(flowing)));
  }
}
