package com.taremon.shores.ecology;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.shores.genetics.*;import com.taremon.anchorlib.biology.genetics.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GullHabitatTest {
 final GeneticProfile g=GeneticProfile.of(Genome17.baseline());
 @Test void chickCannotCompensateMissingSupportWithFood(){var r=HabitatProfiles.gull(HabitatProfiles.Context.BABY,new HabitatProfiles.GullInputs(true,.5,true,false,true,1,0),g);assertEquals(0,r.score());assertEquals("support",r.limiting());}
 @Test void allStagesExcludeWaterAndBlockedSpace(){for(var stage:HabitatProfiles.Context.values()){assertEquals(0,HabitatProfiles.gull(stage,new HabitatProfiles.GullInputs(true,.5,false,true,true,1,0),g).score());assertEquals(0,HabitatProfiles.gull(stage,new HabitatProfiles.GullInputs(true,.5,true,true,false,1,0),g).score());}}
 @Test void airProfileIsIndependentOfAquaticOxygenAndAllowsAdultFlight(){var r=HabitatProfiles.gull(HabitatProfiles.Context.ADULT,new HabitatProfiles.GullInputs(true,.5,true,false,true,1,0),g);assertEquals(1,r.score());assertFalse(r.factors().containsKey("oxygen"));assertFalse(r.factors().containsKey("salinity"));}
 @Test void weakestFoodOrThreatFactorLimitsHabitat(){assertEquals(.2,HabitatProfiles.gull(HabitatProfiles.Context.ADULT,new HabitatProfiles.GullInputs(true,.5,true,true,true,.2,0),g).score(),1e-9);assertEquals(.1,HabitatProfiles.gull(HabitatProfiles.Context.ADULT,new HabitatProfiles.GullInputs(true,.5,true,true,true,1,.9),g).score(),1e-9);}
}
