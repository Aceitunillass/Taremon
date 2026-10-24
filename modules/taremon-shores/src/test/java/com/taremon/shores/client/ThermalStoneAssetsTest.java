package com.taremon.shores.client;

import com.google.gson.*;
import net.neoforged.neoforge.client.model.ExtraFaceData;
import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ThermalStoneAssetsTest {
 private static final Path ASSETS=Path.of("src/main/resources/assets/taremon_shores");
 private static JsonObject json(String path)throws Exception{return JsonParser.parseString(Files.readString(ASSETS.resolve(path))).getAsJsonObject();}
 @Test void abyssalStoneHasItsOwnPatternAndVentUsesAFullMagmaCube()throws Exception{
  assertFalse(Arrays.equals(Files.readAllBytes(ASSETS.resolve("textures/block/basalt_rock.png")),Files.readAllBytes(ASSETS.resolve("textures/block/abyssal_stone.png"))));
  var vent=json("models/block/hydrothermal_vent.json");assertEquals(1,vent.getAsJsonArray("elements").size());assertEquals("taremon_shores:block/hydrothermal_vent",vent.getAsJsonObject("textures").get("all").getAsString());assertFalse(vent.has("render_type"));
  var cube=vent.getAsJsonArray("elements").get(0).getAsJsonObject();assertEquals(JsonParser.parseString("[0,0,0]"),cube.get("from"));assertEquals(JsonParser.parseString("[16,16,16]"),cube.get("to"));assertEquals(6,cube.getAsJsonObject("faces").size());
  var sulfur=json("models/block/sulfurous_stone.json");assertEquals("taremon_shores:block/sulfurous_stone_base",sulfur.getAsJsonObject("textures").get("base").getAsString());assertFalse(sulfur.getAsJsonArray("elements").get(0).getAsJsonObject().has("neoforge_data"));
 }
 @Test void nativeNeoForgeFaceDataPreservesMagmaAndSulfurGlow()throws Exception{
  for(String name:List.of("hydrothermal_vent","sulfurous_stone")){
   var elements=json("models/block/"+name+".json").getAsJsonArray("elements");assertEquals(name.equals("hydrothermal_vent")?1:7,elements.size());Set<String> sides=new HashSet<>();
   if(name.equals("hydrothermal_vent")){var data=ExtraFaceData.read(elements.get(0).getAsJsonObject().get("neoforge_data"),ExtraFaceData.DEFAULT);assertEquals(15,data.blockLight());assertEquals(15,data.skyLight());assertFalse(data.ambientOcclusion());continue;}
   for(int i=1;i<elements.size();i++){
    var plane=elements.get(i).getAsJsonObject();var data=ExtraFaceData.read(plane.get("neoforge_data"),ExtraFaceData.DEFAULT);
    int glow=name.equals("hydrothermal_vent")?15:8;assertEquals(glow,data.blockLight());assertEquals(glow,data.skyLight());assertFalse(data.ambientOcclusion());assertFalse(plane.get("shade").getAsBoolean());
    var low=plane.getAsJsonArray("from");var high=plane.getAsJsonArray("to");int flat=0;
    for(int axis=0;axis<3;axis++){double a=low.get(axis).getAsDouble(),b=high.get(axis).getAsDouble();if(a==b){flat++;assertTrue(a<0||a>16);assertEquals(.02,Math.min(Math.abs(a),Math.abs(a-16)),1e-9);}else assertEquals(16,b-a);}
    assertEquals(1,flat);assertEquals(1,plane.getAsJsonObject("faces").size());var face=plane.getAsJsonObject("faces").entrySet().iterator().next();assertTrue(sides.add(face.getKey()));assertEquals(face.getKey(),face.getValue().getAsJsonObject().get("cullface").getAsString());
   }
   assertEquals(6,sides.size());
  }
 }
 @Test void atlasGlitterKeepsGeometryAndTransparencyStableAcrossFrames()throws Exception{
  for(String name:List.of("hydrothermal_vent","sulfurous_stone")){
   var image=ImageIO.read(ASSETS.resolve("textures/block/"+name+".png").toFile());assertEquals(16,image.getWidth());int frames=name.equals("hydrothermal_vent")?24:8;assertEquals(frames*16,image.getHeight());
   var anim=json("textures/block/"+name+".png.mcmeta").getAsJsonObject("animation");assertEquals(16,anim.get("width").getAsInt());assertEquals(16,anim.get("height").getAsInt());assertTrue(anim.get("interpolate").getAsBoolean());assertEquals(frames,anim.getAsJsonArray("frames").size());
   int visible=0,changed=0;
   for(int y=0;y<16;y++)for(int x=0;x<16;x++){
    int first=image.getRGB(x,y),alpha=first>>>24;assertTrue(alpha==0||alpha==255);if(alpha==255)visible++;
    for(int frame=1;frame<frames;frame++){int pixel=image.getRGB(x,y+frame*16);assertEquals(alpha,pixel>>>24,"No disappearing vein pixels");if(pixel!=first)changed++;if(alpha==0)assertEquals(0,pixel);}
   }
   if(name.equals("hydrothermal_vent"))assertEquals(256,visible,"Magma reskin is a complete opaque block");else assertTrue(visible>0&&visible<128,"Sulfur deposits remain sparse");assertTrue(changed>0,"Animation must change actual vein colors");
  }
 }
}
