package com.taremon.shores.client;

import com.taremon.anchorlib.overlay.client.SpatialOverlayRenderer;
import com.taremon.shores.overlay.ShoreOverlays;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.world.phys.AABB;
import org.joml.*;

/** Small source-compatible facade; there is a single renderer implementation, in AnchorLib. */
public final class VolumeOverlayRenderer {
  private VolumeOverlayRenderer() {}

  public static void clear() {
    ShoreOverlayClient.binding().cache().clearSnapshot();
    ShoreOverlayClient.binding().renderer().clear();
  }

  public static int loadedPercent() {
    return ShoreOverlayClient.binding().cache().loadedPercent();
  }

  static AABB bounds(int x, int y, int z) {
    return SpatialOverlayRenderer.bounds(ShoreOverlays.BOX, x, y, z);
  }

  static VertexSorting faceOrder(Vector3f camera) {
    return SpatialOverlayRenderer.faceOrder(camera);
  }

  static Matrix4f worldTransform(
      Matrix4f view, int x, int y, int z, double cameraX, double cameraY, double cameraZ) {
    return SpatialOverlayRenderer.worldTransform(view, x, y, z, cameraX, cameraY, cameraZ);
  }
}
