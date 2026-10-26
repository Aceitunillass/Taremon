package com.taremon.shores.biology;

import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;

/**
 * One bounded timeline, owned by one actor. Real participants retain their UUIDs. No detached task,
 * global scan, clone, teleport, or animation-funded resources.
 */
public final class CoordinatedScene {
  public enum Kind {
    GULL_FEED(64),
    WHALE_TOUCH(100),
    WHALE_PLAY(180),
    WHALE_NURSE(160),
    SHELL_PLAY(160),
    HAGFISH_FEED(120),
    HERMIT_CONTEST(140),
    HERMIT_EXCHANGE(100),
    MUREX_DRILL(200),
    MANTIS_DEFEND(76);
    public final double duration;

    Kind(double duration) {
      this.duration = duration;
    }
  }

  public enum Phase {
    APPROACH,
    ALIGN,
    CONTACT,
    ACTION,
    SEPARATE
  }

  private Kind kind;
  private UUID owner, peer, prop, oldShell;
  private double clock, approach, blocked, cooldown;
  private boolean committed, detached;
  private int bites;
  private Vec3 lastGoal = Vec3.ZERO;
  private Vec3 approachSide = new Vec3(0, 0, 1);
  private Vec3 shellOffset = Vec3.ZERO;
  private Vec3 origin;
  private float yaw;

  public com.google.gson.JsonObject inspect() {
    var j = new com.google.gson.JsonObject();
    j.addProperty("kind", kind == null ? "NONE" : kind.name());
    j.addProperty("clock", clock);
    j.addProperty("approachTicks", approach);
    j.addProperty("blockedTicks", blocked);
    j.addProperty("goal", lastGoal.toString());
    j.addProperty("committed", committed);
    return j;
  }

  public boolean active() {
    return kind != null;
  }

  public Kind kind() {
    return kind;
  }

  public boolean committed() {
    return committed;
  }

  public Phase phase() {
    return clock < 0
        ? Phase.APPROACH
        : clock < 16
            ? Phase.ALIGN
            : clock < 24
                ? Phase.CONTACT
                : clock < 24 + kind.duration ? Phase.ACTION : Phase.SEPARATE;
  }

  public double actionProgress() {
    return active() ? Math.max(0, Math.min(1, (clock - 24) / kind.duration)) : 0;
  }

  public static CoordinatedScene of(Entity e) {
    return e instanceof SceneActor a ? a.scene() : null;
  }

  private static UUID anchor(Entity e) {
    if (e instanceof ShellEntity shell) return shell.sceneAnchorId();
    return e instanceof com.taremon.anchorlib.ecology.EcologicalParticipant a
        ? a.anchorId()
        : e instanceof com.taremon.anchorlib.biology.organism.EcologicalOrganism a
            ? a.anchorId()
            : null;
  }

  public static boolean begin(Kind kind, Mob actor, Entity other, ShellEntity shell) {
    if (!(actor instanceof SceneActor a)
        || !actor.isAlive()
        || other == null
        || other == actor
        || !other.isAlive()
        || actor.level() != other.level()
        || !Objects.equals(anchor(actor), anchor(other))
        || anchor(actor) == null
        || !actor.hasLineOfSight(other)
        || actor.distanceToSqr(other) > 144) return false;
    if (!roles(kind, actor, other, shell)
        || urgent(actor)
        || other instanceof Mob mob && urgent(mob)) return false;
    var state = a.scene();
    var p = of(other);
    if (state.active() || state.cooldown > 0 || p != null && (p.active() || p.cooldown > 0))
      return false;
    if (shell != null
        && (!shell.isAlive()
            || shell.level() != actor.level()
            || !Objects.equals(anchor(actor), anchor(shell)))) return false;
    // A prop may be reserved by at most one nearby scene, even if it is empty.
    for (var e :
        actor
            .level()
            .getEntities(actor, actor.getBoundingBox().inflate(12), v -> v instanceof SceneActor))
      if (of(e).active() && shell != null && shell.getUUID().equals(of(e).prop)) return false;
    state.kind = kind;
    state.owner = actor.getUUID();
    state.peer = other.getUUID();
    state.prop = shell == null ? null : shell.getUUID();
    state.oldShell = actor instanceof ArticulatedBody c ? c.shellId : null;
    state.approachSide = actor.position().subtract(other.position()).multiply(1, 0, 1).normalize();
    if (state.approachSide.lengthSqr() < .01) state.approachSide = local(other, new Vec3(0, 0, 1));
    state.clock = -1;
    state.approach = state.blocked = 0;
    state.committed = state.detached = false;
    state.bites = 0;
    state.origin = kind == Kind.SHELL_PLAY ? actor.position() : other.position();
    state.yaw = kind == Kind.SHELL_PLAY ? actor.getYRot() : other.getYRot();
    state.shellOffset = shell == null ? Vec3.ZERO : shell.position().subtract(actor.position());
    if (p != null) p.copy(state);
    a.sceneStop();
    if (other instanceof SceneActor b) b.sceneStop();
    suspendTask(actor);
    suspendTask(other);
    state.publish(actor, other);
    return true;
  }

