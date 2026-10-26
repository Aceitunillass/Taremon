package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.biology.reproduction.BirthBudget;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.entity.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.genetics.*;
import com.taremon.anchorlib.biology.genetics.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Paid colony/propagule/hosted cycle. A host keeps its shell UUID, owner and voxel history. */
public final class PorousFilterFeeding {
  public enum Mode {
    COLONY,
    PROPAGULE,
    HOSTED,
    COLLAPSE
  }

  public final com.taremon.anchorlib.biology.ai.BiologicalDecisionState decisions =
      new com.taremon.anchorlib.biology.ai.BiologicalDecisionState();
  public com.taremon.anchorlib.biology.ai.NormalizedUtility.Decision decision =
      new com.taremon.anchorlib.biology.ai.NormalizedUtility.Decision(null, List.of());
  public Mode mode = Mode.COLONY;
  public double biomass = .12, stress, conversionCredit, hungerPhysiologyCredit;
  public long cooldown, propAge, collapseAge, matureTicks;
  public UUID host;
  public String reefSocket = "";
  public boolean emitted;
  public double detritusConsumed, abioticConsumed, foodAssimilated, saltEmitted, bonesConsumed;
  public String foodAction = "REST";
  public final AnimalMetabolism metabolism = new AnimalMetabolism();
  private static final Map<String, List<Integer>> ORDERS = new HashMap<>();
  private List<Integer> conversion = List.of();
  private int cursor, lastConstructed = -1;
  private String cachedKind = "";

  private record FeedingPulse(int hunger, int energy, double food) {}
  private FeedingPulse feedingPulse;

  public double mass() {
    return biomass + metabolism.reserve;
  }

  /** Paid feeding is an action motor; continuous physiology remains in tick. */
  private FeedingPulse feed(PorousBody sponge, ServerLevel level, EcosystemData.Anchor a,
      CellResources cell, int dt, int hunger, int energy) {
    double food;
    var meal =
        com.taremon.shores.reef.SpongeReefDiet.consume(
            cell, metabolism, dt * .001, a.oceanEnabled(), energy / 1000.);
    detritusConsumed += meal.detritus();
    abioticConsumed += meal.abiotic();
    foodAssimilated += meal.assimilated();
    saltEmitted += meal.salt();
    food = meal.mass();
    foodAction =
        meal.detritus() > 0 ? "DETRITUS_FILTER" : meal.abiotic() > 0 ? "MINERAL_FILTER" : "REST";
    hunger = EcologyMath.clamp(hunger - (int) Math.floor(meal.hungerRelief() * 1000));
    if (food > 0) energy = Math.max(0, energy - (meal.abiotic() > 0 ? 4 : 2));
    // Specialized skeletal recycling remains block-local and bounded, after ordinary food.
    double boneFood = 0;
    int checked = 0;
    for (var remains :
        level.getEntitiesOfClass(
            CarcassEntity.class,
            new net.minecraft.world.phys.AABB(sponge.blockPosition()),
            CarcassEntity::skeleton)) {
      if (checked++ >= 16 || boneFood >= SpongeRules.boneBudget(dt)) break;
      boneFood += remains.consumeSkeleton(SpongeRules.boneBudget(dt) - boneFood, sponge);
    }
    if (boneFood > 0) {
      metabolism.ingest(cell, boneFood);
      bonesConsumed += boneFood;
      food += boneFood;
      hunger = EcologyMath.clamp(hunger - (int) Math.floor(boneFood * 700));
      if (foodAction.equals("REST")) foodAction = "SKELETAL_RECYCLING";
    }
    return new FeedingPulse(hunger, energy, food);
  }

  public void newborn(double paid) {
    mode = Mode.PROPAGULE;
    biomass = Math.max(0, paid * .6);
    metabolism.reserve = Math.max(0, paid * .4);
    stress = 0;
    propAge = 0;
  }

  public boolean terminal(double dt, boolean severe, long age) {
    stress = Math.max(0, Math.min(2400, stress + dt * (severe ? 1 : -.5)));
    return mode != Mode.PROPAGULE && mode != Mode.COLLAPSE && stress >= 300 && age >= cooldown;
  }

