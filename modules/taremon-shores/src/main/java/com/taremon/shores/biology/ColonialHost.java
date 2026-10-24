package com.taremon.shores.biology;

import net.minecraft.world.phys.Vec3;
import java.util.List;

/** Stable exposed body sockets; skin colonies remain real individual organisms. */
public interface ColonialHost {
  record Socket(String id, Vec3 point, Vec3 normal, double clearance) {}

  List<Socket> colonySockets();

  default String algaeVisual() {
    return "[]";
  }

  default double colonyBurial() {
    return 0;
  }

  default boolean colonyExposed(Socket s) {
    return colonyBurial() < .5;
  }

  default Vec3 colonyLocalPoint(Socket s) {
    return s.point().add(0, -.06 * colonyBurial(), 0);
  }

  default Socket socket(String id) {
    return colonySockets().stream().filter(s -> s.id().equals(id)).findFirst().orElse(null);
  }

  static Vec3 toWorld(Vec3 p, Vec3 origin, float yaw) {
    double a = Math.toRadians(180 - yaw), c = Math.cos(a), s = Math.sin(a);
    return new Vec3(p.x * c + p.z * s, p.y, p.z * c - p.x * s).add(origin);
  }
}
