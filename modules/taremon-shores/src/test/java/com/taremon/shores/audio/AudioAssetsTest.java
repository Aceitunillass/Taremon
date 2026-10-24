package com.taremon.shores.audio;
import com.google.gson.*;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class AudioAssetsTest {
 private static final Path ASSETS=Path.of("src/main/resources/assets");
 private static JsonObject read(String path)throws Exception{return JsonParser.parseString(Files.readString(ASSETS.resolve(path))).getAsJsonObject();}
 @Test void allThirtyEightEventsHaveValidOggFilesAndStreamPolicy()throws Exception{
  var sounds=read("taremon_shores/sounds.json");assertEquals(50,sounds.size());int voices=0,ambience=0,music=0,whale=0;
  for(var entry:sounds.entrySet()){
   String event=entry.getKey();if(event.startsWith("fauna."))voices++;else if(event.startsWith("ambience."))ambience++;else if(event.startsWith("whale.syllable."))whale++;else music++;
   var sound=entry.getValue().getAsJsonObject().getAsJsonArray("sounds").get(0).getAsJsonObject();byte[] bytes=Files.readAllBytes(ASSETS.resolve("taremon_shores/sounds/"+sound.get("name").getAsString().split(":")[1]+".ogg"));assertEquals("OggS",new String(bytes,0,4,java.nio.charset.StandardCharsets.US_ASCII));
   int channels=-1;for(int i=0;i<Math.min(bytes.length-12,512);i++)if(bytes[i]==1&&new String(bytes,i+1,6,java.nio.charset.StandardCharsets.US_ASCII).equals("vorbis")){channels=bytes[i+11];break;}assertTrue(channels==1||channels==2);
   if(event.startsWith("fauna.")){assertEquals(1,channels,"Positional animal voices must be mono");assertFalse(sound.get("stream").getAsBoolean());}if(event.startsWith("music."))assertTrue(sound.get("stream").getAsBoolean());
  }
  assertEquals(12,whale);assertEquals(18,voices);assertEquals(14,ambience);assertEquals(6,music);
 }
 @Test void replacedVanillaEventsUseSuppliedAssetsAndAllSubtitlesExist()throws Exception{
  var aliases=read("minecraft/sounds.json");for(var entry:aliases.entrySet()){var value=entry.getValue().getAsJsonObject();assertTrue(value.get("replace").getAsBoolean());assertTrue(value.getAsJsonArray("sounds").get(0).getAsJsonObject().get("name").getAsString().startsWith("taremon_shores:"));}
  assertTrue(aliases.has("weather.rain")&&aliases.has("weather.rain.above")&&aliases.has("entity.lightning_bolt.thunder")&&aliases.has("ambient.underwater.enter"));
  var es=read("taremon_shores/lang/es_es.json");var en=read("taremon_shores/lang/en_us.json");for(var entry:read("taremon_shores/sounds.json").entrySet()){var event=entry.getValue().getAsJsonObject();if(event.has("subtitle")){String key=event.get("subtitle").getAsString();assertTrue(es.has(key),key);assertTrue(en.has(key),key);}}
 }
}
