package com.taremon.shores.audio;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AnimalSpeech018Test {
 private FaunaSoundPolicy.Context c(String action,boolean alarm){return new FaunaSoundPolicy.Context("GULL",action,true,false,false,false,alarm,false);}
 @Test void foodCaptionsRequireAnActualFoodContext(){assertEquals("FOOD",AnimalSpeech.meaning("gull_chick_call",c("CHICK_BEG",false)));assertEquals("CONTACT",AnimalSpeech.meaning("gull_chick_call",c("CHICK_IDLE",false)));assertEquals("DANGER",AnimalSpeech.meaning("gull_chick_call",c("CHICK_BEG",true)));assertEquals("FAMILY",AnimalSpeech.meaning("gull_family_call",c("GUARD_NEST",false)));}
 @Test void everyRegisteredFaunaSoundHasACaptionButUnknownSoundsDoNot()throws Exception{try(var in=getClass().getResourceAsStream("/assets/taremon_shores/sounds.json")){var sounds=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in)).getAsJsonObject();int count=0;for(String cue:sounds.keySet())if(cue.startsWith("fauna.")){assertNotNull(AnimalSpeech.meaning(cue.substring(6),c("IDLE",false)),cue);count++;}assertEquals(18,count);}assertNull(AnimalSpeech.meaning("music.or.unknown",c("IDLE",false)));}
}
