package com.taremon.anchorlib.biology.environment;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import net.minecraft.world.phys.Vec3;
class SettlementFlow0797Test {
 @Test void compensatesWeakCurrentWithoutOvershooting(){var move=FlowLocomotion.approach(new Vec3(.044,0,0),new Vec3(.044,0,0),.08);assertEquals(.044,move.x,1e-12);}
 @Test void strongFlowRemainsStrongerThanStroke(){var move=FlowLocomotion.approach(new Vec3(.03,0,0),new Vec3(.2,0,0),.08);assertEquals(.12,move.x,1e-12);assertEquals(.08,move.subtract(new Vec3(.2,0,0)).length(),1e-12);}
 @Test void zeroStrokeOnlyDrifts(){assertEquals(new Vec3(.2,0,0),FlowLocomotion.approach(new Vec3(.03,0,0),new Vec3(.2,0,0),0));}
}