  public void tick(PorousBody sponge, ServerLevel level, EcosystemData.Anchor a, int dt) {
    if (a == null || !a.contains(sponge.getX(), sponge.getY(), sponge.getZ()) || dt <= 0) {
      sponge.feedingVisual(false);
      return;
    }
    long key =
        a.grid(level.dimension().location().toString())
            .cellAt(sponge.getX(), sponge.getY(), sponge.getZ());
    var in = a.spatial(level).request(key);
    var cell = a.biology.cached(key);
    if (in == null || !in.loaded || in.dirty || cell == null || !cell.known) {
      sponge.feedingVisual(false);
      return;
    }
    sponge.sampleBiologicalHabitat(cell);
    if (mode == Mode.COLLAPSE) {
      sponge.feedingVisual(false);
      collapseAge += dt;
      if (collapseAge >= 200) sponge.discard();
      return;
    }
    hungerPhysiologyCredit +=
        1000
            * AnimalPhysiology.hunger(
                AnimalPhysiology.SPONGE,
                dt,
                AnimalPhysiology.day(a),
                sponge.genetics.profile().metabolism());
    int hungerIncrement = (int) hungerPhysiologyCredit;
    hungerPhysiologyCredit -= hungerIncrement;
    int hunger = EcologyMath.clamp(sponge.cycleHunger() + hungerIncrement),
        energy = sponge.cycleEnergy();
    double food = 0;
    foodAction = "REST";
    boolean canFilter = cell.aquatic && cell.oxygenKnown && cell.oxygen > .025 && hunger > 200;
    var snapshot =
        new com.taremon.anchorlib.biology.ai.BiologicalSnapshot(
            sponge.getUUID(),
            (long) sponge.ecologicalTime(),
            hunger / 1000.,
            energy / 1000.,
            sponge.happinessScore(),
            Math.max(0, 1 - stress / 2400.),
            Math.min(1, stress / 300.),
            Math.max(0, 1 - sponge.environmentalStrain()),
            mode == Mode.PROPAGULE ? "BABY" : "ADULT",
            0,
            sponge.genetics.profile(),
            decisions.commitment.action(),
            decisions.commitment.target(),
            Math.max(0, (long) sponge.ecologicalTime() - decisions.commitment.started()),
            mode == Mode.PROPAGULE ? "DRIFT" : "SESSILE",
            "",
            "");
    var proposals =
        List.of(
            new com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate(
                "FEED",
                "",
                Genome17.Primary.RESOURCE,
                1,
                .5 + .5 * hunger / 1000.,
                .002,
                0,
                0,
                0,
                0,
                canFilter,
                "local oxygen/water/hunger"),
            new com.taremon.anchorlib.biology.ai.NormalizedUtility.Candidate(
                "REST",
                "",
                Genome17.Primary.ENERGY,
                1,
                com.taremon.anchorlib.biology.ai.NeedCurves.rest(energy / 1000.),
                0,
                0,
                0,
                0,
                0,
                true,
                ""));
    var inputs = new com.taremon.anchorlib.biology.ai.DecisionContext.BiologicalInputs(
        snapshot, sponge.capabilities(),
        new com.taremon.anchorlib.biology.ai.DecisionContext.Habitat(snapshot.habitat(), true, "", Map.of()),
        new com.taremon.anchorlib.biology.extension.BiologyExtensions.LearningFrame(
            snapshot.currentIntent(), snapshot.hunger(), snapshot.energy(), snapshot.health(),
            snapshot.happiness(), snapshot.threat(), snapshot.habitat(), false, "",
            snapshot.simulationTime(), false), "", false, OptionalDouble.empty());
    decision =
        com.taremon.anchorlib.biology.ai.IntentRegistry.select(inputs,
            ShoreBrainContext.scope(sponge, sponge, ShoreBrainContext.physiology(inputs,
                Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY)), decisions, proposals);
    com.taremon.anchorlib.biology.ai.IntentRegistry.execute(
        decisions,
        sponge.getUUID(),
        (long) sponge.ecologicalTime(),
        decision,
        candidate -> candidate.allowed() ? "READY" : "DISALLOWED",
        candidate -> true);
    int capturedHunger = hunger, capturedEnergy = energy;
    feedingPulse = null;
    decisions.brain.pulse(
        sponge.getUUID(),
        (long) sponge.ecologicalTime(),
        0,
        () -> "READY",
        () -> {
          if (canFilter && decisions.commitment.action().equals("FEED"))
            feedingPulse = feed(sponge, level, a, cell, dt, capturedHunger, capturedEnergy);
        },
        () -> false,
        why -> decisions.accept(null, (long) sponge.ecologicalTime()));
    if (feedingPulse != null) {
      hunger = feedingPulse.hunger();
      energy = feedingPulse.energy();
      food = feedingPulse.food();
    }
    if (food > 0)
      decisions.outcome(
          new com.taremon.anchorlib.ai.ActionOutcome(
              decisions.commitment.action(),
              decisions.commitment.target(),
              com.taremon.anchorlib.ai.ActionOutcome.Kind.PARTIAL_SUCCESS,
              dt,
              0,
              food,
              0,
              "paid local food"),
          (long) sponge.ecologicalTime(),
          sponge.getUUID());
    sponge.feedingVisual(food > 0);
    if (cell.aquatic && cell.oxygenKnown)
      metabolism.respire(
          cell,
          .2,
          dt
              / sponge.genetics.profile().metabolism()
              * AnimalPhysiology.maintenance(
                  AnimalPhysiology.SPONGE,
                  hunger / 1000.,
                  foodAction.equals("REST"),
                  AnimalPhysiology.deficit(
                      AnimalPhysiology.SPONGE,
                      cell.oxygen,
                      sponge.genetics.profile().oxygenTolerance())));
    if (energy < 900) energy = EcologyMath.clamp(energy + dt / 5);
    double deficit =
        cell.oxygenKnown
            ? AnimalPhysiology.deficit(
                AnimalPhysiology.SPONGE, cell.oxygen, sponge.genetics.profile().oxygenTolerance())
            : 0;
    double severity =
        !cell.aquatic || AnimalPhysiology.depleted(metabolism.reserve)
            ? 1
            : Math.max(deficit, sponge.environmentalStrain());
    stress = AnimalPhysiology.exposure(stress, dt, severity);
    boolean severe =
        stress
            > AnimalPhysiology.day(a)
                * AnimalPhysiology.SPONGE.anoxiaGraceDays()
                * sponge.genetics.profile().resilience();
    int happiness = EcologyMath.clamp(sponge.cycleHappiness() + (severe ? -dt / 5 : dt / 10));
    sponge.cycleStats(hunger, energy, happiness);
    if (severe
        && mode != Mode.PROPAGULE
        && mode != Mode.COLLAPSE
        && sponge.ecologicalAge() >= cooldown) {
      collapse(sponge, level, a, cell);
      return;
    }
    if (mode == Mode.PROPAGULE) {
      propAge += dt;
      if (propAge > 6000 || biomass <= .001) {
        sponge.discard();
        return;
      }
      seekHost(sponge, level, a, dt);
      return;
    }
    if (mode == Mode.COLONY) {
      matureTicks += dt;
      reproduceHosted(sponge, level, a, null);
    }
    if (mode == Mode.HOSTED) {
      EntityHost(sponge, level, a, cell, dt, food);
      return;
    }
    if (food > 0 && metabolism.reserve > .04 && biomass < .8) {
      double growth =
          Math.min(metabolism.reserve - .04, food * .1 * sponge.genetics.profile().maturation());
      metabolism.reserve -= growth;
      biomass += growth;
      sponge.cycleStage(Math.min(12, Math.max(1, (int) Math.floor(biomass / .06) + 1)));
    }
  }

