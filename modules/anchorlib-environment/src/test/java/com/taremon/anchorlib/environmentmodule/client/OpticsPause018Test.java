package com.taremon.anchorlib.environmentmodule.client;
import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environmentmodule.structure.StructureNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
/** Protocol regression: the server sends optics once per epoch, so a quiet interval must not delete that table. */
class OpticsPause018Test {
 static long time;
 static final class World extends ClientLevel {World(){super(null,null,null,null,0,0,null,null,false,0);}@Override public long getGameTime(){return time;}}
 @Test void cachedOpticsSurviveSilenceAndResumeWithOnlyTheNormalHeartbeat()throws Exception{
  WeatherBufferLifecycleTest.bootstrap();var previous=Minecraft.getInstance();var mc=CoastalGroundRegressionTest.bare(CoastalGroundRegressionTest.FakeMinecraft.class);var world=CoastalGroundRegressionTest.bare(World.class);var renderer=CoastalGroundRegressionTest.bare(GameRenderer.class);var camera=new Camera();
  CoastalGroundRegressionTest.set(Level.class,world,"dimension",Level.OVERWORLD);CoastalGroundRegressionTest.set(GameRenderer.class,renderer,"mainCamera",camera);CoastalGroundRegressionTest.set(Minecraft.class,mc,"gameRenderer",renderer);mc.level=world;CoastalGroundRegressionTest.set(Minecraft.class,null,"instance",mc);
  try{time=0;var progress=new StructureNetwork.Progress("minecraft:overworld",BlockPos.ZERO,18,1,false,"Preparing simulation");var optics=new StructureNetwork.Optics("minecraft:overworld",BlockPos.ZERO,18,new AnchorGeometry(AnchorShape.CUBE,3,0),new float[]{64,1});SimulationVisuals.receive(progress);SimulationVisuals.receive(optics);
   var entries=(Map<?,?>)CoastalGroundRegressionTest.get(SimulationVisuals.class,null,"entries");assertEquals(1,entries.size());var entry=entries.values().iterator().next();assertSame(optics,CoastalGroundRegressionTest.get(entry.getClass(),entry,"optics"));
   time=400;SimulationVisuals.tick(null);assertEquals(1,entries.size(),"Retain the table while its heartbeat is stale, so a pause/lag cannot lose it permanently");SimulationVisuals.receive(progress);SimulationVisuals.tick(null);assertSame(optics,CoastalGroundRegressionTest.get(entry.getClass(),entry,"optics"),"A normal heartbeat restores the existing table without a second bulk packet");
  }finally{mc.level=null;SimulationVisuals.tick(null);CoastalGroundRegressionTest.set(Minecraft.class,null,"instance",previous);}
 }
}
