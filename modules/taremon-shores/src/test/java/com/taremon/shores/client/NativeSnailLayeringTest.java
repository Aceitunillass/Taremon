package com.taremon.shores.client;

import static org.junit.jupiter.api.Assertions.*;
import com.mojang.blaze3d.vertex.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import org.junit.jupiter.api.*;

/** EGL reproduction of a transparent shell occluding its own opaque pupils/body. */
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="taremon.nativeGraphics",matches="true")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NativeSnailLayeringTest {
  final NativeCreatureBatchParityTest fixture=new NativeCreatureBatchParityTest();
  ByteBufferBuilder memory;
  MultiBufferSource.BufferSource source;
  RenderType skin,organs;
  @BeforeAll void start() throws Exception {
    fixture.start();
    memory=new ByteBufferBuilder(4096);source=MultiBufferSource.immediate(memory);
    var buffers=Beta3245NativeBiologyParityTest.bare(RenderBuffers.class);
    Beta3245NativeBiologyParityTest.set(RenderBuffers.class,buffers,"bufferSource",source);
    Beta3245NativeBiologyParityTest.set(Minecraft.class,Minecraft.getInstance(),"renderBuffers",buffers);
    skin=fixture.material("snail_skin",true);organs=fixture.material("snail_pupils",false);
    TranslucentCreaturePass.clear();
  }
  @AfterAll void stop() throws Exception {
    try {TranslucentCreaturePass.clear();source.endBatch();memory.close();}
    finally {fixture.stop();}
  }
  void anatomy(float x,float z) {
    NativeCreatureBatchParityTest.quad(source,organs,x,z,.1f,.25f,.9f,1);
  }
  void body(float x,float z) {
    NativeCreatureBatchParityTest.quad(source,skin,x,z-.10f,.3f,.8f,.75f,.3f);
  }
  void shell(float x,float z) {
    NativeCreatureBatchParityTest.quad(source,skin,x,z-.20f,.8f,.4f,.2f,.35f);
  }
  void finish() {source.endBatch();}
  byte[] reference(int individuals) {
    fixture.graphics.clear();
    for(int n=0;n<individuals;n++){anatomy(n*.2f,n*-.4f);finish();}
    for(int n=0;n<individuals;n++){body(n*.2f,n*-.4f);finish();shell(n*.2f,n*-.4f);finish();}
    return fixture.graphics.pixels();
  }
  @Test void shellFirstReproducesLostInteriorAndCompoundOrderingKeepsItForEitherSubmissionOrder() {
    var expected=reference(1);
    fixture.graphics.clear();
    shell(0,0);finish();anatomy(0,0);finish();body(0,0);finish();
    assertFalse(Arrays.equals(expected,fixture.graphics.pixels()),
        "The old whole-entity ordering really loses the interior through depth rejection");
    for(int frame=0;frame<24;frame++) {
      fixture.graphics.clear();
      var flesh=new TranslucentCreaturePass.Draw(10,7,0,new PoseStack(),source,
          p->anatomy(0,0),p->body(0,0));
      var outer=new TranslucentCreaturePass.Draw(10,7,1,new PoseStack(),source,null,p->shell(0,0));
      if(frame%2==0){TranslucentCreaturePass.enqueue(outer);TranslucentCreaturePass.enqueue(flesh);}
      else {TranslucentCreaturePass.enqueue(flesh);TranslucentCreaturePass.enqueue(outer);}
      TranslucentCreaturePass.flush(false);
      assertArrayEquals(expected,fixture.graphics.pixels(),"Stable composed layers, frame "+frame);
    }
  }
  @Test void allIndividualsOpaqueAnatomyPrecedesAnyEnclosingSkin() {
    var expected=reference(2);fixture.graphics.clear();var calls=new ArrayList<String>();
    for(int n=1;n>=0;n--) {
      final int i=n;float x=n*.2f,z=n*-.4f;
      TranslucentCreaturePass.enqueue(new TranslucentCreaturePass.Draw(10-n,n,1,new PoseStack(),source,null,
          p->{calls.add("shell"+i);shell(x,z);}));
      TranslucentCreaturePass.enqueue(new TranslucentCreaturePass.Draw(10-n,n,0,new PoseStack(),source,
          p->{calls.add("organs"+i);anatomy(x,z);},p->{calls.add("body"+i);body(x,z);}));
    }
    TranslucentCreaturePass.flush(false);
    assertTrue(calls.get(0).startsWith("organs") && calls.get(1).startsWith("organs"));
    assertEquals(List.of("body0","shell0","body1","shell1"),calls.subList(2,6));
    assertArrayEquals(expected,fixture.graphics.pixels());
  }
  @Test void earlyOutlineBoundaryPreparesAnatomyOnceAndDoesNotRepeatItAtTheNormalBoundary() {
    var expected=reference(1);fixture.graphics.clear();int[] anatomyCalls={0},skinCalls={0};
    TranslucentCreaturePass.enqueue(new TranslucentCreaturePass.Draw(10,7,0,new PoseStack(),source,
        p->{anatomyCalls[0]++;anatomy(0,0);},p->{skinCalls[0]++;body(0,0);}));
    TranslucentCreaturePass.enqueue(new TranslucentCreaturePass.Draw(10,7,1,new PoseStack(),source,null,p->shell(0,0)));
    TranslucentCreaturePass.flush(true);
    assertEquals(1,anatomyCalls[0]);assertEquals(0,skinCalls[0]);
    TranslucentCreaturePass.flush(false);
    assertEquals(1,anatomyCalls[0]);assertEquals(1,skinCalls[0]);
    assertArrayEquals(expected,fixture.graphics.pixels());
  }
  @Test void anOutlinedShellCannotBeFlushedBeforeItsNonOutlinedSoftBody() throws Exception {
    var expected=reference(1);fixture.graphics.clear();int[] calls={0,0,0};
    // Type marker for the outline scheduling boundary; actual pixels use the real main buffers.
    var outline=Beta3245NativeBiologyParityTest.bare(OutlineBufferSource.class);
    TranslucentCreaturePass.enqueue(new TranslucentCreaturePass.Draw(10,7,0,new PoseStack(),source,
        p->{calls[0]++;anatomy(0,0);},p->{calls[1]++;body(0,0);}));
    TranslucentCreaturePass.enqueue(new TranslucentCreaturePass.Draw(10,7,1,new PoseStack(),outline,null,
        p->{calls[2]++;shell(0,0);}));
    TranslucentCreaturePass.flush(true);
    assertArrayEquals(new int[]{1,1,1},calls);
    TranslucentCreaturePass.flush(false);
    assertArrayEquals(new int[]{1,1,1},calls);
    assertArrayEquals(expected,fixture.graphics.pixels());
  }
}
