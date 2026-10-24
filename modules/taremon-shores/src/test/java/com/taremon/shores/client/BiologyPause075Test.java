package com.taremon.shores.client;
import com.taremon.shores.biology.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class BiologyPause075Test {
 private BiologyClient.View view(float speed){var v=new BiologyClient.View();v.header=new BiologyNetwork.Snapshot(new UUID(75,1),"minecraft:overworld",0,0,0,0,speed,false,false,List.of(),List.of());return v;}
 @Test void clientTicksDuringPauseDoNotAdvanceVisualOrEcologicalAnimationTime(){
  for(float speed:new float[]{.5f,1f,2f,3f}){
   var v=view(speed);v.visualClock=12.5;v.time=200;
   for(int i=0;i<1200;i++)v.advanceClock(true);
   assertEquals(12.5,v.visualClock);assertEquals(200,v.time);
   v.advanceClock(false);assertEquals(12.5+speed,v.visualClock);assertEquals(200+speed,v.time);
  }
 }
 @Test void anchorPauseRemainsIndependentOfTheMinecraftMenu(){var v=view(0);for(int i=0;i<100;i++)v.advanceClock(false);assertEquals(0,v.time);assertEquals(0,v.visualClock);}
}
