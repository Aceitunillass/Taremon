package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.anchorlib.biology.reproduction.*;
import com.taremon.anchorlib.biology.suitability.SuitabilityEngine;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.ShoreContent;
import net.minecraft.core.*;
import com.taremon.anchorlib.environment.CellKey3D;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.*;
import java.util.*;
import static com.taremon.anchorlib.biology.genetics.Genome17.Primary.*;

/** Guild physiology, decision pipeline and paid reproduction. Morph supplies capabilities only. */
public final class ModularFeeding {
  public enum LifeMode {
    PLANULA,
    POLYP,
    STROBILATING,
    MEDUSA
  }

  public enum AttachmentMode {
    SEDIMENT_STOLON,
    HARD_PEDAL,
    SHELL_EPIZOAN
  }

  public LifeMode mode = LifeMode.POLYP;
  public AttachmentMode attachmentMode = AttachmentMode.HARD_PEDAL;
  public final AnimalMetabolism metabolism = new AnimalMetabolism();
  public final AnimalReproduction reproduction = new AnimalReproduction();
  public final BiologicalDecisionState decisions = new BiologicalDecisionState();
  final IntentRegistry<List<NormalizedUtility.Candidate>> intentRegistry =
      new IntentRegistry<List<NormalizedUtility.Candidate>>()
          .withBrainContext(ShoreBrainContext::scope)
          .register("capabilities", (organism, candidates) -> candidates);
  public final CnidarianColonyShape colony = new CnidarianColonyShape();
  public final SuitabilityEngine.Cache habitat = new SuitabilityEngine.Cache();
  public String decisionStatus = "WAITING_FOR_ENVIRONMENT";
  public NormalizedUtility.Decision decision = new NormalizedUtility.Decision(null, List.of());
  public double hunger = .35,
      energy = .85,
      happiness = .6,
      condition = 1,
      stress,
      body = .12,
      threat,
      strobilation,
      tempReference = .5,
      tempTrend,
      temperatureAge,
      readyAge;
  public double anemoneSettlement, jellySettlement, localZoo, localOxygen;
  public boolean committed = true, retracted, supportValid;
  public CnidarianMorph sourceMorph = CnidarianMorph.ANEMONE;
  public long budUntil, spawnUntil, targetCell;
  public UUID mother, father;
  public String siteReason = "awaiting support", freeSiteReason = "not searched";
  public Vec3 movementTarget;
  public long lastElapsed;
  private CnidarianShellGrowth.Growth shellGrowth;
  private CnidarianColonyShape.PolypNode freeNode;
  private ModularBody mate;

  public static boolean travels(String action) {
    return Set.of("DRIFT", "SEEK_HABITAT", "FORAGE", "HABITAT", "FLEE", "SEEK_SUPPORT")
        .contains(action);
  }

  public void blockedRoute(ModularBody e, String reason) {
    if (movementTarget != null) routeMemory.reject(movementTarget, e.ecologicalAge());
    var c = decisions.commitment;
    decisions.outcome(
        new com.taremon.anchorlib.ai.ActionOutcome(
            c.action(),
            c.target(),
            com.taremon.anchorlib.ai.ActionOutcome.Kind.FAIL_ROUTE,
            Math.max(0, e.ecologicalAge() - c.started()),
            0,
            0,
            0,
            reason),
        e.ecologicalAge(),
        e.getUUID());
    decisions.accept(null, e.ecologicalAge());
    movementTarget = null;
    decisionStatus = "ROUTE_BLOCKED";
  }

  /** Reuse the normal support-seeking intent and motor; selecting a site never moves the body. */
  public void relocateTo(ModularBody e, ServerLevel l, EcosystemData.Anchor a, Vec3 destination) {
    e.attachment().detach();
    supportValid = false;
    colony.stolons.clear();
    movementTarget = destination;
    targetCell = a.grid(l.dimension().location().toString())
        .cellAt(destination.x, destination.y, destination.z);
    routeStarted = e.ecologicalAge();
    decisions.accept(null, e.ecologicalAge());
    decisionStatus = "SEEKING_PHYSICAL_SUPPORT";
    e.refreshVisualState();
  }

  private double routeArrivalDistanceSqr(ModularBody e) {
    return e.mobile() && (mode == LifeMode.POLYP || mode == LifeMode.STROBILATING) ? 1e-8 : .1;
  }

  public int effectivePolyps() {
    return colony.nodes.size() + colony.shellTentacles.size() / 8;
  }

  public UUID skinHost;
  public final java.util.List<String> skinSockets = new java.util.ArrayList<>();
  public double filteredFood, emittedSalt;

  public double mass() {
    return body + metabolism.reserve + reproduction.reservedMass;
  }

  public void newborn(double paid, CnidarianMorph source) {
    mode = LifeMode.PLANULA;
    committed = false;
    sourceMorph = source;
    body = paid * .6;
    metabolism.reserve = paid * .4;
    hunger = .2;
    colony.nodes.clear();
    colony.nodes.add(new CnidarianColonyShape.PolypNode(0, 0, 0, 0, 0));
  }

  public double capture(CnidarianMorph morph, CellResources c, double dt) {
    if (morph == CnidarianMorph.BARNACLE_COLONY
        || retracted
        || mode == LifeMode.PLANULA
        || !c.aquatic
        || !c.oxygenKnown
        || c.oxygen <= .025) return 0;
    double paid =
        c.consume(
            CellResources.Resource.ZOOPLANKTON,
            morph.capture(mode == LifeMode.MEDUSA, effectivePolyps())
                * NeedCurves.feed(hunger)
                * dt);
    metabolism.ingest(c, paid, .75);
    hunger = unit(hunger - paid * 4);
    return paid;
  }

  public static boolean cue(double change, double wait, double habitat) {
    return Math.abs(change) >= .03 || wait >= 16800 && habitat > .70;
  }

