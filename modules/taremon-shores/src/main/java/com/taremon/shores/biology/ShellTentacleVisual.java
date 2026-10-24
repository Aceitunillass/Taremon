package com.taremon.shores.biology;

import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Two articulated native 1×2 pixel planes per paid tentacle, zero thickness, anchored to a real shell face. */
public final class ShellTentacleVisual {
  private ShellTentacleVisual() {}

  public static List<float[]> planes(
      ShellCnidarianSurface.Surface socket, double time, boolean retract) {
    Vec3 normal = socket.normal(), side = normal.cross(new Vec3(0, 0, 1));
    if (side.lengthSqr() < .01) side = normal.cross(new Vec3(1, 0, 0));
    side = side.normalize();
    var bend = side.cross(normal).normalize();
    var start = socket.point().add(.5, 0, .5);
    var out = new ArrayList<float[]>();
    for (int segment = 0; segment < 2; segment++) {
      double angle =
          (retract ? 1.18 : 0)
              + .23 * Math.sin(time * .045 + socket.socket().voxel() * .71 + segment * .9);
      var direction = normal.scale(Math.cos(angle)).add(bend.scale(Math.sin(angle)));
      var end = start.add(direction.scale(2. / 16));
      var half = side.scale(1. / 32);
      var corners =
          new Vec3[] {start.subtract(half), start.add(half), end.add(half), end.subtract(half)};
      float[] xyz = new float[12];
      for (int i = 0; i < 4; i++) {
        xyz[i * 3] = (float) corners[i].x;
        xyz[i * 3 + 1] = (float) corners[i].y;
        xyz[i * 3 + 2] = (float) corners[i].z;
      }
      out.add(xyz);
      start = end;
    }
    return List.copyOf(out);
  }
}
