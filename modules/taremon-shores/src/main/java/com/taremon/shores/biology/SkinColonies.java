package com.taremon.shores.biology;

import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.reef.*;
import com.taremon.shores.ecology.*;
import com.taremon.anchorlib.attachment.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;
import net.minecraft.core.*;
import java.util.*;

/** Common use of existing host sockets/attachments. Organisms keep their own identity and paid reserves. */
public final class SkinColonies {
  /** A real attachment is contact with the host, not an independent body to repel. */
  public static boolean attachedTo(Entity child, Entity host) {
    return !child.isRemoved()
        && child instanceof AnchoredEntity a
        && a.attachment().mode() == AttachmentState.Mode.ENTITY
        && host.getUUID().equals(a.attachment().target());
  }

  public static boolean valid(Entity e) {
    return e instanceof ColonialHost h
        && !e.isRemoved()
        && !h.colonySockets().isEmpty()
        && (e instanceof CarcassEntity c ? !c.skeleton() : e.isAlive());
  }

  public static Vec3 point(Entity e, ColonialHost.Socket s) {
    var h = (ColonialHost) e;
    return ColonialHost.toWorld(h.colonyLocalPoint(s), e.position(), e.getYRot());
  }

  public static boolean occupied(ServerLevel l, Entity host, String id, Entity self) {
    var h = (ColonialHost) host;
    var socket = h.socket(id);
    if (socket == null) return true;
    var p = point(host, socket);
    double r = self instanceof PorousBody ? .3 : self instanceof ReefEchinodermEntity ? .25 : .18;
    for (var e : l.getEntities(host, host.getBoundingBox().inflate(2))) {
      if (e == self) continue;
      if (e instanceof ModularBody c && host.getUUID().equals(c.cycle.skinHost))
        for (var s : c.cycle.skinSockets) {
          var q = h.socket(s);
          if (q != null && point(host, q).distanceToSqr(p) < Math.pow(r + .18, 2)) return true;
        }
      if (e instanceof PorousBody s && host.getUUID().equals(s.cycle.host)) {
        var q = h.socket(s.cycle.reefSocket);
        if (q != null && point(host, q).distanceToSqr(p) < Math.pow(r + .3, 2)) return true;
      }
      if (e instanceof ReefEchinodermEntity reef
          && reef.attachment().mode() == AttachmentState.Mode.ENTITY
          && host.getUUID().equals(reef.attachment().target())
          && reef.position().distanceToSqr(p) < Math.pow(r + .25, 2)) return true;
    }
    var a = BiologySpawnItem.anchor(l, host.blockPosition());
    return a != null
        && a.biology.hosted(host.getUUID()).stream()
            .anyMatch(
                o -> {
                  var q = h.socket(o.skinSocket);
                  return q != null && point(host, q).distanceToSqr(p) < Math.pow(r + .25, 2);
                });
  }

  public static Runnable polypContact(ModularBody e, ServerLevel l) {
    int n = 0;
    for (var host : l.getEntities(e, e.getBoundingBox().inflate(2), SkinColonies::valid)) {
      if (n++ >= 8) break;
      for (var s : ((ColonialHost) host).colonySockets()) {
        if (occupied(l, host, s.id(), e)) continue;
        var p = point(host, s);
        if (!EcosystemWater.water(l, p)) continue;
        if (e.position().distanceToSqr(p) < .04) return () -> attach(e, host, s.id());
        if (PsychologyAwareness.seesPoint(e, p)) e.cycle.movementTarget = p;
      }
    }
    return null;
  }

  public static boolean attach(ModularBody e, Entity host, String id) {
    if (!(e.level() instanceof ServerLevel l) || !valid(host) || occupied(l, host, id, e))
      return false;
    var s = ((ColonialHost) host).socket(id);
    if (s == null) return false;
    e.cycle.skinHost = host.getUUID();
    e.cycle.skinSockets.clear();
    e.cycle.skinSockets.add(id);
    e.cycle.mode = ModularFeeding.LifeMode.POLYP;
    e.cycle.committed = true;
    e.cycle.supportValid = true;
    e.attachment().attach(host.getUUID(), s.point().x, s.point().y, s.point().z);
    e.setPos(point(host, s));
    e.supportFace(Direction.getNearest(s.normal().x, s.normal().y, s.normal().z).ordinal());
    e.refreshVisualState();
    return true;
  }

  public static boolean followSponge(PorousBody e) {
    if (!(e.level() instanceof ServerLevel l)) return false;
    var host = e.cycle.host == null ? null : l.getEntity(e.cycle.host);
    if (!valid(host)) return false;
    var s = ((ColonialHost) host).socket(e.cycle.reefSocket);
    if (s == null) return false;
    var p = point(host, s);
    e.setPos(p);
    var d = p.subtract(host.position());
    e.attachment().attach(host.getUUID(), d.x, d.y, d.z);
    return true;
  }

