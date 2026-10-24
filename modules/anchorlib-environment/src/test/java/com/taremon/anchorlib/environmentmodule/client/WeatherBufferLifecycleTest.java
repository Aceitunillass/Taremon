package com.taremon.anchorlib.environmentmodule.client;
import com.mojang.blaze3d.vertex.*;
import com.taremon.anchorlib.environmentmodule.sky.*;
import net.minecraft.client.renderer.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
/** Real Minecraft shared BufferSource and BufferBuilder; only GPU submission is replaced. */
class WeatherBufferLifecycleTest {
 @org.junit.jupiter.api.BeforeAll static void bootstrap(){net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();}
 static final class CpuBuffers extends MultiBufferSource.BufferSource {
  final Map<RenderType,Integer> vertices=new HashMap<>();
  CpuBuffers(ByteBufferBuilder bytes){super(bytes,new LinkedHashMap<>());}
  @Override public void endBatch(RenderType layer){var builder=startedBuilders.remove(layer);if(builder!=null){try(var mesh=builder.build()){if(mesh!=null)vertices.merge(layer,mesh.drawState().vertexCount(),Integer::sum);}if(layer.equals(lastSharedType))lastSharedType=null;}}
 }
 static RenderType layer(String field)throws Exception{var f=LocalWeatherRenderer.class.getDeclaredField(field);f.setAccessible(true);return (RenderType)f.get(null);}
 static void rainQuad(VertexConsumer out){for(int i=0;i<4;i++)out.addVertex(i%2,i/2,0).setColor(255,255,255,150).setUv(i%2,i/2).setLight(15728880);}
 static LocalSkyProfile profile(){return new LocalSkyProfile(0,0,0,31,16,5600,0,0);}
 static LocalClimateView climate(){return new LocalClimateView(0,10,0,1,5600,.5,1,1,-2,0,1);}
 static LocalLightning.Strike strike(){return new LocalLightning.Strike(0,123,0,false,8,3);}
 @Test void reproducesOriginalCrashWhenPrecipitationInvalidatesRetainedLightningConsumer()throws Exception{
  try(var bytes=new ByteBufferBuilder(4096)){var buffers=new CpuBuffers(bytes);var stale=buffers.getBuffer(layer("LAYER"));rainQuad(buffers.getBuffer(layer("RAIN")));var error=assertThrows(IllegalStateException.class,()->stale.addVertex(0,0,0));assertEquals("Not building!",error.getMessage());buffers.endBatch();}
 }
 @Test void realLightningWriterReacquiresLiveBufferAfterRainAndSnowForSeveralProfilesAndFrames()throws Exception{
  var lightning=layer("LAYER");var rain=layer("RAIN");var snow=layer("SNOW");
  try(var bytes=new ByteBufferBuilder(4096)){var buffers=new CpuBuffers(bytes);for(int frame=0;frame<3;frame++)for(int sun=0;sun<2;sun++){
   // Same shared source as mc.renderBuffers().bufferSource(), including switching texture/type.
   rainQuad(buffers.getBuffer(rain));rainQuad(buffers.getBuffer(snow));
   assertDoesNotThrow(()->LocalWeatherRenderer.lightning(new PoseStack(),buffers,profile(),climate(),strike()));
  }buffers.endBatch();assertEquals(6*4,buffers.vertices.get(rain));assertEquals(6*4,buffers.vertices.get(snow));assertEquals(6*56,buffers.vertices.get(lightning));}
 }
 @Test void lightningWithoutPrecipitationStillProducesItsCompleteGeometry()throws Exception{
  var lightning=layer("LAYER");try(var bytes=new ByteBufferBuilder(4096)){var buffers=new CpuBuffers(bytes);LocalWeatherRenderer.lightning(new PoseStack(),buffers,profile(),climate(),strike());buffers.endBatch();assertEquals(56,buffers.vertices.get(lightning));}
 }
}
