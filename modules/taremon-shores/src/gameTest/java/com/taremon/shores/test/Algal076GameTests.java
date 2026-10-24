package com.taremon.shores.test;
import com.taremon.shores.biology.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_algae076_qa")
@PrefixGameTestTemplate(false)
public final class Algal076GameTests {
  @GameTest(template="empty",timeoutTicks=80)
  public static void ebbRemovesWaterContactWithoutRemovingTheRealRock(GameTestHelper h) {
    var a=Movement019GameTests.arena(h);var level=h.getLevel();
    StaticGeometry321GameTests.readyFixture(a,level);
    var grid=a.grid(level.dimension().location().toString());
    long key=grid.cellAt(a.pos.getX()+.5,a.pos.getY()+.1,a.pos.getZ()+.5);
    var spatial=a.spatial(level);var in=spatial.request(key);
    h.assertTrue(in!=null && !in.supports.isEmpty(),"Surveyed underwater support");
    var support=in.supports.stream().filter(s->s.face()==Direction.UP.ordinal()).findFirst().orElseThrow();
    var o=spatial.spawn(key,SessileOrganism.Kind.MACROALGAE,support,AlgalMorph.FUCUS);
    h.assertTrue(o!=null,"Fucus on rock");
    level.setBlock(BlockPos.of(support.target()),Blocks.AIR.defaultBlockState(),2);
    spatial.invalidate(BlockPos.of(support.target()));spatial.request(key);
    h.assertTrue(o.attachmentValid,"Low tide leaves the actual rock and holdfast intact");
    h.assertTrue(!o.waterContact,"The colony itself is exposed even while neighbouring water remains");
    var c=a.biology.cell(key);c.aquatic=true;c.salinity=.5;c.oxygen=.9;c.oxygenKnown=true;
    for(int t=0;t<2800;t+=20)o.advance(c,20,0,0,1,14./42,3);
    h.assertTrue(o.health>.9 && o.hydration>.2,"Single dark low tide is survived with finite moisture");
    level.setBlock(BlockPos.of(support.target()),Blocks.WATER.defaultBlockState(),2);
    spatial.invalidate(BlockPos.of(support.target()));spatial.request(key);
    h.assertTrue(o.waterContact && o.attachmentValid,"Water returning restores immersion");
    level.setBlock(BlockPos.of(support.block()),Blocks.AIR.defaultBlockState(),2);
    spatial.invalidate(BlockPos.of(support.block()));spatial.request(key);
    h.assertTrue(!o.attachmentValid,"Removing the rock still removes physical support");
    System.out.println("ALGAE076_TIDE wet=false/true holdfast=retained/removed health="+o.health);
    Movement019GameTests.done(h,a);
  }
  @GameTest(template="empty",timeoutTicks=80)
  public static void sevenMorphsShareRockUsingDistinctPersistedQuarterPlots(GameTestHelper h) {
    var a=Movement019GameTests.arena(h);var level=h.getLevel();
    StaticGeometry321GameTests.readyFixture(a,level);
    long key=a.grid(level.dimension().location().toString()).cellAt(a.pos.getX()+.5,a.pos.getY()+.1,a.pos.getZ()+.5);
    var spatial=a.spatial(level);var support=spatial.request(key).supports.getFirst();
    int mask=0;
    for(var morph:AlgalMorph.values()) {
      var o=spatial.spawn(key,SessileOrganism.Kind.MACROALGAE,support,morph);
      h.assertTrue(o!=null,"Morph has room on the same rock: "+morph);
      h.assertTrue((mask&o.surfaceMask)==0 && Integer.bitCount(o.surfaceMask)==1,"Distinct quarter-block plot");
      mask|=o.surfaceMask;
    }
    double mass=a.biology.at(key).stream().mapToDouble(o->o.biomass).sum();
    var saved=a.biology.save();a.biology.load(saved,a.clock.units());
    int restored=0;
    for(var o:a.biology.at(key)) {
      h.assertTrue((restored&o.surfaceMask)==0,"Saved positions remain disjoint");restored|=o.surfaceMask;
    }
    h.assertTrue(mask==restored && mass==a.biology.at(key).stream().mapToDouble(o->o.biomass).sum(),"Reload retains plots and all organic mass");
    h.assertTrue(a.biology.at(key).size()==7,"No population culling");
    System.out.println("ALGAE076_MOSAIC morphs=7 plots="+Integer.bitCount(mask)+" biomass="+mass);
    Movement019GameTests.done(h,a);
  }
}
