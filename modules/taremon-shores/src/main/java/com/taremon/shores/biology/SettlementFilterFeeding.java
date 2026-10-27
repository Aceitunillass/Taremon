package com.taremon.shores.biology;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.anchorlib.biology.reproduction.BirthBudget;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;
import java.util.*;

/** Barnacle capabilities on the existing CNIDARIAN PLANULA/POLYP + BABY/ADULT cycle. */
public final class SettlementFilterFeeding {
  public static final double SALT_PER_FOOD = .0003;

  private SettlementFilterFeeding() {}

  public static void tick(
      ModularFeeding c, ModularBody e, ServerLevel l, EcosystemData.Anchor a, double dt) {
    long key = a.grid(l.dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    var in = a.spatial(l).request(key);
    var food = a.biology.cached(key);
    if (in == null || !in.loaded || in.dirty || food == null || !food.known) return;
    boolean larva = c.mode == ModularFeeding.LifeMode.PLANULA,
        wet = l.getFluidState(e.blockPosition()).is(net.minecraft.tags.FluidTags.WATER),
        supported = larva || supported(e, l),
        exposed = wet && exposed(e, l);
    var env = a.environment(l);
    var f = env.cell(key);
    var depth = env.habitatDepth(key, false);
    double available = food.phyto * .8 + food.detritus * .2;
    var h =
        CnidarianHabitat.evaluate(
            CnidarianMorph.BARNACLE_COLONY,
            larva,
            new CnidarianHabitat.Inputs(
                f.temperature().available() && depth.available(),
                f.temperature().value(),
                f.moisture().value(),
                food.oxygen,
                food.salinity,
                depth.value(),
                .5,
                available,
                supported ? 1 : 0,
                a.environment(l).cachedWaterDepthMetres(key).available()
                    ? a.environment(l).cachedWaterDepthMetres(key).value()
                    : Double.NaN),
            e.genetics.profile());
    c.habitat.update(h, l.getGameTime(), 20);
    PsychologyAwareness.place(e, key, h.score(), available, e.position());
    c.localOxygen = food.oxygen;
    c.localZoo = 0;
    c.supportValid = supported;
    c.threat = Math.max(0, c.threat - dt * .001);
    var physiology = AnimalPhysiology.SESSILE;
    double day = AnimalPhysiology.day(a),
        hypoxia =
            AnimalPhysiology.deficit(
                physiology, food.oxygen, e.genetics.profile().oxygenTolerance());
    c.metabolism.respire(
        food,
        larva ? .02 : Math.max(.06, c.colony.nodes.size() * .035),
        dt
            / e.genetics.profile().metabolism()
            * AnimalPhysiology.maintenance(physiology, c.hunger, c.retracted, hypoxia));
    c.hunger =
        CellResources.clamp(
            c.hunger
                + AnimalPhysiology.hunger(physiology, dt, day, e.genetics.profile().metabolism()));
    double severity = !wet || AnimalPhysiology.depleted(c.metabolism.reserve) ? 1 : hypoxia;
    c.stress = AnimalPhysiology.exposure(c.stress, dt, severity);
    if (c.stress > day * physiology.anoxiaGraceDays() * e.genetics.profile().resilience())
      c.condition =
          Math.max(
              0,
              c.condition
                  - dt / (day * physiology.depletedDays() * e.genetics.profile().resilience()));
    if (larva && e.ecologicalAge() >= 5600) {
      e.planulaExpired = true;
      e.discard();
      return;
    }
    if (c.condition <= 0 || e.ecologicalAge() > 1120000 * e.genetics.profile().longevity()) {
      e.biologicalDeath();
      return;
    }
    if (!larva) {
      e.life.advance(
          dt,
          e.ecologicalAge(),
          c.hunger,
          c.energy,
          c.condition,
          c.threat,
          e.genetics.profile(),
          16800,
          () -> true);
      growPaid(c, dt * e.genetics.profile().maturation());
    }
    if (c.reproduction.fertilized) c.reproduction.gestation += dt;
    var options = new ArrayList<NormalizedUtility.Candidate>();
    add(
        options,
        "RETRACT",
        Genome17.Primary.SAFETY,
        1,
        Math.max(c.threat, !exposed ? 1 : hypoxia),
        .001,
        !c.retracted,
        c.threat >= .7 || !exposed);
    add(
        options,
        "EMERGE",
        Genome17.Primary.ENVIRONMENT,
        .8,
        .85,
        .002,
        c.retracted && exposed && c.threat < .3,
        false);
    add(
        options,
        "FEED",
        Genome17.Primary.RESOURCE,
        1,
        NeedCurves.feed(c.hunger),
        .008,
        exposed && supported && !c.retracted && available > 0,
        false);
    add(options, "REST", Genome17.Primary.ENERGY, 1, NeedCurves.rest(c.energy), 0, true, false);
    var site = larva ? settlement(e, l, a) : null;
    add(options, "SETTLEMENT", Genome17.Primary.ENVIRONMENT, 1, 1, .01, site != null, false);
    add(options, "DRIFT", Genome17.Primary.ENVIRONMENT, .8, .8, .01, larva && site == null, false);
    var bud = !larva && e.life.stage() == AnimalLifeHistory.AgeStage.ADULT ? bud(e, l, a) : null;
    add(
        options,
        "BUD",
        Genome17.Primary.REPRODUCTION,
        .9,
        NeedCurves.reproduction(c.hunger, c.energy, c.happiness, h.score()),
        .02,
        bud != null && c.metabolism.reserve >= .03,
        false);
    var mate = !larva ? mate(e, l) : null;
    add(
        options,
        "BROADCAST_SPAWN",
        Genome17.Primary.REPRODUCTION,
        1,
        NeedCurves.reproduction(c.hunger, c.energy, c.happiness, h.score())
            * NeedCurves.reproductiveDampening(c.hunger, c.energy, c.threat, c.condition),
        .02,
        mate != null && !c.reproduction.fertilized && c.metabolism.reserve >= .08,
        false);
    add(
        options,
        "RELEASE_LARVAE",
        Genome17.Primary.REPRODUCTION,
        1,
        .98,
        .01,
        c.reproduction.fertilized && c.reproduction.gestation >= 1600,
        false);
    c.decision = c.intentRegistry.decide(e, options);
    c.intentRegistry.execute(
        e,
        c.decision,
        candidate -> candidate.allowed() ? "READY" : "DISALLOWED",
        candidate -> true);
    AnimalBehavior.pulse(
        e, e, c.movementTarget, .25,
        () -> {
          c.decisionStatus = "ACTION_SELECTED";
          var action = c.decisions.commitment.action();
          if (!action.equals("REST")) c.energy = CellResources.clamp(c.energy - dt * .00002);
          switch (action) {
            case "RETRACT" -> c.retracted = true;
            case "EMERGE" -> c.retracted = false;
            case "REST" -> {
              c.retracted = true;
              c.energy = CellResources.clamp(c.energy + dt * .00035 * (1 - hypoxia));
            }
            case "FEED" -> e.life.ingest(filter(c, food, dt, a.oceanEnabled()));
            case "SETTLEMENT" -> {
              if (site != null) site.run();
            }
            case "DRIFT" -> {
              if (c.movementTarget == null || c.movementTarget.distanceToSqr(e.position()) < .04) {
                double angle = e.getUUID().hashCode() + e.ecologicalAge() * .001;
                c.movementTarget = e.position().add(Math.cos(angle), .15, Math.sin(angle));
              }
            }
            case "BUD" -> {
              if (bud != null && !larva && c.metabolism.reserve >= .03) {
                // The closure was discovered during proposal collection. Its socket,
                // support or clearance may have changed before the motor is pulsed.
                // Revalidate the bounded physical opportunity before paying biomass.
                var viableBud = bud(e, l, a);
                if (viableBud != null) {
                  viableBud.run();
                  c.metabolism.reserve -= .03;
                  c.body += .03;
                  e.refreshVisualState();
                }
              }
            }
            case "BROADCAST_SPAWN" -> {
              if (mate != null && !larva && !c.reproduction.fertilized
                  && c.metabolism.reserve >= .08 && eligibleMate(e, mate)) {
                // A donor is not authoritative merely because it existed at choice
                // time; preserve its exact identity and current mating eligibility.
                c.metabolism.reserve -= .08;
                c.reproduction.reservedMass = .08;
                c.reproduction.fertilize(mate.genetics.genome(), mate.getUUID(), false);
                e.reproductiveEmission();
                e.record("CROSS_FERTILIZATION existing internal incubation");
                PsychologyAwareness.reproduction(e, "BROADCAST_SPAWN");
              }
            }
            case "RELEASE_LARVAE" -> release(e, l, a);
            default -> {}
          }
          if (!larva) c.movementTarget = null;
        },
        why -> {
          c.movementTarget = null;
          c.decisions.accept(null, e.ecologicalAge());
          c.decisionStatus = "ROUTE_BLOCKED";
        });
  }

  /** Native module maturation is funded by organic reserve; starvation never creates visible tissue. */
  public static void growPaid(ModularFeeding c, double dt) {
    if (!(dt > 0)) return;
    for (int i = 0; i < c.colony.nodes.size(); i++) {
      var n = c.colony.nodes.get(i);
      double progress =
          Math.min(
              Math.max(0, 1 - n.maturity()),
              Math.min(dt / 5600, Math.max(0, c.metabolism.reserve) / .06));
      if (progress <= 0) continue;
      double paid = progress * .06;
      c.metabolism.reserve -= paid;
      c.body += paid;
      c.colony.nodes.set(
          i,
          new CnidarianColonyShape.PolypNode(
              n.dx16(), n.dy16(), n.dz16(), n.yawQuarter(), n.maturity() + progress));
    }
  }

  public static double filter(ModularFeeding c, CellResources food, double dt, boolean ocean) {
    if (!(dt > 0) || c.retracted || !food.aquatic || !food.oxygenKnown || food.oxygen <= .025)
      return 0;
    double demand =
        dt
            * .0006
            * Math.min(c.colony.nodes.size(), Math.max(0, c.body / .06))
            * (.2 + .8 * c.hunger);
    double phyto = food.consume(CellResources.Resource.PHYTOPLANKTON, demand * .8),
        detritus = food.consume(CellResources.Resource.DETRITUS, demand * .2);
    double remaining = Math.max(0, demand - phyto - detritus);
    double extra = food.consume(CellResources.Resource.PHYTOPLANKTON, remaining);
    phyto += extra;
    detritus += food.consume(CellResources.Resource.DETRITUS, Math.max(0, remaining - extra));
    double paid = phyto + detritus;
    if (paid <= 0) return 0;
    double salt = ocean ? food.hydrology.queueBiogenicSalt(food.salinity, paid * SALT_PER_FOOD) : 0;
    double retained = phyto * .8 + detritus * .45;
    c.metabolism.ingest(food, paid - salt, retained / (paid - salt));
    c.filteredFood += paid;
    c.emittedSalt += salt;
    c.hunger = CellResources.clamp(c.hunger - paid * 4);
    return paid;
  }

  private static void add(
      List<NormalizedUtility.Candidate> c,
      String s,
      Genome17.Primary need,
      double benefit,
      double urgency,
      double cost,
      boolean okay,
      boolean interrupt) {
    c.add(
        new NormalizedUtility.Candidate(
                s,
                "",
                need,
                benefit,
                urgency,
                cost,
                0,
                0,
                0,
                0,
                okay,
                okay ? "" : "physical condition unavailable")
            .interrupt(interrupt));
  }

  public static AABB bounds(Vec3 at, int face, CnidarianColonyShape.PolypNode n) {
    var points = new ArrayList<Vec3>();
    for (double x : new double[] {-.18, .18})
      for (double y : new double[] {.002, .65})
        for (double z : new double[] {-.18, .18})
          points.add(
              ModularBody.rotatePoint(
                      face, x + n.dx16() / 16., y + n.dy16() / 16., z + n.dz16() / 16.)
                  .add(at));
    return new AABB(
        points.stream().mapToDouble(p -> p.x).min().orElse(0),
        points.stream().mapToDouble(p -> p.y).min().orElse(0),
        points.stream().mapToDouble(p -> p.z).min().orElse(0),
        points.stream().mapToDouble(p -> p.x).max().orElse(0),
        points.stream().mapToDouble(p -> p.y).max().orElse(0),
        points.stream().mapToDouble(p -> p.z).max().orElse(0));
  }

  private static boolean supported(ModularBody e, ServerLevel l) {
    return e.cycle.skinHost != null
        ? l.getEntity(e.cycle.skinHost) instanceof ColonialHost
        : e.hosted()
            ? CnidarianShellGrowth.host(e, l) != null
            : OrganismPhysics.attachmentValid(e, e.attachment());
  }

  public static boolean exposed(ModularBody e, ServerLevel l) {
    if (e.cycle.skinHost == null) return true;
    var host = l.getEntity(e.cycle.skinHost);
    if (!(host instanceof ColonialHost h) || e.cycle.skinSockets.isEmpty()) return false;
    var s = h.socket(e.cycle.skinSockets.getFirst());
    return s != null && h.colonyExposed(s);
  }

  public static boolean follow(ModularBody e, ServerLevel l) {
    if (e.cycle.skinHost == null) return false;
    var host = l.getEntity(e.cycle.skinHost);
    if (host == null) return true;
    if (!(host instanceof ColonialHost h)
        || !SkinColonies.valid(host)
        || e.cycle.skinSockets.isEmpty()) {
      detach(e);
      return true;
    }
    var s = h.socket(e.cycle.skinSockets.getFirst());
    if (s == null) {
      detach(e);
      return true;
    }
    e.setPos(ColonialHost.toWorld(h.colonyLocalPoint(s), host.position(), host.getYRot()));
    e.setYRot(host.getYRot());
    e.setDeltaMovement(Vec3.ZERO);
    return true;
  }

  public static void detach(ModularBody e) {
    e.cycle.skinHost = null;
    e.cycle.skinSockets.clear();
    e.supportFace(Direction.UP.ordinal());
    e.attachment().detach();
    e.cycle.supportValid = false;
    e.refreshVisualState();
  }

  private static boolean occupied(ServerLevel l, Entity host, String id, ModularBody self) {
    if (SkinColonies.occupied(l, host, id, self)) return true;
    if (host instanceof com.taremon.shores.reef.ReefEchinodermEntity reef
        && reef.occupied(id, self)) return true;
    return l.getEntitiesOfClass(ModularBody.class, host.getBoundingBox().inflate(1)).stream()
        .anyMatch(
            e ->
                e != self
                    && host.getUUID().equals(e.cycle.skinHost)
                    && e.cycle.skinSockets.contains(id));
  }

  public static Runnable settlement(ModularBody e, ServerLevel l, EcosystemData.Anchor a) {
    int checked = 0;
    for (var host :
        l.getEntities(
            e,
            e.getBoundingBox().inflate(2),
            v -> v instanceof ColonialHost h && !h.colonySockets().isEmpty())) {
      if (checked++ >= 8) break;
      var h = (ColonialHost) host;
      for (var s : h.colonySockets()) {
        var p = ColonialHost.toWorld(h.colonyLocalPoint(s), host.position(), host.getYRot());
        if (!h.colonyExposed(s)
            || occupied(l, host, s.id(), e)
            || !l.getFluidState(BlockPos.containing(p)).is(net.minecraft.tags.FluidTags.WATER))
          continue;
        if (p.distanceToSqr(e.position()) > .04) {
          if (PsychologyAwareness.seesPoint(e, p)) e.cycle.movementTarget = p;
          continue;
        }
        return () -> {
          e.cycle.skinHost = host.getUUID();
          e.cycle.skinSockets.add(s.id());
          e.attachment().attach(host.getUUID(), s.point().x, s.point().y, s.point().z);
          e.cycle.mode = ModularFeeding.LifeMode.POLYP;
          e.cycle.committed = true;
          follow(e, l);
          e.refreshVisualState();
          e.record("BARNACLE_SKIN_SETTLEMENT " + s.id());
        };
      }
    }
    for (var shell : l.getEntitiesOfClass(ShellEntity.class, e.getBoundingBox().inflate(2))) {
      var s = CnidarianShellGrowth.first(l, shell, e);
      if (s != null) return () -> CnidarianShellGrowth.attach(e, l, shell, s);
    }
    long key = a.grid(l.dimension().location().toString()).cellAt(e.getX(), e.getY(), e.getZ());
    var in = a.spatial(l).cached(key);
    if (in == null) return null;
    checked = 0;
    for (var support : in.supports) {
      if (checked++ >= 24) break;
      var face = Direction.from3DDataValue(support.face());
      var at =
          new Vec3(
                  a.pos.getX() + support.x(),
                  a.pos.getY() + support.y(),
                  a.pos.getZ() + support.z())
              .add(face.getStepX() * .002, face.getStepY() * .002, face.getStepZ() * .002);
      if (CnidarianHabitat.support(
              CnidarianMorph.BARNACLE_COLONY,
              com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(
                  l.getBlockState(BlockPos.of(support.block()))))
          <= 0) continue;
      if (at.distanceToSqr(e.position()) > .04) {
        if (PsychologyAwareness.seesPoint(e, at)) e.cycle.movementTarget = at;
        continue;
      }
      var box = bounds(at, support.face(), e.cycle.colony.nodes.getFirst());
      if (!l.noCollision(e, box) || !SessileClearance.free(l, a, box, e.getUUID())) continue;
      return () -> {
        e.setPos(at);
        e.supportFace(support.face());
        e.attachment().substrate(support.block());
        e.cycle.mode = ModularFeeding.LifeMode.POLYP;
        e.cycle.committed = true;
        e.refreshVisualState();
      };
    }
    return null;
  }

  private static Runnable bud(ModularBody e, ServerLevel l, EcosystemData.Anchor a) {
    var c = e.cycle;
    if (c.colony.nodes.size() >= 12 || c.colony.nodes.stream().anyMatch(n -> n.maturity() < 1))
      return null;
    if (c.skinHost != null && l.getEntity(c.skinHost) instanceof ColonialHost h) {
      var host = l.getEntity(c.skinHost);
      for (var s : h.colonySockets())
        if (!c.skinSockets.contains(s.id()) && !occupied(l, host, s.id(), e) && h.colonyExposed(s))
          return () -> {
            c.skinSockets.add(s.id());
            c.colony.nodes.add(new CnidarianColonyShape.PolypNode(0, 0, 0, 0, 0));
          };
      return null;
    }
    if (e.hosted()) {
      var shell = CnidarianShellGrowth.host(e, l);
      if (shell == null) return null;
      for (var s : ShellCnidarianSurface.exposed(shell)) {
        if (s.normal().y < .7
            || c.colony.shellPolyps.contains(s.socket())
            || c.colony.shellPolyps.stream()
                .anyMatch(
                    id -> {
                      var old = ShellCnidarianSurface.get(shell.kind(), id);
                      return old != null && !ShellCnidarianSurface.spaced(old, s, .38);
                    })) continue;
        return () -> {
          c.colony.shellPolyps.add(s.socket());
          c.colony.nodes.add(new CnidarianColonyShape.PolypNode(0, 0, 0, 0, 0));
        };
      }
      return null;
    }
    for (var node :
        BarnacleGrowth.candidates(c.colony.nodes, e.getUUID().getLeastSignificantBits())) {
      var box = bounds(e.position(), e.supportFace(), node);
      var floor =
          BlockPos.containing(
              e.localPoint(node.dx16() / 16., node.dy16() / 16. - .01, node.dz16() / 16.)
                  .add(e.position()));
      if (!a.contains(box.minX, box.minY, box.minZ)
          || !a.contains(box.maxX, box.maxY, box.maxZ)
          || c.colony.nodes.stream()
              .anyMatch(n -> bounds(e.position(), e.supportFace(), n).intersects(box))
          || !l.hasChunkAt(floor)
          || CnidarianHabitat.support(
                  e.morph(),
                  com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(
                      l.getBlockState(floor)))
              <= 0
          || !l.noCollision(e, box)
          || !SessileClearance.free(l, a, box, e.getUUID())) continue;
      return () -> {
        c.colony.nodes.add(node);
        c.buildRoots(e, l);
      };
    }
    return null;
  }

  /** Shared offer/motor gate for the same exact reproductive partner. No second scan. */
  private static boolean eligibleMate(ModularBody e, ModularBody mate) {
    return mate != null && mate != e
        && e.isAlive() && mate.isAlive() && !e.isRemoved() && !mate.isRemoved()
        && e.level() == mate.level()
        && e.life.stage() == AnimalLifeHistory.AgeStage.ADULT
        && mate.life.stage() == AnimalLifeHistory.AgeStage.ADULT
        && mate.morph() == e.morph()
        && e.getUUID().compareTo(mate.getUUID()) < 0
        && e.getBoundingBox().inflate(1.5).intersects(mate.getBoundingBox())
        && PsychologyAwareness.visible(e, mate);
  }

  private static ModularBody mate(ModularBody e, ServerLevel l) {
    if (e.life.stage() != AnimalLifeHistory.AgeStage.ADULT) return null;
    return l.getEntitiesOfClass(ModularBody.class, e.getBoundingBox().inflate(1.5)).stream()
        .filter(v -> eligibleMate(e, v))
        .findFirst()
        .orElse(null);
  }

  private static void release(ModularBody e, ServerLevel l, EcosystemData.Anchor a) {
    var c = e.cycle;
    if (!c.reproduction.fertilized
        || c.reproduction.gestation < 1600
        || c.reproduction.reservedMass <= 0
        || !BirthBudget.acquire(l, a.id)) return;
    var child = ShoreContent.CNIDARIAN.get().create(l);
    if (child == null) return;
    child.setPos(e.position().add(0, .75, 0));
    child.initialize(a, CnidarianMorph.BARNACLE_COLONY, false);
    child.genetics.set(
        Genome17.sexual(
            e.genetics.genome(),
            c.reproduction.donor,
            new Random(e.getUUID().getLeastSignificantBits() ^ e.ecologicalAge())));
    child.born(c.reproduction.reservedMass, CnidarianMorph.BARNACLE_COLONY);
    child.cycle.mother = e.getUUID();
    child.cycle.father = c.reproduction.mate;
    boolean placed = false;
    var origin = e.position();
    for (var offset :
        List.of(
            new Vec3(0, e.getBoundingBox().maxY - e.getY() + .125, 0),
            new Vec3(.875, .25, 0),
            new Vec3(-.875, .25, 0),
            new Vec3(0, .25, .875),
            new Vec3(0, .25, -.875))) {
      var at = origin.add(offset);
      if (!a.contains(at.x, at.y, at.z)
          || !l.hasChunkAt(BlockPos.containing(at))
          || !l.getFluidState(BlockPos.containing(at)).is(net.minecraft.tags.FluidTags.WATER))
        continue;
      child.setPos(at);
      if (l.noCollision(child, child.getBoundingBox())) {
        placed = true;
        break;
      }
    }
    if (!placed || !l.addFreshEntity(child)) {
      a.participants.remove(child.getUUID());
      return;
    }
    c.reproduction.completed(e.ecologicalAge(), child.getUUID());
    e.record("PLANULA_RELEASE " + child.getUUID());
  }

  public static boolean introduce(ServerLevel l, BlockPos support, Direction face) {
    var at = support.relative(face);
    var a = BiologySpawnItem.anchor(l, at);
    if (a == null
        || !l.hasChunkAt(at)
        || !l.getFluidState(at).is(net.minecraft.tags.FluidTags.WATER)
        || CnidarianHabitat.support(
                CnidarianMorph.BARNACLE_COLONY,
                com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(
                    l.getBlockState(support)))
            <= 0) return false;
    var e = ShoreContent.CNIDARIAN.get().create(l);
    if (e == null) return false;
    e.setPos(
        Vec3.atCenterOf(support)
            .add(face.getStepX() * .502, face.getStepY() * .502, face.getStepZ() * .502));
    e.initialize(a, CnidarianMorph.BARNACLE_COLONY, true);
    e.supportFace(face.ordinal());
    e.attachment().substrate(support.asLong());
    e.refreshVisualState();
    var box = bounds(e.position(), face.ordinal(), e.cycle.colony.nodes.getFirst());
    if (!l.noCollision(e, box)
        || !SessileClearance.free(l, a, box, e.getUUID())
        || !l.addFreshEntity(e)) {
      a.participants.remove(e.getUUID());
      return false;
    }
    return true;
  }

  public static String clip(ModularBody e) {
    if (e.lifeMode() == ModularFeeding.LifeMode.PLANULA) return "swim";
    if (e.retracted()) return e.visualAction().equals("RETRACT") ? "threat_retract" : "closed_idle";
    return switch (e.visualAction()) {
      case "EMERGE" -> "reopen";
      case "FEED" -> "feeding_active";
      case "BUD" -> "growth";
      default -> "cirri_sweep";
    };
  }
}