  private static void suspendTask(Entity actor) {
    if (actor instanceof com.taremon.anchorlib.biology.organism.DecisionAgent animal)
      animal.decisionState().brain.suspend((long) animal.ecologicalTime(), "Coordinated scene owns the motor");
  }

  private static void endTask(Entity actor) {
    if (actor instanceof com.taremon.anchorlib.biology.organism.DecisionAgent animal)
      animal.decisionState().brain.abort((long) animal.ecologicalTime(), "Coordinated scene ended; reassess objective");
  }

  private static boolean roles(Kind kind, Mob actor, Entity peer, ShellEntity shell) {
    return switch (kind) {
      case GULL_FEED ->
          actor instanceof FlightBody adult
              && !adult.baby()
              && peer instanceof FlightBody chick
              && chick.baby()
              && (adult.getUUID().equals(chick.mother) || adult.getUUID().equals(chick.father));
      case WHALE_NURSE ->
          actor instanceof ForagingBody calf
              && calf.whale()
              && calf.baby()
              && peer instanceof ForagingBody mom
              && mom.whale()
              && !mom.baby()
              && mom.getUUID().equals(calf.motherId);
      case WHALE_PLAY ->
          actor instanceof ForagingBody calf
              && calf.whale()
              && calf.baby()
              && peer instanceof ForagingBody mom
              && mom.whale()
              && mom.getUUID().equals(calf.motherId);
      case WHALE_TOUCH ->
          actor instanceof ForagingBody a
              && a.whale()
              && peer instanceof ForagingBody b
              && b.whale();
      case HAGFISH_FEED ->
          actor instanceof ForagingBody hag
              && hag.hag()
              && peer instanceof CarcassEntity corpse
              && corpse.edible();
      case HERMIT_CONTEST ->
          actor instanceof ArticulatedBody a
              && a.morph() == ShoreMorph.HERMIT_CRAB
              && peer instanceof ArticulatedBody b
              && b.morph() == ShoreMorph.HERMIT_CRAB
              && shell != null
              && b.getUUID().equals(shell.owner);
      case HERMIT_EXCHANGE ->
          actor instanceof ArticulatedBody c
              && c.morph() == ShoreMorph.HERMIT_CRAB
              && peer == shell
              && shell.owner == null
              && shell.protectsHermit(c);
      case MUREX_DRILL ->
          actor instanceof ArticulatedBody c
              && c.morph() == ShoreMorph.MUREX
              && peer instanceof ArticulatedBody prey
              && prey.morph().bivalve();
      case MANTIS_DEFEND ->
          actor instanceof ArticulatedBody c
              && c.morph() == ShoreMorph.MANTIS_SHRIMP
              && peer instanceof LivingEntity;
      case SHELL_PLAY ->
          actor instanceof ArticulatedBody c
              && c.morph() == ShoreMorph.CHONKY_SHRIMP
              && shell != null
              && (peer == shell
                  || peer instanceof ArticulatedBody occupant
                      && occupant.getUUID().equals(shell.owner));
    };
  }

  private void copy(CoordinatedScene s) {
    kind = s.kind;
    owner = s.owner;
    peer = s.peer;
    prop = s.prop;
    oldShell = s.oldShell;
    clock = s.clock;
    committed = s.committed;
    origin = s.origin;
    yaw = s.yaw;
    shellOffset = s.shellOffset;
    approachSide = s.approachSide;
  }

  public boolean allows(Entity self, Entity other) {
    return active()
        && (other.getUUID().equals(peer)
            || other.getUUID().equals(owner)
            || other.getUUID().equals(prop)
            || other.getUUID().equals(oldShell));
  }

  public static boolean contactAllowed(Entity self, Entity other) {
    var s = of(self);
    if (s != null && s.allows(self, other)) return true;
    var p = of(other);
    return p != null && p.allows(other, self);
  }

