package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL;

/** Logical resets and GPU disposal never drain each other's queues during map iteration. */
public final class RenderResources {
  private static final RenderDisposalQueue GPU = new RenderDisposalQueue(RenderResources::contextCurrent);
  private static final RenderDisposalQueue RESETS = new RenderDisposalQueue(RenderResources::contextCurrent);
  private static boolean contextCurrent() {
    if (!RenderSystem.isOnRenderThread()) return false;
    try { return GL.getCapabilities() != null; }
    catch (IllegalStateException noContext) { return false; }
  }
  static void release(Runnable deletion) { GPU.submit(deletion); }
  static void reset(Runnable reset) { RESETS.submit(reset); }
  public static void drain() { RESETS.drain(); GPU.drain(); }
  /** Before Minecraft closes its renderers; repeated at Window.close as a safety net. */
  public static void releaseAll() {
    WaveRenderer.clear();
    LocalWeatherRenderer.clear();
    OceanClient.clear();
  }
  /** Window.close HEAD: GLFW has not destroyed the context yet. */
  public static void shutdown() {
    releaseAll();
    RESETS.shutdown();
    GPU.shutdown();
  }
  private RenderResources() {}
}