  public static void detachSponge(PorousBody e) {
    e.cycle.host = null;
    e.cycle.reefSocket = "";
    e.cycle.mode = PorousFilterFeeding.Mode.COLONY;
    e.attachment().detach();
    e.setDeltaMovement(0, -.01, 0);
    e.syncLifeMode();
  }

  public static void transfer(Entity live, CarcassEntity corpse) {
    if (!(live.level() instanceof ServerLevel l) || !(live instanceof ColonialHost h)) return;
    var n = corpse.remainsShape().normalization().add(0, .01, 0);
    corpse.skinSockets(
        h.colonySockets().stream()
            .map(s -> new ColonialHost.Socket(s.id(), s.point().add(n), s.normal(), s.clearance()))
            .toList());
    for (var e : l.getEntities(live, live.getBoundingBox().inflate(3))) {
      if (e instanceof ModularBody c && live.getUUID().equals(c.cycle.skinHost)) {
        c.cycle.skinHost = corpse.getUUID();
        c.attachment().attach(corpse.getUUID(), 0, 0, 0);
        SettlementFilterFeeding.follow(c, l);
        c.refreshVisualState();
      }
      if (e instanceof PorousBody s && live.getUUID().equals(s.cycle.host)) {
        s.cycle.host = corpse.getUUID();
        followSponge(s);
      }
      if (e instanceof ReefEchinodermEntity reef
          && live.getUUID().equals(reef.attachment().target())) reef.moveSkinHost(corpse);
    }
    var a = BiologySpawnItem.anchor(l, live.blockPosition());
    if (a != null)
      for (var o : List.copyOf(a.biology.hosted(live.getUUID())))
        a.biology.attachSkin(o, corpse.getUUID(), o.skinSocket);
  }

  public static void release(Entity host) {
    if (!(host.level() instanceof ServerLevel l)) return;
    for (var e : l.getEntities(host, host.getBoundingBox().inflate(3))) {
      if (e instanceof ModularBody c && host.getUUID().equals(c.cycle.skinHost)) {
        SettlementFilterFeeding.detach(c);
        c.setDeltaMovement(0, -.01, 0);
      }
      if (e instanceof PorousBody s && host.getUUID().equals(s.cycle.host)) detachSponge(s);
      if (e instanceof ReefEchinodermEntity r && host.getUUID().equals(r.attachment().target()))
        r.detachSkin();
    }
    var a = BiologySpawnItem.anchor(l, host.blockPosition());
    if (a != null)
      for (var o : List.copyOf(a.biology.hosted(host.getUUID()))) a.biology.attachSkin(o, null, "");
  }

  public static boolean introduceAlgae(ServerLevel l, Entity host) {
    if (!valid(host)) return false;
    var a = BiologySpawnItem.anchor(l, host.blockPosition());
    if (a == null) return false;
    for (var s : ((ColonialHost) host).colonySockets()) {
      if (occupied(l, host, s.id(), null)) continue;
      var p = point(host, s);
      if (!EcosystemWater.water(l, p)) continue;
      long k = a.grid(l.dimension().location().toString()).cellAt(p.x, p.y, p.z);
      var o = a.biology.spawn(k, SessileOrganism.Kind.MACROALGAE);
      if (o == null) return false;
      o.biomass = .12;
      o.x = p.x - a.pos.getX();
      o.y = p.y - a.pos.getY();
      o.z = p.z - a.pos.getZ();
      a.biology.attachSkin(o, host.getUUID(), s.id());
      EcosystemData.get(l).setDirty();
      return true;
    }
    return false;
  }

  public static boolean settleAlgae(
      ServerLevel l, EcosystemData.Anchor a, SessilePropagule p, double dt) {
    if (p.kind != SessileOrganism.Kind.MACROALGAE || p.algalMorph != AlgalMorph.ULVA) return false;
    var at = new Vec3(a.pos.getX() + p.x, a.pos.getY() + p.y, a.pos.getZ() + p.z);
    int seen = 0;
    for (var host :
        l.getEntities((Entity) null, new AABB(at, at).inflate(2), SkinColonies::valid)) {
      if (seen++ >= 8) break;
      if (!(host instanceof ForagingBody whale) || !whale.whale()) continue;
      for (var s : ((ColonialHost) host).colonySockets()) {
        if (occupied(l, host, s.id(), null)) continue;
        var dest = point(host, s);
        if (!EcosystemWater.water(l, dest)) continue;
        var diff = dest.subtract(at);
        if (diff.lengthSqr() < .04) {
          var o = a.biology.settleSkin(p, host.getUUID(), s.id());
          return o != null;
        }
        var step = diff.normalize().scale(Math.min(diff.length(), .01 * Math.min(dt, 40)));
        if (l.clip(
                    new net.minecraft.world.level.ClipContext(
                        at,
                        at.add(step),
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE,
                        (Entity) null))
                .getType()
            != HitResult.Type.MISS) continue;
        a.biology.cell(p.cell).revision++;
        var q = at.add(step);
        p.x = q.x - a.pos.getX();
        p.y = q.y - a.pos.getY();
        p.z = q.z - a.pos.getZ();
        p.cell = a.grid(l.dimension().location().toString()).cellAt(q.x, q.y, q.z);
        a.biology.cell(p.cell).revision++;
        return true;
      }
    }
    return false;
  }

