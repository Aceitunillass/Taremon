package com.taremon.anchorlib.environmentmodule.client;
import com.taremon.anchorlib.environmentmodule.EnvironmentHosts;
import com.taremon.anchorlib.environmentmodule.structure.ConstructionPolicy;
import java.util.List;
import java.util.concurrent.atomic.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ConstructionUnloadThreadTest {
 @Test void integratedServerUnloadDoesNotDispatchClientTeardown()throws Exception{
  WeatherBufferLifecycleTest.bootstrap();var f=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);var u=(sun.misc.Unsafe)f.get(null);
  var server=(ServerLevel)u.allocateInstance(ServerLevel.class);var client=(ClientLevel)u.allocateInstance(ClientLevel.class);
  var side=Level.class.getDeclaredField("isClientSide");side.setAccessible(true);side.setBoolean(client,true);
  var unload=ConstructionPolicy.class.getDeclaredMethod("unload",LevelEvent.Unload.class);unload.setAccessible(true);
  var old=ConstructionPolicy.clientReset;var provider=EnvironmentHosts.provider();var count=new AtomicInteger();var error=new AtomicReference<Throwable>();
  try{
   EnvironmentHosts.install(l->List.of());ConstructionPolicy.clientReset=l->{assertSame(client,l);count.incrementAndGet();};
   Thread t=new Thread(()->{try{unload.invoke(null,new LevelEvent.Unload(server));}catch(Throwable e){error.set(e);}},"Server thread");t.start();t.join();
   assertNull(error.get());assertEquals(0,count.get());unload.invoke(null,new LevelEvent.Unload(client));assertEquals(1,count.get());
  }finally{ConstructionPolicy.clientReset=old;EnvironmentHosts.install(provider);}
 }
}
