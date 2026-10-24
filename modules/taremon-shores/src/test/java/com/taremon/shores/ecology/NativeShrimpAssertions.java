package com.taremon.shores.ecology;
import com.google.gson.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
/** Contract for the actual native mesh: one no-cull quad per sheet, six per volume. */
final class NativeShrimpAssertions {
 static JsonObject geo(String folder,String morph)throws Exception{try(var in=NativeShrimpAssertions.class.getResourceAsStream("/assets/taremon_shores/geo/"+folder+morph+".geo.json")){assertNotNull(in);return JsonParser.parseReader(new java.io.InputStreamReader(in)).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();}}
 static void pixels(String morph)throws Exception{
  assertEquals(1,MorphFit.bodyScale(ShoreMorph.valueOf(morph.toUpperCase(Locale.ROOT))));
  for(String folder:List.of("","carcass/","baby/","carcass/baby/"))for(var raw:geo(folder,morph).getAsJsonArray("bones")){var b=raw.getAsJsonObject();if(!b.has("cubes"))continue;
   for(var item:b.getAsJsonArray("cubes")){var c=item.getAsJsonObject();var size=c.getAsJsonArray("size");for(var v:size){assertTrue(v.getAsDouble()>=0);assertEquals(Math.rint(v.getAsDouble()),v.getAsDouble(),1e-8,folder+b.get("name"));}for(var v:c.getAsJsonArray("origin"))assertEquals(Math.rint(v.getAsDouble()*32),v.getAsDouble()*32,1e-8,"hinge/contact clearance is quantized, geometry size stays whole pixels");
    for(var e:c.getAsJsonObject("uv").entrySet()){int[] axes=switch(e.getKey()){case "north","south"->new int[]{0,1};case "up","down"->new int[]{0,2};default->new int[]{2,1};};var uv=e.getValue().getAsJsonObject().getAsJsonArray("uv_size");for(int i=0;i<2;i++)assertEquals(size.get(axes[i]).getAsDouble(),Math.abs(uv.get(i).getAsDouble()),1e-8,folder+b.get("name")+" "+e.getKey());}
   }
  }
 }
 static void surfaces(String morph)throws Exception{
  for(String folder:List.of("","carcass/","baby/","carcass/baby/"))for(var raw:geo(folder,morph).getAsJsonArray("bones")){var b=raw.getAsJsonObject();if(!b.has("cubes"))continue;for(var item:b.getAsJsonArray("cubes")){var c=item.getAsJsonObject();var s=c.getAsJsonArray("size");int zero=-1,count=0;for(int i=0;i<3;i++)if(s.get(i).getAsDouble()==0){zero=i;count++;}
   assertTrue(count<=1,morph+" degenerate line");if(count==1){assertEquals(Set.of(switch(zero){case 0->"west";case 1->"up";default->"north";}),c.getAsJsonObject("uv").keySet(),morph+" a no-cull sheet must not contain coincident opposite faces");}else assertEquals(Set.of("north","south","east","west","up","down"),c.getAsJsonObject("uv").keySet(),morph+" missing articulated volume cap");
   String name=b.get("name").getAsString();if(name.contains("leg")||name.contains("antenna")||name.endsWith("feeler"))assertEquals(1,count,morph+" appendage must be flat: "+name);
  }}
 }
}
