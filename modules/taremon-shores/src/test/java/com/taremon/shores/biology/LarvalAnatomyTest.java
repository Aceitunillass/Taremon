package com.taremon.shores.biology;
import com.google.gson.*;
import com.taremon.shores.client.*;
import com.taremon.shores.ecology.*;
import java.util.*;
import java.nio.file.*;
import java.util.zip.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LarvalAnatomyTest {
 static final Path A=Path.of("src/main/resources/assets/taremon_shores");
 JsonObject json(Path p)throws Exception{return JsonParser.parseString(Files.readString(p)).getAsJsonObject();}
 @Test void translucentLarvaeHaveOpaqueInteriorAndNativeOneToOneUvs()throws Exception{
  for(String key:List.of("mantis_shrimp","turban_snail")){
   var g=json(A.resolve("geo/baby/"+key+".geo.json")).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();var image=javax.imageio.ImageIO.read(A.resolve("textures/entity/baby/"+key+".png").toFile());int organs=0,skin=0,pupils=0,lobes=0;
   for(var raw:g.getAsJsonArray("bones")){var b=raw.getAsJsonObject();String name=b.get("name").getAsString();if(name.contains("velar_lobe"))lobes++;if(!b.has("cubes"))continue;
    for(var item:b.getAsJsonArray("cubes")){var cube=item.getAsJsonObject();var size=cube.getAsJsonArray("size");for(var n:size)assertEquals(Math.rint(n.getAsDouble()),n.getAsDouble());
     for(var face:cube.getAsJsonObject("uv").entrySet()){int[] axes=switch(face.getKey()){case "north","south"->new int[]{0,1};case "up","down"->new int[]{0,2};default->new int[]{2,1};};var uv=face.getValue().getAsJsonObject();for(int k=0;k<2;k++)assertEquals(size.get(axes[k]).getAsInt(),uv.getAsJsonArray("uv_size").get(k).getAsInt());int u=uv.getAsJsonArray("uv").get(0).getAsInt(),v=uv.getAsJsonArray("uv").get(1).getAsInt();int alpha=image.getRGB(u,v)>>>24;
      if(JuvenileMaterials.opaqueBone(name)){assertEquals(255,alpha);if(name.startsWith("organs_"))organs++;else pupils++;}else{assertTrue(alpha>=64&&alpha<255);skin++;}
     }
    }
   }
   assertTrue(organs>0&&skin>0);if(key.equals("turban_snail")){assertTrue(pupils>0);assertEquals(6,lobes);}
  }
 }
 @Test void juvenileMaterialsDoNotChangeAnyAdultsOrOtherBabies(){for(var m:ShoreMorph.values()){assertFalse(JuvenileMaterials.translucent(m,false));assertEquals(m==ShoreMorph.MANTIS_SHRIMP||m==ShoreMorph.TURBAN_SNAIL,JuvenileMaterials.translucent(m,true));}assertTrue(JuvenileMaterials.translucentShell("baby_turban_snail_shell"));assertFalse(JuvenileMaterials.translucentShell("turban_snail_shell"));}
 @Test void shellDetailDoesNotChangeGrowthIdsVolumesOrCavities()throws Exception{
  try(var z=new ZipFile("../../art/reference/juveniles/shells-native-baseline.zip")){
   var entries=z.entries();while(entries.hasMoreElements()){var entry=entries.nextElement();if(!entry.getName().endsWith(".json"))continue;var old=JsonParser.parseReader(new java.io.InputStreamReader(z.getInputStream(entry))).getAsJsonObject();if(entry.getName().equals("shell_growth/baby_sea_urchin.json"))try(var nativeUrchin=new ZipFile("../../art/reference/shell-phenotypes-native.zip")){old=JsonParser.parseReader(new java.io.InputStreamReader(nativeUrchin.getInputStream(nativeUrchin.getEntry(entry.getName())))).getAsJsonObject();}var now=json(A.resolve(entry.getName()));assertEquals(old.get("count"),now.get("count"));assertEquals(old.get("juvenile_count"),now.get("juvenile_count"));var before=old.getAsJsonArray("voxels");var after=now.getAsJsonArray("voxels");assertEquals(before.size(),after.size());for(int i=0;i<before.size();i++){var a=before.get(i).getAsJsonObject();var b=after.get(i).getAsJsonObject();for(String field:List.of("from","to","source","upper","pearl","pivot","rotation")){if(entry.getName().contains("turban_snail")&&Set.of("from","to").contains(field)&&a.getAsJsonArray("from").get(2).getAsInt()==7&&a.getAsJsonArray("from").get(0).getAsInt()>=6&&a.getAsJsonArray("from").get(0).getAsInt()<=9&&a.getAsJsonArray("from").get(1).getAsInt()>=2&&a.getAsJsonArray("from").get(1).getAsInt()<=3){var expected=a.getAsJsonArray(field).deepCopy();expected.set(2,new JsonPrimitive(field.equals("from")?13:14));assertEquals(expected,b.get(field));}else assertEquals(a.get(field),b.get(field),entry.getName()+" index "+i+" "+field);}}}
  }
 }
 @Test void larvaeStopActiveLobesAndArmsAtRest(){for(var m:List.of(ShoreMorph.MANTIS_SHRIMP,ShoreMorph.TURBAN_SNAIL)){var p=BabyPose.at(m,"REST",8,false,false);for(String key:List.of("left_velum","right_velum","left_raptorial_forearm","right_raptorial_forearm"))assertEquals(new BabyPose.Part(0,0,0,0,false),p.get(key));assertFalse(p.get("eyes").hidden(),"Rest keeps translucent mantis eyes and the snail eyelid geometry; full retraction is tested separately");}assertNotEquals(BabyPose.at(ShoreMorph.TURBAN_SNAIL,"FORAGE",2,true,false).get("left_velum"),BabyPose.at(ShoreMorph.TURBAN_SNAIL,"FORAGE",5,true,false).get("left_velum"));}
 @Test void originalMantisIsKeptOnlyAsAnAuthoringReference()throws Exception{Path legacy=Path.of("../../art/reference/juveniles/legacy-mantis");assertTrue(Files.size(legacy.resolve("mantis_shrimp.png"))>100);assertNotEquals(Files.readString(legacy.resolve("mantis_shrimp.geo.json")),Files.readString(A.resolve("geo/baby/mantis_shrimp.geo.json")));assertFalse(Files.exists(A.resolve("geo/baby/legacy-mantis.geo.json")));}
 @Test void mantisUsesApprovedBabyChonkyCoreAndColouredEyes()throws Exception{
  var original=json(Path.of("../../art/reference/shrimp/baby-chonky-approved/chonky_shrimp.geo.json")).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();var now=json(A.resolve("geo/baby/mantis_shrimp.geo.json")).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();var bones=new HashMap<String,JsonObject>();for(var e:now.getAsJsonArray("bones")){var b=e.getAsJsonObject();bones.put(b.get("name").getAsString(),b);}assertTrue(bones.size()<=16);
  for(var e:original.getAsJsonArray("bones")){var b=e.getAsJsonObject();String name=b.get("name").getAsString();if(!Set.of("body","head","abdomen","tail").contains(name))continue;var old=b.getAsJsonArray("cubes").get(0).getAsJsonObject();var actual=bones.get(name).getAsJsonArray("cubes").get(0).getAsJsonObject();for(int axis=0;axis<3;axis++)assertEquals(old.getAsJsonArray("origin").get(axis).getAsDouble(),actual.getAsJsonArray("origin").get(axis).getAsDouble(),1./32,name+" baby Chonky origin with native contact clearance");assertEquals(old.get("size"),actual.get("size"),name+" baby Chonky size");}
  assertFalse(bones.containsKey("segment_1"));assertFalse(bones.containsKey("pupil_left"));var im=javax.imageio.ImageIO.read(A.resolve("textures/entity/baby/mantis_shrimp.png").toFile());for(var cube:bones.get("eyes").getAsJsonArray("cubes"))for(var uv:cube.getAsJsonObject().getAsJsonObject("uv").asMap().values()){var v=uv.getAsJsonObject();int u=v.getAsJsonArray("uv").get(0).getAsInt(),y=v.getAsJsonArray("uv").get(1).getAsInt();int c=im.getRGB(u,y);assertTrue((c>>>24)>=64&&(c>>>24)<255&&(c>>8&255)>100&&(c&255)>100,"Mantis baby eyes are pale translucent grey, never black");}
 }

}
