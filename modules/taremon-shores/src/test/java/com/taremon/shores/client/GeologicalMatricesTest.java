package com.taremon.shores.client;
import com.google.gson.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
class GeologicalMatricesTest {
 private static final Path ASSETS=Path.of("src/main/resources/assets/taremon_shores");
 private static final Map<String,String> HOSTS=Map.of("native_sulfur_limestone","limestone_rock","pyritic_shale","shale_rock","hematitic_sandstone","quartz_sandstone","magnetite_basalt","basalt_rock","native_copper_basalt","basalt_rock","malachite_limestone","limestone_rock","phosphatic_limestone","limestone_rock");
 private static JsonObject model(String name)throws Exception{return JsonParser.parseString(Files.readString(ASSETS.resolve("models/block/"+name+".json"))).getAsJsonObject();}
 @Test void recoloredOresUseNativeOpaqueCubeModelsWithoutExtraPlanes()throws Exception{
  for(String name:HOSTS.keySet()){
   var m=model(name);assertEquals("minecraft:block/cube_all",m.get("parent").getAsString());assertEquals("taremon_shores:block/"+name,m.getAsJsonObject("textures").get("all").getAsString());assertFalse(m.has("elements"));assertFalse(m.has("render_type"));
  }
 }
 @Test void mineralizedSpritesAreDistinctFromTheirCleanHostsAndEachOther()throws Exception{
  var images=new HashSet<String>();
  for(var entry:HOSTS.entrySet()){
   var ore=ImageIO.read(ASSETS.resolve("textures/block/"+entry.getKey()+".png").toFile());var clean=ImageIO.read(ASSETS.resolve("textures/block/"+entry.getValue()+".png").toFile());int changed=0;
   for(int y=0;y<16;y++)for(int x=0;x<16;x++)if(ore.getRGB(x,y)!=clean.getRGB(x,y))changed++;
   assertTrue(changed>32,"Mineralized rocks must have an observable distinct pattern");assertTrue(images.add(Arrays.toString(ore.getRGB(0,0,16,16,null,0,16))),"No duplicated ore textures");
  }
 }
 @Test void allMatrixAndOreSpritesAreOpaqueSixteenBySixteen()throws Exception{
  Set<String> textures=new HashSet<>(HOSTS.keySet());textures.addAll(HOSTS.values());
  for(String texture:textures){var image=ImageIO.read(ASSETS.resolve("textures/block/"+texture+".png").toFile());assertNotNull(image);assertEquals(16,image.getWidth());assertEquals(16,image.getHeight());for(int y=0;y<16;y++)for(int x=0;x<16;x++)assertEquals(255,image.getRGB(x,y)>>>24);}
 }
}