  public static double circadian(
      NormalizedUtility.Candidate c,
      com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase phase) {
    if (phase == null
        || c.hardInterrupt()
        || c.need() == SAFETY
        || c.urgency() >= .95
            && (c.need() == RESOURCE || c.need() == ENERGY || c.need() == CONDITION)) return 1;
    int p = phase.ordinal();
    return switch (c.action()) {
      case "FEED", "FORAGE" ->
          switch (phase) {
            case DAWN -> 1;
            case DAY -> .95;
            default -> 1.10;
          };
      case "REST" ->
          phase == com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase.DAY
              ? 1.05
              : phase == com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase.DAWN
                  ? 1
                  : .95;
      case "EMERGE" ->
          phase == com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase.DAY
              ? .95
              : phase == com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase.DAWN
                  ? 1
                  : 1.05;
      default -> 1;
    };
  }

  private static double unit(double v) {
    return CellResources.clamp(v);
  }

  public static double hypoxia(double oxygen, double tolerance) {
    return AnimalPhysiology.deficit(AnimalPhysiology.JELLY, oxygen, tolerance);
  }

  private CnidarianHabitat.Inputs inputs(
      ModularBody e,
      ServerLevel l,
      EcosystemData.Anchor a,
      long key,
      boolean medusa,
      CnidarianMorph morph,
      double support) {
    var c = a.biology.cached(key);
    var env = a.environment(l);
    var s = env.cached(key);
    var d = env.cachedHabitatDepth(key);
    var light = env.cachedLight(key);
    return new CnidarianHabitat.Inputs(
        c != null
            && c.known
            && s.moisture().available()
            && s.temperature().available()
            && d.available(),
        s.temperature().available() ? s.temperature().value() : 0,
        s.moisture().available() ? s.moisture().value() : 0,
        c != null && c.oxygenKnown ? c.oxygen : 0,
        c == null ? 0 : c.salinity,
        d.available() ? d.value() : 0,
        light.available() ? light.value() : .4,
        c == null ? 0 : c.zoo,
        support,
        env.cachedWaterDepthMetres(key).available()
            ? env.cachedWaterDepthMetres(key).value()
            : Double.NaN);
  }

  private final com.taremon.shores.fauna.FaunaRouteMemory routeMemory =
      new com.taremon.shores.fauna.FaunaRouteMemory();
  private long routeStarted;