  public boolean tick(Mob actor, double dt) {
    if (!(dt > 0) || !(actor.level() instanceof ServerLevel level)) return active();
    cooldown = Math.max(0, cooldown - dt);
    if (!active()) return false;
    var other = level.getEntity(actor.getUUID().equals(owner) ? peer : owner);
    if (!(actor instanceof SceneActor a)
        || other == null
        || !other.isAlive()
        || !Objects.equals(anchor(actor), anchor(other))
        || actor.distanceToSqr(other) > 196
        || urgent(actor)
        || other instanceof Mob m && urgent(m)) {
      end(actor, other);
      return false;
    }
    a.sceneStop();
    if (!actor.getUUID().equals(owner)) {
      var source = of(other);
      if (source == null || !source.active() || !actor.getUUID().equals(source.peer)) {
        end(actor, other);
        return false;
      }
      copy(source);
      a.sceneVisual(source.visual(false, other.getId()));
      return true;
    }
    if (other instanceof SceneActor b) b.sceneStop();
    var shell = prop != null && level.getEntity(prop) instanceof ShellEntity s ? s : null;
    if (prop != null && shell == null) {
      end(actor, other);
      return false;
    }
    if (kind == Kind.HERMIT_EXCHANGE && shell.owner != null && !actor.getUUID().equals(shell.owner)
        || kind == Kind.SHELL_PLAY
            && shell.owner != null
            && !shell.owner.equals(other.getUUID())
            && !shell.owner.equals(actor.getUUID())) {
      end(actor, other);
      return false;
    }
    var goal = goal(actor, other);
    lastGoal = goal;
    var beforeMove = actor.position();
    boolean reached = move(actor, goal, dt);
    if (clock < 0) {
      approach += dt;
      if (reached) {
        clock = 0;
        if (kind != Kind.SHELL_PLAY) {
          origin = other.position();
          yaw = other.getYRot();
        }
      } else if (approach > 400) {
        end(actor, other);
        return false;
      }
    } else {
      if (!reached) {
        if (actor.position().distanceToSqr(beforeMove) > 1e-10) blocked = 0;
        else blocked += dt;
        if (blocked > 30) {
          end(actor, other);
          return false;
        }
      } else {
        blocked = 0;
        clock += dt;
      }
      if (kind == Kind.HERMIT_EXCHANGE
          && clock >= 24
          && !detached
          && actor instanceof ArticulatedBody c) {
        detached = true;
        c.dropShell();
      }
      if (clock >= 24 && clock <= 24 + kind.duration && reached) {
        if (!act(actor, other, shell, dt)) clock = 24 + kind.duration;
      }
      if (clock >= 24 + kind.duration + 20) {
        end(actor, other);
        return false;
      }
    }
    pose(actor, other);
    publish(actor, other);
    return true;
  }

  private static boolean urgent(Mob e) {
    if (e instanceof ArticulatedBody c)
      return c.threatLevel() > .85 || !c.physiologicalActionInterrupt().isEmpty();
    if (e instanceof ForagingBody n) return n.sceneUrgent();
    return e instanceof com.taremon.anchorlib.biology.organism.BiologicalOrganism b
        && b.threatScore() > .85;
  }

  private Vec3 goal(Mob actor, Entity other) {
    if (clock >= 24 + kind.duration && kind != Kind.HERMIT_EXCHANGE && kind != Kind.SHELL_PLAY) {
      var a = actor.getBoundingBox();
      var b = other.getBoundingBox();
      double halfX = (a.getXsize() + b.getXsize()) * .5 + .1,
          halfZ = (a.getZsize() + b.getZsize()) * .5 + .1;
      double radius =
          Math.min(
              Math.abs(approachSide.x) > .01
                  ? halfX / Math.abs(approachSide.x)
                  : Double.POSITIVE_INFINITY,
              Math.abs(approachSide.z) > .01
                  ? halfZ / Math.abs(approachSide.z)
                  : Double.POSITIVE_INFINITY);
      var center = b.getCenter();
      var offset = a.getCenter().subtract(actor.position());
      return new Vec3(
          center.x + approachSide.x * radius - offset.x,
          actor.getY(),
          center.z + approachSide.z * radius - offset.z);
    }
    double p = actionProgress();
    return switch (kind) {
      case SHELL_PLAY -> origin;
      case WHALE_NURSE -> {
        var mom = (ForagingBody) other;
        yield mom.mammaryPoint()
            .subtract(((ForagingBody) actor).mouthPoint().subtract(actor.position()));
      }
      case WHALE_TOUCH ->
          other
              .position()
              .add(local(other, new Vec3((actor.getBbWidth() + other.getBbWidth()) * .42, 0, 0)));
      case WHALE_PLAY -> {
        double a = p * Math.PI * 2;
        var mom = other.getBoundingBox();
        var calf = actor.getBoundingBox();
        double x = (mom.getXsize() + calf.getXsize()) * .5 + .2,
            z = (mom.getZsize() + calf.getZsize()) * .5 + .2;
        yield other
            .position()
            .add(local(other, new Vec3(Math.cos(a) * x, Math.sin(a) * .25, Math.sin(a) * z)));
      }
      case GULL_FEED -> {
        var adult = (FlightBody) actor;
        var chick = (FlightBody) other;
        yield chick.sceneBeak().subtract(adult.sceneBeak().subtract(actor.position()));
      }
      case HERMIT_EXCHANGE -> {
        if (committed) yield actor.position();
        double f = clock < 24 ? 0 : Math.min(1, p * 1.45);
        Vec3 base = origin.add(approachSide.scale(.65));
        yield base.lerp(other.position(), f);
      }
      case MUREX_DRILL -> ((ArticulatedBody) actor).sceneDrillGoal((ArticulatedBody) other);
      case HAGFISH_FEED -> {
        var point = closest(other.getBoundingBox(), ((ForagingBody) actor).mouthPoint());
        yield point.subtract(((ForagingBody) actor).mouthPoint().subtract(actor.position()));
      }
      default -> {
        double radius = (actor.getBbWidth() + other.getBbWidth()) * .45;
        yield other.position().add(approachSide.scale(radius));
      }
    };
  }

