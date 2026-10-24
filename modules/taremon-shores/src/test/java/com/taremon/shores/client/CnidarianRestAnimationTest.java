package com.taremon.shores.client;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import java.nio.file.*;import com.google.gson.*;
class CnidarianRestAnimationTest {
 @Test void restingFormsHaveIndependentTentacleMotion()throws Exception{for(String name:new String[]{"cnidarian_anemone","cnidarian_baby_polyp","cnidarian_shell_attached_polyp","cnidarian_jellyfish"}){var d=JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/taremon_shores/animations/"+name+".animation.json"))).getAsJsonObject().getAsJsonObject("animations");var rest=d.getAsJsonObject("rest");assertTrue(rest.get("loop").getAsBoolean());assertTrue(rest.getAsJsonObject("bones").size()>=12,name);assertEquals(d.getAsJsonObject("idle").getAsJsonObject("bones"),rest.getAsJsonObject("bones"));}}
}
