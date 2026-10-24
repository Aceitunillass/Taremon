package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ActionBudgetTest {
 @Test void ordinaryProgressCanContinue(){assertEquals("",ShoreActionPolicy.reason(900,800,300,320,6,6,6,200,2400));assertEquals("",ShoreActionPolicy.reason(900,800,950,960,6,6,6,200,2400));}
 @Test void spendingDoesNotCancelBeforeCompletion(){assertEquals("",ShoreActionPolicy.reason(900,650,300,320,6,6,6,200,2400));assertEquals("critically low energy",ShoreActionPolicy.reason(300,80,300,320,6,6,6,200,2400));}
 @Test void ordinaryHungerAndElapsedTimeDoNotCancel(){assertEquals("",ShoreActionPolicy.reason(900,850,300,500,6,6,6,200,2400));assertEquals("",ShoreActionPolicy.reason(900,850,300,350,6,6,6,2400,2400));assertEquals("critical hunger",ShoreActionPolicy.reason(900,850,300,1000,6,6,6,2400,2400));}
 @Test void DamageOverridesOtherCosts(){assertEquals("health loss",ShoreActionPolicy.reason(900,800,300,400,6,4,6,200,2400));assertEquals("health loss",ShoreActionPolicy.reason(900,800,300,400,2,1.5f,2,200,2400));}
 @Test void ApproachDrillAndFeedShareBudget(){assertEquals(ShoreActionPolicy.family("APPROACH_PREY"),ShoreActionPolicy.family("DRILLING"));assertEquals(ShoreActionPolicy.family("DRILLING"),ShoreActionPolicy.family("FEED"));assertEquals("",ShoreActionPolicy.family("SHELL_FLEE"));assertEquals("",ShoreActionPolicy.family("SEEK_WATER"));}
 @Test void BuriedPreyCannotBeAcquiredOrRetained(){assertTrue(ShoreActionPolicy.hiddenPrey(0,"BURROWING"));assertTrue(ShoreActionPolicy.hiddenPrey(0,"BURIED"));assertTrue(ShoreActionPolicy.hiddenPrey(.5f,"IDLE"));assertFalse(ShoreActionPolicy.hiddenPrey(0,"FILTERING"));}

 @Test void NeedsUseTenthsOnA100PointScale(){assertEquals(100,ShoreActionPolicy.points(1000));assertEquals(0,ShoreActionPolicy.points(0));assertEquals(32.7,ShoreActionPolicy.points(327),1e-10);}
 @Test void starvingAnimalsRetainTheActionsThatCanActuallySaveThem(){for(String action:java.util.List.of("HUNT","FORAGE","FEED","FILTER","GRAZE_OPAL","EXPLORE","HABITAT","ESCAPE"))assertTrue(ShoreActionPolicy.nutritionOrSurvivalTravel(action),action);for(String action:java.util.List.of("SHELL_PLAY","SOCIAL","COURT","TERRITORY"))assertFalse(ShoreActionPolicy.nutritionOrSurvivalTravel(action),action);}
}