  public void tick(ModularBody e, ServerLevel l, EcosystemData.Anchor a, double dt) {
    if (dt <= 0 || a == null) return;
    if (e.morph() == CnidarianMorph.BARNACLE_COLONY) {
      SettlementFilterFeeding.tick(this, e, l, a, dt);
      return;
    }
    var grid = a.grid(l.dimension().location().toString());
    long key = grid.cellAt(e.getX(), e.getY(), e.getZ());
    var spatial = a.spatial(l);
    var in = spatial.request(key);
    var c = a.biology.cached(key);
    if (in == null || !in.loaded || in.dirty || c == null || !c.known) {
      decisionStatus = "WAITING_FOR_ENVIRONMENT";
      movementTarget = null;
      decisions.accept(null, e.ecologicalAge());
      return;
    }
    var genes = e.genetics.profile();
    localZoo = c.zoo;
    localOxygen = c.oxygen;
    threat = Math.max(0, threat - dt * .001);
    boolean mobile = mode == LifeMode.MEDUSA || mode == LifeMode.PLANULA;
    boolean relocating = e.mobile() && !mobile;
    double support = mobile ? 1 : validateSupport(e, l);
    var sampled = inputs(e, l, a, key, mobile, e.morph(), support);
    var evaluated = CnidarianHabitat.evaluate(e.morph(), mobile, sampled, genes);
    habitat.update(evaluated, l.getGameTime(), 20);
    supportValid = mobile || support > 0;
    var physiology = AnimalPhysiology.of(e.morph().name());
    double day = AnimalPhysiology.day(a);
    metabolism.respire(
        c,
        e.morph().respiratorySize(mode == LifeMode.MEDUSA, effectivePolyps()),
        dt
            / genes.metabolism()
            * AnimalPhysiology.maintenance(
                physiology,
                hunger,
                retracted,
                AnimalPhysiology.deficit(physiology, c.oxygen, genes.oxygenTolerance())));
    if (e.morph() == CnidarianMorph.ANEMONE
        && e.life.stage() == AnimalLifeHistory.AgeStage.ADULT
        && !e.hosted()
        && support > 0
        && e.anemoneSize() < 2
        && metabolism.reserve > .3
        && growthClear(e, l)) {
      double growth = Math.min(metabolism.reserve - .3, dt * .0003 * colony.nodes.size());
      metabolism.reserve -= growth;
      body += growth;
    }
    hunger = unit(hunger + AnimalPhysiology.hunger(physiology, dt, day, genes.metabolism()));
    localOxygen = c.oxygen;
    double oxygenDeficit =
        c.oxygenKnown ? AnimalPhysiology.deficit(physiology, c.oxygen, genes.oxygenTolerance()) : 0;
    double severity =
        !c.aquatic || !supportValid
            ? 1
            : AnimalPhysiology.depleted(metabolism.reserve)
                ? Math.max(oxygenDeficit, 1)
                : oxygenDeficit;
    stress = AnimalPhysiology.exposure(stress, dt, severity);
    if (stress > day * physiology.anoxiaGraceDays() * genes.resilience())
      condition = unit(condition - dt / (day * physiology.depletedDays() * genes.resilience()));
    energy = unit(energy - dt * .00006 * oxygenDeficit);
    happiness = unit(happiness + dt * (severity > 0 ? -.00006 * severity : .00001));
    if (condition <= 0
        || e.ecologicalAge()
            > (mode == LifeMode.PLANULA
                ? Double.POSITIVE_INFINITY
                : (e.morph() == CnidarianMorph.ANEMONE
                        ? 1120000
                        : mode == LifeMode.MEDUSA ? 280000 : 1120000)
                    * genes.longevity())) {
      e.biologicalDeath();
      return;
    }
    if (mode == LifeMode.PLANULA && e.ecologicalAge() >= 5600) {
      e.planulaExpired = true;
      e.discard();
      return;
    }
    if (!mobile) {
      e.life.advance(
          dt,
          e.ecologicalAge(),
          hunger,
          energy,
          condition,
          threat,
          genes,
          e.morph() == CnidarianMorph.ANEMONE ? 28000 : 22400,
          () -> e.morph() == CnidarianMorph.ANEMONE);
      colony.mature(dt * genes.maturation());
    }
    temperatureAge += dt;
    if (temperatureAge >= 2800) {
      tempTrend = sampled.temperature() - tempReference;
      tempReference = sampled.temperature();
      temperatureAge = 0;
    }
    if (e.life.development() >= 1
        && e.morph() == CnidarianMorph.JELLYFISH
        && mode == LifeMode.POLYP) readyAge += dt;
    if (movementTarget != null
        && (movementTarget.distanceToSqr(e.position()) < routeArrivalDistanceSqr(e)
            || e.ecologicalAge() - routeStarted > 1000)) {
      routeMemory.visit(movementTarget, e.ecologicalAge());
      movementTarget = null;
    }
    freeNode = null;
    shellGrowth = null;
    mate = null;
    boolean canSettle = false, canStrobilate = false;
    var nearby =
        e.level()
            .getEntities(
                e,
                e.getBoundingBox().inflate(8),
                other ->
                    other.isAlive()
                        && e.distanceToSqr(other) <= 64
                        && a.contains(other.getX(), other.getY(), other.getZ())
                        && PsychologyAwareness.visible(e, other));
    var alarm = PsychologyAwareness.observe(e, e, nearby);
    threat = Math.max(threat, alarm.fear());
    if (alarm.animal() != null && alarm.fear() > .08) e.perceivedDanger(alarm.animal().position());
    PsychologyAwareness.place(e, key, evaluated.score(), c.zoo, e.position());
    var socialPeer =
        nearby.stream()
            .filter(
                other ->
                    other instanceof ModularBody
                        && PsychologyAwareness.visible(e, other)
                        && e.distanceToSqr(other) <= 4)
            .map(other -> (ModularBody) other)
            .findFirst()
            .orElse(null);
    boolean contactFood = e.senseContactPrey(a);
    var candidates = new ArrayList<NormalizedUtility.Candidate>();
    double hs = evaluated.score();
    if (mode == LifeMode.PLANULA) {
      canSettle = settlement(e, l, a, in, key, false);
      add(
          candidates,
          "SETTLEMENT",
          ENVIRONMENT,
          Math.max(anemoneSettlement, jellySettlement),
          1,
          .01,
          canSettle,
          siteReason,
          false);
      add(
          candidates,
          "DRIFT",
          ENVIRONMENT,
          .65,
          .8,
          .02,
          !canSettle,
          "available physical settlement takes precedence",
          false);
      add(
          candidates,
          "SEEK_HABITAT",
          ENVIRONMENT,
          .85,
          1,
          .03,
          !canSettle,
          "available physical settlement takes precedence",
          false);
      chooseCell(e, l, a, key, true);
    } else {
      if (relocating) {
        chooseCell(e, l, a, key, false);
        add(candidates, "SEEK_SUPPORT", SAFETY, 1, .99, .08, true, "lost support", true);
      }
      if (mode != LifeMode.MEDUSA) {
        add(
            candidates,
            "RETRACT",
            SAFETY,
            1,
            NeedCurves.safety(threat, genes.riskTolerance()),
            .001,
            !retracted,
            "already retracted",
            threat >= .70);
        add(
            candidates,
            "EMERGE",
            ENVIRONMENT,
            .65,
            .9,
            .002,
            retracted && threat < .25 && c.oxygen > .025,
            "threat or hypoxia",
            false);
      } else {
        add(
            candidates,
            "FLEE",
            SAFETY,
            1,
            NeedCurves.safety(threat, genes.riskTolerance()),
            .04,
            threat > .1,
            "no threat",
            threat >= .70);
        chooseCell(e, l, a, key, false);
        add(
            candidates,
            "FORAGE",
            RESOURCE,
            .8,
            NeedCurves.forage(hunger),
            .02,
            movementTarget != null,
            "no loaded neighbor",
            false);
        add(
            candidates,
            "HABITAT",
            ENVIRONMENT,
            .9,
            Math.max(.65, NeedCurves.habitat(hs)),
            .02,
            movementTarget != null,
            "no loaded neighbor",
            false);
      }
      add(
          candidates,
          "FEED",
          RESOURCE,
          contactFood ? 1 : SuitabilityEngine.abundance(c.zoo, .2),
          NeedCurves.feed(hunger),
          .006,
          !retracted && c.aquatic && c.oxygen > .025,
          "exposure/water/oxygen",
          false);
      if (e.morph() == CnidarianMorph.ANEMONE
          && mode == LifeMode.POLYP
          && !e.baby()
          && !e.hosted()
          && supportValid
          && e.anemoneSize() < 2
          && true) {
        add(
            candidates,
            "GROW",
            ENVIRONMENT,
            .75,
            .55,
            .012,
            metabolism.reserve > .15 && growthClear(e, l),
            "paid native body growth requires real clearance",
            false);
      }
      if (mode == LifeMode.MEDUSA)
        candidates.add(
            new NormalizedUtility.Candidate(
                    "SOCIAL",
                    socialPeer == null ? "" : socialPeer.getUUID().toString(),
                    CONDITION,
                    .65,
                    NeedCurves.wellbeing(happiness),
                    .005,
                    threat,
                    0,
                    .02,
                    0,
                    socialPeer != null,
                    "visible local contact")
                .ambient(true));
      add(candidates, "REST", ENERGY, 1, NeedCurves.rest(energy), 0, true, "", false);
      add(
          candidates,
          "RECOVER",
          CONDITION,
          1,
          NeedCurves.health(condition),
          0,
          hunger < .5 && energy > .6 && metabolism.reserve > .01,
          "nutrition/energy/reserve",
          false);
      double reproductive =
          NeedCurves.reproduction(hunger, energy, happiness, hs)
              * NeedCurves.reproductiveDampening(hunger, energy, threat, condition);
      if (e.morph() == CnidarianMorph.ANEMONE && mode == LifeMode.POLYP && supportValid) {
        if (e.life.stage() == AnimalLifeHistory.AgeStage.ADULT
            && e.ecologicalAge() >= budUntil
            && metabolism.reserve >= BiologyRates.get("cnidarian_bud_mass") / 8) {
          if (attachmentMode == AttachmentMode.SHELL_EPIZOAN)
            shellGrowth = CnidarianShellGrowth.next(e, l);
          else if (colony.nodes.size() < 12
              && metabolism.reserve >= BiologyRates.get("cnidarian_bud_mass")) findBud(e, l, a);
        }
        boolean paid =
            shellGrowth != null
                ? metabolism.reserve >= CnidarianShellGrowth.cost(shellGrowth)
                : metabolism.reserve >= BiologyRates.get("cnidarian_bud_mass");
        add(
            candidates,
            "BUD",
            REPRODUCTION,
            .9,
            reproductive,
            .012,
            e.life.stage() == AnimalLifeHistory.AgeStage.ADULT
                && paid
                && (freeNode != null || shellGrowth != null)
                && e.ecologicalAge() >= budUntil,
            "adult/paid/free site; shell cap 4 + coverage",
            false);
      }
      if (e.life.stage() == AnimalLifeHistory.AgeStage.ADULT
          && e.ecologicalAge() >= spawnUntil
          && metabolism.reserve >= BiologyRates.get("cnidarian_planula_mass")) findMate(e, l);
      if (e.morph() == CnidarianMorph.ANEMONE || mode == LifeMode.MEDUSA)
        add(
            candidates,
            "BROADCAST_SPAWN",
            REPRODUCTION,
            .95,
            reproductive,
            .02,
            mate != null,
            "adult/compatible mate/paid mass/cycle",
            false);
      if (e.morph() == CnidarianMorph.JELLYFISH && mode == LifeMode.POLYP) {
        canStrobilate =
            e.life.development() >= 1
                && readyAge >= 5600
                && energy > .65
                && condition > .65
                && hs > .55
                && cue(tempTrend, readyAge, hs);
        add(
            candidates,
            "STROBILATE",
            ENVIRONMENT,
            1,
            canStrobilate ? 1 : 0,
            .01,
            canStrobilate,
            "development/temperature-change/physiology",
            false);
      }
      if (mode == LifeMode.STROBILATING) {
        decisionStatus = "LIFECYCLE_TRANSITION";
        strobilation += dt;
        if (strobilation >= 600) {
          mode = LifeMode.MEDUSA;
          e.makeAdult();
          e.attachment().detach();
          e.record("STROBILATION_COMPLETE same UUID/genome/parents");
        }
        return;
      }
    }
    var phase = a.circadianPhase();
    boolean perceivedFood = com.taremon.anchorlib.biology.ai.LifeGoalRisk.foodAvailable(candidates);
    var adjusted =
        candidates.stream()
            .map(
                v -> {
                  if (v.action().equals("SOCIAL") && v.allowed() && socialPeer != null) {
                    double info =
                        com.taremon.anchorlib.biology.extension.BiologyExtensions.informationValue(
                            e.getUUID(), socialPeer.getUUID(), e.learningFrame());
                    if (c.zoo > 0) info *= .25;
                    if (info > .2) v = v.information(.35 + .6 * info);
                  }
                  return v.circadian(
                      phase == null ? "NONE" : phase.name(), "WEAK", circadian(v, phase));
                })
            .toList();
    decision = intentRegistry.decide(e, adjusted);
    decisionStatus =
        decision.chosen() != null
            ? "ACTION_SELECTED"
            : decision.evaluations().stream().anyMatch(v -> v.candidate().allowed())
                ? "BELOW_THRESHOLD"
                : "NO_FEASIBLE_ACTION";
    intentRegistry.execute(
        e, decision, candidate -> candidate.allowed() ? "READY" : "DISALLOWED", candidate -> true);
    String action = decisions.commitment.action();
    boolean selectedSettlement = canSettle;
    AnimalBehavior.pulse(
        e, e, travels(action) ? movementTarget : null, .25,
        () -> {
          if (!travels(action)) movementTarget = null;
          if (!action.equals("REST") && !action.equals("RECOVER")) {
            energy =
                unit(
                    energy
                        - dt
                            * .000015
                            * genes.costSensitivity()
                            * com.taremon.anchorlib.biology.environment.FlowLocomotion.effect(
                                    e, e, a.environment(l), e.getDeltaMovement())
                                .energy());
          }
          switch (action) {
            case "FLEE" -> e.ensureEscapeTarget(l, a);
            case "SEEK_SUPPORT" -> {
              if (OrganismPhysics.supported(e)) {
                var floor = BlockPos.containing(e.position().add(0, -.03, 0));
                if (CnidarianHabitat.support(
                            e.morph(),
                            com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(
                                l.getBlockState(floor)))
                        > 0
                    && CnidarianSpace.freeEntity(l, e)) {
                  e.attachment().substrate(floor.asLong());
                  e.supportFace(Direction.UP.ordinal());
                  supportValid = true;
                  movementTarget = null;
                  buildRoots(e, l);
                  e.record("REATTACHED paid relocation");
                }
              }
            }
            case "GROW" -> {
              double paid =
                  Math.min(Math.max(0, metabolism.reserve - .15), dt * .001 * colony.nodes.size());
              metabolism.reserve -= paid;
              body += paid;
            }
            case "SOCIAL" -> {
              if (socialPeer != null) {
                PsychologyAwareness.social(e, socialPeer);
                happiness = unit(happiness + dt * .00004);
              }
            }
            case "RETRACT" -> retracted = true;
            case "EMERGE" -> retracted = false;
            case "FEED" -> {
              double paid = capture(e.morph(), c, dt);
              e.life.ingest(paid * .75);
              if (contactFood) e.captureContactPrey(c, dt);
            }
            case "REST" -> {
              energy = unit(energy + dt * .00025 * genes.recovery() * (1 - oxygenDeficit));
              if (!mobile) retracted = true;
            }
            case "RECOVER" -> {
              double paid = Math.min(metabolism.reserve, dt * .00001 * (1 - oxygenDeficit));
              metabolism.reserve -= paid;
              c.add(CellResources.Resource.ABIOTIC, paid);
              condition = unit(condition + paid * 2 * genes.recovery());
            }
            case "BUD" -> {
              if (shellGrowth != null) {
                if (CnidarianShellGrowth.grow(e, l, shellGrowth))
                  budUntil = e.ecologicalAge() + (long) (5600 / genes.fertility());
              } else if (freeNode != null
                  && CnidarianSpace.free(l, e, e.position(), e.supportFace(), freeNode, true)
                  && colony.add(freeNode, v -> worldFree(e, l, a, v))) {
                double paid = BiologyRates.get("cnidarian_bud_mass");
                metabolism.reserve -= paid;
                body += paid;
                budUntil = e.ecologicalAge() + (long) (5600 / genes.fertility());
                buildRoots(e, l);
                e.record("BUD paid=" + paid + " nodes=" + colony.nodes.size());
              }
            }
            case "BROADCAST_SPAWN" -> spawn(e, l, a);
            case "STROBILATE" -> {
              mode = LifeMode.STROBILATING;
              strobilation = 0;
            }
            case "SETTLEMENT" -> {
              if (selectedSettlement) settlement(e, l, a, in, key, true);
            }
            default -> {}
          }
          if (mobile
              && mode == LifeMode.PLANULA
              && (action.equals("DRIFT") || action.equals("SEEK_HABITAT"))
              && movementTarget == null) {
            double angle = e.ecologicalAge() * .0008 + (e.getUUID().hashCode() & 65535);
            movementTarget = e.position().add(Math.cos(angle), .1, Math.sin(angle));
          }
          if (mode == LifeMode.MEDUSA && action.equals("REST")) movementTarget = null;
        },
        why -> {
          if (movementTarget != null) routeMemory.reject(movementTarget, e.ecologicalAge());
          movementTarget = null;
          decisions.accept(null, e.ecologicalAge());
          decisionStatus = "ROUTE_BLOCKED";
        });
  }

