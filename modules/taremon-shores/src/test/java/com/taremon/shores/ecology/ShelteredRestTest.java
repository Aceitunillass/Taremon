package com.taremon.shores.ecology;
import com.taremon.shores.client.GullPose;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ShelteredRestTest {
 @Test void onlyCompletedRetractionHidesAnatomy(){for(String s:new String[]{"RETRACTED","HOLDFAST_RETRACTED","REST_FILTERING","BURIED_REST"})assertTrue(ShelteredRest.hidden(s));for(String s:new String[]{"RETRACTING","FILTERING","COURTSHIP","EMERGING"})assertFalse(ShelteredRest.hidden(s));}
 @Test void evenBriefSocialActionsPayOneUnitButSleepDoesNot(){assertEquals(1,ShelteredRest.activationCost("SOCIAL","SOCIAL"));assertEquals(1,ShelteredRest.activationCost("COURT","COURTSHIP"));assertEquals(0,ShelteredRest.activationCost("REST","RETRACTING"));assertEquals(0,ShelteredRest.activationCost("RECOVER","RECOVER"));}
 @Test void onlyRestOrRecoveryRestoresEnergy(){assertTrue(ShelteredRest.recovers("REST","REST"));assertTrue(ShelteredRest.recovers("RECOVER","IDLE"));for(String s:new String[]{"SOCIAL","COURT","PREEN","FORAGE_SCAN","INCUBATE","GUARD_NEST"})assertFalse(ShelteredRest.recovers(s,s));}
 @Test void adultAndChickSleepWithTuckedHeadOnActualBones(){for(boolean baby:new boolean[]{false,true}){var pose=GullPose.at(baby?"CHICK_REST":"REST",20,false,baby);assertFalse(pose.containsKey("left_eye"));assertFalse(pose.containsKey("right_eye"));assertTrue(pose.get("head").y()>1);assertTrue(pose.get("root").offsetY()<-.8);assertEquals(0,pose.get("left_leg").x());}}
}
