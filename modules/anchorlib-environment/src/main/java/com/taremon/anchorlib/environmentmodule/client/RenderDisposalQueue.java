package com.taremon.anchorlib.environmentmodule.client;

import java.util.ArrayDeque;
import java.util.function.BooleanSupplier;

/** Producers transfer ownership; only the context-owning consumer executes callbacks. */
final class RenderDisposalQueue {
  private final BooleanSupplier contextCurrent;
  private final ArrayDeque<Runnable> pending = new ArrayDeque<>();
  private boolean stopped, draining;
  RenderDisposalQueue(BooleanSupplier contextCurrent) { this.contextCurrent = contextCurrent; }
  void submit(Runnable deletion) {
    synchronized (this) {
      if (stopped) {
        com.mojang.logging.LogUtils.getLogger().warn("Render cleanup requested after window shutdown; no OpenGL call performed");
        return;
      }
      pending.addLast(deletion);
    }
    drain();
  }
  void drain() {
    if (!contextCurrent.getAsBoolean()) return;
    synchronized (this) {
      if (stopped || draining) return;
      draining = true;
    }
    Throwable failure = null;
    try {
      while (true) {
        Runnable deletion;
        synchronized (this) {
          if (pending.isEmpty()) break;
          deletion = pending.removeFirst();
        }
        try {
          deletion.run();
        } catch (RuntimeException | Error e) {
          if (failure == null) failure = e;
          else if (failure != e) failure.addSuppressed(e);
        }
      }
    } finally { synchronized (this) { draining = false; } }
    if (failure instanceof RuntimeException e) throw e;
    if (failure instanceof Error e) throw e;
  }
  void shutdown() {
    synchronized (this) {
      if (stopped) return;
      if (draining) throw new IllegalStateException("Cannot shut down render cleanup from a cleanup callback");
      if (pending.isEmpty() && !contextCurrent.getAsBoolean()) { stopped = true; return; }
    }
    if (!contextCurrent.getAsBoolean())
      throw new IllegalStateException("Render cleanup must finish before destroying the graphics context");
    while (true) {
      drain();
      synchronized (this) {
        if (pending.isEmpty()) { stopped = true; return; }
      }
    }
  }
  synchronized int pendingCount() { return pending.size(); }
}