  private boolean growthClear(ModularBody e, ServerLevel l) {
    var box = e.getBoundingBox().inflate(.125, 0, .125).expandTowards(0, .375, 0);
    if (!l.noCollision(e, box)
        || !l.getEntitiesOfClass(ModularBody.class, box, x -> x != e && !x.mobile()).isEmpty())
      return false;
    int next = e.anemoneSize() + 1;
    for (int i = 0; i < colony.nodes.size(); i++)
      for (int k = i + 1; k < colony.nodes.size(); k++)
        if (CnidarianSpace.bounds(e.position(), e.supportFace(), colony.nodes.get(i), next)
            .intersects(
                CnidarianSpace.bounds(e.position(), e.supportFace(), colony.nodes.get(k), next)))
          return false;
    return true;
  }

  private void add(
      List<NormalizedUtility.Candidate> cs,
      String action,
      Genome17.Primary need,
      double benefit,
      double urgency,
      double cost,
      boolean allowed,
      String gate,
      boolean interrupt) {
    cs.add(
        new NormalizedUtility.Candidate(
                action,
                movementTarget == null ? "" : "cell:" + targetCell,
                need,
                benefit,
                urgency,
                cost,
                0,
                0,
                0,
                0,
                allowed,
                gate)
            .interrupt(interrupt));
  }

