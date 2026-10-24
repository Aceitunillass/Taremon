package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
class ApprovedBabyShrimpTest {
 @Test void allThreeBabiesUseTheApprovedFourPixelBodyAndPlanarTailAndEyes() throws Exception {
  for(var key:List.of("chonky_shrimp","prawn","crayfish")){
   var g=NativeShrimpAssertions.geo("baby/",key);var by=new HashMap<String,com.google.gson.JsonObject>();for(var raw:g.getAsJsonArray("bones")){var b=raw.getAsJsonObject();by.put(b.get("name").getAsString(),b);}
   var body=by.get("body").getAsJsonArray("cubes").get(0).getAsJsonObject();assertEquals(4,body.getAsJsonArray("size").get(0).getAsInt());
   var tail=by.get("tail").getAsJsonArray("cubes").get(0).getAsJsonObject();assertEquals(0,tail.getAsJsonArray("size").get(1).getAsInt());
   for(var raw:by.get("eyes").getAsJsonArray("cubes")){var size=raw.getAsJsonObject().getAsJsonArray("size");assertEquals(1,size.asList().stream().filter(v->v.getAsDouble()==0).count());assertEquals(1,size.asList().stream().mapToDouble(v->v.getAsDouble()).max().orElseThrow());}
  }
 }
 @Test void chonkyOpenTextureIsTheExactUploadedReference() throws Exception {
  var expected=Files.readAllBytes(Path.of("../../art/reference/shrimp/baby-chonky-approved/chonky_shrimp.png"));try(var in=getClass().getResourceAsStream("/assets/taremon_shores/textures/entity/baby/chonky_shrimp.png")){assertNotNull(in);assertArrayEquals(expected,in.readAllBytes());}
 }
}