  private static Vec3 closest(net.minecraft.world.phys.AABB b, Vec3 p) {
    return new Vec3(
        Math.max(b.minX, Math.min(b.maxX, p.x)),
        Math.max(b.minY, Math.min(b.maxY, p.y)),
        Math.max(b.minZ, Math.min(b.maxZ, p.z)));
  }

  private static Vec3 local(Entity e, Vec3 offset) {
    return ColonialHost.toWorld(offset, Vec3.ZERO, e.getYRot());
  }

  private boolean move(Mob actor, Vec3 goal, double dt) {
    if (!Double.isFinite(goal.x + goal.y + goal.z)
        || !actor.level().hasChunkAt(net.minecraft.core.BlockPos.containing(goal))) return false;
    Vec3 d = goal.subtract(actor.position());
    double distance = d.length();
    if (distance < .035) {
      actor.setDeltaMovement(Vec3.ZERO);
      return true;
    }
    Vec3 step = d.scale(Math.min(1, .035 * Math.min(4, dt) / distance));
    if (!OrganismObstacles.clear(actor, step)) return false;
    if (actor.level() instanceof ServerLevel level) {
      var a = EcosystemData.get(level).anchors.get(anchor(actor));
      var box = actor.getBoundingBox().move(step);
      if (a == null
          || !a.contains(box.minX, box.minY, box.minZ)
          || !a.contains(box.maxX, box.maxY, box.maxZ)) return false;
    }
    actor.move(MoverType.SELF, step);
    actor.setDeltaMovement(Vec3.ZERO);
    return actor.position().distanceToSqr(goal) < .035 * .035;
  }

  private boolean act(Mob actor, Entity other, ShellEntity shell, double dt) {
    double p = actionProgress();
    switch (kind) {
      case GULL_FEED -> {
        if (!committed && p >= .2) {
          committed = true;
          return ((FlightBody) actor).sceneDeliver((FlightBody) other);
        }
      }
      case WHALE_NURSE -> {
        return ((ForagingBody) other).nurse((ForagingBody) actor, dt) > 0;
      }
      case WHALE_TOUCH, WHALE_PLAY -> {
        if (other instanceof com.taremon.anchorlib.biology.organism.BiologicalOrganism b)
          PsychologyAwareness.social(
              (com.taremon.anchorlib.biology.organism.BiologicalOrganism) actor, b);
      }
      case HERMIT_EXCHANGE -> {
        if (!committed && p >= .7) {
          committed = true;
          shell.attach((ArticulatedBody) actor);
          if (!actor.getUUID().equals(shell.owner)) return false;
          ((ArticulatedBody) actor).wellbeingEvent(8);
        }
      }
      case HERMIT_CONTEST -> {
        if (!committed && p >= .7) {
          committed = true;
          var c = (ArticulatedBody) actor;
          var victim = (ArticulatedBody) other;
          if (c.bodyMass() > victim.bodyMass() * 1.1
              && c.energyScore() > .3
              && shell.protectsHermit(c)) {
            shell.attach(c);
            victim.sceneLostShell();
          } else victim.wellbeingEvent(2);
        }
      }
      case HAGFISH_FEED -> {
        int bite = (int) ((clock - 24) / 30);
        if (bite > bites) {
          bites = bite;
          double paid = ((CarcassEntity) other).consume(.04);
          ((ForagingBody) actor).sceneEat(paid);
          if (!(paid > 0)) return false;
        }
      }
      case MUREX_DRILL -> {
        return ((ArticulatedBody) actor).sceneDrill((ArticulatedBody) other, dt);
      }
      case MANTIS_DEFEND -> {
        if (!committed && p >= .45) {
          committed = true;
          ((ArticulatedBody) actor).sceneMantisStrike(other);
        }
      }
      case SHELL_PLAY -> {
        if (!((ArticulatedBody) actor).sceneManipulate(shell, other, p, shellOffset, yaw))
          return false;
      }
    }
    return true;
  }