  public static void algaeTick(ServerLevel l, EcosystemData.Anchor a, double dt) {
    if (!(dt > 0)) return;
    for (var o : a.biology.mobileSkin()) {
      if (o.skinHost == null && !o.falling) continue;
      var old = new Vec3(o.x, o.y, o.z);
      if (o.skinHost != null) {
        var e = l.getEntity(o.skinHost);
        if (e == null) {
          if (++o.missingHostTicks < 100) continue;
          a.biology.attachSkin(o, null, "");
        } else if (valid(e) && ((ColonialHost) e).socket(o.skinSocket) != null) {
          o.missingHostTicks = 0;
          var p = point(e, ((ColonialHost) e).socket(o.skinSocket));
          o.x = p.x - a.pos.getX();
          o.y = p.y - a.pos.getY();
          o.z = p.z - a.pos.getZ();
          o.attachmentValid = true;
        } else a.biology.attachSkin(o, null, "");
      }
      if (o.falling) {
        var p = new Vec3(a.pos.getX() + o.x, a.pos.getY() + o.y, a.pos.getZ() + o.z);
        double distance = .025 * Math.min(dt, 6);
        var below = BlockPos.containing(p.add(0, -distance - .01, 0));
        if (!l.hasChunkAt(below)) continue;
        var shape = l.getBlockState(below).getCollisionShape(l, below);
        if (!shape.isEmpty()) {
          double top = below.getY() + shape.max(Direction.Axis.Y);
          if (top <= p.y + .01) {
            o.y = top - a.pos.getY() + .002;
            o.support = below.asLong();
            o.face = Direction.UP.ordinal();
            a.biology.skinLanded(o);
            o.attachmentValid = true;
          }
        } else o.y -= distance;
      }
      if (!a.contains(a.pos.getX() + o.x, a.pos.getY() + o.y, a.pos.getZ() + o.z)) {
        a.biology.die(o.id);
        continue;
      }
      if (old.distanceToSqr(new Vec3(o.x, o.y, o.z)) > 1e-12) {
        long k =
            a.grid(l.dimension().location().toString())
                .cellAt(a.pos.getX() + o.x, a.pos.getY() + o.y, a.pos.getZ() + o.z);
        if (a.geometry.index(k) >= 0) a.biology.relocate(o, k);
        a.biology.cell(o.cellKey).revision++;
      }
    }
  }

  public static String algaeDescription(Entity host, EcosystemData.Anchor a) {
    var out = new com.google.gson.JsonArray();
    for (var o : a.biology.hosted(host.getUUID())) {
      var n = new com.google.gson.JsonArray();
      n.add(o.skinSocket);
      n.add(o.visualSeed);
      n.add(o.biomass);
      n.add(o.visualCondition);
      out.add(n);
    }
    return out.toString();
  }

  public static boolean introduceSponge(ServerLevel l, Entity host) {
    if (!valid(host)) return false;
    var a = BiologySpawnItem.anchor(l, host.blockPosition());
    if (a == null) return false;
    for (var s : ((ColonialHost) host).colonySockets()) {
      if (occupied(l, host, s.id(), null) || !EcosystemWater.water(l, point(host, s))) continue;
      var sponge = com.taremon.shores.ShoreContent.BORING_SPONGE.get().create(l);
      sponge.setPos(point(host, s));
      sponge.manualAnchor(a);
      sponge.cycle.host = host.getUUID();
      sponge.cycle.reefSocket = s.id();
      sponge.cycle.mode = PorousFilterFeeding.Mode.HOSTED;
      if (!l.addFreshEntity(sponge)) {
        a.spongeColonies.remove(sponge.getUUID());
        return false;
      }
      followSponge(sponge);
      sponge.syncLifeMode();
      return true;
    }
    return false;
  }

  private SkinColonies() {}
}
