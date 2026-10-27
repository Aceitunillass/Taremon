package com.taremon.shores.reef;

import com.google.gson.JsonObject;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.anchorlib.biology.locomotion.LocomotionMode;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.anchorlib.biology.reproduction.*;
import com.taremon.anchorlib.time.*;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One free population per cell/morph with genetic cohorts; hosted populations retain their
 * association.
 */
public final class ReefSymbiontEntity extends com.taremon.shores.entity.InterpolatedEntity
    implements BiologicalOrganism {
  public com.taremon.anchorlib.biology.organism.CreatureCapabilities capabilities() {
    return PlanktonMorph.PHYTOPLANKTON.traits();
  }

  private static final EntityDataAccessor<Boolean> HOSTED =
      SynchedEntityData.defineId(ReefSymbiontEntity.class, EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<Float>
      MASS = SynchedEntityData.defineId(ReefSymbiontEntity.class, EntityDataSerializers.FLOAT),
      HEALTH = SynchedEntityData.defineId(ReefSymbiontEntity.class, EntityDataSerializers.FLOAT),
      SPEED = SynchedEntityData.defineId(ReefSymbiontEntity.class, EntityDataSerializers.FLOAT);
  private static final EntityDataAccessor<Integer> COLOR =
      SynchedEntityData.defineId(ReefSymbiontEntity.class, EntityDataSerializers.INT);
  public final ReefSymbiosis state = new ReefSymbiosis();
  public final GeneticState genetics;
  private final AnimalLifeHistory life;
  private final AnimalReproduction reproduction = new AnimalReproduction();
  private final BiologicalDecisionState decisions = new BiologicalDecisionState();
  private final SimulationTime clock = new SimulationTime();
  private PopulationGenetics population;
  private boolean populationReady;
  private EcosystemData.Anchor indexedAnchor;
  private long indexedCell;

  public PopulationGenetics populationGenetics() {
    if (!populationReady) {
      population = new PopulationGenetics(getUUID().getLeastSignificantBits());
      population.reset(genetics.genome());
      populationReady = true;
    }
    return population;
  }

  private void unindex() {
    if (indexedAnchor != null) {
      indexedAnchor.freeSymbiontPopulations.remove(indexedCell, getUUID());
      indexedAnchor = null;
    }
  }

  /** One free population of this morph per cell; hosted populations retain their host identity. */
  public ReefSymbiontEntity coalesce(EcosystemData.Anchor a) {
    if (isRemoved() || !(level() instanceof ServerLevel l)) return this;
    if (host != null
        || state.mass <= 0
        || state.health <= 0
        || !a.contains(getX(), getY(), getZ())) {
      unindex();
      return this;
    }
    long key = a.grid(l.dimension().location().toString()).cellAt(getX(), getY(), getZ());
    if (indexedAnchor != a || indexedCell != key) {
      unindex();
      indexedAnchor = a;
      indexedCell = key;
    }
    UUID id = a.freeSymbiontPopulations.get(key);
    var entity = id == null ? null : l.getEntity(id);
    if (entity instanceof ReefSymbiontEntity existing
        && existing != this
        && !existing.isRemoved()
        && existing.host == null
        && existing.state.health > 0
        && a.id.equals(existing.ecosystemId)
        && a.grid(l.dimension().location().toString())
                .cellAt(existing.getX(), existing.getY(), existing.getZ())
            == key) {
      double total = existing.state.mass + state.mass;
      if (!Double.isFinite(total))
        throw new IllegalStateException("Non-finite symbiont population");
      double weight = total > 0 ? state.mass / total : 0;
      if (weight > 0) existing.decisions.adaptation.discardObservation();
      existing.populationGenetics().mix(populationGenetics(), weight);
      existing.state.health += (state.health - existing.state.health) * weight;
      existing.state.pigment += (state.pigment - existing.state.pigment) * weight;
      existing.state.behavior.blend(state.behavior, weight);
      existing.state.transferred += state.transferred;
      existing.state.totalFixed += state.totalFixed;
      existing.state.mass = total;
      state.mass = 0;
      credited = true;
      a.participants.remove(getUUID());
      var old = a.observations.subjects.get(getUUID());
      if (old != null) {
        a.observations.subjects.update(
            old.id(),
            old.type(),
            old.kind(),
            false,
            false,
            old.x(),
            old.y(),
            old.z(),
            a.clock.now());
        a.observations.subjects.departed(old.id(), true);
      }
      discard();
      existing.sync();
      EcosystemData.get(l).setDirty();
      return existing;
    }
    a.freeSymbiontPopulations.put(key, getUUID());
    return this;
  }

  public double visualTicks;
  public UUID ecosystemId, host, parent;
  private Vec3 destination;
  private long lastPass, nextDivision;
  private boolean credited;
  private NormalizedUtility.Decision decision = new NormalizedUtility.Decision(null, List.of());
  private double light = .5, temperature = .5;
  private String activity = "PHOTOSYNTHESIZE";

  public ReefSymbiontEntity(EntityType<? extends ReefSymbiontEntity> t, Level l) {
    super(t, l);
    genetics = new GeneticState(getUUID().getLeastSignificantBits());
    life = new AnimalLifeHistory(false, getUUID().getLeastSignificantBits());
    setNoGravity(true);
  }

  protected void defineSynchedData(SynchedEntityData.Builder b) {
    b.define(HOSTED, false);
    b.define(MASS, .12f);
    b.define(HEALTH, 1f);
    b.define(SPEED, 0f);
    b.define(COLOR, 0);
  }

  public void initialize(EcosystemData.Anchor a, double mass) {
    ecosystemId = a.id;
    state.mass = Math.max(0, mass);
    a.participants.register(this);
    sync();
  }

  private void sync() {
    entityData.set(HOSTED, host != null);
    entityData.set(MASS, (float) state.mass);
    entityData.set(HEALTH, (float) state.pigment);
    entityData.set(COLOR, genetics.genome().value(Genome17.Locus.PHENOTYPIC_VARIANT));
  }

  public int color() {
    return ReefSymbiosis.modulation(entityData.get(COLOR), pigmentation()) & 0xffffff;
  }

  public float pigmentation() {
    return entityData.get(HEALTH);
  }

  public float visibleMass() {
    return entityData.get(MASS);
  }

  public boolean hosted() {
    return entityData.get(HOSTED);
  }

  public void tick() {
    super.tick();
    if (level().isClientSide) {
      visualTicks += ecologicalRate();
      return;
    }
    var l = (ServerLevel) level();
    var a = EcosystemData.get(l).anchors.get(ecosystemId);
    if (a == null) {
      entityData.set(SPEED, 0f);
      return;
    }
    a.participants.register(this);
    if (coalesce(a) != this) return;
    int dt = clock.advance(a.paused() ? 0 : a.clock.deltaUnits());
    entityData.set(SPEED, a.paused() ? 0f : (float) a.clock.speed());
    if (dt == 0) return;
    ReefEchinodermEntity reef = null;
    if (host != null) {
      // A hosted cohort never resumes an old free-swimming destination on release.
      destination = null;
      var e = l.getEntity(host);
      if (e == null) {
        lastPass = clock.now();
        return;
      }
      if (e instanceof ReefEchinodermEntity r && r.isAlive()
          && getUUID().equals(r.symbiontId)
          && Objects.equals(ecosystemId, r.anchorId())) {
        // Both sides must still identify the same hosted cohort. A live reef that
        // has transferred its slot must not tow or feed an obsolete population.
        reef = r;
        setPos(r.position().add(0, .1, 0));
      } else host = null;
    }
    if (host == null) {
      var v =
          com.taremon.anchorlib.biology.environment.FlowLocomotion.motion(
              this,
              this,
              a.environment(l),
              destination == null || !state.behavior.mayMove()
                  || decisions.commitment.action().equals("SYMBIOSIS")
                  ? Vec3.ZERO
                  : destination
                      .subtract(position())
                      .normalize()
                      .scale(Math.min(destination.distanceTo(position()), .004 * dt)),
              dt);
      if (a.contains(getX() + v.x, getY() + v.y, getZ() + v.z)
          && l.hasChunkAt(net.minecraft.core.BlockPos.containing(position().add(v)))) {
        var before = position();
        move(MoverType.SELF, v);
        state.behavior.moved(position().distanceTo(before) / 3);
        if (destination != null && destination.distanceToSqr(position()) < .04) destination = null;
      }
    }
    if (coalesce(a) != this) return;
    if (!SimulationWorkGate.maintenance(l.getGameTime(), getUUID(), 20)) return;
    double elapsed = clock.now() - lastPass;
    lastPass = clock.now();
    long key = a.grid(l.dimension().location().toString()).cellAt(getX(), getY(), getZ());
    var c = a.biology.cached(key);
    if (c == null || !c.known) return;
    var env = a.environment(l);
    var f = env.cached(key);
    var le = env.cachedLight(key);
    if (!le.available() || !f.temperature().available()) return;
    light = le.value();
    temperature = f.temperature().value();
    double readiness =
        a.solar() == null ? 1 : BiologyStore.coralReadiness(a.solar().state().phase());
    var candidates = new ArrayList<NormalizedUtility.Candidate>();
    candidates.add(
        new NormalizedUtility.Candidate(
            "PHOTOSYNTHESIZE",
            "",
            Genome17.Primary.RESOURCE,
            1,
            Math.min(1, .4 + state.behavior.hunger),
            .001,
            0,
            0,
            0,
            0,
            light > 0 && readiness > .1,
            "effective local light"));
    candidates.add(
        new NormalizedUtility.Candidate(
            "RESPIRATORY_REST",
            "",
            Genome17.Primary.ENERGY,
            1,
            .9,
            0,
            0,
            0,
            0,
            0,
            light <= 0
                || readiness <= .1
                || state.health < .2
                || state.behavior.resting && !(light * 1.25 * readiness >= .12 && c.abiotic > 0),
            "continuous paid respiration"));
    var contact =
        host == null
            ? l
                .getEntitiesOfClass(ReefEchinodermEntity.class, getBoundingBox().inflate(.6))
                .stream()
                .filter(
                    r ->
                        r.settled()
                            && r.symbiontId == null
                            && Objects.equals(ecosystemId, r.anchorId()))
                .findFirst()
                .orElse(null)
            : null;
    candidates.add(
        new NormalizedUtility.Candidate(
            "SYMBIOSIS",
            contact == null ? "" : contact.getUUID().toString(),
            Genome17.Primary.RESOURCE,
            1,
            Math.min(1, .5 + state.behavior.hunger),
            .001,
            0,
            0,
            0,
            0,
            contact != null,
            "optional local contact with a compatible unoccupied host; independent life remains viable"));
    var inputs = decisionInputs();
    decision = populationGenetics().choose(inputs,
        com.taremon.shores.biology.ShoreBrainContext.scope(this, inputs), decisions, candidates);
    // Acceptance now shares the physical preflight and bounded fallback of other hosts.
    // A SYMBIOSIS proposal is not permission to attach until its particular observed
    // host is still loaded, eligible and within the original local contact radius.
    var accepted = IntentRegistry.execute(decisions, getUUID(), clock.now(), decision, candidate -> {
      if (!candidate.allowed()) return "DISALLOWED";
      if (!candidate.action().equals("SYMBIOSIS")) return "READY";
      if (contact == null || host != null
          || !contact.getUUID().toString().equals(candidate.target())
          || !contact.isAlive() || !contact.settled()
          || contact.isRemoved() || contact.symbiontId != null
          || !Objects.equals(ecosystemId, contact.anchorId())
          || !getBoundingBox().inflate(.6).intersects(contact.getBoundingBox()))
        return "TARGET_LOST";
      return "READY";
    }, candidate -> true);
    // Inspector and downstream observers report the *executed/preflighted* winner,
    // not a candidate that was rejected after the initial arbitration.
    decision = new NormalizedUtility.Decision(accepted, decision.evaluations(), decision.emergency());
    activity = decisions.commitment.action();
    if (activity.equals("SYMBIOSIS")) destination = null;
    state.advance(
        c,
        light,
        temperature,
        activity.equals("RESPIRATORY_REST") ? 0 : readiness,
        elapsed,
        host == null ? Double.MAX_VALUE : .8);
    populationGenetics().grow(state.flux.growth, state.mass);
    life.ingest(state.flux.growth);
    life.advance(
        elapsed,
        clock.now(),
        hungerScore(),
        energyScore(),
        healthScore(),
        0,
        genetics.profile(),
        5600,
        () -> true);
    if (reef != null) reef.receivePhotosynthate(this);
    // Every accepted activity now has one shared execution lifecycle. Continuous
    // photosynthesis/respiration remain *measured physiological flux* in state.advance,
    // not fabricated success events from an empty executor callback.
    // Only SYMBIOSIS has a discrete physical motor: verified host acquisition.
    if (!activity.isEmpty()) {
      var physicalContact = activity.equals("SYMBIOSIS") ? contact : null;
      AnimalBehavior.pulse(this, this,
          physicalContact == null ? null : physicalContact.position(), .6,
          () -> {
            if (physicalContact != null
                && host == null && physicalContact.isAlive() && physicalContact.settled()
                && physicalContact.symbiontId == null
                && Objects.equals(ecosystemId, physicalContact.anchorId())
                && getBoundingBox().inflate(.6).intersects(physicalContact.getBoundingBox()))
              physicalContact.acquire(this);
          },
          why -> {
            decisions.accept(null, clock.now());
            activity = "RESPIRATORY_REST";
          });
    }
    // Route exploration is a subordinate motor only when no host-contact action owns
    // the body. Passive environmental drift is still applied by FlowLocomotion.
    if (host == null && !activity.equals("SYMBIOSIS") && state.behavior.mayMove())
      seekLocal(l, a, c, key);
    if (state.mass < .00001 || state.health <= 0) {
      discard();
      return;
    }
    if (host != null
        && life.stage() == AnimalLifeHistory.AgeStage.ADULT
        && state.mass >= .2
        && state.health > .7
        && clock.now() >= nextDivision) {
      var child = split(l, a, .05, null);
      if (child != null)
        nextDivision = clock.now() + (long) (5600 / genetics.profile().fertility());
    }
    sync();
    EcosystemData.get(l).setDirty();
  }

  /** The physical candidate inventory stays bounded to six visible, loaded neighbors.
   * The existing light/food threshold and obstruction check remain physical gates; among
   * viable opportunities the common arbiter, not a local best-score loop, chooses a route.
   * The route only steers the free population: photosynthesis and biomass accounting stay
   * in the original physiological owner. No extra agent or per-particle memory is created. */
  private void seekLocal(ServerLevel l, EcosystemData.Anchor a, CellResources current, long key) {
    double baseline = PlanktonBehavior.score(current, false, light);
    var routes = new ArrayList<ActionArbiter.Proposal>(6);
    var locations = new HashMap<com.taremon.anchorlib.ai.TargetKey, Vec3>(6);
    for (var dir : net.minecraft.core.Direction.values()) {
      var at = position().add(dir.getStepX() * 3, dir.getStepY() * 3, dir.getStepZ() * 3);
      var pos = net.minecraft.core.BlockPos.containing(at);
      if (!a.contains(at.x, at.y, at.z)
          || !l.hasChunkAt(pos)
          || !l.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)) continue;
      long destinationCell = a.grid(l.dimension().location().toString())
          .cellAt(at.x, at.y, at.z);
      var candidate = a.biology.cached(destinationCell);
      var sample = a.environment(l).cachedLight(destinationCell);
      if (candidate == null || !candidate.known || !candidate.aquatic || !sample.available())
        continue;
      double value = PlanktonBehavior.score(candidate, false, sample.value());
      if (!(value > baseline + .035)
          || l.clip(new net.minecraft.world.level.ClipContext(
                  position(), at,
                  net.minecraft.world.level.ClipContext.Block.COLLIDER,
                  net.minecraft.world.level.ClipContext.Fluid.NONE, this))
              .getType() != net.minecraft.world.phys.HitResult.Type.MISS) continue;
      var target = new com.taremon.anchorlib.ai.TargetKey.BlockTarget(pos.asLong());
      // The biology score lies within [-.6,1.25]. Affine normalization preserves ranking
      // without allowing raw light, oxygen or risk to escape the arbiter's score domain.
      double normalized = Math.max(0, Math.min(1, (value + .6) / 1.85));
      var offer = new com.taremon.anchorlib.ai.UtilityEngine.ActionProposal(
          "MIGRATE", target, "LOCAL_ROUTE", normalized, 0, 0, 0, 0, 0,
          com.taremon.anchorlib.ai.UtilityEngine.Profile.LOCOMOTION, true, "", false);
      routes.add(new ActionArbiter.Proposal(offer, normalized, normalized, 0));
      locations.put(target, at);
    }
    if (routes.isEmpty()) return;
    var resolution = BrainPipeline.minimal(
        BrainProfiles.of(morph()), InstinctSignals.NONE, routes,
        com.taremon.anchorlib.ai.UtilityEngine.Commitment.empty(), clock.now());
    if (resolution.selection().chosen() != null) {
      var target = resolution.selection().chosen().proposal().target();
      Vec3 selected = locations.get(target);
      if (selected != null) destination = selected;
    }
  }

  public ReefSymbiontEntity split(
      ServerLevel l, EcosystemData.Anchor a, double amount, ReefEchinodermEntity target) {
    if (!(amount > 0) || state.mass < amount + .005 || target != null && target.symbiontId != null)
      return null;
    var child = ShoreContent.REEF_SYMBIONT.get().create(l);
    if (child == null) return null;
    Vec3 at = target == null ? null : target.position();
    if (at == null) {
      for (var offset :
          List.of(
              new Vec3(.3, .1, 0),
              new Vec3(-.3, .1, 0),
              new Vec3(0, .1, .3),
              new Vec3(0, .1, -.3),
              new Vec3(0, .35, 0))) {
        var p = position().add(offset);
        var pos = net.minecraft.core.BlockPos.containing(p);
        child.setPos(p);
        if (a.contains(p.x, p.y, p.z)
            && l.hasChunkAt(pos)
            && l.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)
            && l.noCollision(child)) {
          at = p;
          break;
        }
      }
    }
    if (at == null || !BirthBudget.acquire(l, a.id)) return null;
    child.setPos(at);
    child.genetics.set(
        Genome17.asexual(
            populationGenetics()
                .sample(new Random(getUUID().getLeastSignificantBits() ^ clock.now()).nextDouble()),
            new Random(getUUID().getLeastSignificantBits() ^ clock.now())));
    child.parent = getUUID();
    child.life.newborn();
    child.initialize(a, amount);
    child.state.health = state.health;
    child.state.pigment = state.pigment;
    child.state.behavior.blend(state.behavior, 1);
    if (!l.addFreshEntity(child)) {
      a.participants.remove(child.getUUID());
      return null;
    }
    state.mass -= amount;
    if (target != null) target.acquire(child);
    child.sync();
    return child;
  }

  @Override
  public void push(net.minecraft.world.entity.Entity other) {
    /* Passive overlap is not a force. */
  }

  @Override
  public void remove(RemovalReason reason) {
    unindex();
    if (reason.shouldDestroy() && level() instanceof ServerLevel l) {
      var a = EcosystemData.get(l).anchors.get(ecosystemId);
      // Detritus is paid exactly once, only while physically inside the Anchor.
      // Host ownership and participant removal must not depend on that payment:
      // an already credited or out-of-bounds symbiont is still being destroyed.
      if (!credited && a != null && a.contains(getX(), getY(), getZ())) {
        a.biology
            .cell(a.grid(l.dimension().location().toString()).cellAt(getX(), getY(), getZ()))
            .add(CellResources.Resource.DETRITUS, state.mass);
        state.mass = 0;
        credited = true;
      }
      if (a != null) a.participants.remove(getUUID());
      if (host != null
          && l.getEntity(host) instanceof ReefEchinodermEntity r
          && getUUID().equals(r.symbiontId)) r.symbiontId = null;
    }
    super.remove(reason);
  }

  public boolean isPickable() {
    return !hosted() && !isRemoved();
  }

  protected void addAdditionalSaveData(CompoundTag t) {
    genetics.save(t);
    t.put("SymbiontPopulationGenetics", populationGenetics().save());
    life.save(t);
    state.save(t);
    reproduction.save(t);
    decisions.save(t);
    t.putString("SymbiontActivity", activity);
    if (ecosystemId != null) t.putUUID("Ecosystem", ecosystemId);
    if (host != null) t.putUUID("SymbioticHost", host);
    if (parent != null) t.putUUID("PopulationParent", parent);
    t.putLong("SimulationUnits", clock.units());
    t.putLong("LastSymbiontPass", lastPass);
    t.putLong("NextDivision", nextDivision);
    t.putBoolean("MassCredited", credited);
  }

  protected void readAdditionalSaveData(CompoundTag t) {
    unindex();
    genetics.load(t, getUUID().getLeastSignificantBits());
    population = new PopulationGenetics(getUUID().getLeastSignificantBits());
    population.reset(genetics.genome());
    if (t.contains("SymbiontPopulationGenetics"))
      population.load(t.getCompound("SymbiontPopulationGenetics"));
    populationReady = true;
    life.load(t);
    state.load(t);
    ecosystemId = t.hasUUID("Ecosystem") ? t.getUUID("Ecosystem") : null;
    host = t.hasUUID("SymbioticHost") ? t.getUUID("SymbioticHost") : null;
    parent = t.hasUUID("PopulationParent") ? t.getUUID("PopulationParent") : null;
    clock.restore(t.getLong("SimulationUnits"));
    lastPass = t.getLong("LastSymbiontPass");
    nextDivision = t.getLong("NextDivision");
    credited = t.getBoolean("MassCredited");
    reproduction.load(t);
    activity =
        t.contains("SymbiontActivity") ? t.getString("SymbiontActivity") : "RESPIRATORY_REST";
    decisions.load(t, activity, Objects.toString(host, ""), clock.now());
    sync();
  }

  public JsonObject inspectFields() {
    var j = new JsonObject();
    j.addProperty("Population mass", state.mass);
    j.addProperty(
        "Representation",
        host == null
            ? "One aggregate population per cell and morph"
            : "Host-associated population");
    j.add("Population genetics", populationGenetics().inspect());
    j.addProperty("Hunger", state.behavior.hunger);
    j.addProperty("Energy", state.behavior.energy);
    j.addProperty("Happiness", state.behavior.happiness);
    j.addProperty("Independent population", host == null);
    j.addProperty("Population health", state.health);
    j.addProperty("Pigmentation", state.pigment);
    j.addProperty("Host", Objects.toString(host, "none"));
    j.addProperty("Population parent", Objects.toString(parent, "none"));
    j.addProperty("Photosynthate transferred", state.transferred);
    state.flux.inspect(j);
    return j;
  }

  public ReefSymbiontMorph morph() {
    return ReefSymbiontMorph.REEF_SYMBIONT;
  }

  public UUID ecologicalId() {
    return getUUID();
  }

  public UUID anchorId() {
    return ecosystemId;
  }

  public double ecologicalX() {
    return getX();
  }

  public double ecologicalY() {
    return getY();
  }

  public double ecologicalZ() {
    return getZ();
  }

  public boolean ecologicallyActive() {
    return !isRemoved();
  }

  public long ecologicalAge() {
    return clock.now();
  }

  public double ecologicalTime() {
    return clock.units() / 2.;
  }

  public double ecologicalRate() {
    return entityData.get(SPEED);
  }

  public boolean mobile() {
    return !hosted();
  }

  public double hungerScore() {
    return state.behavior.hunger;
  }

  public double energyScore() {
    return state.behavior.energy;
  }

  public double happinessScore() {
    return state.behavior.happiness;
  }

  public double healthScore() {
    return state.health;
  }

  public String readableLabel() {
    return "Reef Symbiont " + getUUID().toString().substring(0, 6);
  }

  public BiologicalDecisionState decisionState() {
    return decisions;
  }

  public GeneticState geneticState() {
    return genetics;
  }

  public AnimalLifeHistory lifeHistoryState() {
    return life;
  }

  public AnimalReproduction reproductionState() {
    return reproduction;
  }

  public Set<LocomotionMode> locomotionModes() {
    return Set.of(currentLocomotionMode());
  }

  public LocomotionMode currentLocomotionMode() {
    return hosted() ? LocomotionMode.SESSILE : LocomotionMode.AQUATIC;
  }

  public String biologicalIntent() {
    return activity;
  }

  public String biologicalAction() {
    return activity;
  }

  @Override
  public boolean biologicalActionComplete() {
    // Contact completion is observed from the real host link, never from proposal acceptance.
    if (decisions.commitment.action().equals("SYMBIOSIS"))
      return decisions.commitment.target()
          instanceof com.taremon.anchorlib.ai.TargetKey.EntityTarget target
          && target.id().equals(host);
    return BiologicalOrganism.super.biologicalActionComplete();
  }


  public String biologicalTarget() {
    return Objects.toString(host, "");
  }

  public NormalizedUtility.Decision biologicalDecision() {
    return decision;
  }

  public JsonObject biologicalSuitability() {
    var j = new JsonObject();
    j.addProperty("score", state.health * light);
    j.addProperty("limitingFactor", light <= 0 ? "light" : "temperature / nutrients");
    return j;
  }
}
