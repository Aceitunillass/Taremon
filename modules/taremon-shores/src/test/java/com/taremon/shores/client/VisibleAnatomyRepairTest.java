package com.taremon.shores.client;
import com.google.gson.*;
import com.taremon.shores.ecology.ShoreMorph;
import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.io.*;
import static org.junit.jupiter.api.Assertions.*;
class VisibleAnatomyRepairTest {
 private static JsonObject geometry(String name)throws Exception{try(var in=VisibleAnatomyRepairTest.class.getResourceAsStream("/assets/taremon_shores/geo/"+name+".geo.json")){return JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();}}
 @Test void oysterAndUrchinActuallySelectedMeshesMatchTheirSelectedAtlases()throws Exception{
  for(var m:new ShoreMorph[]{ShoreMorph.OYSTER,ShoreMorph.URCHIN}){
   var g=geometry(m.model);String texture=m==ShoreMorph.URCHIN?"bivalve_orange_cirri":"bivalve_body_cirri";
   for(String suffix:new String[]{"","_closed"}){
    var im=ImageIO.read(getClass().getResourceAsStream("/assets/taremon_shores/textures/entity/"+texture+suffix+".png"));
    assertEquals(im.getWidth(),g.getAsJsonObject("description").get("texture_width").getAsInt());
    int opaqueVolumes=0;
    for(var raw:g.getAsJsonArray("bones")){
     var b=raw.getAsJsonObject();if(!b.has("cubes"))continue;
     for(var cr:b.getAsJsonArray("cubes")){
      var c=cr.getAsJsonObject();var size=c.getAsJsonArray("size");boolean solid=true;
      for(var x:size){assertEquals(Math.rint(x.getAsDouble()),x.getAsDouble());solid&=x.getAsDouble()>0;}
      if(!solid)continue;opaqueVolumes++;
      for(var f:c.getAsJsonObject("uv").entrySet()){
       var uv=f.getValue().getAsJsonObject();int x=uv.getAsJsonArray("uv").get(0).getAsInt(),y=uv.getAsJsonArray("uv").get(1).getAsInt();
       int w=uv.getAsJsonArray("uv_size").get(0).getAsInt(),h=uv.getAsJsonArray("uv_size").get(1).getAsInt();
       for(int yy=y;yy<y+h;yy++)for(int xx=x;xx<x+w;xx++)assertEquals(255,im.getRGB(xx,yy)>>>24,m+" solid body cannot disappear through empty atlas pixels");
      }
     }
    }assertTrue(opaqueVolumes>=5);
   }
  }
 }
 @Test void sleepingRestingAndDreamingSelectClosedEyes(){for(var action:new String[]{"SLEEP","REST","RECOVER_REST","DREAM","REM_DREAM"})for(int i=0;i<200;i++)assertTrue(Blink.closed(action,i,17));}
}