  private void collapse(
      PorousBody sponge, ServerLevel level, EcosystemData.Anchor a, CellResources cell) {
    mode = Mode.COLLAPSE;
    cooldown = sponge.ecologicalAge() + 12000;
    sponge.cycleRecord(
        "TERMINAL_COLLAPSE accumulated hunger/hypoxia stress="
            + stress
            + "; paid local propagules");
    if (!emitted) {
      emitted = true;
      for (int i = 0; i < 2; i++) {
        if (mass() < .08 || !BirthBudget.acquire(level, a.id)) break;
        double paid = Math.min(.12, mass() * .3);
        var child = ShoreContent.BORING_SPONGE.get().create(level);
        if (child == null) break;
        child.setPos(sponge.getX() + (i == 0 ? -.65 : .65), sponge.getY() + .08, sponge.getZ());
        child.initializeManual(a);
        child.genetics.set(
            Genome17.asexual(
                sponge.genetics.genome(),
                new Random(
                    sponge.getUUID().getLeastSignificantBits() + i + sponge.ecologicalAge())));
        child.cycle.newborn(paid);
        child.syncLifeMode();
        if (level.addFreshEntity(child)) {
          double body = Math.min(biomass, paid);
          biomass -= body;
          metabolism.reserve = Math.max(0, metabolism.reserve - (paid - body));
          EcosystemData.get(level).register(child);
          child.cycleRecord("TERMINAL_PROPAGULE parent=" + sponge.getUUID() + " paid=" + paid);
        } else a.spongeColonies.remove(child.getUUID());
      }
    }
    EcosystemData.get(level).setDirty();
  }

