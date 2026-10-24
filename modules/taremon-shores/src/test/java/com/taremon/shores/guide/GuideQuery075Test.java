package com.taremon.shores.guide;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GuideQuery075Test {
 @Test void malformedOrWrongRootJsonNeverReachesAWorldOperation(){
  for(String q:new String[]{"{", "null", "[]", "7", "true", "\"article\""}) assertTrue(GuideQuery.decode(q).isEmpty(),q);
  assertTrue(GuideQuery.decode(null).isEmpty());
 }
 @Test void wrongFieldShapesAndNonfiniteCoordinatesAreRejected(){
  for(String q:new String[]{"{\"key\":null}","{\"key\":[]}","{\"open\":\"true\"}","{\"kind\":{}}",
   "{\"kind\":\"habitat\",\"x\":0,\"y\":0}","{\"kind\":\"habitat\",\"x\":1e309,\"y\":0,\"z\":0}"})
   assertTrue(GuideQuery.decode(q).isEmpty(),q);
 }
 @Test void validArticlesAndHabitatCoordinatesKeepTheirMeaning(){
  var a=GuideQuery.decode("{\"key\":\"clam\",\"open\":true}").orElseThrow();
  assertEquals("clam",a.key());assertTrue(a.open());assertFalse(a.habitat());
  var h=GuideQuery.decode("{\"kind\":\"habitat\",\"x\":1.25,\"y\":-60,\"z\":4}").orElseThrow();
  assertTrue(h.habitat());assertEquals(-60,h.coordinates().get("y").getAsDouble());
 }
 @Test void wireAndArticleLengthBoundsAreEnforced(){
  assertTrue(GuideQuery.decode(" ".repeat(2049)).isEmpty());
  assertTrue(GuideQuery.decode("{\"key\":\""+"a".repeat(97)+"\"}").isEmpty());
  assertTrue(GuideQuery.decode("{\"key\":\""+"a".repeat(96)+"\"}").isPresent());
 }
}
