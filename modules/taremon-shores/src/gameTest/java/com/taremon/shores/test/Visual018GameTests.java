package com.taremon.shores.test;
import com.taremon.shores.ecology.*;
import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.anchorlib.environmentmodule.structure.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("taremon_visual018_qa") @PrefixGameTestTemplate(false)
public final class Visual018GameTests {
 private static EcosystemData.Anchor scene(GameTestHelper h){var l=h.getLevel();var p=h.absolutePos(new BlockPos(32,20,32));var a=EcosystemData.get(l).add(p,new AnchorGeometry(AnchorShape.CUBE,3,1));a.simulationRate(0);for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){l.setBlock(p.offset(x,-1,z),Blocks.STONE.defaultBlockState(),2);for(int y=0;y<=2;y++)l.setBlock(p.offset(x,y,z),Blocks.WATER.defaultBlockState(),2);}return a;}
 private static void done(GameTestHelper h,EcosystemData.Anchor a){EcosystemData.get(h.getLevel()).remove(h.getLevel(),a.pos);h.succeed();}
 @GameTest(template="empty",templateNamespace="taremon_visual018_qa",timeoutTicks=80)
 public static void simulationWaitsForRealOpticsPreparationBeforeItsClockResumes(GameTestHelper h){var a=scene(h);long before=a.clock.units();a.simulationRate(2);a.structure().prepare(h.getLevel());h.assertTrue(a.paused()&&a.structure().preparing(),"Initialization holds the real simulation clock");h.assertTrue(a.structure().preparationProgress()<1,"Never reports completion before optics are ready");poll(h,a,before,0);}
 private static void poll(GameTestHelper h,EcosystemData.Anchor a,long before,int ticks){h.runAfterDelay(1,()->{if(a.structure().preparing()){h.assertTrue(a.clock.units()==before,"No ecological time passes during preparation");h.assertTrue(ticks<50,"Bounded initialization completes");poll(h,a,before,ticks+1);}else{h.assertTrue(!a.paused()&&a.environment(h.getLevel()).visualOptics().ready(),"Actual surfaces prepared before resume");var optics=a.environment(h.getLevel()).visualOptics().values();int i=a.geometry.index(0)*2;h.assertTrue(Float.isFinite(optics[i])&&optics[i]>=a.pos.getY()+2,"Optics uses the actual water surface");done(h,a);}});}
 @GameTest(template="empty",templateNamespace="taremon_visual018_qa",timeoutTicks=30)
 public static void cancellationKeepsTheClockPausedAndDoesNotDiscardBiomass(GameTestHelper h){var a=scene(h);a.biology.cell(0).phyto=7;a.biology.cell(0).zoo=3;long before=a.clock.units();a.simulationRate(2);a.structure().prepare(h.getLevel());a.simulationRate(0);h.runAfterDelay(6,()->{h.assertTrue(a.paused()&&!a.structure().preparing()&&a.clock.units()==before,"Pause cancels initialization without sneaking a resume");h.assertTrue(a.biology.cell(0).phyto==7&&a.biology.cell(0).zoo==3,"Preparation/cancellation is never Refill cells");done(h,a);});}
}
