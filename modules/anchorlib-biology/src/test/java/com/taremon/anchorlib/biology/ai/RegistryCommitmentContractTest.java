package com.taremon.anchorlib.biology.ai;
import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.lifecycle.*;
import com.taremon.anchorlib.biology.reproduction.*;
import com.taremon.anchorlib.biology.locomotion.*;
import com.taremon.anchorlib.identity.*;
import com.google.gson.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RegistryCommitmentContractTest {
 private static final class Organism implements BiologicalOrganism {
  final UUID id=UUID.randomUUID();final BiologicalDecisionState state=new BiologicalDecisionState();final GeneticState genes=new GeneticState(1);final AnimalLifeHistory life=new AnimalLifeHistory(false,1);final AnimalReproduction reproduction=new AnimalReproduction();
  Organism(){genes.set(Genome17.baseline());}
  public UUID ecologicalId(){return id;}public UUID anchorId(){return id;}public double ecologicalX(){return 0;}public double ecologicalY(){return 0;}public double ecologicalZ(){return 0;}public boolean ecologicallyActive(){return true;}public long ecologicalAge(){return 1000;}public double ecologicalTime(){return 1000;}public double ecologicalRate(){return 1;}public boolean mobile(){return true;}public double hungerScore(){return 1;}public double energyScore(){return 1;}public double happinessScore(){return 1;}public String readableLabel(){return "Fixture";}public Morph morph(){return new Morph(){public String id(){return "fixture:organism";}public Guild guild(){return new Guild("fixture:organism");}public String displayName(){return "Fixture";}};}
  public BiologicalDecisionState decisionState(){return state;}public GeneticState geneticState(){return genes;}public AnimalLifeHistory lifeHistoryState(){return life;}public AnimalReproduction reproductionState(){return reproduction;}public Set<LocomotionMode> locomotionModes(){return Set.of(LocomotionMode.GROUND);}public LocomotionMode currentLocomotionMode(){return LocomotionMode.GROUND;}public String biologicalIntent(){return state.commitment.action();}public String biologicalAction(){return biologicalIntent();}public String biologicalTarget(){return state.commitment.target().encoded();}public NormalizedUtility.Decision biologicalDecision(){return new NormalizedUtility.Decision(null,List.of());}public JsonObject biologicalSuitability(){var result=new JsonObject();result.addProperty("score",1);return result;}
 }
 private NormalizedUtility.Candidate proposal(String target,double benefit){return new NormalizedUtility.Candidate("MOVE",target,Genome17.Primary.RESOURCE,benefit,1,0,0,0,0,0,true,"");}
 @Test void incumbentIsReservedBeforeThreePerActionCap(){var organism=new Organism();organism.state.commitment=new UtilityEngine.Commitment("MOVE",TargetKey.parse("cell:99"),980,1);var registry=new IntentRegistry<List<NormalizedUtility.Candidate>>().register("fixture",(o,c)->c);var d=registry.decide(organism,List.of(proposal("cell:1",1),proposal("cell:2",1),proposal("cell:3",1),proposal("cell:99",.5)));assertEquals(3,d.evaluations().size());assertEquals("cell:99",d.chosen().candidate().target());}
 @Test void hardInterruptCannotBeDiscardedByEarlierProviders(){var organism=new Organism();var registry=new IntentRegistry<List<NormalizedUtility.Candidate>>().register("fixture",(o,c)->c);var supplied=new ArrayList<NormalizedUtility.Candidate>();for(int i=0;i<40;i++)supplied.add(new NormalizedUtility.Candidate("MOVE"+i,"cell:"+i,Genome17.Primary.RESOURCE,1,1,0,0,0,0,0,true,""));supplied.add(new NormalizedUtility.Candidate("ESCAPE","block:99",Genome17.Primary.SAFETY,1,1,0,0,0,0,0,true,"").interrupt(true));var d=registry.decide(organism,supplied);assertEquals(24,d.evaluations().size());assertEquals("ESCAPE",d.chosen().candidate().action());}
 @Test void failedExecutionDoesNotLeaveUnstartedNewCommitment(){var organism=new Organism();var previous=new UtilityEngine.Commitment("OLD",TargetKey.parse("cell:8"),900,1);organism.state.commitment=previous;var registry=new IntentRegistry<List<NormalizedUtility.Candidate>>().register("fixture",(o,c)->c);var d=registry.decide(organism,List.of(proposal("cell:1",1)));assertNull(registry.execute(organism,d,c->"READY",c->false));assertEquals(previous,organism.state.commitment);}

 @Test void unavailableProposalsCannotStarveAvailableActivityOfBudget(){var o=new Organism();var registry=new IntentRegistry<List<NormalizedUtility.Candidate>>().register("fixture",(a,c)->c);var supplied=new ArrayList<NormalizedUtility.Candidate>();for(int i=0;i<30;i++)supplied.add(new NormalizedUtility.Candidate("BLOCKED"+i,"cell:"+i,Genome17.Primary.RESOURCE,1,1,0,0,0,0,0,false,"not available"));supplied.add(new NormalizedUtility.Candidate("HABITAT","cell:99",Genome17.Primary.ENVIRONMENT,1,1,0,0,0,0,0,true,"measured improvement"));var d=registry.decide(o,supplied);assertEquals(24,d.evaluations().size());assertEquals("HABITAT",d.chosen().candidate().action());}
 @Test void noEligibleActionReleasesStaleRestCommitment(){var o=new Organism();o.state.commitment=new UtilityEngine.Commitment("REST",TargetKey.parse(""),900,1);var registry=new IntentRegistry<List<NormalizedUtility.Candidate>>().register("fixture",(a,c)->c);var d=registry.decide(o,List.of(new NormalizedUtility.Candidate("REST","",Genome17.Primary.ENERGY,1,0,0,0,0,0,0,true,"")));assertNull(d.chosen());assertNull(registry.execute(o,d,c->"READY",c->true));assertTrue(o.state.commitment.action().isEmpty());}
 @Test void failedTargetIsNotRetriedByAnotherActionInTheSameCycle(){
  var o=new Organism();var registry=new IntentRegistry<List<NormalizedUtility.Candidate>>().register("fixture",(a,c)->c);
  var first=proposal("cell:1",1);var same=new NormalizedUtility.Candidate("HUNT","cell:1",Genome17.Primary.RESOURCE,.9,1,0,0,0,0,0,true,"");var other=proposal("cell:2",.8);
  var decision=registry.decide(o,List.of(first,same,other));var attempted=new ArrayList<String>();
  var selected=registry.execute(o,decision,c->{attempted.add(c.target());return c.target().equals("cell:1")?"NO_ROUTE":"READY";},c->true);
  assertNotNull(selected);assertEquals("cell:2",selected.candidate().target());assertEquals(List.of("cell:1","cell:2"),attempted);
 }
 @Test void identicalOffersDoNotConsumeFamilyOrGlobalBudget(){
  var o=new Organism();
  var registry=new IntentRegistry<List<NormalizedUtility.Candidate>>().register("fixture",(a,c)->c);
  var supplied=new ArrayList<NormalizedUtility.Candidate>();
  var duplicate=proposal("cell:1",1);
  for(int i=0;i<30;i++) supplied.add(duplicate);
  supplied.add(proposal("cell:2",.9));
  supplied.add(proposal("cell:3",.8));
  var d=registry.decide(o,supplied);
  assertEquals(Set.of("cell:1","cell:2","cell:3"),
      d.evaluations().stream().map(e->e.candidate().target()).collect(java.util.stream.Collectors.toSet()));
  assertEquals(3,d.evaluations().size());
 }
 @Test void distinctOffersForSameTargetRetainTheirOwnMetadata(){
  var o=new Organism();
  var registry=new IntentRegistry<List<NormalizedUtility.Candidate>>().register("fixture",(a,c)->c);
  var d=registry.decide(o,List.of(proposal("cell:1",1),proposal("cell:1",.8),proposal("cell:2",.7)));
  assertEquals(3,d.evaluations().size());
 }
 @Test void identicalRejectedExecutionCannotExhaustPhysicalFallbackBudget(){
  var o=new Organism();
  var g=GeneticProfile.of(Genome17.baseline());
  var first=NormalizedUtility.evaluate(proposal("cell:1",1),g,false);
  var duplicate=NormalizedUtility.evaluate(proposal("cell:1",1),g,false);
  var other=NormalizedUtility.evaluate(proposal("cell:2",.9),g,false);
  var decision=new NormalizedUtility.Decision(first,List.of(first,duplicate,other));
  var visited=new ArrayList<String>();
  var selected=IntentRegistry.execute(o.state,o.id,1000,decision,c->"READY",c->{
    visited.add(c.target());return c.target().equals("cell:2");
  });
  assertSame(other,selected);
  assertEquals(List.of("cell:1","cell:2"),visited);
 }
 @Test void acceptedFallbackRetainsEmergencyAndEvaluationIdentity(){
  var g=GeneticProfile.of(Genome17.baseline());
  var first=NormalizedUtility.evaluate(proposal("cell:1",1),g,false);
  var other=NormalizedUtility.evaluate(proposal("cell:2",.9),g,false);
  var signal=new InstinctSignals.Signal(InstinctSignals.Hazard.RESPIRATION,
      InstinctSignals.Urgency.CRITICAL,1,10,Set.of("MOVE"),"fixture oxygen");
  var original=new NormalizedUtility.Decision(first,List.of(first,other),signal);
  var actual=original.withChosen(other);
  assertSame(other,actual.chosen());
  assertSame(signal,actual.emergency());
  assertEquals(original.evaluations(),actual.evaluations());
  assertFalse(actual.debug().get(0).getAsJsonObject().get("selected").getAsBoolean());
  assertTrue(actual.debug().get(1).getAsJsonObject().get("selected").getAsBoolean());
  assertSame(original,original.withChosen(first));
 }
 @Test void loadingLegacyDecisionReplacesFailuresFromPreviousState(){var state=new BiologicalDecisionState();var target=TargetKey.parse("block:123");state.failures.fail(target,100,"old route");state.load(new net.minecraft.nbt.CompoundTag(),"REST","",200);assertTrue(state.failures.entries().isEmpty());}
}
