package com.taremon.anchorlib.biology.ai;

import static org.junit.jupiter.api.Assertions.*;
import static com.taremon.anchorlib.biology.ai.BrainContractFixtures.*;
import static com.taremon.anchorlib.biology.ai.InstinctSignals.Hazard.*;
import static com.taremon.anchorlib.biology.ai.InstinctSignals.Urgency.*;
import com.taremon.anchorlib.ai.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ActionArbiterTest {
  final ActionArbiter arbiter = new ActionArbiter();
  @Test void criticalRespirationOverridesMemoryPreferenceEvenAtMaximumConsciousness() {
    var signals = new InstinctSignals(List.of(signal(RESPIRATION,CRITICAL,.95,40,"SURFACE")));
    for (double c : new double[]{0,.5,1}) {
      var decision = arbiter.resolve(context(c), signals,
          List.of(proposal("EXPLORE",1,1), proposal("SURFACE",.01,-1)), POLICY);
      assertEquals("SURFACE",decision.selection().chosen().proposal().action());
      assertTrue(decision.selection().chosen().proposal().hardInterrupt());
    }
  }
  @Test void anImpossibleEmergencyRouteNeverFallsBackToUnrelatedExploration() {
    var signals = new InstinctSignals(List.of(signal(RESPIRATION,CRITICAL,1,0,"SURFACE")));
    var impossible = new ActionArbiter.Proposal(action("SURFACE",false,true),1,1,1);
    var r = arbiter.resolve(context(1),signals,List.of(impossible,proposal("EXPLORE",1,1)),POLICY);
    assertEquals(ActionArbiter.Status.NO_FEASIBLE_ACTION,r.status());
    assertNull(r.selection().chosen());assertTrue(r.emergency().isPresent());
  }
  @Test void noncriticalDangerRemainsNegotiableAndMemoryCanFavourCautionOrRisk() {
    var signals = new InstinctSignals(List.of(signal(DAMAGE,ELEVATED,.2,1000,"HIDE")));
    for (double sign : new double[]{-1,1}) {
      var r = arbiter.resolve(context(1),signals,
          List.of(proposal("HIDE",.6,-sign),proposal("EXPLORE",.6,sign)),POLICY);
      assertEquals(sign > 0 ? "EXPLORE" : "HIDE",r.selection().chosen().proposal().action());
      assertTrue(r.emergency().isEmpty());
    }
  }
  @Test void providerFlagsCannotInventCriticalAuthorityAndMemoryCannotRemovePhysicalGates() {
    var fake = new ActionArbiter.Proposal(action("COURT",true,true),.01,.01,0);
    var blocked = new ActionArbiter.Proposal(action("WALK_THROUGH_WALL",false,true),1,1,1);
    var r = arbiter.resolve(context(.5),InstinctSignals.NONE,
        List.of(fake,blocked,proposal("REST",.8,0)),POLICY);
    assertEquals("REST",r.selection().chosen().proposal().action());
    assertTrue(fake.action().hardInterrupt(),"Input is immutable; the arbiter does not modify it");
  }
  @Test void physicalDeadlinesPrecedeObjectiveRiskAndCannotBeChangedByPreferences() {
    var water = signal(HYDRATION,CRITICAL,.7,3,"DRINK");
    var signals = new InstinctSignals(List.of(signal(RESPIRATION,CRITICAL,.99,20,"SURFACE"),water));
    assertSame(water,signals.emergency().orElseThrow());
    var r = arbiter.resolve(context(1),signals,
        List.of(proposal("SURFACE",1,1),proposal("DRINK",0,-1)),POLICY);
    assertEquals("DRINK",r.selection().chosen().proposal().action());
  }
  @Test void negotiatedActionsRetainCoreHysteresisButRealEmergenciesInterruptIt() {
    var old = new UtilityEngine.Commitment("REST",TargetKey.parse("cell:12"),99,7);
    var proposals = List.of(proposal("REST",.4,0),proposal("SURFACE",1,0));
    assertEquals("REST",arbiter.resolve(context(.5,old),InstinctSignals.NONE,proposals,POLICY)
        .selection().chosen().proposal().action());
    var emergency = new InstinctSignals(List.of(signal(RESPIRATION,CRITICAL,1,5,"SURFACE")));
    assertEquals("SURFACE",arbiter.resolve(context(.5,old),emergency,proposals,POLICY)
        .selection().chosen().proposal().action());
  }
  @Test void unnormalizedValuesAndDuplicatePhysicalReportsAreRejected() {
    assertThrows(IllegalArgumentException.class, () -> proposal("REST",Double.NaN,0));
    assertThrows(IllegalArgumentException.class, () -> proposal("REST",1,1.01));
    assertThrows(IllegalArgumentException.class, () -> signal(DAMAGE,URGENT,.5,-1,"HIDE"));
    assertThrows(IllegalArgumentException.class, () -> new InstinctSignals(List.of(
        signal(DAMAGE,URGENT,.5,20,"HIDE"),signal(DAMAGE,CRITICAL,.8,10,"HIDE"))));
  }

  @Test void measuredCriticalConstraintsSurviveEvenIfAControllerSuppliesNoEmergency() {
    var measured = new InstinctSignals(List.of(signal(RESPIRATION,CRITICAL,.95,40,"SURFACE")));
    var c = observed(context(1),new DecisionContext.Observations(measured,List.of(),Map.of(),List.of()));
    var r = arbiter.resolve(c,InstinctSignals.NONE,
        List.of(proposal("EXPLORE",1,1),proposal("SURFACE",0,-1)),POLICY);
    assertEquals("SURFACE",r.selection().chosen().proposal().action());
  }

  @Test void configuredInfluenceCurveIsUsedWithoutChangingTheTypesFixedConsciousness() {
    var c=context(.25);
    var proposals=List.of(new ActionArbiter.Proposal(action("REFLEX",true,false),1,0,0),
        new ActionArbiter.Proposal(action("INVESTIGATE",true,false),0,1,0));
    assertEquals("REFLEX",arbiter.resolve(c,InstinctSignals.NONE,proposals,POLICY)
        .selection().chosen().proposal().action());
    var curve=new BrainProfile.InfluenceCurve(new BrainProfile.InfluenceWeights(.4,.4,.2),
        new BrainProfile.InfluenceWeights(.1,.5,.4));
    assertEquals("INVESTIGATE",new ActionArbiter(curve).resolve(c,InstinctSignals.NONE,proposals,POLICY)
        .selection().chosen().proposal().action());
    assertEquals(.25,c.profile().consciousness());
  }
  @Test void neutralSubconsciousDoesNotDepressTheSameObjectiveValueAsConsciousnessChanges() {
    for (double consciousness : new double[]{0, .25, .5, .75, 1}) {
      var decision = arbiter.resolve(context(consciousness), InstinctSignals.NONE,
          List.of(proposal("FORAGE", .8, 0)), POLICY);
      assertNotNull(decision.selection().chosen());
      assertEquals(.8, decision.selection().chosen().score(), 1e-12,
          "Absent learning is neutral, not a loss of baseline motivation at C=" + consciousness);
    }
  }

  @Test void memoryStillModulatesBothSignsAndIncreasesWithConsciousness() {
    double previousPositive = Double.NEGATIVE_INFINITY;
    double previousNegative = Double.POSITIVE_INFINITY;
    for (double consciousness : new double[]{0, .5, 1}) {
      double positive = arbiter.resolve(context(consciousness), InstinctSignals.NONE,
          List.of(proposal("FORAGE", .5, .4)), POLICY).selection().chosen().score();
      double negative = arbiter.resolve(context(consciousness), InstinctSignals.NONE,
          List.of(proposal("FORAGE", .5, -.4)), POLICY).selection().chosen().score();
      assertTrue(positive >= previousPositive);
      assertTrue(negative <= previousNegative);
      assertTrue(positive > .5 && negative < .5);
      previousPositive = positive;
      previousNegative = negative;
    }
  }

  @Test void elementaryAssociationsCanChangeNegotiableChoicesAtZeroConsciousness() {
    assertEquals("FAMILIAR_FOOD",arbiter.resolve(context(0),InstinctSignals.NONE,
        List.of(proposal("UNKNOWN_FOOD",.5,-1),proposal("FAMILIAR_FOOD",.5,1)),POLICY)
        .selection().chosen().proposal().action());
  }
}
