package com.taremon.anchorlib.biology.organism;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class HydrationStateTest {
 @Test void marineAndAmphibiousAnimalsNeverAcquireThirst(){for(var requirement:new WaterRequirement[]{WaterRequirement.MARINE,WaterRequirement.AMPHIBIOUS}){var s=new HydrationState();assertEquals(0,s.advance(requirement,100000,5600,1,1,true));assertEquals(1,s.water);assertEquals(0,s.emptyTicks);}}
 @Test void pauseDoesNotConsumeWaterOrAdvanceExposure(){var s=new HydrationState();s.water=0;assertEquals(0,s.advance(WaterRequirement.TERRESTRIAL_AERIAL,10000,5600,1,1,false));assertEquals(0,s.emptyTicks);}
 @Test void damageNeedsQuarterDayEmptyAndExposed(){var s=new HydrationState();s.water=0;assertEquals(0,s.advance(WaterRequirement.TERRESTRIAL_AERIAL,1400,5600,.9,0,true));assertEquals(1400,s.exposedEmptyTicks);assertEquals(1,s.advance(WaterRequirement.TERRESTRIAL_AERIAL,700,5600,.9,0,true),1e-10);}
 @Test void coolDarkEmptinessAloneDoesNotKill(){var s=new HydrationState();s.water=0;assertEquals(0,s.advance(WaterRequirement.TERRESTRIAL_AERIAL,20000,5600,.5,0,true));assertEquals(0,s.exposedEmptyTicks);assertEquals(0,s.advance(WaterRequirement.TERRESTRIAL_AERIAL,1399,5600,.5,1,true));assertTrue(s.advance(WaterRequirement.TERRESTRIAL_AERIAL,2,5600,.5,1,true)>0);}
 @Test void timestepAndSimulationSpeedDoNotChangeWaterBalance(){var coarse=new HydrationState();var fine=new HydrationState();double a=coarse.advance(WaterRequirement.TERRESTRIAL_AERIAL,26000,5600,.8,.8,true),b=0;for(int i=0;i<26000;i++)b+=fine.advance(WaterRequirement.TERRESTRIAL_AERIAL,1,5600,.8,.8,true);assertEquals(coarse.water,fine.water,1e-10);assertEquals(coarse.emptyTicks,fine.emptyTicks,1e-6);assertEquals(a,b,1e-7);}
 @Test void foodAndRealDrinkingAreBoundedAndPersisted(){var s=new HydrationState();s.water=0;s.emptyTicks=2000;s.exposedEmptyTicks=1500;assertEquals(.035,s.food(.1),1e-10);assertEquals(0,s.emptyTicks);assertEquals(.965,s.drink(1000),1e-10);assertEquals(1,s.water);s.advance(WaterRequirement.TERRESTRIAL_AERIAL,2000,5600,.5,0,true);var tag=new CompoundTag();s.save(tag);var copy=new HydrationState();copy.load(tag);assertEquals(s.water,copy.water);copy.load(new CompoundTag());assertEquals(1,copy.water);}
}
