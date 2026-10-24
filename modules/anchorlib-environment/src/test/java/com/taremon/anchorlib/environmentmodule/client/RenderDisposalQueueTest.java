package com.taremon.anchorlib.environmentmodule.client;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RenderDisposalQueueTest {
 @Test void workerCannotDeleteOrDrainEvenWhileRenderContextIsCurrentElsewhere()throws Exception{
  Thread render=Thread.currentThread();var calls=new ArrayList<Thread>();var q=new RenderDisposalQueue(()->Thread.currentThread()==render);
  Thread server=new Thread(()->{q.submit(()->calls.add(Thread.currentThread()));q.drain();},"Server thread");server.start();server.join();
  assertTrue(calls.isEmpty());assertEquals(1,q.pendingCount());q.drain();q.drain();assertEquals(List.of(render),calls);
 }
 @Test void missingContextDefersDeletionAndRejectsPrematureShutdown(){
  var context=new AtomicBoolean();var calls=new ArrayList<Integer>();var q=new RenderDisposalQueue(context::get);
  q.submit(()->calls.add(1));q.drain();assertTrue(calls.isEmpty());assertThrows(IllegalStateException.class,q::shutdown);
  context.set(true);q.shutdown();assertEquals(List.of(1),calls);
 }
 @Test void shutdownDrainsOnceBeforeContextDestructionAndNeverCallsGlAfterwards(){
  var context=new AtomicBoolean();var calls=new ArrayList<Integer>();var q=new RenderDisposalQueue(context::get);
  q.submit(()->calls.add(1));q.submit(()->calls.add(2));context.set(true);q.shutdown();context.set(false);q.shutdown();q.submit(()->fail("Context destroyed"));q.drain();
  assertEquals(List.of(1,2),calls);assertEquals(0,q.pendingCount());
 }
 @Test void nestedRetirementDoesNotReenterLogicalTeardown(){
  var calls=new ArrayList<Integer>();var q=new RenderDisposalQueue(()->true);
  q.submit(()->{calls.add(1);q.submit(()->calls.add(3));calls.add(2);});assertEquals(List.of(1,2,3),calls);
 }
 @Test void startupFailureWithoutResourcesDoesNotNeedAGraphicsContext(){
  var q=new RenderDisposalQueue(()->false);assertDoesNotThrow(q::shutdown);q.submit(()->fail("No context was created"));assertEquals(0,q.pendingCount());
 }

 @Test void aFailedDeletionDoesNotStrandLaterResourcesAndTheOriginalFailureIsReported(){
  var context=new AtomicBoolean(false);var q=new RenderDisposalQueue(context::get);var calls=new ArrayList<Integer>();
  var first=new IllegalStateException("first disposal");var second=new IllegalArgumentException("second disposal");
  q.submit(()->{calls.add(1);throw first;});q.submit(()->{calls.add(2);throw second;});q.submit(()->calls.add(3));
  context.set(true);assertSame(first,assertThrows(IllegalStateException.class,q::drain));
  assertEquals(List.of(1,2,3),calls);assertArrayEquals(new Throwable[]{second},first.getSuppressed());
  assertEquals(0,q.pendingCount());assertDoesNotThrow(q::shutdown);
 }
 @Test void reentrantShutdownFailsInsteadOfSpinningAndRemainingDeletionStillRuns(){
  var context=new AtomicBoolean(false);var q=new RenderDisposalQueue(context::get);var calls=new ArrayList<Integer>();
  q.submit(q::shutdown);q.submit(()->calls.add(1));context.set(true);
  var failure=assertThrows(IllegalStateException.class,q::drain);
  assertTrue(failure.getMessage().contains("callback"));assertEquals(List.of(1),calls);assertDoesNotThrow(q::shutdown);
 }
}
