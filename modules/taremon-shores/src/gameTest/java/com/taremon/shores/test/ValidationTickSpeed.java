package com.taremon.shores.test;
import net.neoforged.fml.common.EventBusSubscriber;import net.neoforged.bus.api.SubscribeEvent;import net.neoforged.neoforge.event.server.ServerStartedEvent;
/** Disposable GameTest clock acceleration only; excluded from all production JARs. */
@EventBusSubscriber(modid="taremon_shores")
public final class ValidationTickSpeed {
 private static boolean pacing;
 private static long nextTickNanos;
 private static int requestedRate;
 /** GameTestServer can sprint independently of TickRateManager. Pace only disposable
  * QA overworld ticks; a naturally paced server does not incur an additional delay. */
 @SubscribeEvent public static void pace(net.neoforged.neoforge.event.tick.LevelTickEvent.Pre event){
  if(!pacing || !(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
      || level.dimension()!=net.minecraft.world.level.Level.OVERWORLD)return;
  long remaining;
  while((remaining=nextTickNanos-System.nanoTime())>0 && !Thread.currentThread().isInterrupted())
   java.util.concurrent.locks.LockSupport.parkNanos(remaining);
  nextTickNanos=System.nanoTime()+1_000_000_000L/requestedRate;
 }
 @SubscribeEvent public static void started(ServerStartedEvent event){if(Boolean.getBoolean("neoforge.gameTestServer")){int rate=Math.max(20,Math.min(1000,Integer.getInteger("taremon.qaTickRate",20)));requestedRate=rate;nextTickNanos=0;pacing=true;event.getServer().tickRateManager().setTickRate(rate);System.out.println("VALIDATION_ONLY_WORLD_TICK_RATE_"+rate+"; Anchor simulation rates unchanged");var watchdog=new Thread(()->{for(int i=0;i<8;i++){try{Thread.sleep(20000);}catch(InterruptedException ex){return;}Thread.getAllStackTraces().forEach((t,stack)->{if(t.getName().equals("Server thread")){System.out.println("QA_SERVER_STACK "+t.getState());for(int j=0;j<Math.min(24,stack.length);j++)System.out.println("  "+stack[j]);}});}},"QA-only-stack-watchdog");watchdog.setDaemon(true);watchdog.start();}}
}

