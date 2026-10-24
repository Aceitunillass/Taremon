package com.taremon.shores.client;

import com.taremon.shores.network.QuantizedVolume;
import org.junit.jupiter.api.Test;
import com.taremon.anchorlib.overlay.OverlayNetwork;
import com.taremon.anchorlib.overlay.OverlayMetric;
import com.taremon.shores.overlay.ShoreOverlays;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.RegistryAccess;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import org.joml.Vector3f;
import static org.junit.jupiter.api.Assertions.*;

/** Real wire quantization -> shared palette -> exact normalized VBO color bytes. */
class OverlayColorFlowTest {
 private static int transmitted(String metric,double scalar,boolean delta){
  var definition=(com.taremon.anchorlib.overlay.ScalarMetric<?>)ShoreOverlays.REGISTRY.metric(metric);var before=new com.taremon.anchorlib.overlay.ScalarBuffer(ShoreOverlays.CELLS.count(),definition.precision());var next=new com.taremon.anchorlib.overlay.ScalarBuffer(ShoreOverlays.CELLS.count(),definition.precision());next.set(3570,true,scalar);
  var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
  com.taremon.anchorlib.overlay.ScalarBuffer received;
  try{
   var packet=new OverlayNetwork.Snapshot("taremon_shores",UUID.randomUUID(),"test:dimension",103,80,-207,metric,OverlayMetric.Family.CELL_SCALAR,12,1,!delta,delta?null:ShoreOverlays.CELLS,delta?next.delta(before):next.full());
   OverlayNetwork.Snapshot.CODEC.encode(wire,packet);
   var decoded=OverlayNetwork.Snapshot.CODEC.decode(wire);
   assertEquals(packet.anchor(),decoded.anchor());assertEquals(metric,decoded.metric());assertEquals(103,decoded.x());assertEquals(-207,decoded.z());assertEquals(!delta,decoded.full());
   received=decoded.full()?com.taremon.anchorlib.overlay.ScalarBuffer.full(before.count(),decoded.bytes(),before.bits()):com.taremon.anchorlib.overlay.ScalarBuffer.apply(before,decoded.bytes());
  }finally{wire.release();}
  assertTrue(received.available(3570));assertEquals((int)Math.round(scalar*before.maximum()),received.value(3570));
  return definition.quantizedRgba(received.value(3570));
 }
 @Test void temperatureEndpointsSurviveFullAndDeltaIncludingAvailableZero(){
  for(boolean delta:new boolean[]{false,true}){
   assertEquals(0x6010266a,transmitted("temperature",0,delta));
   assertEquals(0x60db2527,transmitted("temperature",1,delta));
   int neutral=transmitted("temperature",.5,delta);assertEquals(4,neutral>>>24);
   assertTrue(Math.abs((neutral>>16&255)-215)<=1);assertTrue(Math.abs((neutral>>8&255)-225)<=1);assertTrue(Math.abs((neutral&255)-215)<=1);
  }
 }
 @Test void exactNeutralAndContinuousColdToNeutralToHot(){
  assertEquals(0x04d7e1d7,HeatmapPalette.overlayColor("temperature",.5));
  assertEquals(0xff10266a,HeatmapPalette.color("temperature",0));assertEquals(0xffdb2527,HeatmapPalette.color("temperature",1));
  for(int q=1;q<65536;q++){
   int a=HeatmapPalette.overlayColor("temperature",(q-1)/65535.0),b=HeatmapPalette.overlayColor("temperature",q/65535.0);
   for(int shift:new int[]{0,8,16,24})assertTrue(Math.abs((a>>>shift&255)-(b>>>shift&255))<=2,"no color/opacity jumps");
  }
 }
 @Test void moistureExtremesArePaleAndDeepBlueOnBothWireRoutes(){
  for(boolean delta:new boolean[]{false,true}){assertEquals(0x04d9e7f1,transmitted("moisture",0,delta));assertEquals(0x60031b68,transmitted("moisture",1,delta));}
 }
 @Test void localizedColdAndHotAreNotWashedOutByNeutralLayers(){
  for(double value:new double[]{0,1}){
   int color=transmitted("temperature",value,false),neutral=transmitted("temperature",.5,false);
   double alpha=(color>>>24)/255.0,retained=(1-Math.pow(1-alpha,2))*Math.pow(1-(neutral>>>24)/255.0,20);
   double oldRetained=(1-Math.pow(1-12/255.0,2))*Math.pow(1-12/255.0,20);
   assertTrue(retained>.4);assertTrue(retained>oldRetained*10);
  }
 }
 @Test void facesAreFarToNearFromOppositeAndDistantCameras(){
  var faces=new Vector3f[]{new Vector3f(0,0,-30),new Vector3f(0,0,0),new Vector3f(0,0,30)};
  assertArrayEquals(new int[]{0,1,2},VolumeOverlayRenderer.faceOrder(new Vector3f(0,0,64)).sort(faces));
  assertArrayEquals(new int[]{0,1,2},VolumeOverlayRenderer.faceOrder(new Vector3f(0,0,512)).sort(faces));
  assertArrayEquals(new int[]{2,1,0},VolumeOverlayRenderer.faceOrder(new Vector3f(0,0,-512)).sort(faces));
 }
 @Test void presentationNeverModifiesSnapshotOrAvailability(){
  var v=new QuantizedVolume();for(int i=0;i<QuantizedVolume.COUNT;i++)v.set(i,true,(i%256)/255.0);byte[] before=v.full();
  for(String metric:new String[]{"moisture","temperature","depth"})for(int i=0;i<QuantizedVolume.COUNT;i++)HeatmapPalette.overlayColor(metric,v.value(i)/255.0);
  assertArrayEquals(before,v.full());assertEquals(12,HeatmapPalette.overlayColor("depth",.5)>>>24);
 }
}
