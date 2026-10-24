package com.taremon.shores.test;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import java.util.*;
@GameTestHolder("taremon_guide072_qa")
@PrefixGameTestTemplate(false)
public final class Guide072GameTests {
 private static EcosystemData.Anchor arena(GameTestHelper h){var p=h.absolutePos(new BlockPos(32,20,32));var a=EcosystemData.get(h.getLevel()).add(p,com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);a.simulationRate(0);for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){h.getLevel().setBlock(p.offset(x,-1,z),Blocks.SAND.defaultBlockState(),2);for(int y=0;y<4;y++)h.getLevel().setBlock(p.offset(x,y,z),Blocks.WATER.defaultBlockState(),2);}return a;}
 private static MetabolicBody animal(GameTestHelper h,EcosystemData.Anchor a,FaunaMorph m,boolean male){var e=ShoreContent.FAUNA.get(m).get().create(h.getLevel());e.ecosystemId=a.id;e.genetics.set(Genome17.baseline());var t=new CompoundTag();e.lifeHistory.save(t);t.putString("AgeStage","ADULT");e.lifeHistory.load(t);e.lifeHistory.sex(male?AnimalLifeHistory.Sex.MALE:AnimalLifeHistory.Sex.FEMALE);e.metabolism.reserve=2;e.setPos(a.pos.getX()+.5,a.pos.getY()+.5,a.pos.getZ()+.5);h.getLevel().addFreshEntity(e);a.participants.register(e);return e;}
 private static Object call(Object e,String method,Class<?>[] types,Object...args){try{var m=MetabolicBody.class.getDeclaredMethod(method,types);m.setAccessible(true);return m.invoke(e,args);}catch(ReflectiveOperationException x){throw new RuntimeException(x);}}
 private static Object field(Object e,String name){try{var f=MetabolicBody.class.getDeclaredField(name);f.setAccessible(true);return f.get(e);}catch(ReflectiveOperationException x){throw new RuntimeException(x);}}
 private static void done(GameTestHelper h,EcosystemData.Anchor a){for(var p:List.copyOf(a.participants.values()))if(p instanceof net.minecraft.world.entity.Entity e)e.discard();EcosystemData.get(h.getLevel()).remove(h.getLevel(),a.pos);h.succeed();}
 @GameTest(template="empty",timeoutTicks=30)
 public static void seahorseCourtshipAcceptsOwnGuildAndRejectsCrabsBothWays(GameTestHelper h){var a=arena(h);var dad=animal(h,a,FaunaMorph.SEAHORSE,true);var mom=animal(h,a,FaunaMorph.SEAHORSE,false);var crab=animal(h,a,FaunaMorph.SHORE_CRAB,false);Class<?>[] types={com.taremon.anchorlib.biology.organism.BiologicalOrganism.class};h.assertTrue((boolean)call(dad,"compatible",types,mom),"Two ready seahorses remain compatible");h.assertTrue(!(boolean)call(dad,"compatible",types,crab),"Seahorse rejects crab");h.assertTrue(!(boolean)call(crab,"compatible",types,dad),"Crab rejects seahorse");done(h,a);}
 @GameTest(template="empty",timeoutTicks=30)
 public static void paternalPouchCreatesSyngnathidBroodAndPersists(GameTestHelper h){var a=arena(h);var dad=animal(h,a,FaunaMorph.SEAHORSE,true);var mom=animal(h,a,FaunaMorph.SEAHORSE,false);dad.reproduction.reservedMass=1;dad.reproduction.fertilize(Genome17.baseline(),mom.getUUID(),false);dad.reproduction.gestation=6000;call(dad,"release",new Class<?>[]{EcosystemData.Anchor.class},a);var b=(BroodRecord)field(dad,"internalBrood");h.assertTrue(b!=null&&b.kind==BroodRecord.Kind.SYNGNATHID,"Paternal development uses internal Syngnathid brood, not echinoderm or crab eggs");h.assertTrue(b.father.equals(dad.getUUID())&&b.mother.equals(mom.getUUID()),"Correct paternal carrier and maternal identity");var copy=ShoreContent.FAUNA.get(FaunaMorph.SEAHORSE).get().create(h.getLevel());copy.load(dad.saveWithoutId(new CompoundTag()));var saved=(BroodRecord)field(copy,"internalBrood");h.assertTrue(saved!=null&&saved.id.equals(b.id)&&saved.mass==b.mass&&saved.consumed==b.consumed,"Pouch identity, remaining tissue and birth count survive save/load");done(h,a);}
}
