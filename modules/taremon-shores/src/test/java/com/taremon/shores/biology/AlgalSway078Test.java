package com.taremon.shores.biology;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AlgalSway078Test {
  @Test void allNativeSupportFacesStayInsideTheirPlotDuringSway() {
    for (byte face=0;face<6;face++) {
      final int side=face;
      var o=new BiologyNetwork.Individual(new UUID(78,face),(byte)0,78,0,0,0,face,1,1,(byte)0,1,(byte)0,0xffff);
      AlgalGeometry.emit(o,(group,color,texture,motion,xyz,uv)-> {
        assertEquals(255,color>>>24,"Algae remain opaque cutout vegetation");
        for(int i=0;i<xyz.length;i+=3)for(int t=0;t<720;t+=7) {
          var p=BiologyMotion.position(xyz[i],xyz[i+1],xyz[i+2],motion,t);
          double x=p[0],z=p[2];
          if(side==2||side==3)z=p[1];
          if(side==4||side==5)x=p[1];
          assertTrue(Math.abs(x)<=.500001&&Math.abs(z)<=.500001,"Sway crossed into adjacent block face="+side);
        }
      });
    }
  }
}
