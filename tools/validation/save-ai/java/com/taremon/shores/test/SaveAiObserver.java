package com.taremon.shores.test;
import com.google.gson.*;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.*;
@EventBusSubscriber(modid="taremon_shores")
public final class SaveAiObserver {
 private static int ticks;
 private static long wall,cpu,allocated;
 private static final com.sun.management.ThreadMXBean bean=(com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();
 @SubscribeEvent public static void pre(ServerTickEvent.Pre e){if(System.getProperty("taremon.saveAudit","").isEmpty())return;wall=System.nanoTime();cpu=bean.getCurrentThreadCpuTime();allocated=bean.getThreadAllocatedBytes(Thread.currentThread().threadId());}

 @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
  String out=System.getProperty("taremon.saveAudit","");if(out.isEmpty())return;
  var server=event.getServer();var level=server.overworld();ticks++;
  var measure=new JsonObject();measure.addProperty("tick",ticks);measure.addProperty("wallNanos",System.nanoTime()-wall);measure.addProperty("cpuNanos",bean.getCurrentThreadCpuTime()-cpu);measure.addProperty("allocatedBytes",bean.getThreadAllocatedBytes(Thread.currentThread().threadId())-allocated);measure.addProperty("heapUsed",Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory());measure.addProperty("decisions",com.taremon.anchorlib.biology.ai.IntentRegistry.TELEMETRY.decisions());measure.addProperty("decisionNanos",com.taremon.anchorlib.biology.ai.IntentRegistry.TELEMETRY.cpuNanos());
  measure.addProperty("processCpuNanos",((com.sun.management.OperatingSystemMXBean)java.lang.management.ManagementFactory.getOperatingSystemMXBean()).getProcessCpuTime());
  measure.addProperty("active",com.taremon.shores.ecology.EcosystemData.get(level).anchors.values().stream().anyMatch(a->!a.paused()));
  try{Files.writeString(Path.of(out+".metrics"),measure+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(Exception ex){throw new RuntimeException(ex);}

  if(ticks==1)for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)level.setChunkForced(x,z,true);
  if(ticks%20==0){
   var frame=new JsonObject();frame.addProperty("tick",ticks);frame.addProperty("time",level.getGameTime());var anchors=new JsonArray();for(var a:com.taremon.shores.ecology.EcosystemData.get(level).anchors.values()){var j=new JsonObject();j.addProperty("time",a.clock.now());j.addProperty("rate",a.clock.rate());j.addProperty("preparing",a.structure().preparing());j.addProperty("progress",a.structure().preparationProgress());anchors.add(j);}frame.add("anchors",anchors);var animals=new JsonArray();
   for(var entity:level.getAllEntities())if(entity instanceof BiologicalOrganism o){
    var j=new JsonObject();j.addProperty("id",o.ecologicalId().toString());j.addProperty("morph",o.morph().id());j.addProperty("x",entity.getX());j.addProperty("y",entity.getY());j.addProperty("z",entity.getZ());j.addProperty("hunger",o.hungerScore());j.addProperty("energy",o.energyScore());j.addProperty("health",o.healthScore());j.addProperty("intent",o.biologicalIntent());j.addProperty("action",o.biologicalAction());j.addProperty("target",o.biologicalTarget());j.add("movement",o.movementDiagnostics());j.add("habitat",o.biologicalSuitability());j.add("decision",o.biologicalDecision().debug());
    if(entity instanceof com.taremon.shores.fauna.ForagingBody whale && whale.whale()){
     j.addProperty("bbox",entity.getBoundingBox().toString());j.addProperty("yaw",entity.getYRot());j.addProperty("collisionFree",level.noCollision(entity,entity.getBoundingBox()));
     if(ticks==20){var probes=new JsonArray();for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int dy=-2;dy<=0;dy++){
       var d=new net.minecraft.world.phys.Vec3(dx,dy*.5,dz);var at=entity.position().add(d);var q=new JsonObject();q.addProperty("delta",d.toString());q.addProperty("bottomWet",com.taremon.shores.biology.EcosystemWater.water(level,at.add(0,.05,0)));q.addProperty("topWet",com.taremon.shores.biology.EcosystemWater.water(level,at.add(0,entity.getBbHeight()-.0625,0)));q.addProperty("clear",level.noCollision(entity,entity.getBoundingBox().move(d)));q.addProperty("swept",com.taremon.shores.biology.OrganismObstacles.clear(entity,d));probes.add(q);
      }j.add("probes",probes);
      var boxes=new JsonArray();for(var shape:level.getBlockCollisions(entity,entity.getBoundingBox().inflate(1)))for(var box:shape.toAabbs())boxes.add(box.toString());j.add("blocks",boxes);
     }
    }animals.add(j);
   }
   frame.add("animals",animals);
   try {Files.writeString(Path.of(out),frame+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(Exception e){throw new RuntimeException(e);}
  }
  if(ticks>=Integer.getInteger("taremon.auditTicks",600)){
   System.gc();var memory=new JsonObject();memory.addProperty("heapUsedAfterGc",Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory());memory.addProperty("heapCommitted",Runtime.getRuntime().totalMemory());memory.addProperty("heapMax",Runtime.getRuntime().maxMemory());
   try{Files.writeString(Path.of(out+".heap"),memory.toString());}catch(Exception ex){throw new RuntimeException(ex);}server.halt(false);
  }
 }
}
