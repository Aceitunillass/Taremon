package com.taremon.shores.test;
import net.neoforged.fml.common.EventBusSubscriber;import net.neoforged.bus.api.SubscribeEvent;import net.neoforged.neoforge.event.server.ServerStartedEvent;
/** Disposable GameTest clock acceleration only; excluded from all production JARs. */
@EventBusSubscriber(modid="taremon_shores")
public final class ValidationTickSpeed {
 @SubscribeEvent public static void started(ServerStartedEvent event){if(Boolean.getBoolean("neoforge.gameTestServer")){int rate=Math.max(20,Math.min(1000,Integer.getInteger("taremon.qaTickRate",20)));event.getServer().tickRateManager().setTickRate(rate);System.out.println("VALIDATION_ONLY_WORLD_TICK_RATE_"+rate+"; Anchor simulation rates unchanged");var watchdog=new Thread(()->{for(int i=0;i<8;i++){try{Thread.sleep(20000);}catch(InterruptedException ex){return;}Thread.getAllStackTraces().forEach((t,stack)->{if(t.getName().equals("Server thread")){System.out.println("QA_SERVER_STACK "+t.getState());for(int j=0;j<Math.min(24,stack.length);j++)System.out.println("  "+stack[j]);}});}},"QA-only-stack-watchdog");watchdog.setDaemon(true);watchdog.start();}}
}
