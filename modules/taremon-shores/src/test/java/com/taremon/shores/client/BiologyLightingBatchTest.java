package com.taremon.shores.client;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.biology.*;
class BiologyLightingBatchTest {
  static List<BiologyGeometryCache.Face> faces() {
    var all=new ArrayList<BiologyGeometryCache.Face>();
    for(int type=1;type<=6;type++)for(int i=0;i<24;i++)all.add(BiologyVegetationPagesTest.face(i%4,type));
    return all;
  }
  static int[] traditional(BiologyLighting light,List<BiologyGeometryCache.Face> faces) {
    int[] result=new int[faces.size()*4];int at=0;
    for(var f:faces)for(int i=0;i<4;i++)result[at++]=light.request(f.xyz()[3*i],f.xyz()[3*i+1],f.xyz()[3*i+2],f.motion());
    return result;
  }
  @Test void uniqueProbeRegistrationKeepsExactSamplingOrderAndPackedLights() {
    var a=new BiologyLighting();var b=new BiologyLighting();var faces=faces();var batch=BiologyLighting.batch(faces);
    for(int frame=0;frame<8;frame++) {
      a.begin();b.begin();
      var m=new BiologyVisuals.Motion(7,0,0,0,0,0);
      a.request(0,.2f,0,m);b.request(0,.2f,0,m);
      traditional(a,faces);b.register(batch);a.end();b.end();
      assertEquals(a.size(),b.size());assertEquals(a.ready(),b.ready());
      var first=new ArrayList<String>();var second=new ArrayList<String>();
      final int f=frame;
      a.refresh(p->{first.add(Arrays.toString(p));return (int)(p[0]*256+p[1]*16+p[2])+f+10000;},8);
      b.refresh(p->{second.add(Arrays.toString(p));return (int)(p[0]*256+p[1]*16+p[2])+f+10000;},8);
      assertEquals(first,second);assertEquals(a.revision,b.revision);
      assertArrayEquals(traditional(a,faces),b.lights(batch));
    }
    assertTrue(batch.keys.size()<batch.vertices.length/4);
  }
  @Test void unchangedResidentLightsKeepThePublishedArrayEvenWhenOtherProbesChange() {
    var light=new BiologyLighting();var batch=BiologyLighting.batch(faces());light.begin();light.register(batch);
    light.request(100,100,100,new BiologyVisuals.Motion(0,0,0,0,0,0));light.end();
    light.refresh(p->42,Integer.MAX_VALUE);var first=light.lights(batch);
    light.refresh(p->p[0]>50?77:42,Integer.MAX_VALUE);assertSame(first,light.lights(batch));
    light.refresh(p->99,Integer.MAX_VALUE);var second=light.lights(batch);assertNotSame(first,second);
    for(int x:first)assertEquals(42,x);for(int x:second)assertEquals(99,x);
    light.clear();assertEquals(0,light.size());
    light.begin();light.register(batch);light.end();assertFalse(light.ready());
    light.refresh(p->123,Integer.MAX_VALUE);for(int x:light.lights(batch))assertEquals(123,x);
  }
}
