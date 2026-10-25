package com.taremon.shores.client;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.ecology.ShoreMorph;
import java.util.*;
import org.junit.jupiter.api.Test;
class BabySnailShelterVisibilityTest {
 @Test void transparentSnailNeverErasesItsHeadAcrossRestRetractionAndEmergence(){
  for(String state:List.of("REST","SLEEP","BABY_REST","RETRACTING","RETRACTED","REST_FILTERING","BURIED_REST","EXPLORE")){
   var pose=BabyPose.at(ShoreMorph.TURBAN_SNAIL,state,12,false,false);
   assertFalse(pose.get("head").hidden(),state);assertFalse(pose.get("eyes").hidden(),state);assertFalse(pose.get("body").hidden(),state);
  }
  assertTrue(BabyPose.at(ShoreMorph.HERMIT_CRAB,"RETRACTED",12,false,false).get("head").hidden(),"Other existing opaque shelter poses retain their contract");
 }
}
