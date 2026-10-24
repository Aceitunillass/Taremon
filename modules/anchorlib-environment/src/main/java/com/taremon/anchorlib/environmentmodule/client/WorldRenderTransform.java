package com.taremon.anchorlib.environmentmodule.client;

import org.joml.Matrix4f;

/** Direct VBO draw needs the event view rotation, unlike buffered vertices which use the global view stack. */
public final class WorldRenderTransform {
  public static Matrix4f anchored(
      Matrix4f view,
      double originX,
      double originY,
      double originZ,
      double eyeX,
      double eyeY,
      double eyeZ) {
    return new Matrix4f(view)
        .translate((float) (originX - eyeX), (float) (originY - eyeY), (float) (originZ - eyeZ));
  }

  private WorldRenderTransform() {}
}
