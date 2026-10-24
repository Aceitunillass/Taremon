package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import com.google.gson.JsonParser;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class GeckoResourceLayoutTest {
 @Test void everyGeckoScannedModelIsGeometry() throws Exception {
  var root=Path.of("src/main/resources/assets/taremon_shores/geo");
  try(var files=Files.walk(root)){
   for(var file:files.filter(Files::isRegularFile).toList()){
    assertTrue(file.toString().endsWith(".geo.json"),file.toString());
    var json=JsonParser.parseString(Files.readString(file));
    assertTrue(json.isJsonObject(),file.toString());
    assertTrue(json.getAsJsonObject().has("minecraft:geometry"),file.toString());
   }
  }
  assertNotNull(getClass().getResource("/assets/taremon_shores/biology/cnidarian_solid_mask.json"));
  assertNull(getClass().getResource("/assets/taremon_shores/geo/cnidarian_solid_mask.json"));
 }
}