  private void pose(Mob actor, Entity other) {
    String clip =
        switch (kind) {
          case GULL_FEED -> "feed_chick";
          case WHALE_NURSE -> "nurse";
          case WHALE_TOUCH, WHALE_PLAY -> "mother_calf";
          case SHELL_PLAY -> "shell_play";
          case HAGFISH_FEED -> "knot";
          case HERMIT_CONTEST -> "shell_snatch";
          case HERMIT_EXCHANGE -> "shell_exchange";
          case MUREX_DRILL -> "drill";
          case MANTIS_DEFEND -> "attack";
        };
    ((SceneActor) actor).scenePose(clip, phase().name());
    if (other instanceof SceneActor b)
      b.scenePose(
          kind == Kind.GULL_FEED
              ? "chick_receive"
              : kind == Kind.WHALE_NURSE
                  ? "mother_calf"
                  : kind == Kind.MUREX_DRILL || kind == Kind.SHELL_PLAY ? "retract" : clip,
          phase().name());
    // Softly align bodies; the shared frame is fixed while in contact.
    float target =
        kind == Kind.SHELL_PLAY
            ? yaw
            : kind == Kind.WHALE_NURSE || kind == Kind.WHALE_TOUCH || kind == Kind.WHALE_PLAY
                ? other.getYRot()
                : kind == Kind.GULL_FEED
                    ? other.getYRot() + 180
                    : (float) Math.toDegrees(Math.atan2(approachSide.x, -approachSide.z));
    actor.setYRot(
        actor.getYRot() + net.minecraft.util.Mth.wrapDegrees(target - actor.getYRot()) * .25f);
    actor.yBodyRot = actor.getYRot();
  }

  private CompoundTag visual(boolean leader, int target) {
    var t = new CompoundTag();
    t.putDouble("ShellX", shellOffset.x);
    t.putDouble("ShellY", shellOffset.y);
    t.putDouble("ShellZ", shellOffset.z);
    t.putFloat("Yaw", yaw);
    t.putString("Kind", kind.name());
    t.putFloat("Clock", (float) clock);
    t.putFloat("Progress", (float) actionProgress());
    t.putBoolean("Leader", leader);
    t.putInt("Peer", target);
    t.putBoolean("Committed", committed);
    return t;
  }

  private void publish(Mob actor, Entity other) {
    ((SceneActor) actor).sceneVisual(visual(true, other.getId()));
    if (other instanceof SceneActor b) {
      b.scene().copy(this);
      b.sceneVisual(visual(false, actor.getId()));
    }
  }

  private void end(Mob actor, Entity other) {
    // A dropped old shell remains a real empty shell; a completed transfer is never reversed.
    cooldown = 120;
    kind = null;
    endTask(actor);
    if (actor instanceof SceneActor a) {
      a.sceneVisual(new CompoundTag());
      a.sceneFinished();
    }
    if (other instanceof SceneActor b
        && Objects.equals(owner, b.scene().owner)
        && (Objects.equals(peer, b.scene().peer))) {
      b.scene().kind = null;
      b.scene().cooldown = 120;
      endTask(other);
      b.sceneVisual(new CompoundTag());
      b.sceneFinished();
    }
  }

  /**
   * Save cooldown and committed event evidence, but cancel choreography on reload. This
   * deliberately avoids resuming against unloaded participants or replaying a payment.
   */
  public void save(CompoundTag tag) {
    var t = new CompoundTag();
    t.putDouble("Cooldown", cooldown);
    t.putBoolean("Interrupted", active());
    t.putBoolean("Committed", committed);
    tag.put("CoordinatedScene", t);
  }

  public void load(CompoundTag tag) {
    var t = tag.getCompound("CoordinatedScene");
    kind = null;
    cooldown =
        Math.max(
            t.getBoolean("Interrupted") ? 120 : 0, CellResources.safe(t.getDouble("Cooldown")));
    committed = t.getBoolean("Committed");
  }
}
