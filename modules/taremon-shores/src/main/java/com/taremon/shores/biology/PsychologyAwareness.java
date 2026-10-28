package com.taremon.shores.biology;

import com.taremon.shores.ecology.CnidarianMorph;
import com.taremon.anchorlib.biology.extension.BiologyExtensions;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.MetabolicBody;

/** Only existing local sensor results and real contact are used. No knowledge of unseen resources. */
public final class PsychologyAwareness {
  private PsychologyAwareness() {}

  public record PerceivedThreat(Entity animal, double fear) {}

  public record Alarm(Entity animal, double fear, java.util.List<PerceivedThreat> threats) {
    public Alarm { threats = java.util.List.copyOf(threats); }
    public Alarm(Entity animal, double fear) { this(animal, fear, java.util.List.of()); }
  }

  public static double visualSize(Entity e) {
    var b = e.getBoundingBox();
    double size = Math.max(b.getXsize(), Math.max(b.getYsize(), b.getZsize()));
    if (e instanceof ArticulatedBody c && c.shell() != null) {
      var shell = c.shell().getBoundingBox();
      size =
          Math.max(size, Math.max(shell.getXsize(), Math.max(shell.getYsize(), shell.getZsize())));
    }
    return Math.max(1.0 / 16, size);
  }

  public static boolean seesPoint(Entity e, Vec3 point) {
    if (e instanceof Mob m) return AnimalPerception.seesPoint(m, point, 8);
    return AnimalPerception.inCone(e.getViewVector(1), point.subtract(e.getEyePosition()), 8)
        && e.level()
                .clip(
                    new ClipContext(
                        e.getEyePosition(),
                        point,
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        e))
                .getType()
            == HitResult.Type.MISS;
  }

  public static boolean visible(Entity e, Entity other) {
    return e instanceof Mob m
        ? AnimalPerception.sees(m, other, 8)
        : other.isAlive() && seesPoint(e, other.getEyePosition());
  }

