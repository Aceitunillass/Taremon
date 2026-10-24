package com.taremon.anchorlib.psychology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ReportedMemory075Test {
 @Test void immediatelyEvictedHearsayDoesNotRemainInTheReportedIndex(){
  var m=new ExperienceMemory(1,MemoryDecayPolicy.exponential(1000));
  var personal=new MemoryKey("FOOD","personally-seen");
  m.observe(new ExperienceEvent(personal,new MemoryStrength(1),0),LearningRule.bounded(1));
  for(int i=0;i<2000;i++){
   var key=new MemoryKey("PLACE","heard-"+i);
   m.hear(new LearnedAssociation(key,new MemoryStrength(.001),0,1),.001);
   assertFalse(m.reported(key));assertFalse(m.contains(key));
  }
  assertEquals(1,m.size());assertTrue(m.contains(personal));
 }
 @Test void retainedHearsayStillPersistsAndPersonalObservationReplacesItsStatus(){
  var key=new MemoryKey("FOOD","shore");var m=new ExperienceMemory(2,MemoryDecayPolicy.exponential(1000));
  m.hear(new LearnedAssociation(key,new MemoryStrength(.5),0,1),.5);
  assertTrue(m.reported(key));var restored=new ExperienceMemory(2,MemoryDecayPolicy.exponential(1000));
  restored.load(m.save());assertTrue(restored.reported(key));
  restored.observe(new ExperienceEvent(key,new MemoryStrength(.8),1),LearningRule.bounded(1));
  assertFalse(restored.reported(key));assertTrue(restored.contains(key));
 }
}