  public double validateSupport(ModularBody e, ServerLevel l) {
    if (skinHost != null) return SkinColonies.valid(l.getEntity(skinHost)) ? 1 : 0;
    if (e.attachment().mode() == com.taremon.anchorlib.attachment.AttachmentState.Mode.ENTITY) {
      var host = l.getEntity(e.attachment().target());
      if (!(host instanceof ShellEntity shell)
          || shell.isRemoved()
          || shell.mineralFragments() <= 0) return 0;
      CnidarianShellGrowth.migrate(e, shell);
      return colony.shellPolyps.stream()
              .anyMatch(
                  s ->
                      ShellCnidarianSurface.present(
                          shell, ShellCnidarianSurface.get(shell.kind(), s)))
          ? 1
          : 0;
    }
    if (e.attachment().mode() != com.taremon.anchorlib.attachment.AttachmentState.Mode.SUBSTRATE)
      return 0;
    var p = BlockPos.of(e.attachment().substrate());
    if (!l.hasChunkAt(p)) return 0;
    double score =
        CnidarianHabitat.support(
            e.morph(),
            com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(l.getBlockState(p)));
    for (var n : colony.nodes) {
      var floor =
          BlockPos.containing(
              e.localPoint(n.dx16() / 16., n.dy16() / 16. - .01, n.dz16() / 16.).add(e.position()));
      if (!l.hasChunkAt(floor)) return 0;
      score =
          Math.min(
              score,
              CnidarianHabitat.support(
                  e.morph(),
                  com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(
                      l.getBlockState(floor))));
    }
    return score;
  }

