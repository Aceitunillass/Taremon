package com.taremon.anchorlib.biology.ai;
import com.taremon.anchorlib.ai.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GoalAttribution075Test {
 private final UUID animal=new UUID(75,1),first=new UUID(75,2),other=new UUID(75,3);
 private BiologicalDecisionState state(){var s=new BiologicalDecisionState();s.commitment=new UtilityEngine.Commitment("HUNT",new TargetKey.EntityTarget(first),0,1);return s;}
 @Test void failureForAnotherTargetDoesNotCancelTheCurrentTask(){
  var s=state();var recover=new AtomicInteger();
  var status=s.brain.pulse(animal,20,0,()->"READY",()->s.outcome(new ActionOutcome("HUNT",new TargetKey.EntityTarget(other),ActionOutcome.Kind.FAIL_TARGET,0,0,0,0,"other target lost"),20,animal),()->false,why->recover.incrementAndGet());
  assertEquals(GoalExecution.Status.RUNNING,status);assertEquals(0,recover.get());
  assertTrue(s.failures.blocked(new TargetKey.EntityTarget(other),20));
  assertFalse(s.failures.blocked(new TargetKey.EntityTarget(first),20));
 }
 @Test void aMatchingFailureWithoutTextStillFailsAndIsNotRecordedTwice(){
  for(String reason:Arrays.asList("",null)){
   var s=state();var recover=new ArrayList<String>();
   var status=s.brain.pulse(animal,20,0,()->"READY",()->s.outcome(new ActionOutcome("HUNT",new TargetKey.EntityTarget(first),ActionOutcome.Kind.FAIL_ROUTE,0,0,0,0,reason),20,animal),()->false,recover::add);
   assertEquals(GoalExecution.Status.FAILURE,status);assertEquals(List.of("FAIL_ROUTE"),recover);
   assertEquals(1,s.failures.entries().get(new TargetKey.EntityTarget(first)).count());
  }
 }
}
