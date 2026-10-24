package com.taremon.shores.fauna;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.world.phys.Vec3;

/** Bounded personal route memory, never a world map or global scan. */
public final class FaunaRouteMemory {
  private record Point(Vec3 p, long until, boolean blocked) {}

  private final ArrayDeque<Point> points = new ArrayDeque<>();

  public void visit(Vec3 p, long now) {
    add(p, now + 1600, false);
  }

  public void reject(Vec3 p, long now) {
    if (p != null) add(p, now + 800, true);
  }

  private void add(Vec3 p, long until, boolean blocked) {
    if (p == null || !Double.isFinite(p.x) || !Double.isFinite(p.y) || !Double.isFinite(p.z))
      return;
    points.removeIf(q -> q.p.distanceToSqr(p) < .1 && q.blocked == blocked);
    points.addLast(new Point(p, until, blocked));
    while (points.size() > 32) points.removeFirst();
  }

  public boolean blocked(Vec3 p, long now) {
    return p != null
        && points.stream()
            .anyMatch(
                q ->
                    q.blocked && q.until > now && q.until - now <= 800 && q.p.distanceToSqr(p) < 1);
  }

  public boolean recent(Vec3 p, long now) {
    return penalty(p, now) > .5;
  }

  public double penalty(Vec3 p, long now) {
    points.removeIf(q -> q.until <= now || q.until - now > (q.blocked ? 800 : 1600));
    return points.stream()
        .mapToDouble(q -> q.blocked ? 0 : Math.max(0, 1 - q.p.distanceTo(p) / 3) * 2)
        .max()
        .orElse(0);
  }

  public int size() {
    return points.size();
  }

  public void save(CompoundTag t) {
    var list = new ListTag();
    for (var q : points) {
      var n = new CompoundTag();
      n.putDouble("X", q.p.x);
      n.putDouble("Y", q.p.y);
      n.putDouble("Z", q.p.z);
      n.putLong("Until", q.until);
      n.putBoolean("Blocked", q.blocked);
      list.add(n);
    }
    t.put("FaunaRoutes", list);
  }

  public void load(CompoundTag t) {
    points.clear();
    var list = t.getList("FaunaRoutes", 10);
    for (int i = Math.max(0, list.size() - 32); i < list.size(); i++) {
      var n = list.getCompound(i);
      add(
          new Vec3(n.getDouble("X"), n.getDouble("Y"), n.getDouble("Z")),
          n.getLong("Until"),
          n.getBoolean("Blocked"));
    }
  }
}