  private void chooseCell(
      ModularBody e, ServerLevel l, EcosystemData.Anchor a, long key, boolean larva) {
    if (movementTarget != null
        && e.ecologicalAge() - routeStarted < 1000
        && movementTarget.distanceToSqr(e.position()) > routeArrivalDistanceSqr(e)) return;
    var g = a.grid(l.dimension().location().toString());
    double best = -1;
    for (var hint : PsychologyAwareness.hints(e)) {
      var point = new Vec3(hint.x(), hint.y(), hint.z());
      if (!a.contains(point.x, point.y, point.z)
          || !l.hasChunkAt(BlockPos.containing(point))
          || !l.getFluidState(BlockPos.containing(point)).is(net.minecraft.tags.FluidTags.WATER)
          || !l.noCollision(e, e.getBoundingBox().move(point.subtract(e.position())))
          || point.distanceToSqr(e.position()) < .1
          || routeMemory.blocked(point, e.ecologicalAge())) continue;
      double value =
          hint.score() * hint.confidence() - routeMemory.penalty(point, e.ecologicalAge());
      if (value > best) {
        best = value;
        targetCell = hint.cell();
        movementTarget = point;
        routeStarted = e.ecologicalAge();
      }
    }
    for (int axis = 0; axis < 3; axis++)
      for (int sign : new int[] {-1, 1}) {
        long k = CellKey3D.neighbor(key, axis, sign);
        if (!g.containsCell(k)) continue;
        var in = a.spatial(l).request(k);
        if (in == null || !in.loaded || in.dirty || !in.aquatic) continue;
        var point =
            new Vec3(g.layout().minX(k) + 1.5, g.layout().centerY(k), g.layout().minZ(k) + 1.5);
        if (!l.noCollision(e, e.getBoundingBox().move(point.subtract(e.position())))
            || !l.getFluidState(BlockPos.containing(point)).is(net.minecraft.tags.FluidTags.WATER)
            || routeMemory.blocked(point, e.ecologicalAge())) continue;
        double v = .45;
        var c = a.biology.cached(k);
        if (PsychologyAwareness.seesPoint(e, point) && c != null) {
          var h =
              CnidarianHabitat.evaluate(
                  e.morph(), true, inputs(e, l, a, k, true, e.morph(), 1), e.genetics.profile());
          if (h.hardGate().isEmpty()) {
            double food = SuitabilityEngine.abundance(c.zoo, 2);
            v =
                (hunger > .5 ? .4 : .65) * HabitatSeeking.navigation(h)
                    + (hunger > .5 ? .6 : .35) * food;
          }
        }
        v += PsychologyAwareness.routeBias(e, point);
        v -= routeMemory.penalty(point, e.ecologicalAge());
        if (v > best) {
          best = v;
          targetCell = k;
          movementTarget = point;
          routeStarted = e.ecologicalAge();
        }
      }
  }

  private boolean settlement(
      ModularBody e,
      ServerLevel l,
      EcosystemData.Anchor a,
      SpatialEcosystem.Inputs in,
      long key,
      boolean apply) {
    var skin = SkinColonies.polypContact(e, l);
    if (skin != null) {
      anemoneSettlement = jellySettlement = .8;
      siteReason = "physical living skin contact";
      if (apply) skin.run();
      return true;
    } // Real local contact is considered before static supports; never searches distant shells.
    int hosts = 0;
    for (var shell : l.getEntitiesOfClass(ShellEntity.class, e.getBoundingBox().inflate(2))) {
      if (hosts++ >= 16) break;
      var socket = CnidarianShellGrowth.first(l, shell, e);
      if (socket == null) {
        if (shell.mineralFragments() > 0
            && !CnidarianShellGrowth.occupied(l, shell, e)
            && PsychologyAwareness.seesPoint(e, shell.position())) {
          var surface =
              ShellCnidarianSurface.exposed(shell).stream()
                  .filter(v -> v.normal().y > .7)
                  .min(
                      java.util.Comparator.comparingDouble(
                          v -> ShellCnidarianSurface.worldPoint(shell, v).distanceToSqr(e.position())))
                  .orElse(null);
          if (surface != null) {
            var at = ShellCnidarianSurface.worldPoint(shell, surface);
            if (l.getFluidState(BlockPos.containing(at)).is(net.minecraft.tags.FluidTags.WATER)
                && l.noCollision(e, e.getBoundingBox().move(at.subtract(e.position())))) {
              movementTarget = at;
              targetCell = key;
              routeStarted = e.ecologicalAge();
              siteReason = "approaching perceived shell surface";
            }
          }
        }
        continue;
      }
      var h =
          CnidarianHabitat.evaluate(
              sourceMorph,
              false,
              inputs(e, l, a, key, false, sourceMorph, 1),
              e.genetics.profile());
      if (!h.hardGate().isEmpty() || h.score() < .35) continue;
      if (sourceMorph == CnidarianMorph.ANEMONE) anemoneSettlement = h.score();
      else jellySettlement = h.score();
      siteReason = "loaded physical shell contact";
      if (apply) {
        e.setMorph(sourceMorph);
        if (!CnidarianShellGrowth.attach(e, l, shell, socket)) return false;
        movementTarget = null;
      }
      return true;
    }
    SpatialEcosystem.Support best = null;
    CnidarianMorph selected = null;
    double score = 0;
    anemoneSettlement = jellySettlement = 0;
    int tested = 0;
    for (var s : in.supports) {
      if (tested++ >= 24) break;
      var p = BlockPos.of(s.block());
      if (!l.hasChunkAt(p)) continue;
      long mask =
          com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(l.getBlockState(p));
      for (var m : CnidarianMorph.values()) {
        double support = CnidarianHabitat.support(m, mask);
        var h =
            CnidarianHabitat.evaluate(
                m, false, inputs(e, l, a, key, false, m, support), e.genetics.profile());
        if (m == CnidarianMorph.ANEMONE) anemoneSettlement = Math.max(anemoneSettlement, h.score());
        else jellySettlement = Math.max(jellySettlement, h.score());
        if (!h.hardGate().isEmpty() || h.score() < .35) continue;
        double rank = h.score() + (m == sourceMorph ? .03 : 0);
        if (rank > score && settlementFree(e, l, a, s)) {
          score = rank;
          best = s;
          selected = m;
        }
      }
    }
    siteReason = best == null ? "no viable free loaded support" : "valid " + selected;
    if (best == null) return false;
    var contact =
        new Vec3(a.pos.getX() + best.x(), a.pos.getY() + best.y(), a.pos.getZ() + best.z());
    if (contact.distanceToSqr(e.position()) > .20 * .20) {
      movementTarget = contact;
      targetCell = key;
      routeStarted = e.ecologicalAge();
      siteReason = "approaching viable physical support";
      return false;
    }
    if (apply) {
      e.setMorph(selected);
      e.supportFace(best.face());
      committed = true;
      mode = LifeMode.POLYP;
      var outward = Direction.values()[best.face()];
      e.setPos(
          a.pos.getX() + best.x() + outward.getStepX() * .002,
          a.pos.getY() + best.y() + outward.getStepY() * .002,
          a.pos.getZ() + best.z() + outward.getStepZ() * .002);
      e.attachment().substrate(best.block());
      long mask =
          com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(
              l.getBlockState(BlockPos.of(best.block())));
      attachmentMode =
          best.face() == Direction.UP.ordinal()
                  && (mask
                          & (com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.GRANULAR
                                  .bit
                              | com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.MUDDY
                                  .bit))
                      != 0
              ? AttachmentMode.SEDIMENT_STOLON
              : AttachmentMode.HARD_PEDAL;
      buildRoots(e, l);
      e.record("SETTLED once " + selected);
    }
    return true;
  }

