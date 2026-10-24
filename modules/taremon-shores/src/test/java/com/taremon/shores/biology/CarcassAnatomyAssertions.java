package com.taremon.shores.biology;
import com.google.gson.*;import java.util.*;import static org.junit.jupiter.api.Assertions.*;
/** Whole-bone identity and native UV constraints survive deliberate wounds. */
public final class CarcassAnatomyAssertions {
 private static JsonObject geometry(JsonObject d){return d.has("minecraft:geometry")?d.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject():d;}
 public static void nativePixels(JsonObject input){var g=geometry(input);int W=g.getAsJsonObject("description").get("texture_width").getAsInt(),H=g.getAsJsonObject("description").get("texture_height").getAsInt();
  for(var raw:g.getAsJsonArray("bones")){var b=raw.getAsJsonObject();if(!b.has("cubes"))continue;for(var cr:b.getAsJsonArray("cubes")){var c=cr.getAsJsonObject();var size=c.getAsJsonArray("size");int zeros=0;for(var s:size){assertTrue(s.getAsDouble()>=0);assertEquals(Math.rint(s.getAsDouble()),s.getAsDouble(),1e-8);if(s.getAsDouble()==0)zeros++;}assertTrue(zeros<=1);assertEquals(zeros==0?6:1,c.getAsJsonObject("uv").size());
   for(var entry:c.getAsJsonObject("uv").entrySet()){int[] axes=switch(entry.getKey()){case "north","south"->new int[]{0,1};case "up","down"->new int[]{0,2};default->new int[]{2,1};};var f=entry.getValue().getAsJsonObject();var uv=f.getAsJsonArray("uv");var wh=f.getAsJsonArray("uv_size");for(int i=0;i<2;i++){double origin=uv.get(i).getAsDouble(),length=wh.get(i).getAsDouble();assertEquals(size.get(axes[i]).getAsDouble(),Math.abs(length),1e-8);assertTrue(Math.min(origin,origin+length)>=0);assertTrue(Math.max(origin,origin+length)<=(i==0?W:H));}}
  }}
 }
 public static void wounded(JsonObject live,JsonObject dead){var a=geometry(live);var b=geometry(dead);assertNotEquals(a,b,"A wounded corpse has its own anatomy");var names=new HashSet<String>();for(var raw:b.getAsJsonArray("bones"))names.add(raw.getAsJsonObject().get("name").getAsString());for(var raw:a.getAsJsonArray("bones"))assertTrue(names.contains(raw.getAsJsonObject().get("name").getAsString()),"Retain anatomical attachments");assertTrue(names.contains("exposed_tissue"),"Deliberate exposed tissue, not a live-skin color filter");nativePixels(b);}
}
