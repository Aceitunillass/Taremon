package com.taremon.anchorlib.ai;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class DecisionContractTest {
 private UtilityEngine.Scored row(String action,String target,double score,boolean allowed,boolean interrupt){var p=new UtilityEngine.ActionProposal(action,TargetKey.parse(target),"TEST",score,0,0,0,0,0,UtilityEngine.Profile.GENERAL,allowed,"",interrupt);return new UtilityEngine.Scored(p,score,0,0,score,allowed,"");}
 private final UtilityEngine.Policy policy=new UtilityEngine.Policy(.26,.1365,36,.075,.045);
 @Test void actionMarginAndTargetMarginAreDistinct(){var current=row("MOVE","cell:1",.5,true,false);var same=row("MOVE","cell:2",.55,true,false);var other=row("WAIT","cell:2",.55,true,false);var commit=new UtilityEngine.Commitment("MOVE",TargetKey.parse("cell:1"),0,1);assertSame(same,UtilityEngine.select(List.of(current,same),commit,policy,40).chosen());assertSame(current,UtilityEngine.select(List.of(current,other),commit,policy,40).chosen());}
 @Test void duplicateIncumbentKeepsHighestEligibleScore(){
  var weak=row("MOVE","cell:1",.40,true,false);
  var strong=row("MOVE","cell:1",.80,true,false);
  var challenger=row("MOVE","cell:2",.82,true,false);
  var commit=new UtilityEngine.Commitment("MOVE",TargetKey.parse("cell:1"),0,1);
  assertSame(strong,UtilityEngine.select(List.of(weak,challenger,strong),commit,policy,1).chosen());
  assertSame(strong,UtilityEngine.select(List.of(weak,challenger,strong),commit,policy,40).chosen());
 }
 @Test void duplicateIncumbentCannotBypassFeasibilityOrEmergency(){
  var invalid=row("MOVE","cell:1",.99,false,false);
  var weak=row("MOVE","cell:1",.40,true,false);
  var strong=row("MOVE","cell:1",.80,true,false);
  var emergency=row("ESCAPE","cell:2",.10,true,true);
  var commit=new UtilityEngine.Commitment("MOVE",TargetKey.parse("cell:1"),0,1);
  assertSame(strong,UtilityEngine.select(List.of(invalid,weak,strong),commit,policy,1).chosen());
  assertSame(emergency,UtilityEngine.select(List.of(invalid,weak,strong,emergency),commit,policy,1).chosen());
 }
 @Test void minimumCommitCannotRetainInvalidTarget(){var current=row("MOVE","cell:1",.8,false,false);var other=row("WAIT","",.3,true,false);assertSame(other,UtilityEngine.select(List.of(current,other),new UtilityEngine.Commitment("MOVE",TargetKey.parse("cell:1"),0,1),policy,1).chosen());}
 @Test void minimumCommitHoldsAgainstOrdinaryChallenger(){var current=row("MOVE","cell:1",.4,true,false);var challenger=row("WAIT","",1,true,false);assertSame(current,UtilityEngine.select(List.of(current,challenger),new UtilityEngine.Commitment("MOVE",TargetKey.parse("cell:1"),0,1),policy,35).chosen());}
 @Test void physicalEmergencyInterruptsCommitmentButCannotOverrideGate(){var current=row("MOVE","cell:1",.9,true,false);var blocked=row("ESCAPE","cell:3",1,false,true);var emergency=row("ESCAPE","cell:2",.1,true,true);var commit=new UtilityEngine.Commitment("MOVE",TargetKey.parse("cell:1"),0,1);assertSame(current,UtilityEngine.select(List.of(current,blocked),commit,policy,1).chosen());assertSame(emergency,UtilityEngine.select(List.of(current,emergency),commit,policy,1).chosen());}
 @Test void everyProfileUsesMultiplicativePenalty(){var p=new UtilityEngine.ActionProposal("X",TargetKey.parse("cell:3"),"TEST",.8,.5,.4,.3,.2,.1,UtilityEngine.Profile.GENERAL,true,"",false);assertEquals(.8*(1-(.30*.5+.30*.4+.18*.3+.14*.2+.08*.1)),UtilityEngine.score(p),1e-12);}
 @Test void jitterIsStableWithinEpochAndBounded(){var id=UUID.randomUUID();var key=TargetKey.parse("cell:1");assertEquals(UtilityEngine.ambientJitter(id,1,"MOVE",key),UtilityEngine.ambientJitter(id,199,"MOVE",key));for(int i=0;i<100;i++)assertTrue(Math.abs(UtilityEngine.ambientJitter(id,i*200,"MOVE",key))<=.015);}
 @Test void failureEscalatesAndSuccessResets(){var m=new FailedTargetMemory();var k=TargetKey.parse("block:123");m.fail(k,0,"NO_ROUTE");assertTrue(m.blocked(k,399));assertFalse(m.blocked(k,400));m.fail(k,400,"NO_ROUTE");assertEquals(1200,m.entries().get(k).until());m.fail(k,1200,"NO_ROUTE");assertEquals(2800,m.entries().get(k).until());m.success(k);m.fail(k,1201,"NO_ROUTE");assertEquals(1601,m.entries().get(k).until());}
 @Test void failureNbtRestoresStableKeysAndHasFiniteCapacity(){var m=new FailedTargetMemory();for(int i=0;i<100;i++)m.fail(TargetKey.parse("cell:"+i),0,"BLOCKED");assertEquals(32,m.entries().size());var restored=new FailedTargetMemory();restored.load(m.save());assertEquals(m.entries(),restored.entries());}
 @Test void spatialBucketsUpdateAndRemoveWithoutGhostTargets(){var index=new SpatialIndex<String>(4);var a=UUID.randomUUID();var b=UUID.randomUUID();index.update(a,0,0,0,"a");index.update(b,2,0,0,"b");assertEquals(List.of("a","b"),index.query(0,0,0,3,16,v->true));index.update(a,100,0,0,"a");assertEquals(List.of("b"),index.query(0,0,0,3,16,v->true));index.remove(b);assertTrue(index.query(0,0,0,3,16,v->true).isEmpty());}
 @Test void targetSerializationRetainsIdentity(){for(String key:List.of("","cell:1","block:-2",UUID.randomUUID().toString(),"food:13:PHYTOPLANKTON"))assertEquals(TargetKey.parse(key),TargetKey.parse(TargetKey.parse(key).encoded()));}
}
