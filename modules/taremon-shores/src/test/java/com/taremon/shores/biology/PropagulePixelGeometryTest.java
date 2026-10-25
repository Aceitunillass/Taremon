package com.taremon.shores.biology;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
class PropagulePixelGeometryTest {
 @Test void opaquePropaguleKeepsItsExteriorAndMapsOneTexelToOneWorldPixel() {
  var o = new SessilePropagule(new UUID(1,2),new UUID(3,4),SessileOrganism.Kind.MACROALGAE,1,0,0,0,0,.1).visual();
  int[] faces={0};
  BiologyVisuals.organism(o,List::of,(group,color,texture,motion,xyz,uv)->{
   if(!texture.equals("taremon_shores:block/macroalgae_propagule"))return;
   faces[0]++;assertEquals(255,color>>>24);
   float minU=1,maxU=0,minV=1,maxV=0;
   for(int i=0;i<4;i++){
    minU=Math.min(minU,uv[i*2]);maxU=Math.max(maxU,uv[i*2]);minV=Math.min(minV,uv[i*2+1]);maxV=Math.max(maxV,uv[i*2+1]);
   }
   assertEquals(1f/16,maxU-minU);assertEquals(1f/16,maxV-minV);
   double dx=xyz[0]-xyz[3],dy=xyz[1]-xyz[4],dz=xyz[2]-xyz[5];
   assertEquals(1f/16,Math.sqrt(dx*dx+dy*dy+dz*dz));
  });
  assertEquals(42,faces[0],"Exactly the exterior faces of the original fourteen unit voxels; no interior quads");
 }
}
