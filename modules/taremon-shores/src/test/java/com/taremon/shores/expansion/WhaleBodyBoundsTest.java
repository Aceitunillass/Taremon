package com.taremon.shores.expansion;
import com.taremon.shores.fauna.WhaleBodyBounds;import net.minecraft.world.phys.Vec3;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import com.google.gson.*;import java.io.*;import java.util.Set;
class WhaleBodyBoundsTest {
 @Test void nativeAdultLengthExcludesEmptyTailSpace(){var b=WhaleBodyBounds.at(Vec3.ZERO,false,0);assertEquals(6.25,b.getZsize(),1e-12);assertEquals(2,b.getXsize(),1e-12);assertEquals(2,b.getYsize());var r=WhaleBodyBounds.at(Vec3.ZERO,false,90);assertEquals(6.25,r.getXsize(),1e-12);assertEquals(2,r.getZsize(),1e-12);}
 @Test void babyCollisionExcludesFinsWithoutChangingItsModel(){var b=WhaleBodyBounds.at(new Vec3(10,20,30),true,0);assertEquals(3.125,b.getZsize(),1e-12);assertEquals(1.,b.getXsize(),1e-12);assertEquals(20,b.minY);}
 @Test void everyRealFleshCornerIsContainedAtEveryHeading()throws Exception{
  for(boolean baby:new boolean[]{true,false}){
   var path="/assets/taremon_shores/geo/"+(baby?"blue_whale_baby":"blue_whale_p0")+".geo.json";
   try(var in=getClass().getResourceAsStream(path)){
    var bones=JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
    for(int yaw=0;yaw<360;yaw++){
     double a=Math.toRadians(180-yaw);var bound=WhaleBodyBounds.at(Vec3.ZERO,baby,yaw).inflate(1e-9);
     for(var raw:bones){var b=raw.getAsJsonObject();if(!Set.of("body","head","jaw","tail").contains(b.get("name").getAsString())||!b.has("cubes"))continue;
      for(var cr:b.getAsJsonArray("cubes")){var c=cr.getAsJsonObject();var o=c.getAsJsonArray("origin");var s=c.getAsJsonArray("size");
       for(int i=0;i<8;i++){double x=(o.get(0).getAsDouble()+((i&1)==0?0:s.get(0).getAsDouble()))/16.,y=(o.get(1).getAsDouble()+((i&2)==0?0:s.get(1).getAsDouble()))/16.,z=(o.get(2).getAsDouble()+((i&4)==0?0:s.get(2).getAsDouble()))/16.;assertTrue(bound.contains(x*Math.cos(a)+z*Math.sin(a),y,z*Math.cos(a)-x*Math.sin(a)));}
      }
     }
    }
   }
  }
 }
}
