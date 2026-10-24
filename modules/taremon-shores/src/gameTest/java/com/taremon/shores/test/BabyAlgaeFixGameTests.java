package com.taremon.shores.test;

import com.taremon.shores.biology.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_baby_algae_fix_qa")
@PrefixGameTestTemplate(false)
public final class BabyAlgaeFixGameTests {
  @GameTest(template="empty",timeoutTicks=100)
  public static void shallowWaterReleasesPaidAlgalPropaguleBelowItsSurface(GameTestHelper h) {
    var a=Movement019GameTests.arena(h);var level=h.getLevel();
    a.simulationRate(0);
    for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++) {
      level.setBlock(a.pos.offset(x,-1,z),Blocks.STONE.defaultBlockState(),2);
      level.setBlock(a.pos.offset(x,0,z),Blocks.WATER.defaultBlockState(),2);
      for(int y=1;y<=3;y++)level.setBlock(a.pos.offset(x,y,z),Blocks.AIR.defaultBlockState(),2);
    }
    StaticGeometry321GameTests.readyFixture(a,level);
    var grid=a.grid(level.dimension().location().toString());
    long key=grid.cellAt(a.pos.getX()+.5,a.pos.getY()+.1,a.pos.getZ()+.5);
    var spatial=a.spatial(level);
    var support=spatial.request(key).supports.stream()
        .filter(s->s.face()==Direction.UP.ordinal() && BlockPos.of(s.block()).equals(a.pos.offset(0,-1,0)))
        .findFirst().orElseThrow();
    var parent=spatial.spawn(key,SessileOrganism.Kind.MACROALGAE,support,AlgalMorph.ULVA);
    h.assertTrue(parent!=null,"Real shallow holdfast");
    parent.age=6000;parent.maturity=1;parent.reproductionProgress=BiologyRates.get("propagule_period");
    double before=parent.biomass;
    spatial.reproduction.parent(key,20);
    h.assertTrue(a.biology.propagules().size()==1,"A paid larva is released in a one-block-deep pool");
    var p=a.biology.propagules().iterator().next();
    h.assertTrue(Math.abs(p.y-.3)<1e-9,"Release stays near its holdfast instead of above the water");
    h.assertTrue(Math.abs(before-parent.biomass-p.mass)<1e-12,"Mass is paid exactly once");
    h.assertTrue(p.visual().kind()==2,"Packet exposes the existing visible algal propagule");
    for(double dx:new double[]{-.25,.25})for(double dy:new double[]{-.25,.25})for(double dz:new double[]{-.25,.25})
      h.assertTrue(level.getFluidState(BlockPos.containing(a.pos.getX()+p.x+dx,a.pos.getY()+p.y+dy,a.pos.getZ()+p.z+dz))
          .is(net.minecraft.tags.FluidTags.WATER),"Entire larval volume is underwater");
    var copy=new BiologyStore(a.id,a.geometry);copy.load(a.biology.save(),a.clock.units());
    h.assertTrue(copy.propagules().iterator().next().save().equals(p.save()),"Save/reload retains paid propagule");
    Movement019GameTests.done(h,a);
  }
}
