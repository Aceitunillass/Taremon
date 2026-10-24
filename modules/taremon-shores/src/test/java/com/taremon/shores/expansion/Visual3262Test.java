package com.taremon.shores.expansion;
import com.google.gson.*;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import java.util.*;
final class Visual3262Test {
 private JsonObject json(String path)throws Exception{try(var in=getClass().getResourceAsStream("/assets/taremon_shores/"+path)){assertNotNull(in,path);return JsonParser.parseString(new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();}}
 private JsonArray bones(String name)throws Exception{return json("geo/"+name+".geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");}
 @Test void whalesHaveSolidPectoralFinsAndConservativeJawAngle()throws Exception{
  for(String suffix:List.of("","_baby")){
   for(var b:bones("blue_whale"+suffix)){var bone=b.getAsJsonObject();if(bone.get("name").getAsString().startsWith("pectoral_"))for(var c:bone.getAsJsonArray("cubes"))assertTrue(c.getAsJsonObject().getAsJsonArray("size").get(1).getAsDouble()>=1);}
   var clips=json("animations/blue_whale"+suffix+".animation.json").getAsJsonObject("animations");for(String clip:List.of("mouth_open","lunge_feed","filter"))for(var rotation:clips.getAsJsonObject(clip).getAsJsonObject("bones").getAsJsonObject("jaw").getAsJsonObject("rotation").entrySet())assertTrue(Math.abs(rotation.getValue().getAsJsonArray().get(0).getAsDouble())<=19);
  }
 }
 @Test void mantaKeepsTwoDiscreetPixelEyesAndButterflyNoEyeVoxels()throws Exception{
  for(String suffix:List.of("","_baby")){int eyes=0;for(var b:bones("stingray"+suffix)){var bone=b.getAsJsonObject();if(bone.get("name").getAsString().startsWith("eye_")){eyes++;for(var c:bone.getAsJsonArray("cubes")){var cube=c.getAsJsonObject();assertEquals(0,cube.getAsJsonArray("size").get(0).getAsDouble());assertEquals(1,cube.getAsJsonArray("size").get(1).getAsDouble());assertEquals(2,cube.getAsJsonArray("size").get(2).getAsDouble());}}}assertEquals(2,eyes);}
  for(var b:bones("zooid_sea_butterfly"))assertFalse(b.getAsJsonObject().get("name").getAsString().startsWith("eye"));
 }
 @Test void larvaeAreFourDistinctNativeMeshes()throws Exception{
  var forms=new HashSet<String>();for(String morph:List.of("copepod","ostracod","krill","sea_butterfly")){var larva=new StringBuilder();for(var b:bones("zooid_"+morph+"_baby")){var bone=b.getAsJsonObject();if(bone.get("name").getAsString().equals("larva"))larva.append(bone.getAsJsonArray("cubes"));if(bone.has("cubes"))for(var c:bone.getAsJsonArray("cubes"))for(var size:c.getAsJsonObject().getAsJsonArray("size")){double s=size.getAsDouble();assertEquals(Math.rint(s),s);}}forms.add(larva.toString());}assertEquals(4,forms.size());
 }
 @Test void blackIconPreservesVanillaSizeAndAlpha()throws Exception{
  try(var in=getClass().getResourceAsStream("/assets/taremon_shores/textures/item/black_light_barrier.png")){var im=javax.imageio.ImageIO.read(in);assertEquals(16,im.getWidth());assertEquals(16,im.getHeight());boolean clear=false,ink=false;for(int y=0;y<16;y++)for(int x=0;x<16;x++){int p=im.getRGB(x,y);if((p>>>24)==0)clear=true;else {ink=true;assertTrue((p&255)<=34);}}assertTrue(clear&&ink);}
 }
}
