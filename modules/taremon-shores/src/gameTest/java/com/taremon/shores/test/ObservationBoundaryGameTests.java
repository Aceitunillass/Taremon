package com.taremon.shores.test;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.inspection.ShoreObservations;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("taremon_cnidarian_qa") @PrefixGameTestTemplate(false)
public final class ObservationBoundaryGameTests {
 @GameTest(batch="observation_boundary",template="empty",templateNamespace="taremon_cnidarian_qa",timeoutTicks=25)
 public static void gullDeathOutsideAnchor(GameTestHelper h){
  var l=h.getLevel();var a=EcosystemData.get(l).add(h.absolutePos(new BlockPos(80,20,80)),com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);a.simulationRate(0);
  for(var offset:new int[][]{{70,0,0},{0,70,0},{31,0,31}}){
   var e=ShoreContent.GULL.get().create(l);e.ecosystemId=a.id;e.setPos(a.pos.getX()+offset[0],a.pos.getY()+offset[1],a.pos.getZ()+offset[2]);l.addFreshEntity(e);a.participants.register(e);
   h.assertTrue(!a.contains(e.getX(),e.getY(),e.getZ()),"Fixture outside Anchor");
   ShoreObservations.observe(l,a,e);e.hurt(l.damageSources().drown(),100);
   var s=a.observations.subjects.get(e.getUUID());h.assertTrue(s!=null&&!s.alive(),"Death recorded outside grid without crash");e.discard();
  }
  EcosystemData.get(l).remove(l,a.pos);h.succeed();
 }
}
