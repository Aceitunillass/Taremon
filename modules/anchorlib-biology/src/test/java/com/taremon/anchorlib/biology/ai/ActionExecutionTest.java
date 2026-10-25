package com.taremon.anchorlib.biology.ai;

import static org.junit.jupiter.api.Assertions.*;
import static com.taremon.anchorlib.biology.ai.ActionExecution.State.*;
import com.taremon.anchorlib.ai.TargetKey;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ActionExecutionTest {
  ActionExecution proposed(long expiry) {
    return new ActionExecution(new ActionExecution.Identity("FORAGE",TargetKey.parse("cell:12"),1,0,expiry));
  }
  ActionExecution running(long expiry) {
    var a = proposed(expiry);assertTrue(a.ready(0));assertTrue(a.start(0));return a;
  }
  ActionExecution.Result step(ActionExecution a,long now,double distance,Runnable motor,boolean done) {
    return a.advance(now,distance,() -> "READY",motor,() -> "",() -> done);
  }
  @Test void proposedAndReadyDoNotMeanRunningOrSuccessful() {
    var a = proposed(1000);var calls = new AtomicInteger();
    assertFalse(a.start(0));assertEquals(PROPOSED,step(a,0,0,calls::incrementAndGet,true).state());
    assertTrue(a.ready(1));assertEquals(READY,step(a,1,0,calls::incrementAndGet,true).state());
    assertEquals(0,calls.get());assertTrue(a.start(2));assertEquals(RUNNING,a.result().state());
  }
  @Test void completionIsTerminalAndCannotRepeatPhysicalEffectsOrVerification() {
    var a = running(1000);var effects = new AtomicInteger();var verification = new AtomicInteger();
    assertEquals(COMPLETED,a.advance(1,0,() -> "READY",effects::incrementAndGet,() -> "",
        () -> {verification.incrementAndGet();return true;}).state());
    for (long now : new long[]{1,2,500})
      assertEquals(COMPLETED,a.advance(now,0,() -> {fail("No guard after completion");return "READY";},
          effects::incrementAndGet,() -> "",() -> {fail("No repeated verification");return true;}).state());
    assertFalse(a.abort(500,"too late"));assertEquals(1,effects.get());assertEquals(1,verification.get());
  }
  @Test void repeatedRunningPulsesInOneCycleCannotAdvanceTheMotorTwice() {
    var a = running(1000);var calls = new AtomicInteger();
    step(a,1,1,calls::incrementAndGet,false);step(a,1,1,calls::incrementAndGet,false);
    assertEquals(1,calls.get());step(a,2,1,calls::incrementAndGet,false);assertEquals(2,calls.get());
  }
  @Test void suspensionPausesMotorAndWatchdogButNotTheObjectivesExpiry() {
    var a = running(1000);var calls = new AtomicInteger();
    step(a,10,1,calls::incrementAndGet,false);
    assertTrue(a.suspend(100,"urgent respiration"));
    assertEquals(SUSPENDED,step(a,200,1,calls::incrementAndGet,false).state());
    assertEquals(1,calls.get());
    assertTrue(a.resume(400,() -> true));
    assertEquals(RUNNING,step(a,400,1,calls::incrementAndGet,false).state());
    assertEquals(FAILED,step(a,510,1,calls::incrementAndGet,false).state());
    assertEquals("APPROACH_STALLED",a.result().reason());
    assertEquals(2,calls.get(),"At 510 only 200 active ticks elapsed, so watchdog rejects before motor");
  }
  @Test void anExpiredSuspensionDoesNotInvokeValidationOrResume() {
    var a = running(100);a.suspend(10,"breathing");
    assertFalse(a.resume(100,() -> {fail("Expired before validation");return true;}));
    assertEquals(ABORTED,a.result().state());assertEquals("Objective expired",a.result().reason());
  }
  @Test void invalidTargetAbortsSuspensionWithoutReplayingOldMotor() {
    var a = running(1000);a.suspend(1,"breathing");
    assertFalse(a.resume(10,() -> false));assertEquals(ABORTED,a.result().state());
    step(a,20,0,() -> fail("Lost target cannot execute"),true);
  }
  @Test void failedPreflightIsTerminalAndRecoveryCannotRestartTheSameCommitment() {
    var a = running(1000);var guards = new AtomicInteger();
    assertEquals(FAILED,a.advance(1,1,() -> {guards.incrementAndGet();return "TARGET_LOST";},
        () -> fail("No motor on failed preflight"),() -> "",() -> false).state());
    step(a,2,0,() -> fail("No retry on terminal commitment"),true);
    assertEquals(1,guards.get());assertFalse(a.ready(3));assertFalse(a.start(3));
  }
  @Test void unknownDistanceRetainsTheExistingProgressWatchdog() {
    var a = running(1000);
    assertEquals(RUNNING,step(a,1,Double.POSITIVE_INFINITY,() -> {},false).state());
    assertEquals(FAILED,step(a,201,Double.POSITIVE_INFINITY,() -> fail("stalled"),false).state());
    assertEquals("APPROACH_STALLED",a.result().reason());
  }
  @Test void invalidDistancesAndExecutorExceptionsCannotProduceSuccessOrReplay() {
    for (double d : new double[]{Double.NaN,-1,Double.NEGATIVE_INFINITY}) {
      var a = running(1000);
      assertEquals(FAILED,step(a,1,d,() -> fail("Invalid distance"),true).state());
    }
    var a = running(1000);
    assertThrows(IllegalStateException.class, () -> step(a,1,0,
        () -> {throw new IllegalStateException("physical transaction failed");},true));
    assertEquals(FAILED,a.result().state());step(a,2,0,() -> fail("No replay after exception"),true);
  }
  @Test void synchronousAbortFromTheMotorIsPreservedAndSkipsLaterCallbacks() {
    var a = running(1000);
    assertEquals(ABORTED,a.advance(1,0,() -> "READY",() -> a.abort(1,"target vanished"),
        () -> {fail("Aborted motor is no longer verified");return "";},
        () -> {fail("Aborted motor is no longer completed");return true;}).state());
    assertEquals("target vanished",a.result().reason());
  }
  @Test void synchronousAbortFromGuardOrResumeValidationCannotBeOverwritten() {
    var a = running(1000);
    assertEquals(ABORTED,a.advance(1,0,() -> {a.abort(1,"lost before start");return "READY";},
        () -> fail("No motor after guard abort"),() -> "",() -> true).state());
    var b = running(1000);b.suspend(1,"pause");
    assertFalse(b.resume(2,() -> {b.abort(2,"cancelled while validating");return true;}));
    assertEquals(ABORTED,b.result().state());
  }
  @Test void reentrantMotorAndValidationFailExplicitlyInsteadOfExecutingTwice() {
    var a = running(1000);
    assertThrows(IllegalStateException.class, () -> step(a,1,0,() -> step(a,1,0,() -> {},false),false));
    assertEquals(FAILED,a.result().state());
    var b = running(1000);b.suspend(1,"pause");
    assertThrows(IllegalStateException.class, () -> b.resume(2,() -> b.resume(2,() -> true)));
    assertEquals(FAILED,b.result().state());
  }
  @Test void aNewCommitmentIsRequiredAfterCompletionAndTimeCannotMoveBackwards() {
    var a = running(1000);step(a,10,0,() -> {},true);
    assertThrows(IllegalArgumentException.class, () -> step(a,9,0,() -> fail("rollback"),true));
    var next = new ActionExecution(new ActionExecution.Identity("FORAGE",TargetKey.parse("cell:12"),2,10,1000));
    assertTrue(next.ready(10));assertTrue(next.start(10));
    assertEquals(COMPLETED,step(next,10,0,() -> {},true).state());
  }
}