  private boolean settlementFree(
      ModularBody e, ServerLevel l, EcosystemData.Anchor a, SpatialEcosystem.Support s) {
    var dir = Direction.values()[s.face()];
    var origin =
        new Vec3(
            a.pos.getX() + s.x() + dir.getStepX() * .002,
            a.pos.getY() + s.y() + dir.getStepY() * .002,
            a.pos.getZ() + s.z() + dir.getStepZ() * .002);
    Vec3
        low =
            new Vec3(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY),
        high =
            new Vec3(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY);
    for (double x : new double[] {-.1875, .1875})
      for (double y : new double[] {0, .3125})
        for (double z : new double[] {-.1875, .1875}) {
          var v = ModularBody.rotatePoint(s.face(), x, y, z).add(origin);
          if (!a.contains(v.x, v.y, v.z) || !l.hasChunkAt(BlockPos.containing(v))) return false;
          low = new Vec3(Math.min(low.x, v.x), Math.min(low.y, v.y), Math.min(low.z, v.z));
          high = new Vec3(Math.max(high.x, v.x), Math.max(high.y, v.y), Math.max(high.z, v.z));
        }
    return l.noCollision(e, new AABB(low, high))
        && CnidarianSpace.free(
            l, e, origin, s.face(), new CnidarianColonyShape.PolypNode(0, 0, 0, 0, 0), false);
  }

  private boolean worldFree(
      ModularBody e, ServerLevel l, EcosystemData.Anchor a, CnidarianColonyShape.Voxel v) {
    var point =
        e.localPoint((v.x() + .5) / 16., (v.y() + .5) / 16., (v.z() + .5) / 16.).add(e.position());
    double x = point.x, y = point.y, z = point.z;
    var p = BlockPos.containing(x, y, z);
    return a.contains(x, y, z)
        && l.hasChunkAt(p)
        && l.getBlockState(p).getCollisionShape(l, p).isEmpty();
  }

  private void findBud(ModularBody e, ServerLevel l, EcosystemData.Anchor a) {
    freeSiteReason = "no nonoverlapping supported site";
    if (attachmentMode == AttachmentMode.SHELL_EPIZOAN) {
      if (!(l.getEntity(e.attachment().target()) instanceof ShellEntity shell)) return;
      int tried = 0;
      var columns = new LinkedHashMap<String, ShellGeometry.Voxel>();
      for (var v : ShellGeometry.voxels(shell.kind())) {
        if (v.pearl() || !shell.fragmentPresent(v.index())) continue;
        String key = Math.round(v.x() * 16) + ":" + Math.round(v.z() * 16);
        var old = columns.get(key);
        if (old == null || v.y() > old.y()) columns.put(key, v);
      }
      for (var v : columns.values()) {
        if (tried++ >= 64) break;
        var n =
            new CnidarianColonyShape.PolypNode(
                (int) Math.round((v.x() - e.attachment().dx()) * 16),
                (int) Math.round((v.y() + 1. / 32 + .002 - e.attachment().dy()) * 16),
                (int) Math.round((v.z() - e.attachment().dz()) * 16),
                tried % 4,
                0);
        if (colony.free(n)
            && CnidarianSpace.free(l, e, e.position(), e.supportFace(), n, true)
            && CnidarianColonyShape.occupancy(n).stream().allMatch(q -> worldFree(e, l, a, q))) {
          freeNode = n;
          freeSiteReason = "loaded shell surface socket";
          return;
        }
      }
      return;
    }
    int seed = Math.floorMod(e.getUUID().hashCode() + colony.nodes.size() * 7, 32);
    for (int i = 0; i < 32; i++) {
      double angle = (i + seed) * Math.PI / 16;
      int radius = Math.min(28, 8 + colony.nodes.size() * 2);
      var n =
          new CnidarianColonyShape.PolypNode(
              (int) Math.round(Math.cos(angle) * radius),
              0,
              (int) Math.round(Math.sin(angle) * radius),
              i % 4,
              0);
      if (!colony.free(n)) continue;
      var floor =
          BlockPos.containing(e.localPoint(n.dx16() / 16., -.01, n.dz16() / 16.).add(e.position()));
      if (!l.hasChunkAt(floor)
          || CnidarianHabitat.support(
                  e.morph(),
                  com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(
                      l.getBlockState(floor)))
              <= 0) continue;
      if (CnidarianSpace.free(l, e, e.position(), e.supportFace(), n, true)
          && CnidarianColonyShape.occupancy(n).stream().allMatch(v -> worldFree(e, l, a, v))) {
        freeNode = n;
        freeSiteReason = "available";
        break;
      }
    }
  }

  public void buildRoots(ModularBody e, ServerLevel l) {
    colony.stolons.clear();
    if (e.hosted()
        || e.morph() != CnidarianMorph.ANEMONE && e.morph() != CnidarianMorph.BARNACLE_COLONY)
      return;
    colony.stolons.addAll(
        AnemoneStolons.generate(colony.nodes, e.getUUID().getLeastSignificantBits()));
  }

  public static boolean gestatesWith(ModularBody e, ModularBody other) {
    var a = e.life.sex();
    var b = other.life.sex();
    if (a == AnimalLifeHistory.Sex.MALE || b == AnimalLifeHistory.Sex.FEMALE) return false;
    if (a == AnimalLifeHistory.Sex.FEMALE) return b != AnimalLifeHistory.Sex.FEMALE;
    return b == AnimalLifeHistory.Sex.MALE
        || b == AnimalLifeHistory.Sex.HERMAPHRODITE && e.getUUID().compareTo(other.getUUID()) < 0;
  }

