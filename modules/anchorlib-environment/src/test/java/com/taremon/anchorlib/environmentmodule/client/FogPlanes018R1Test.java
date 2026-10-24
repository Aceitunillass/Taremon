package com.taremon.anchorlib.environmentmodule.client;
import net.minecraft.client.*;import net.minecraft.client.renderer.*;import net.minecraft.world.level.material.FogType;import net.neoforged.neoforge.client.event.ViewportEvent;import com.mojang.blaze3d.shaders.FogShape;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import static com.taremon.anchorlib.environmentmodule.client.CoastalGroundRegressionTest.*;
class FogPlanes018R1Test {
 @Test void firstDepthCorrectionPreservesTheNearPlaneAndFogShapeContinuously()throws Exception{
  WeatherBufferLifecycleTest.bootstrap();var previous=Minecraft.getInstance();var mc=bare(FakeMinecraft.class);var renderer=bare(GameRenderer.class);var camera=new Camera();set(GameRenderer.class,renderer,"mainCamera",camera);set(Minecraft.class,mc,"gameRenderer",renderer);set(Minecraft.class,null,"instance",mc);float old=(float)get(SimulationVisuals.class,null,"far"),oldPrevious=(float)get(SimulationVisuals.class,null,"previousFar");
  try{for(float far:new float[]{95.999f,80,24,1.25f}){set(SimulationVisuals.class,null,"far",far);set(SimulationVisuals.class,null,"previousFar",far);var event=new ViewportEvent.RenderFog(FogRenderer.FogMode.FOG_TERRAIN,FogType.WATER,camera,0,-8,96,FogShape.CYLINDER);SimulationVisuals.fog(event);assertEquals(far,event.getFarPlaneDistance());assertEquals(-8*far/96,event.getNearPlaneDistance(),1e-5);assertEquals(FogShape.CYLINDER,event.getFogShape());assertTrue(event.isCanceled());}}
  finally{set(SimulationVisuals.class,null,"far",old);set(SimulationVisuals.class,null,"previousFar",oldPrevious);set(Minecraft.class,null,"instance",previous);}
 }
}
