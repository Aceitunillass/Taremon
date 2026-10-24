package com.taremon.anchorlib.environmentmodule.client;

import org.lwjgl.opengl.GL32;

/** Non-blocking polling distinguishes actual driver failure from an ordinary busy store. */
final class GpuFence {
  static boolean ready(long fence, String owner) {
    if (fence == 0) return true;
    int status = GL32.glClientWaitSync(fence, 0, 0);
    if (status == GL32.GL_WAIT_FAILED)
      throw new IllegalStateException("GL_WAIT_FAILED polling " + owner + " GPU fence " + fence);
    return status == GL32.GL_ALREADY_SIGNALED || status == GL32.GL_CONDITION_SATISFIED;
  }
  private GpuFence() {}
}