  public static Alarm observe(Entity e, BiologicalOrganism b, Iterable<? extends Entity> local) {
    long now = (long) b.ecologicalTime();
    Entity danger = null;
    double fear = 0;
    var threats = new java.util.ArrayList<PerceivedThreat>();
    var contexts = new java.util.LinkedHashSet<String>();
    for (var other : local) {
      if (other == e || !visible(e, other)) continue;
      if (other instanceof ModularBody cn
          && cn.morph() == CnidarianMorph.ANEMONE
          && cn.lifeMode() == ModularFeeding.LifeMode.POLYP) contexts.add("ANEMONES");
      if (other instanceof PorousBody) contexts.add("SPONGES");
      if (OpalPrey.matches(other)) contexts.add("TINY_PREY");
      String id = other.getUUID().toString();
      for (var cue : entityCues(other))
        BiologyExtensions.cuePlace(
            b.ecologicalId(),
            new BiologyExtensions.CuePlace(
                cue, id, other.getX(), other.getY(), other.getZ(), now, 1));
      if (!(other instanceof BiologicalOrganism)) continue;
      double ratio = visualSize(other) / visualSize(e),
          baseline = parent(other, e) ? 0 : Math.min(.55, Math.max(0, (ratio - 1.15) * .22));
      // Parental size alone is not danger; learned fear of an actual harmful parent still applies.
      if (other instanceof MetabolicBody luminous
          && luminous.defensiveGlow()
          && other.distanceToSqr(e) < 16
          && b.morph() != luminous.morph()) baseline = Math.max(baseline, .8);
      double f = BiologyExtensions.fear(b.ecologicalId(), id, baseline, now);
      if (f > .08 && threats.size() < com.taremon.anchorlib.ai.DecisionBudget.MAX_SENSOR_ENTITIES)
        threats.add(new PerceivedThreat(other, f));
      boolean hit =
          e instanceof LivingEntity l
              && l.getLastHurtByMob() == other
              && l.tickCount - l.getLastHurtByMobTimestamp() < 40;
      if (!hit)
        BiologyExtensions.event(
            b.ecologicalId(), new BiologyExtensions.Event("SAFE_ENCOUNTER", id, 1, now));
      if (f > fear) {
        fear = f;
        danger = other;
      }
    }
    if (e.level() instanceof net.minecraft.server.level.ServerLevel l) {
      var a = com.taremon.shores.ecology.EcosystemData.get(l).anchors.get(b.anchorId());
      if (a != null
          && a.grid(l.dimension().location().toString())
              .containsWorld(e.getX(), e.getY(), e.getZ())) {
        long cell =
            a.grid(l.dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
        int count = 0;
        for (var colony : a.biology.at(cell)) {
          if (count++ >= 4) break;
          var normal = net.minecraft.core.Direction.from3DDataValue(colony.face);
          var at =
              new Vec3(
                  a.pos.getX() + colony.x + normal.getStepX() * .35,
                  a.pos.getY() + colony.y + normal.getStepY() * .35,
                  a.pos.getZ() + colony.z + normal.getStepZ() * .35);
          if (colony.health <= 0 || !seesPoint(e, at)) continue;
          String cue = colony.kind == SessileOrganism.Kind.CORAL ? "CORAL" : "MACROALGAE";
          contexts.add(cue);
          BiologyExtensions.cuePlace(
              b.ecologicalId(),
              new BiologyExtensions.CuePlace(cue, colony.id.toString(), at.x, at.y, at.z, now, 1));
        }
      }
    }
    BiologyExtensions.learningContext(
        b.ecologicalId(), String.join("+", contexts.stream().limit(2).toList()), now);
    return new Alarm(danger, fear, threats);
  }

  private static java.util.List<String> entityCues(Entity e) {
    var cues = new java.util.ArrayList<String>();
    if (e instanceof ModularBody c
        && c.morph() == CnidarianMorph.ANEMONE
        && c.lifeMode() == ModularFeeding.LifeMode.POLYP) cues.add("ANEMONES");
    if (e instanceof PorousBody) cues.add("SPONGES");
    if (OpalPrey.matches(e)) cues.add("TINY_PREY");
    if (e instanceof ShellEntity shell && shell.owner == null) cues.add("SHELLS");
    return cues;
  }

  public static double routeBias(BiologicalOrganism b, Vec3 at) {
    return BiologyExtensions.routeBias(
        b.ecologicalId(), at.x, at.y, at.z, (long) b.ecologicalTime());
  }

  public static void reproduction(BiologicalOrganism b, String action) {
    BiologyExtensions.event(
        b.ecologicalId(),
        new BiologyExtensions.Event("REPRODUCTIVE_SUCCESS", action, 1, (long) b.ecologicalTime()));
  }

  public static void attacked(Entity e, Entity source) {
    if (e instanceof BiologicalOrganism b && source != null)
      BiologyExtensions.event(
          b.ecologicalId(),
          new BiologyExtensions.Event(
              "ENCOUNTER_DANGER", source.getUUID().toString(), 1, (long) b.ecologicalTime()));
  }

  private static boolean parent(Entity adult, Entity child) {
    var id = adult.getUUID();
    return child instanceof ArticulatedBody c && (id.equals(c.motherId) || id.equals(c.fatherId))
        || child instanceof MetabolicBody n && (id.equals(n.motherId) || id.equals(n.fatherId))
        || child instanceof FlightBody g && (id.equals(g.mother) || id.equals(g.father))
        || child instanceof ModularBody c
            && (id.equals(c.cycle.mother) || id.equals(c.cycle.father));
  }

  public static void social(BiologicalOrganism a, BiologicalOrganism b) {
    if (!(a instanceof Entity ea)
        || !(b instanceof Entity eb)
        || !java.util.Objects.equals(a.anchorId(), b.anchorId())
        || ea.distanceToSqr(eb) > 4
            && !ea.getBoundingBox().inflate(.2).intersects(eb.getBoundingBox())
        || !visible(ea, eb)) return;
    boolean care =
        b.lifeHistoryState().stage()
                == com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory.AgeStage.BABY
            && parent(ea, eb);
    BiologyExtensions.social(
        a.ecologicalId(),
        (long) a.ecologicalTime(),
        b.ecologicalId(),
        (long) b.ecologicalTime(),
        care);
  }

  public static void place(BiologicalOrganism b, long cell, double score, double food, Vec3 at) {
    if (!Double.isFinite(score) || score < 0) return;
    BiologyExtensions.place(
        b.ecologicalId(),
        new BiologyExtensions.PlaceKnowledge(
            b.morph().id(),
            cell,
            at.x,
            at.y,
            at.z,
            score,
            Math.max(0, food),
            (long) b.ecologicalTime(),
            1));
  }

  public static java.util.List<BiologyExtensions.PlaceKnowledge> hints(BiologicalOrganism b) {
    return BiologyExtensions.places(b.ecologicalId(), b.morph().id(), (long) b.ecologicalTime())
        .stream()
        .filter(p -> HabitatSeeking.better(b.biologicalSnapshot().habitat(), p.score()))
        .toList();
  }

  public static boolean flowAvailable(Entity e, BiologicalOrganism b) {
    if (!OrganismPhysics.inWater(e)
        || OrganismPhysics.supported(e)
        || b.currentLocomotionMode()
            != com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC
        || !(e.level() instanceof net.minecraft.server.level.ServerLevel l)) return false;
    var a = com.taremon.shores.ecology.EcosystemData.get(l).anchors.get(b.anchorId());
    return a != null
        && !a.paused()
        && com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
                    e, a.environment(l), b.currentLocomotionMode())
                .strength()
            > 0;
  }

  public static String action(Entity e, BiologicalOrganism b) {
    String a = b.decisionState().commitment.action();
    if (flowAvailable(e, b)
        && e.getDeltaMovement().lengthSqr() > .000001
        && !b.movementDiagnostics().get("routeActive").getAsBoolean()) return "DRIFT";
    return a;
  }
}
