package com.taremon.shores.biology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.biology.environment.FlowResponse;
import com.taremon.anchorlib.environment.FlowVector;
import net.minecraft.world.phys.Vec3;
class JellyfishFlowTest {
 @Test void restingDriftHasNoPropulsionCost(){var flow=new FlowVector(.8,.2,-.4);var effect=FlowResponse.evaluate(CurrentDrift.traits(false),0,0,0,flow);assertEquals(.8*.025,effect.driftX(),1e-12);assertEquals(.2*.025,effect.driftY(),1e-12);assertEquals(-.4*.025,effect.driftZ(),1e-12);assertEquals(0,CurrentDrift.effort(Vec3.ZERO,flow,1));}
 @Test void resistingTheCurrentCostsAndReducesDrift(){var flow=new FlowVector(1,0,0);var prop=new Vec3(-.02,0,0);var idle=FlowResponse.evaluate(CurrentDrift.traits(false),0,0,0,flow);var active=FlowResponse.evaluate(CurrentDrift.traits(true),prop.x,0,0,flow);assertTrue(active.driftX()<idle.driftX());assertTrue(CurrentDrift.effort(prop,flow,1)>CurrentDrift.effort(prop,FlowVector.ZERO,1));assertTrue(CurrentDrift.effort(prop,flow,1)>CurrentDrift.effort(prop,new FlowVector(.2,0,0),1));}
 @Test void actualPropulsionAndSimulationRateAreChargedOnce(){var prop=new Vec3(.02,0,0);var flow=new FlowVector(-.5,0,0);assertEquals(.02,CurrentDrift.effort(prop,FlowVector.ZERO,1),1e-12);assertEquals(2*CurrentDrift.effort(prop,flow,1),CurrentDrift.effort(prop.scale(2),flow,2),1e-12);assertEquals(0,CurrentDrift.effort(prop,flow,0));}
}