  private void findMate(ModularBody e, ServerLevel l) {
    var peers =
        l.getEntitiesOfClass(ModularBody.class, e.getBoundingBox().inflate(8), other -> other != e);
    for (var other :
        LocalAttention.select(
            peers,
            e.getUUID(),
            e.ecologicalAge(),
            other -> other == mate ? 0 : 1,
            e::distanceToSqr,
            other -> true)) {
      if (other == e
          || l.clip(
                      new net.minecraft.world.level.ClipContext(
                          e.getBoundingBox().getCenter(),
                          other.getBoundingBox().getCenter(),
                          net.minecraft.world.level.ClipContext.Block.COLLIDER,
                          net.minecraft.world.level.ClipContext.Fluid.NONE,
                          e))
                  .getType()
              != HitResult.Type.MISS
          || other.morph() != e.morph()
          || other.cycle.mode != mode
          || !Objects.equals(other.anchorId(), e.anchorId())
          || other.life.stage() != AnimalLifeHistory.AgeStage.ADULT
          || !gestatesWith(e, other)
          || !l.hasChunkAt(other.blockPosition())) continue;
      mate = other;
      break;
    }
  }

  private void spawn(ModularBody e, ServerLevel l, EcosystemData.Anchor a) {
    double cost = BiologyRates.get("cnidarian_planula_mass");
    if (mate == null
        || metabolism.reserve < cost
        || e.ecologicalAge() < spawnUntil
        || !BirthBudget.acquire(l, a.id)) return;
    var child = ShoreContent.CNIDARIAN.get().create(l);
    if (child == null) return;
    reproduction.fertilize(mate.genetics.genome(), mate.getUUID(), false);
    metabolism.reserve -= cost;
    reproduction.reservedMass = cost;
    child.setPos(e.position().add(0, .40, 0));
    child.initialize(a, e.morph(), false);
    child.genetics.set(
        Genome17.sexual(
            e.genetics.genome(),
            mate.genetics.genome(),
            new Random(e.getUUID().getLeastSignificantBits() ^ e.ecologicalAge())));
    child.born(cost, e.morph());
    child.cycle.mother = e.getUUID();
    child.cycle.father = mate.getUUID();
    if (l.addFreshEntity(child)) {
      e.reproductiveEmission();
      mate.reproductiveEmission();
      PsychologyAwareness.reproduction(e, "BROADCAST_SPAWN");
      PsychologyAwareness.reproduction(mate, "BROADCAST_SPAWN");
      reproduction.completed(e.ecologicalAge(), child.getUUID());
      spawnUntil = e.ecologicalAge() + (long) (16800 / e.genetics.profile().fertility());
      a.participants.register(child);
      happiness = unit(happiness + .1);
      e.record("BROADCAST_SPAWN paid=" + cost);
    } else {
      a.participants.remove(child.getUUID());
      metabolism.reserve += cost;
      reproduction.completed(e.ecologicalAge(), null);
    }
  }

  public void save(CompoundTag t) {
    if (skinHost != null) t.putUUID("SkinHost", skinHost);
    var bs = new net.minecraft.nbt.ListTag();
    for (var socket : skinSockets) bs.add(net.minecraft.nbt.StringTag.valueOf(socket));
    t.put("SkinSockets", bs);
    t.putDouble("FilteredFood", filteredFood);
    t.putDouble("EmittedSalt", emittedSalt);
    routeMemory.save(t);
    t.putString("LifeMode", mode.name());
    t.putString("AttachmentMode", attachmentMode.name());
    t.putString("SourceMorph", sourceMorph.name());
    t.putBoolean("Committed", committed);
    t.putBoolean("Retracted", retracted);
    t.putDouble("BodyMass", body);
    t.putDouble("Hunger", hunger);
    t.putDouble("Energy", energy);
    t.putDouble("Happiness", happiness);
    t.putDouble("Condition", condition);
    t.putDouble("Stress", stress);
    t.putDouble("Threat", threat);
    t.putDouble("Strobilation", strobilation);
    t.putDouble("TempReference", tempReference);
    t.putDouble("TempTrend", tempTrend);
    t.putDouble("TemperatureAge", temperatureAge);
    t.putDouble("ReadyAge", readyAge);
    t.putLong("BudUntil", budUntil);
    t.putLong("SpawnUntil", spawnUntil);
    if (mother != null) t.putUUID("Mother", mother);
    if (father != null) t.putUUID("Father", father);
    metabolism.save(t);
    reproduction.save(t);
    decisions.save(t);
    colony.save(t);
  }

  public void load(CompoundTag t) {
    skinHost = t.hasUUID("SkinHost") ? t.getUUID("SkinHost") : null;
    skinSockets.clear();
    var bs = t.getList("SkinSockets", 8);
    for (int i = 0; i < bs.size() && i < 24; i++) skinSockets.add(bs.getString(i));
    filteredFood = CellResources.safe(t.getDouble("FilteredFood"));
    emittedSalt = CellResources.safe(t.getDouble("EmittedSalt"));
    routeMemory.load(t);
    mode = LifeMode.valueOf(t.getString("LifeMode"));
    attachmentMode = AttachmentMode.valueOf(t.getString("AttachmentMode"));
    sourceMorph = CnidarianMorph.valueOf(t.getString("SourceMorph"));
    committed = t.getBoolean("Committed");
    retracted = t.getBoolean("Retracted");
    body = CellResources.safe(t.getDouble("BodyMass"));
    hunger = unit(t.getDouble("Hunger"));
    energy = unit(t.getDouble("Energy"));
    happiness = unit(t.getDouble("Happiness"));
    condition = unit(t.getDouble("Condition"));
    stress = CellResources.safe(t.getDouble("Stress"));
    threat = unit(t.getDouble("Threat"));
    strobilation = t.getDouble("Strobilation");
    tempReference = t.getDouble("TempReference");
    tempTrend = t.getDouble("TempTrend");
    temperatureAge = t.getDouble("TemperatureAge");
    readyAge = t.getDouble("ReadyAge");
    budUntil = t.getLong("BudUntil");
    spawnUntil = t.getLong("SpawnUntil");
    mother = t.hasUUID("Mother") ? t.getUUID("Mother") : null;
    father = t.hasUUID("Father") ? t.getUUID("Father") : null;
    metabolism.load(t);
    reproduction.load(t);
    colony.load(t);
  }
}