  private void seekHost(PorousBody sponge, ServerLevel level, EcosystemData.Anchor a, int dt) {
    if (com.taremon.shores.reef.ReefEpibionts.seek(sponge, level, a, dt)) return;
    ShellEntity target = null;
    double closest = Double.POSITIVE_INFINITY;
    int seen = 0;
    for (var shell :
        level.getEntitiesOfClass(ShellEntity.class, sponge.getBoundingBox().inflate(4))) {
      if (seen++ >= 16) break;
      if (shell.spongeId != null
          || shell.mineralFragments() == 0
          || !a.contains(shell.getX(), shell.getY(), shell.getZ())) continue;
      if (shell.owner != null
          && (!(level.getEntity(shell.owner) instanceof ArticulatedBody owner)
              || !owner.isAlive()
              || owner.morph().guild != ShoreGuilds.GASTROPOD
                  && owner.morph() != ShoreMorph.HERMIT_CRAB)) continue;
      double d = sponge.distanceToSqr(shell);
      if (d < closest) {
        closest = d;
        target = shell;
      }
    }
    Vec3 movement;
    Vec3 settlement = target == null ? surfaceSite(sponge, level, a) : null;
    if (mode != Mode.PROPAGULE) return;
    if (target == null && settlement != null)
      movement = settlement.subtract(sponge.position()).normalize().scale(.018);
    else if (target == null) {
      double angle = sponge.getUUID().getLeastSignificantBits() % 628 / 100. + propAge / 100.;
      movement = new Vec3(Math.cos(angle) * .01, .003, Math.sin(angle) * .01);
    } else movement = target.position().subtract(sponge.position()).normalize().scale(.025);
    // movement is blocks per simulation tick, not per maintenance pass.
    var flow =
        com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
            sponge,
            a.environment(level),
            com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC);
    if (!com.taremon.shores.biology.OrganismPhysics.inWater(sponge))
      flow = com.taremon.anchorlib.environment.FlowVector.ZERO;
    var effect =
        com.taremon.anchorlib.biology.environment.FlowResponse.evaluate(
            com.taremon.shores.biology.CurrentDrift.traits(target != null),
            movement.x,
            movement.y,
            movement.z,
            flow);
    sponge.setDeltaMovement(
        movement.scale(effect.speed()).add(effect.driftX(), effect.driftY(), effect.driftZ()));
    double burn = Math.min(metabolism.reserve, .0002 * dt);
    metabolism.reserve -= burn;
    cellReturn(a, level, sponge, burn);
    if (target != null
        && sponge.getBoundingBox().inflate(.03).intersects(target.getBoundingBox())) {
      host = target.getUUID();
      mode = Mode.HOSTED;
      target.spongeId = sponge.getUUID();
      sponge.attachment().attach(host, 0, 0, 0);
      sponge.cycleRecord("HOST_CONTACT shell=" + host + "; preserve owner/creator/holes");
      EcosystemData.get(level).setDirty();
    }
  }

  /** Nearby loaded supports only; attachment is committed at contact, not at detection. */
  private Vec3 surfaceSite(PorousBody sponge, ServerLevel level, EcosystemData.Anchor a) {
    long key =
        a.grid(level.dimension().location().toString())
            .cellAt(sponge.getX(), sponge.getY(), sponge.getZ());
    var in = a.spatial(level).cached(key);
    var c = a.biology.cached(key);
    if (in == null || !in.loaded || in.dirty || c == null || c.oxygen < .06) return null;
    Vec3 best = null;
    double closest = Double.POSITIVE_INFINITY;
    int tested = 0;
    for (var s : in.supports) {
      if (tested++ >= 24) break;
      var d = net.minecraft.core.Direction.from3DDataValue(s.face());
      var origin =
          new Vec3(
              a.pos.getX() + s.x() + d.getStepX() * .002,
              a.pos.getY() + s.y() + d.getStepY() * .002,
              a.pos.getZ() + s.z() + d.getStepZ() * .002);
      var wet = origin.add(d.getStepX() * .125, d.getStepY() * .125, d.getStepZ() * .125);
      if (!level.hasChunkAt(BlockPos.containing(wet))
          || !level.getFluidState(BlockPos.containing(wet)).is(net.minecraft.tags.FluidTags.WATER))
        continue;
      var shape = new CnidarianColonyShape.PolypNode(0, 0, 0, 0, 0);
      var box = CnidarianSpace.bounds(origin, s.face(), shape);
      if (!level.noCollision(sponge, box)
          || !SessileClearance.free(level, a, box, sponge.getUUID())) continue;
      double distance = wet.distanceToSqr(sponge.position());
      if (distance < .08 * .08) {
        mode = Mode.COLONY;
        sponge.setPos(origin);
        sponge.attachment().substrate(s.block());
        sponge.syncLifeMode();
        sponge.setDeltaMovement(Vec3.ZERO);
        sponge.cycleRecord("SURFACE_SETTLEMENT physical loaded contact");
        return null;
      }
      if (distance < closest) {
        closest = distance;
        best = wet;
      }
    }
    return best;
  }

  private void cellReturn(
      EcosystemData.Anchor a, ServerLevel level, PorousBody sponge, double burn) {
    a.biology
        .cell(
            a.grid(level.dimension().location().toString())
                .cellAt(sponge.getX(), sponge.getY(), sponge.getZ()))
        .add(CellResources.Resource.ABIOTIC, burn);
  }

  private void EntityHost(
      PorousBody sponge,
      ServerLevel level,
      EcosystemData.Anchor a,
      CellResources cell,
      int dt,
      double food) {
    var entity = level.getEntity(host);
    if (entity == null) return;
    if (entity instanceof com.taremon.shores.biology.ColonialHost
        && com.taremon.shores.biology.SkinColonies.valid(entity)) {
      if (!com.taremon.shores.biology.SkinColonies.followSponge(sponge)) {
        mode = Mode.COLONY;
        host = null;
        sponge.attachToSurface();
        return;
      }
      matureTicks += dt;
      reproduceHosted(sponge, level, a, null);
      if (food > 0 && metabolism.reserve > .04 && biomass < .8) {
        double growth =
            Math.min(metabolism.reserve - .04, food * .1 * sponge.genetics.profile().maturation());
        metabolism.reserve -= growth;
        biomass += growth;
        sponge.cycleStage(Math.min(12, Math.max(1, (int) Math.floor(biomass / .06) + 1)));
      }
      return;
    }
    if (!(entity instanceof ShellEntity shell) || shell.isRemoved()) {
      mode = Mode.COLONY;
      host = null;
      sponge.attachToSurface();
      return;
    }
    if (!sponge.getUUID().equals(shell.spongeId)) {
      mode = Mode.COLONY;
      host = null;
      sponge.attachToSurface();
      return;
    }
    sponge.setPos(shell.position());
    if (!cachedKind.equals(shell.kind())) {
      cachedKind = shell.kind();
      conversion = ORDERS.computeIfAbsent(shell.kind(), PorousFilterFeeding::conversionOrder);
      cursor = 0;
      lastConstructed = shell.step();
    }
    if (lastConstructed != shell.step()) {
      lastConstructed = shell.step();
      cursor = 0;
    }
    if (food <= 0 || sponge.cycleHunger() >= 900 || cell.oxygen <= .06) return;
    conversionCredit += dt / 20. * sponge.genetics.profile().maturation();
    int budget = Math.min(4, (int) conversionCredit);
    for (int i = 0; i < budget && cursor < conversion.size(); ) {
      int voxel = conversion.get(cursor++);
      if (!shell.fragmentPresent(voxel) || shell.voxels.living(voxel, shell.step())) continue;
      if (metabolism.reserve < .0005) {
        cursor--;
        break;
      }
      if (shell.replaceFragment(voxel)) {
        metabolism.reserve -= .0005;
        biomass += .0005;
        cell.add(CellResources.Resource.ABIOTIC, .002);
        conversionCredit = Math.max(0, conversionCredit - 1);
        i++;
      }
    }
    sponge.cycleStage(
        Math.min(
            12,
            Math.max(
                1,
                (int)
                    Math.ceil(
                        shell.voxels.tissue(shell.step())
                            * 12.
                            / Math.max(1, shell.voxels.presentCount(shell.step()))))));
    boolean full = shell.voxels.presentCount(shell.step()) > 0 && shell.mineralFragments() == 0;
    if (stress < 300) {
      matureTicks += dt;
      reproduceHosted(sponge, level, a, shell);
    }
  }

  private void reproduceHosted(
      PorousBody sponge, ServerLevel level, EcosystemData.Anchor a, ShellEntity shell) {
    if (matureTicks < 400 / sponge.genetics.profile().maturation()
        || sponge.ecologicalAge() < cooldown
        || metabolism.reserve < .08) return;
    Vec3 site = null;
    for (int i = 0; i < 8; i++) {
      double angle = (i + Math.floorMod(sponge.getUUID().hashCode(), 8)) * Math.PI / 4;
      Vec3 p =
          (shell == null ? sponge.position() : shell.position())
              .add(Math.cos(angle) * .7, .15, Math.sin(angle) * .7);
      var block = BlockPos.containing(p);
      if (!a.contains(p.x, p.y, p.z)
          || !level.hasChunkAt(block)
          || !level.getFluidState(block).is(net.minecraft.tags.FluidTags.WATER)) continue;
      var box =
          new net.minecraft.world.phys.AABB(p.x - .1, p.y, p.z - .1, p.x + .1, p.y + .2, p.z + .1);
      if (level.noCollision(box)
          && com.taremon.shores.biology.SessileClearance.free(level, a, box, null)) {
        site = p;
        break;
      }
    }
    if (site == null || !BirthBudget.acquire(level, a.id)) return;
    var child = ShoreContent.BORING_SPONGE.get().create(level);
    if (child == null) return;
    child.setPos(site);
    child.initializeManual(a);
    child.genetics.set(
        Genome17.asexual(
            sponge.genetics.genome(),
            new Random(sponge.getUUID().getLeastSignificantBits() ^ sponge.ecologicalAge())));
    child.cycle.newborn(.08);
    child.syncLifeMode();
    if (!level.addFreshEntity(child)) {
      a.spongeColonies.remove(child.getUUID());
      return;
    }
    metabolism.reserve -= .08;
    cooldown = sponge.ecologicalAge() + (long) (800 / sponge.genetics.profile().fertility());
    EcosystemData.get(level).register(child);
    sponge.cycleRecord("MATURE_LIVING_SHELL_PROPAGULE paid=.08 child=" + child.getUUID());
    child.cycleRecord("LIVING_SHELL_PARENT=" + sponge.getUUID());
    EcosystemData.get(level).setDirty();
  }

  /** Breadth-first adjacency follows the real surface; no centered quarter-block lattice. */
  public static List<Integer> conversionOrder(String kind) {
    var geometry = ShellGeometry.voxels(kind);
    var remaining = new LinkedHashSet<Integer>();
    for (var v : geometry) if (!v.pearl()) remaining.add(v.index());
    var order = new ArrayList<Integer>();
    while (!remaining.isEmpty()) {
      var queue = new ArrayDeque<Integer>();
      int first = remaining.iterator().next();
      remaining.remove(first);
      queue.add(first);
      while (!queue.isEmpty()) {
        int index = queue.removeFirst();
        order.add(index);
        var p = geometry.get(index);
        var it = remaining.iterator();
        while (it.hasNext()) {
          int n = it.next();
          var q = geometry.get(n);
          double dx = p.x() - q.x(), dy = p.y() - q.y(), dz = p.z() - q.z();
          if (dx * dx + dy * dy + dz * dz <= .0041) {
            it.remove();
            queue.add(n);
          }
        }
      }
    }
    return List.copyOf(order);
  }

  public void save(CompoundTag tag) {
    var t = new CompoundTag();
    t.putString("Mode", mode.name());
    t.putString("ReefSocket", reefSocket);
    t.putDouble("DetritusConsumed", detritusConsumed);
    t.putDouble("AbioticConsumed", abioticConsumed);
    t.putDouble("FoodAssimilated", foodAssimilated);
    t.putDouble("SaltEmitted", saltEmitted);
    t.putDouble("BonesConsumed", bonesConsumed);
    t.putDouble("Biomass", biomass);
    t.putDouble("Stress", stress);
    t.putDouble("ConversionCredit", conversionCredit);
    t.putLong("Cooldown", cooldown);
    t.putLong("PropAge", propAge);
    t.putLong("CollapseAge", collapseAge);
    t.putLong("MatureTicks", matureTicks);
    t.putBoolean("Emitted", emitted);
    if (host != null) t.putUUID("Host", host);
    metabolism.save(t);
    t.putDouble("HungerPhysiologyCredit", hungerPhysiologyCredit);
    decisions.save(t);
    tag.put("FilterColony", t);
  }

  public void load(CompoundTag tag) {
    // Compatibility reader only: persisted 0.5 saves used the old implementation's class name.
    // Never use that name for a capability, a decision rule, or new writes.
    String key = tag.contains("FilterColony") ? "FilterColony" : "SpongeCycle";
    if (!tag.contains(key)) return;
    var t = tag.getCompound(key);
    decisions.load(t, "", "", 0);
    mode = Mode.valueOf(t.getString("Mode"));
    reefSocket = t.getString("ReefSocket");
    detritusConsumed = CellResources.safe(t.getDouble("DetritusConsumed"));
    abioticConsumed = CellResources.safe(t.getDouble("AbioticConsumed"));
    foodAssimilated = CellResources.safe(t.getDouble("FoodAssimilated"));
    saltEmitted = CellResources.safe(t.getDouble("SaltEmitted"));
    bonesConsumed = CellResources.safe(t.getDouble("BonesConsumed"));
    biomass = CellResources.safe(t.getDouble("Biomass"));
    stress = CellResources.safe(t.getDouble("Stress"));
    conversionCredit = CellResources.safe(t.getDouble("ConversionCredit"));
    cooldown = Math.max(0, t.getLong("Cooldown"));
    propAge = Math.max(0, t.getLong("PropAge"));
    collapseAge = Math.max(0, t.getLong("CollapseAge"));
    matureTicks = Math.max(0, t.getLong("MatureTicks"));
    emitted = t.getBoolean("Emitted");
    host = t.hasUUID("Host") ? t.getUUID("Host") : null;
    metabolism.load(t);
    hungerPhysiologyCredit = CellResources.clamp(t.getDouble("HungerPhysiologyCredit"));
    conversion = List.of();
    cachedKind = "";
    cursor = 0;
  }
}
