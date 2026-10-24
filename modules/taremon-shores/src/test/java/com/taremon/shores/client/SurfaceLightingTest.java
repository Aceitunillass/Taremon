package com.taremon.shores.client;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import net.minecraft.core.*;import net.minecraft.world.phys.Vec3;
class SurfaceLightingTest {
 @Test void attachmentsSampleExposedWaterInsteadOfOpaqueSupport(){for(var d:Direction.values()){var origin=new Vec3(.5+d.getStepX()*.5,.5+d.getStepY()*.5,.5+d.getStepZ()*.5);assertEquals(BlockPos.ZERO.relative(d),SurfaceLighting.samplePoint(origin,d),d.name());}}
}
