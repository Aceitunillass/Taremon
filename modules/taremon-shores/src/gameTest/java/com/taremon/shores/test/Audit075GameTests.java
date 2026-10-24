package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.guide.GuideNetwork;
import com.taremon.anchorlib.biology.organism.Creature;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_audit075_qa")
@PrefixGameTestTemplate(false)
public final class Audit075GameTests {
  @GameTest(template="empty",timeoutTicks=60)
  public static void denseObservationKeepsTheSameFirst32CreaturesWithoutChangingThePopulation(GameTestHelper h) {
    var level=h.getLevel();
    var player=FakePlayerFactory.getMinecraft(level);
    var at=h.absolutePos(new BlockPos(8,4,8));
    player.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
    var types=new ArrayList<EntityType<?>>();
    for(var type:ShoreContent.CREATURES.values()) types.add(type.get());
    for(var type:ShoreContent.FAUNA.values()) types.add(type.get());
    types.add(ShoreContent.GULL.get());types.add(ShoreContent.CNIDARIAN.get());
    types.add(ShoreContent.BORING_SPONGE.get());
    var created=new ArrayList<Entity>();
    try {
      for(int i=0;i<120;i++) {
        var e=types.get(i%types.size()).create(level);
        h.assertTrue(e!=null,"Registered body creates an entity");
        e.setPos(player.getX()+1+(i%5)*.1,player.getY()+.5,player.getZ()+1+(i%7)*.1);
        level.addFreshEntity(e);created.add(e);
      }
      var reference=level.getEntities(player,player.getBoundingBox().inflate(8),e->e instanceof Creature);
      var expected=reference.stream().limit(32).map(Entity::getUUID).toList();
      var actual=GuideNetwork.observationCandidates(level,player).stream().map(Entity::getUUID).toList();
      h.assertTrue(reference.size()>=120,"Dense fixture contains the whole local population");
      h.assertTrue(actual.size()==32&&actual.equals(expected),"Bounded query preserves the former observation set and order");
      h.assertTrue(created.stream().noneMatch(Entity::isRemoved),"An observation limit never deletes organisms");
      var previous=measure(() -> level.getEntities(player,player.getBoundingBox().inflate(8),e->e instanceof Creature));
      var bounded=measure(() -> GuideNetwork.observationCandidates(level,player));
      System.out.println("AUDIT075_OBSERVATION {\"population\":"+reference.size()+
          ",\"limit\":32,\"iterations\":300,\"oldElapsedNs\":"+previous[0]+
          ",\"newElapsedNs\":"+bounded[0]+",\"oldAllocatedBytes\":"+previous[1]+
          ",\"newAllocatedBytes\":"+bounded[1]+"}");
      h.succeed();
    } finally { created.forEach(Entity::discard); }
  }
  private static long[] measure(java.util.function.Supplier<List<Entity>> query) {
    for(int n=0;n<40;n++) query.get();
    var bean=java.lang.management.ManagementFactory.getThreadMXBean();
    var memory=bean instanceof com.sun.management.ThreadMXBean m && m.isThreadAllocatedMemorySupported()?m:null;
    if(memory!=null && !memory.isThreadAllocatedMemoryEnabled()) memory.setThreadAllocatedMemoryEnabled(true);
    long thread=Thread.currentThread().threadId();
    long allocated=memory==null?-1:memory.getThreadAllocatedBytes(thread),start=System.nanoTime();
    int count=0;
    for(int n=0;n<300;n++) count+=query.get().size();
    long elapsed=System.nanoTime()-start;
    if(count==0) throw new AssertionError("Empty measured fixture");
    return new long[]{elapsed,memory==null?-1:memory.getThreadAllocatedBytes(thread)-allocated};
  }

}
