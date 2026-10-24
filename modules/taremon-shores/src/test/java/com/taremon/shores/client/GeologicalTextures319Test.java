package com.taremon.shores.client;
import com.taremon.shores.GeologicalReskins;import com.google.gson.*;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import java.nio.file.*;import java.util.*;import net.minecraft.client.renderer.block.model.BlockModel;
class GeologicalTextures319Test {
 static final Path ASSETS=Path.of("src/main/resources/assets/taremon_shores"),DATA=Path.of("src/main/resources/data");
 static JsonObject read(Path p)throws Exception{return JsonParser.parseString(Files.readString(p)).getAsJsonObject();}
 @Test void retexturesAreNative16x16OpaqueAndHaveTheirOwnPixelColors()throws Exception{
  Set<String> ids=new HashSet<>(),signatures=new HashSet<>();
  assertEquals(10,GeologicalReskins.SKINS.size());
  for(var skin:GeologicalReskins.SKINS){
   assertTrue(ids.add(skin.id()));assertFalse(skin.id().equals("marl"));
   var model=read(ASSETS.resolve("models/block/"+skin.id()+".json"));
   for(var ref:Map.of("side",skin.side(),"top",skin.top()).entrySet()){
    assertEquals("taremon_shores:block/"+ref.getValue(),model.getAsJsonObject("textures").get(ref.getKey()).getAsString());
    Path png=ASSETS.resolve("textures/block/"+ref.getValue()+".png");
    var im=javax.imageio.ImageIO.read(png.toFile());assertNotNull(im);
    assertEquals(16,im.getWidth());assertEquals(16,im.getHeight());
    Set<Integer> colors=new HashSet<>();int lo=255,hi=0;
    for(int y=0;y<16;y++)for(int x=0;x<16;x++){
     int color=im.getRGB(x,y);assertEquals(255,color>>>24);colors.add(color);
     int light=(((color>>16)&255)*54+((color>>8)&255)*183+(color&255)*19)/256;
     lo=Math.min(lo,light);hi=Math.max(hi,light);
    }
    assertTrue(colors.size()>=6,"Purposeful mineral palette: "+ref.getValue());
    assertTrue(hi-lo>=24,"Visible local shading: "+ref.getValue());
   }
   assertTrue(signatures.add(java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(ASSETS.resolve("textures/block/"+skin.side()+".png"))))));
  }
  assertFalse(Files.exists(Path.of("src/main/java/com/taremon/shores/client/GeologicalColors.java")),"No runtime palette filter over the new pixels");
 }
 @Test void nativeModelParserAcceptsUntintedFacesAtOneTexelPerVoxel()throws Exception{
  for(String suffix:List.of("","_slab","_slab_top")){
   var model=BlockModel.fromString(Files.readString(ASSETS.resolve("models/block/geological"+suffix+".json")));
   assertEquals(1,model.getElements().size());var element=model.getElements().get(0);
   assertEquals(6,element.faces.size());assertEquals(16,element.to.x-element.from.x);assertEquals(16,element.to.z-element.from.z);
   assertEquals(suffix.isEmpty()?16:8,element.to.y-element.from.y);
   for(var face:element.faces.values()){assertEquals(-1,face.tintIndex());assertEquals(0,face.uv().rotation);}
  }
 }
 @Test void eachBlockAndSlabHasLootModelsLocalizationAndProperExistingSubstrateTags()throws Exception{for(var skin:GeologicalReskins.SKINS){for(String suffix:List.of("","_slab")){String id=skin.id()+suffix;assertTrue(Files.exists(ASSETS.resolve("blockstates/"+id+".json")));assertTrue(Files.exists(ASSETS.resolve("models/item/"+id+".json")));var loot=read(DATA.resolve("taremon_shores/loot_table/blocks/"+id+".json"));assertEquals("taremon_shores:"+id,loot.getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString());for(String lang:List.of("en_us","es_es"))assertTrue(read(ASSETS.resolve("lang/"+lang+".json")).has("block.taremon_shores."+id));String[] names={"granular","muddy","consolidated","rough","porous","calcareous","biogenic"};for(int i=0;i<7;i++){var values=read(DATA.resolve("taremon_shores/tags/block/substrate/"+names[i]+".json")).getAsJsonArray("values");boolean tagged=values.asList().contains(new JsonPrimitive("taremon_shores:"+id));assertEquals((skin.traits()&(1<<i))!=0,tagged);}}var drop=read(DATA.resolve("taremon_shores/loot_table/blocks/"+skin.id()+"_slab.json"));assertEquals(2,drop.getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject().getAsJsonArray("functions").get(0).getAsJsonObject().get("count").getAsInt());assertEquals(6,read(DATA.resolve("taremon_shores/recipe/"+skin.id()+"_slab.json")).getAsJsonObject("result").get("count").getAsInt());}}
}
