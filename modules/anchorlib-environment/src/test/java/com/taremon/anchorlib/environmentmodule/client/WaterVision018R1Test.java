package com.taremon.anchorlib.environmentmodule.client;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class WaterVision018R1Test {
 @Test void crossingThePhysicalSurfaceCannotResetTheDisplacedWaterAdaptation(){var v=new WaterVision();float last=0;for(int i=0;i<600;i++){v.tick(true,true,i%2==0?0:1,false);float now=v.value(0);assertTrue(now>=last);assertTrue(now-last<=.0061);last=now;}assertEquals(1,last,1e-6);v.tick(true,true,0,false);assertEquals(1,v.value(0));}
 @Test void preservesInitialPhysicalAdaptationAndLeavesUnrelatedWaterAlone(){var v=new WaterVision();assertEquals(.35f,v.value(.35f));v.tick(true,true,.8f,false);assertTrue(v.value(0)>=.8f&&v.value(0)<.802f);v.tick(false,false,0,false);assertEquals(.24f,v.value(.24f));}
 @Test void leavingWaterDecaysAndSpectatorAdaptationHasTheVanillaRate(){var v=new WaterVision();for(int i=0;i<60;i++)v.tick(true,true,0,true);assertEquals(1,v.value(0),1e-6);v.tick(true,false,0,true);assertEquals(0,v.value(1));v.tick(true,true,0,true);assertEquals(1,v.value(0),1e-6);}
}
