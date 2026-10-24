package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SpongeMetabolismTest {
 @Test void restingNeedsRecoveredEnergy(){assertFalse(SpongeMetabolism.eat(500,699,true));assertTrue(SpongeMetabolism.eat(500,700,true));assertFalse(SpongeMetabolism.eat(99,900,false));}
 @Test void actualEatingConsumesSourceGradually(){assertEquals(100,SpongeMetabolism.remaining(100,0));assertTrue(SpongeMetabolism.remaining(100,200)<100);assertEquals(0,SpongeMetabolism.remaining(100,2200));}
 @Test void eatingAndRestingCyclesReachMaturityWithoutEcosystemFood(){int h=500,e=900,fed=0;boolean rest=false;for(int t=0;t<1200&&fed<2200;t++){h=Math.min(1000,h+2);if(SpongeMetabolism.eat(h,e,rest)){rest=false;h=Math.max(0,h-8);e=Math.max(0,e-20);fed+=20;}else{rest=true;e=Math.min(1000,e+20);}}assertEquals(2200,fed);}
}
