package com.taremon.shores.biology;

import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.*;
import net.minecraft.core.BlockPos;

/** One paid colony per host shell; no ownership, mineral conversion or extra organism registry. */
public final class CnidarianShellGrowth {
  public static final int MAX_POLYPS = 4, MAX_TENTACLES = 64;

  public record Growth(ShellCnidarianSurface.Socket socket, boolean polyp) {}

  private CnidarianShellGrowth() {}

  public static ShellEntity host(ModularBody e, ServerLevel l) {
    return e.attachment().target() != null
            && l.getEntity(e.attachment().target()) instanceof ShellEntity s
            && !s.isRemoved()
        ? s
        : null;
  }

  public static boolean occupied(ServerLevel l, ShellEntity s, ModularBody self) {
    for (var e : l.getEntitiesOfClass(ModularBody.class, s.getBoundingBox().inflate(2)))
      if (e != self && !e.isRemoved() && s.getUUID().equals(e.attachment().target())) return true;
    return false;
  }

  public static ShellCnidarianSurface.Surface first(ServerLevel l, ShellEntity s, ModularBody e) {
    return first(l, s, e, e.mobile());
  }

  /** Manual introduction chooses a valid socket before the new body exists there.
   * Natural mobile settlement still requires actual contact through first(...). */
  static ShellCnidarianSurface.Surface introduction(ServerLevel l, ShellEntity s, ModularBody e) {
    return first(l, s, e, false);
  }

  private static ShellCnidarianSurface.Surface first(
      ServerLevel l, ShellEntity s, ModularBody e, boolean contact) {
    if (s.mineralFragments() <= 0
        || occupied(l, s, e)
        || BiologySpawnItem.anchor(l, s.blockPosition()) == null) return null;
    var surfaces = new java.util.ArrayList<>(ShellCnidarianSurface.exposed(s));
    if (contact)
      surfaces.sort(
          java.util.Comparator.comparingDouble(
              v -> ShellCnidarianSurface.worldPoint(s, v).distanceToSqr(e.position())));
    int checked = 0;
    for (var p : surfaces) {
      if (checked++ >= 256) break;
      if (p.normal().y < .7) continue;
      var at = ShellCnidarianSurface.worldPoint(s, p);
      if (contact && at.distanceToSqr(e.position()) > .2 * .2) continue;
      if (!l.hasChunkAt(BlockPos.containing(at))
          || !l.getFluidState(BlockPos.containing(at)).is(net.minecraft.tags.FluidTags.WATER)
          || !l.noCollision(
              e, new AABB(at.x - .07, at.y, at.z - .07, at.x + .07, at.y + .44, at.z + .07)))
        continue;
      if (!SessileClearance.free(
          l,
          BiologySpawnItem.anchor(l, s.blockPosition()),
          new AABB(at.x - .07, at.y, at.z - .07, at.x + .07, at.y + .44, at.z + .07),
          e.getUUID())) continue;
      return p;
    }
    return null;
  }

  public static boolean attach(
      ModularBody e, ServerLevel l, ShellEntity s, ShellCnidarianSurface.Surface p) {
    if (p == null || !ShellCnidarianSurface.present(s, p) || occupied(l, s, e)) return false;
    var world = ShellCnidarianSurface.worldPoint(s, p);
    var at = world.subtract(s.position());
    e.setPos(world);
    e.supportFace(net.minecraft.core.Direction.UP.ordinal());
    e.attachment().attach(s.getUUID(), at.x, at.y, at.z);
    e.cycle.mode = ModularFeeding.LifeMode.POLYP;
    e.cycle.committed = true;
    e.cycle.attachmentMode = ModularFeeding.AttachmentMode.SHELL_EPIZOAN;
    e.cycle.colony.nodes.clear();
    e.cycle.colony.nodes.add(new CnidarianColonyShape.PolypNode(0, 0, 0, 0, e.baby() ? 0 : 1));
    e.cycle.colony.shellPolyps.clear();
    e.cycle.colony.shellPolyps.add(p.socket());
    e.refreshVisualState();
    e.record("SHELL_SETTLEMENT physical contact; owner/material/sponge preserved");
    return true;
  }

  public static boolean follow(ModularBody e, ServerLevel l) {
    var s = host(e, l);
    if (s == null || e.cycle.colony.shellPolyps.isEmpty()) return false;
    var socket = ShellCnidarianSurface.get(s.kind(), e.cycle.colony.shellPolyps.getFirst());
    if (!ShellCnidarianSurface.present(s, socket)) {
      e.attachment().detach();
      e.cycle.supportValid = false;
      e.refreshVisualState();
      return true;
    }
    var at = ShellCnidarianSurface.worldPoint(s, socket);
    var offset = at.subtract(s.position());
    e.attachment().attach(s.getUUID(), offset.x, offset.y, offset.z);
    e.setPos(at);
    e.setYRot(s.getYRot());
    e.setDeltaMovement(Vec3.ZERO);
    return true;
  }

