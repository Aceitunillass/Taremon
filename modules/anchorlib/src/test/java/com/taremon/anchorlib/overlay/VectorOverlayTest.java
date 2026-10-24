package com.taremon.anchorlib.overlay;
import org.junit.jupiter.api.Test;
import java.util.*;
import com.google.gson.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class VectorOverlayTest {
 static final class State {VectorMetric.Value value=new VectorMetric.Value(true,.2,0,0,.4998);VectorMetric.Clock clock=new VectorMetric.Clock(40,1);}
 static VectorMetric<State> metric(){return new VectorMetric<>("flow",OverlayFrameworkTest.text("flow"),Gradient.divergingContrast(0xff10266a,0xffd7e1d7,0xffdb2527,.5),(s,k)->s.value,(s,c)->c,s->1,s->s.clock);}
 @Test void realFullDeltaClockPauseAndRetainedSnapshot(){
  var registry=new OverlayRegistry<State>("test");registry.register(metric());var state=new State();var sub=new OverlaySubscription<>(registry);assertTrue(sub.select(new OverlaySelection("test","flow","")));assertFalse(registry.accepts("flow","ocean"));
  var id=UUID.randomUUID();var client=OverlayFrameworkTest.client(registry,"flow","",id);var shape=OverlayFrameworkTest.cell();
  var full=OverlayFrameworkTest.wire(sub.snapshot(state,shape,true,i->true,k->true,id,"test:dimension",10,80,-10));assertTrue(client.receive(full));assertEquals(.2,client.vectors().component(0,0),1./32767);assertEquals(.4998,client.vectors().temperature(0),1./65535);assertEquals(40,client.header().time());long serial=client.serial();
  state.clock=new VectorMetric.Clock(50,0);var paused=OverlayFrameworkTest.wire(sub.snapshot(state,shape,true,i->true,k->true,id,"test:dimension",10,80,-10));assertFalse(paused.full());assertEquals(0,paused.bytes().length);assertTrue(client.receive(paused));assertEquals(serial,client.serial());assertEquals(0,client.header().speed());assertNull(sub.snapshot(state,shape,true,i->true,k->true,id,"test:dimension",10,80,-10));
  sub.warm(state,shape,false,2,i->true);assertNull(sub.snapshot(state,shape,false,i->true,k->true,id,"test:dimension",10,80,-10));assertNull(sub.snapshot(state,shape,true,i->true,k->false,id,"test:dimension",10,80,-10));assertEquals(.2,client.vectors().component(0,0),1./32767);
  state.value=new VectorMetric.Value(true,0,-.4,0,.7);assertTrue(client.receive(OverlayFrameworkTest.wire(sub.snapshot(state,shape,true,i->true,k->true,id,"test:dimension",10,80,-10))));assertTrue(client.serial()>serial);assertEquals(-.4,client.vectors().component(0,1),1./32767);assertFalse(client.receive(new OverlayNetwork.Snapshot("test",id,"test:dimension",10,80,-10,"flow",OverlayMetric.Family.CELL_VECTOR,99,1,false,null,new byte[]{1})));assertEquals(-.4,client.vectors().component(0,1),1./32767);
 }
 @Test void verticalDiagonalAndZeroArrowsAreFiniteCenteredAndDoNotGenerateCubes()throws Exception{
  var r=new OverlayRegistry<State>("test");r.register(metric());JsonObject fixture=new JsonObject();
  for(double[] xyz:new double[][]{{.02,0,0},{.9,0,0},{0,-.4,0},{.3,.4,-.2},{0,0,0}}){
   var id=UUID.randomUUID();var c=OverlayFrameworkTest.client(r,"flow","",id);var b=new VectorBuffer(1);b.set(0,new VectorMetric.Value(true,xyz[0],xyz[1],xyz[2],.4));assertTrue(c.receive(OverlayFrameworkTest.wire(new OverlayNetwork.Snapshot("test",id,"test:dimension",0,0,0,"flow",OverlayMetric.Family.CELL_VECTOR,1,1,true,OverlayFrameworkTest.cell(),b.full(),0,1))));OverlayCubes.visit(c,(x,y,z,s,col,f)->fail("No translucent cell cubes for current overlay"));JsonArray faces=new JsonArray();double length=Math.sqrt(xyz[0]*xyz[0]+xyz[1]*xyz[1]+xyz[2]*xyz[2]);double[] max={-2};
   OverlayArrows.visit(c,(vertices,color,uv)->{assertEquals(metric().gradient().color(c.vectors().temperature(0))&0xffffff,color&0xffffff);for(int i=0;i<4;i++){double radius=0,dot=0;for(int axis=0;axis<3;axis++){float p=vertices[i*3+axis];assertTrue(Float.isFinite(p));radius+=p*p;if(length>0)dot+=p*xyz[axis]/length;}assertTrue(radius<1.2);max[0]=Math.max(max[0],dot);}JsonObject face=new JsonObject();face.add("xyz",new Gson().toJsonTree(vertices));face.addProperty("color",Integer.toUnsignedLong(color));face.add("uv",new Gson().toJsonTree(uv));faces.add(face);});
   assertEquals(length==0?2:6,faces.size());if(length>0)assertEquals(.95,max[0],1e-4);fixture.add(Arrays.toString(xyz),faces);
  }
  assertTrue(OverlayArrows.segments(.02)<OverlayArrows.segments(.9));assertEquals(1,OverlayArrows.segments(0));assertEquals(9,OverlayArrows.segments(1));Path p=Path.of("build/validation/overlay-arrows.json");Files.createDirectories(p.getParent());Files.writeString(p,new Gson().toJson(fixture));
 }
 @Test void sixteenBitTemperatureRetainsSubByteChangesOnFullAndDelta(){
  var before=new ScalarBuffer(1,16);before.set(0,true,.5001);var next=new ScalarBuffer(1,16);next.set(0,true,.5003);var received=ScalarBuffer.apply(ScalarBuffer.full(1,before.full(),16),next.delta(before));assertNotEquals(before.value(0),received.value(0));assertEquals(.5003,received.value(0)/65535.,1./65535);var oldA=new ScalarBuffer(1);var oldB=new ScalarBuffer(1);oldA.set(0,true,.5001);oldB.set(0,true,.5003);assertEquals(oldA.value(0),oldB.value(0));assertThrows(IllegalArgumentException.class,()->ScalarBuffer.full(1,before.full()));
 }
}
