package com.taremon.shores.test;
import com.taremon.shores.ecology.EcosystemData;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import jdk.jfr.*;
import java.nio.file.*;
import java.util.*;
/** Opt-in disposable-world diagnosis; excluded with the test package from every install. */
@EventBusSubscriber(modid="taremon_shores")
public final class WorldMovementProfile {
 @SubscribeEvent public static void about(ServerAboutToStartEvent event){if(!Boolean.getBoolean("taremon.profileWorld"))return;var watcher=new Thread(()->{for(int i=0;i<12;i++){try{Thread.sleep(20000);}catch(InterruptedException ex){return;}Thread.getAllStackTraces().forEach((thread,stack)->{if(thread.getName().equals("Server thread")){System.out.println("WORLD_PROFILE_STACK "+thread.getState());for(int j=0;j<Math.min(28,stack.length);j++)System.out.println("  "+stack[j]);}});}},"QA-world-startup-watch");watcher.setDaemon(true);watcher.start();}
 private static final List<Long> activeTimes=new ArrayList<>();private static final Map<UUID,net.minecraft.world.phys.Vec3> positions=new HashMap<>();private static final Set<UUID> moved=new HashSet<>();
 private static Recording recording;private static long start,tick;private static final List<Long> times=new ArrayList<>();
 @SubscribeEvent public static void started(ServerStartedEvent event)throws Exception {
  if(!Boolean.getBoolean("taremon.profileWorld"))return;
  var server=event.getServer();var level=server.overworld();var data=EcosystemData.get(level);
  System.out.println("WORLD_PROFILE anchors="+data.anchors.size());
  for(var a:data.anchors.values()){System.out.println("WORLD_ANCHOR "+a.pos+" cells="+a.biology.cells().size()+" rate="+a.clock.rate());for(int cx=(a.pos.getX()-54)>>4;cx<=(a.pos.getX()+54)>>4;cx++)for(int cz=(a.pos.getZ()-54)>>4;cz<=(a.pos.getZ()+54)>>4;cz++)level.setChunkForced(cx,cz,true);}
  recording=new Recording(Configuration.getConfiguration("profile"));recording.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(5));recording.setDestination(Path.of(System.getProperty("taremon.profileOutput","world-profile.jfr")));recording.start();
  var stopper=new Thread(()->{try{Thread.sleep(60000);}catch(InterruptedException ignored){}server.halt(false);},"QA-world-profile-stop");stopper.setDaemon(true);stopper.start();
 }
 @SubscribeEvent public static void pre(ServerTickEvent.Pre event){if(recording!=null)start=System.nanoTime();}
 @SubscribeEvent public static void post(ServerTickEvent.Post event){if(recording==null)return;long duration=System.nanoTime()-start;times.add(duration);if(EcosystemData.get(event.getServer().overworld()).anchors.values().stream().anyMatch(a->a.clock.deltaUnits()>0))activeTimes.add(duration);for(var e:event.getServer().overworld().getAllEntities())if(e instanceof com.taremon.anchorlib.biology.organism.BiologicalOrganism){var old=positions.put(e.getUUID(),e.position());if(old!=null&&e.position().distanceToSqr(old)>1e-8)moved.add(e.getUUID());}tick++;if(tick%40==0){var counts=new TreeMap<String,Integer>();for(var e:event.getServer().overworld().getAllEntities())counts.merge(e.getType().toShortString(),1,Integer::sum);System.out.println("WORLD_TICK "+tick+" animals="+counts);for(var a:EcosystemData.get(event.getServer().overworld()).anchors.values())System.out.println("WORLD_CLOCK "+a.clock.now()+" rate="+a.clock.rate()+" status="+a.structure().status());}}
 @SubscribeEvent public static void stopping(ServerStoppingEvent event)throws Exception {if(recording==null)return;recording.stop();recording.close();recording=null;var summary=new StringBuilder("WORLD_MOVING_ENTITIES "+moved.size()+" / "+positions.size()+"\n");var all=times.stream().mapToLong(Long::longValue).sorted().toArray();for(var entry:Map.of("WORLD_ACTIVE",activeTimes,"WORLD_PROFILE",times).entrySet()){var data=entry.getValue().stream().mapToLong(Long::longValue).sorted().toArray();if(data.length>0)summary.append(String.format(Locale.ROOT,"%s ticks=%d mean_ms=%.3f p50_ms=%.3f p95_ms=%.3f max_ms=%.3f%n",entry.getKey(),data.length,Arrays.stream(data).average().orElse(0)/1e6,data[data.length/2]/1e6,data[(int)(data.length*.95)]/1e6,data[data.length-1]/1e6));}Files.writeString(Path.of(System.getProperty("taremon.profileOutput")+".summary.txt"),summary);System.out.println(summary);var active=activeTimes.stream().mapToLong(Long::longValue).sorted().toArray();if(active.length>0)System.out.printf(Locale.ROOT,"WORLD_ACTIVE ticks=%d mean_ms=%.3f p50_ms=%.3f p95_ms=%.3f max_ms=%.3f%n",active.length,Arrays.stream(active).average().orElse(0)/1e6,active[active.length/2]/1e6,active[(int)(active.length*.95)]/1e6,active[active.length-1]/1e6);var sorted=times.stream().mapToLong(Long::longValue).sorted().toArray();if(sorted.length>0)System.out.printf(Locale.ROOT,"WORLD_PROFILE ticks=%d mean_ms=%.3f p50_ms=%.3f p95_ms=%.3f max_ms=%.3f%n",sorted.length,Arrays.stream(sorted).average().orElse(0)/1e6,sorted[sorted.length/2]/1e6,sorted[(int)(sorted.length*.95)]/1e6,sorted[sorted.length-1]/1e6);}
}