  public static void migrate(ModularBody e, ShellEntity s) {
    var c = e.cycle.colony;
    if (c.shellPolyps.isEmpty()) {
      var surfaces = ShellCnidarianSurface.exposed(s);
      for (var n : c.nodes) {
        var at =
            new Vec3(
                e.attachment().dx() + n.dx16() / 16.,
                e.attachment().dy() + n.dy16() / 16.,
                e.attachment().dz() + n.dz16() / 16.);
        var p =
            surfaces.stream()
                .filter(v -> v.normal().y > .7 && !c.shellPolyps.contains(v.socket()))
                .filter(
                    v ->
                        c.shellPolyps.stream()
                            .noneMatch(
                                id -> {
                                  var old = ShellCnidarianSurface.get(s.kind(), id);
                                  return old != null
                                      && Math.abs(old.point().x - v.point().x) < .20
                                      && Math.abs(old.point().z - v.point().z) < .20;
                                }))
                .min(java.util.Comparator.comparingDouble(v -> v.point().distanceToSqr(at)))
                .orElse(null);
        if (p != null) c.shellPolyps.add(p.socket());
      }
    }
    while (c.nodes.size() > MAX_POLYPS) c.nodes.removeLast();
    while (c.shellPolyps.size() > c.nodes.size()) c.shellPolyps.removeLast();
  }

  private static boolean clear(
      ModularBody e, ServerLevel l, ShellEntity s, ShellCnidarianSurface.Surface p, boolean polyp) {
    var c = e.cycle.colony;
    for (var socket : c.shellPolyps) {
      var old = ShellCnidarianSurface.get(s.kind(), socket);
      if (old != null
          && (polyp
              ? Math.abs(old.point().x - p.point().x) < .20
                  && Math.abs(old.point().z - p.point().z) < .20
              : !ShellCnidarianSurface.spaced(old, p, .12))) return false;
    }
    for (var socket : c.shellTentacles) {
      if (socket.voxel() == p.socket().voxel()) return false;
      var old = ShellCnidarianSurface.get(s.kind(), socket);
      if (old != null && !ShellCnidarianSurface.spaced(old, p, .0625)) return false;
    }
    var at = ShellCnidarianSurface.worldPoint(s, p);
    if (!l.hasChunkAt(BlockPos.containing(at))
        || !l.getFluidState(BlockPos.containing(at)).is(net.minecraft.tags.FluidTags.WATER))
      return false;
    var box = new AABB(at.x - .06, at.y - .01, at.z - .06, at.x + .06, at.y + .3, at.z + .06);
    if (!l.noCollision(e, box)) return false;
    for (var other : l.getEntitiesOfClass(ModularBody.class, box.inflate(.5)))
      if (other != e
          && !other.mobile()
          && !s.getUUID().equals(other.attachment().target())
          && other.getBoundingBox().intersects(box)) return false;
    return true;
  }

  public static Growth next(ModularBody e, ServerLevel l) {
    var s = host(e, l);
    if (s == null
        || s.mineralFragments() <= 0
        || e.cycle.colony.shellTentacles.size() >= MAX_TENTACLES) return null;
    migrate(e, s);
    var surfaces = ShellCnidarianSurface.exposed(s);
    int checked = 0;
    if (e.cycle.colony.nodes.size() < MAX_POLYPS)
      for (var p : surfaces) {
        if (checked++ >= 512) break;
        if (p.normal().y > .7 && clear(e, l, s, p, true)) return new Growth(p.socket(), true);
      }
    if (e.cycle.colony.shellTentacles.size() >= MAX_TENTACLES) return null;
    checked = 0;
    var desired =
        net.minecraft.core.Direction.values()[
            new int[] {1, 2, 5, 3, 4}[e.cycle.colony.shellTentacles.size() % 5]];
    var axis = new Vec3(desired.getStepX(), desired.getStepY(), desired.getStepZ());
    surfaces = new java.util.ArrayList<>(surfaces);
    surfaces.sort(
        java.util.Comparator.comparingDouble(
                (ShellCnidarianSurface.Surface v) -> -v.normal().dot(axis))
            .thenComparingLong(v -> Integer.toUnsignedLong(v.socket().voxel() * 0x9E3779B9)));
    for (var p : surfaces) {
      if (checked++ >= 1024) break;
      if (p.normal().y < -.25) continue;
      if (clear(e, l, s, p, false)) return new Growth(p.socket(), false);
    }
    return null;
  }

  public static double cost(Growth g) {
    return BiologyRates.get("cnidarian_bud_mass") / (g.polyp ? 1 : 8);
  }

  public static boolean grow(ModularBody e, ServerLevel l, Growth g) {
    if (g == null || e.cycle.metabolism.reserve < cost(g)) return false;
    var s = host(e, l);
    var p = s == null ? null : ShellCnidarianSurface.get(s.kind(), g.socket);
    if (p == null
        || !ShellCnidarianSurface.present(s, p)
        || !clear(e, l, s, p, g.polyp)
        || g.polyp && e.cycle.colony.nodes.size() >= MAX_POLYPS
        || !g.polyp && e.cycle.colony.shellTentacles.size() >= MAX_TENTACLES) return false;
    if (g.polyp) {
      var at = p.point().subtract(e.attachment().dx(), e.attachment().dy(), e.attachment().dz());
      e.cycle.colony.nodes.add(
          new CnidarianColonyShape.PolypNode(
              (int) Math.round(at.x * 16),
              (int) Math.round(at.y * 16),
              (int) Math.round(at.z * 16),
              e.cycle.colony.nodes.size() % 4,
              0));
      e.cycle.colony.shellPolyps.add(g.socket);
    } else e.cycle.colony.shellTentacles.add(g.socket);
    double paid = cost(g);
    e.cycle.metabolism.reserve -= paid;
    e.cycle.body += paid;
    e.refreshVisualState();
    e.record("SHELL_GROWTH " + (g.polyp ? "POLYP" : "TENTACLE") + " paid=" + paid);
    return true;
  }
}

