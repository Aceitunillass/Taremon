package com.taremon.shores.fauna;

import com.taremon.anchorlib.ai.ActionOutcome;
import com.taremon.anchorlib.ai.TargetKey;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.anchorlib.biology.locomotion.LocomotionMode;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/**
 * Species capabilities on the established Fauna physiology, Utility, learning and persistence
 * cycle.
 */
public final class ForagingBody extends MetabolicBody implements ColonialHost {
  private static final EntityDataAccessor<String> SKIN_ALGAE =
      SynchedEntityData.defineId(ForagingBody.class, EntityDataSerializers.STRING);

  public String algaeVisual() {
    return entityData.get(SKIN_ALGAE);
  }

  public void algaeVisual(String s) {
    entityData.set(SKIN_ALGAE, s);
  }

  private static final EntityDataAccessor<Float> FEED_PHASE =
      SynchedEntityData.defineId(ForagingBody.class, EntityDataSerializers.FLOAT);
  private static final EntityDataAccessor<Integer> UNDER =
      SynchedEntityData.defineId(ForagingBody.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Float>
      META = SynchedEntityData.defineId(ForagingBody.class, EntityDataSerializers.FLOAT),
      BURIAL = SynchedEntityData.defineId(ForagingBody.class, EntityDataSerializers.FLOAT);
  public final FamilyColonyState familyColony = new FamilyColonyState();
  private Entity foodTarget, curiosity;
  private List<ForagingBody> shoal = List.of();
  private double isolationFear;
  private long lastOralBite;
  private ForagingBody mother, calf;
  private Vec3 surface, nest, undergroundGoal, burrowSite;
  private UUID guardedClutch;
  private final ArrayDeque<BlockPos> tunnel = new ArrayDeque<>();
  private int burrow;
  private double air = 1, waste, lungeFoodAtStart;
  private long metaStart = -1, nextDeposit, nextCall, slimeUntil, tailUntil;
  private UUID attacker;
  private static final List<Socket> WHALE = whaleSockets(false),
      CALF = whaleSockets(true),
      RAY = raySockets(1),
      RAY_BABY = raySockets(.5);

  public ForagingBody(EntityType<? extends MetabolicBody> t, Level l, FaunaMorph m) {
    super(t, l, m);
    if (m == FaunaMorph.BLUE_WHALE) bodyMass = 24;
    else if (m == FaunaMorph.STINGRAY) bodyMass = 2;
    refreshDimensions();
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder b) {
    super.defineSynchedData(b);
    b.define(SKIN_ALGAE, "[]");
    b.define(UNDER, 0);
    b.define(FEED_PHASE, -1f);
    b.define(META, 1f);
    b.define(BURIAL, 0f);
  }

  private long metaReceived;
  private float metaAtReceive = 1;

  @Override
  public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
    super.onSyncedDataUpdated(key);
    if (key == META) {
      metaAtReceive = entityData.get(META);
      metaReceived = tickCount;
      refreshDimensions();
    }
  }

  public float visualMetamorphosis(float partial) {
    if (!level().isClientSide || metaAtReceive <= 0 || metaAtReceive >= 1) return metamorphosis();
    return Math.min(
        1, metaAtReceive + (float) ((tickCount + partial - metaReceived) * speed() / 80));
  }

  public boolean whale() {
    return morph == FaunaMorph.BLUE_WHALE;
  }

  public boolean ray() {
    return morph == FaunaMorph.STINGRAY;
  }

  public boolean hag() {
    return morph != null && morph.hagfish();
  }

  public boolean fish() {
    return morph == FaunaMorph.FORAGER_FISH;
  }

  @Override
  public boolean canBeCollidedWith() {
    return !whale() && super.canBeCollidedWith();
  }

  @Override
  public boolean isPushable() {
    return !OrganismObstacles.buried(this) && super.isPushable();
  }

  @Override
  public boolean canCollideWith(Entity other) {
    return !OrganismObstacles.buried(this)
        && !OrganismObstacles.buried(other)
        && super.canCollideWith(other);
  }

  public float metamorphosis() {
    return entityData.get(META);
  }

  public float burial() {
    return entityData.get(BURIAL);
  }

  public boolean fullyBuried() {
    return hag() && (level().isClientSide ? entityData.get(UNDER) == 2 : burrow == 2);
  }

  public boolean nursingDependent() {
    return whale() && baby() && lifeHistory.development() < .35;
  }

  @Override
  public boolean baby() {
    return super.baby() || morph != null && morph.zooid() && metamorphosis() < 1;
  }

  @Override
  public EntityDimensions getDefaultDimensions(Pose p) {
    if (morph == null || entityData == null) return super.getDefaultDimensions(p);
    return EntityDimensions.scalable(
        whale()
            ? (baby() ? 16 / 16f : 32 / 16f)
            : ray()
                ? (baby() ? 12 / 16f : 22 / 16f)
                : fish()
                    ? (baby() ? .875f : 1.875f)
                    : hag()
                        ? (morph.deep() ? (baby() ? 2.25f : 5f) : (baby() ? 1.25f : 2.5f))
                        : baby() ? .1875f : morph == FaunaMorph.ZOOID_KRILL ? .875f : .625f,
        whale()
            ? (baby() ? 16 / 16f : 2f)
            : ray()
                ? (baby() ? .1875f : .375f)
                : fish() ? (baby() ? .375f : .875f) : hag() ? .375f : baby() ? .125f : .4375f);
  }

  @Override
  protected boolean maturationClearance() {
    return whale()
        ? level().noCollision(this, WhaleBodyBounds.at(position(), false, getYRot()))
        : !hag()
            || level()
                .noCollision(
                    this, HagfishBodyBounds.at(position(), false, getYRot(), morph.deep()));
  }

  @Override
  public boolean fudgePositionAfterSizeChange(EntityDimensions previous) {
    if (whale() && level().noCollision(this, getBoundingBox())) return true;
    return super.fudgePositionAfterSizeChange(previous);
  }

  @Override
  protected AABB makeBoundingBox() {
    return morph != null && entityData != null && whale()
        ? WhaleBodyBounds.at(position(), baby(), getYRot())
        : hag()
            ? HagfishBodyBounds.at(position(), baby(), getYRot(), morph.deep())
            : super.makeBoundingBox();
  }

  @Override
  public void setYRot(float yaw) {
    if (morph != null && entityData != null && whale()) {
      var box = WhaleBodyBounds.at(position(), baby(), yaw);
      if (!level().isClientSide
          && level().hasChunkAt(blockPosition())
          && !level().noCollision(this, box)) return;
      super.setYRot(yaw);
      setBoundingBox(box);
      return;
    }
    if (morph != null && entityData != null && hag() && burrow == 0) {
      yaw =
          BodyClearance.turn(
              this, yaw, r -> HagfishBodyBounds.at(position(), baby(), r, morph.deep()));
    }
    super.setYRot(yaw);
    if (morph != null && entityData != null && hag()) setBoundingBox(makeBoundingBox());
  }

  @Override
  public void born(Genome17 g, UUID mom, UUID dad, double paid) {
    super.born(g, mom, dad, paid);
    metaStart = -1;
    entityData.set(META, morph.zooid() ? 0f : 1f);
    refreshDimensions();
  }

  @Override
  protected boolean reproductiveReady() {
    return !(morph.zooid() && metamorphosis() < 1) && clutch() == null && super.reproductiveReady();
  }

  @Override
  protected boolean compatible(BiologicalOrganism other) {
    if (!super.compatible(other)) return false;
    if (fish()) {
      var male =
          lifeHistory.sex() == AnimalLifeHistory.Sex.MALE
              ? this
              : other instanceof ForagingBody e ? e : null;
      return male != null && male.findNest() != null;
    }
    return true;
  }

  @Override
  protected void respire(double dt) {
    if (!whale()) {
      super.respire(dt);
      return;
    }
    air = unit(air - dt / airCapacityTicks());
    metabolism.expendInAir(
        cell,
        baby() ? .35 : .72,
        dt
            / genetics.profile().metabolism()
            * AnimalPhysiology.maintenance(
                physiology(), hunger, AnimalPhysiology.resting(action), oxygenDose()));
  }

  /**
   * A reference genome stores one configured local day of atmospheric air; physiology still
   * applies.
   */
  private double airCapacityTicks() {
    var a = anchor();
    double day =
        a != null && a.solar() != null
            ? a.solar().dayLength()
            : com.taremon.anchorlib.environmentmodule.sky.LocalSunConfig.DAY_LENGTH.get();
    return day * genetics.profile().metabolism();
  }

  /** Begin before the remaining safe reserve is smaller than a conservative ascent/route budget. */
  private double surfaceTravelTicks() {
    var a = anchor();
    double distance =
        surface != null
            ? position().distanceTo(surface)
            : a == null
                ? 0
                : Math.max(0, a.pos.getY() + a.geometry.maxBlockExclusive() - blowhole().y);
    return 120 + 2 * distance / morph.speed;
  }

  private double surfaceLeadTicks() {
    return Math.min(airCapacityTicks() * .85,
        Math.max(airCapacityTicks() * .25, surfaceTravelTicks()));
  }

  private boolean surfaceUrgent() {
    return (air - .03) * airCapacityTicks() <= surfaceLeadTicks()
        || Set.of("SURFACE", "BREATHE").contains(action) && air < .99;
  }

  @Override
  public InstinctSignals decisionPhysiology(DecisionContext.BiologicalInputs inputs) {
    var signals = new ArrayList<>(super.decisionPhysiology(inputs).signals());
    if (!whale()) return new InstinctSignals(signals);
    signals.removeIf(s -> s.hazard() == InstinctSignals.Hazard.RESPIRATION);
    // Keep the established capacity, .03 safe reserve and route-lead model unchanged.
    // Early pressure is negotiable; insufficient reserve for the existing ascent budget is not.
    signals.add(new InstinctSignals.Signal(InstinctSignals.Hazard.RESPIRATION,
        (air - .03) * airCapacityTicks() <= surfaceTravelTicks()
                || inputs.interruption().equals("HYPOXIA") ? InstinctSignals.Urgency.CRITICAL
            : surfaceUrgent() ? InstinctSignals.Urgency.URGENT : InstinctSignals.Urgency.ELEVATED,
        Math.max(0, Math.min(1, 1 - air)), Math.max(0, (air - .03) * airCapacityTicks()),
        Set.of("SURFACE", "BREATHE"), "Measured atmospheric air reserve; existing ascent lead"));
    return new InstinctSignals(signals);
  }

  @Override
  protected double oxygenDose() {
    return whale()
        ? AnimalPhysiology.deficit(physiology(), air, genetics.profile().oxygenTolerance())
        : super.oxygenDose();
  }

  @Override
  protected boolean oxygenDeficit() {
    return oxygenDose() > 0;
  }

  @Override
  protected void advanceBiology(EcosystemData.Anchor a, double dt) {
    if ((whale() || ray()) && reproduction.fertilized) {
      double paid =
          Math.min(
              Math.max(0, metabolism.reserve),
              Math.min(dt * .00005, Math.max(0, (whale() ? 2 : 1.6) - reproduction.reservedMass)));
      metabolism.reserve -= paid;
      reproduction.reservedMass += paid;
    }
    boolean young = lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY;
    super.advanceBiology(a, dt);
    if (morph.zooid() && young && lifeHistory.stage() == AnimalLifeHistory.AgeStage.ADULT)
      metaStart = age;
    if (young && lifeHistory.stage() == AnimalLifeHistory.AgeStage.ADULT) refreshDimensions();
    if (metaStart >= 0) entityData.set(META, (float) Math.min(1, (age - metaStart) / 80.));
    if (whale() && waste > 0 && age >= nextDeposit && isInWater()) deposit(a);
    if (morph.zooid()) {
      condition =
          unit(condition + dt * (shoal.isEmpty() ? -.00001 : .000025 * Math.min(3, shoal.size())));
      isolationFear = shoal.isEmpty() ? .12 : 0;
    }
  }

  @Override
  protected boolean stationaryDefense() {
    return hag() && burrow > 0;
  }

  @Override
  protected void choose(EcosystemData.Anchor a) {
    if (hag() && (burrow == 1 || burrow == 3) && undergroundGoal != null && healthScore() > .05) {
      destination = null;
      setAction(
          burrow == 1 ? "BURROW_ENTER" : "EMERGE",
          "",
          "Complete the active physical sediment transition");
      visual(burrow == 1 ? "burrow_enter" : "emerge");
      return;
    }
    if (morph.zooid()
        && metaStart >= 0
        && metamorphosis() < 1
        && threatScore() < .95
        && healthScore() > .2) {
      destination = null;
      setAction(
          "METAMORPHOSIS",
          "",
          "Same individual, finite paid tissue, continuous native metamorphosis");
      visual("baby_metamorphosis");
      return;
    }
    super.choose(a);
  }

  @Override
  protected boolean executeBody(EcosystemData.Anchor a, double dt) {
    switch (action) {
      case "SHOAL" -> {
        if (!morph.zooid() || shoal.isEmpty()) return false;
        var peer =
            shoal.stream()
                .filter(Entity::isAlive)
                .min(Comparator.comparingDouble(this::distanceToSqr))
                .orElse(null);
        if (peer == null) return false;
        double angle = Math.floorMod(getUUID().hashCode(), 16) * Math.PI / 8;
        double spacing = Math.max(.25, getBbWidth() * 1.4);
        var goal =
            peer.position()
                .add(
                    Math.cos(angle) * spacing,
                    Math.sin(angle * .5) * .1,
                    Math.sin(angle) * spacing);
        if (!(level() instanceof ServerLevel l)
            || !validWater(l, a, goal)
            || !l.noCollision(this, getBoundingBox().move(goal.subtract(position())))) return false;
        destination = goal;
        visual("swim");
        if (distanceToSqr(peer) < 4) PsychologyAwareness.social(this, peer);
        return true;
      }
      case "METAMORPHOSIS" -> {
        destination = null;
        visual("baby_metamorphosis");
        return true;
      }
      case "MICRO_FEED", "FORAGE", "FILTER" -> {
        if (nursingDependent()) return false;
        destination = null;
        handling += dt;
        visual(whale() ? "mouth_open" : "forage");
        if (handling < 40) return true;
        handling = 0;
        double paid = feedLocal(a, whale() ? 1.2 : morph.zooid() ? .05 : .2);
        visual(whale() ? "filter" : "nibble");
        return paid > 0;
      }
      case "LUNGE_FEED" -> {
        if (nursingDependent()) return false;
        if (handling == 0) lungeFoodAtStart = foodPaid;
        handling += dt;
        if (feedingPhase() < 40) {
          var v =
              foodTarget != null && edible(foodTarget)
                  ? position().add(foodTarget.getBoundingBox().getCenter().subtract(mouthPoint()))
                  : position().add(getLookAngle().scale(1.5));
          destination =
              level().noCollision(this, getBoundingBox().move(v.subtract(position()))) ? v : null;
          visual("lunge_feed");
        } else {
          destination = null;
          visual(handling < 80 ? "throat_expand" : "filter");
        }
        if (handling >= 80) {
          handling = 0;
          return feedLocal(a, 1.2) > 0 || foodPaid > lungeFoodAtStart;
        }
        return true;
      }
      case "HUNT", "SCAVENGE", "VENTRAL_FEED", "EXCAVATE" -> {
        if (foodTarget == null || !foodTarget.isAlive()) return false;
        if (hag() && foodTarget instanceof CarcassEntity corpse) {
          if (fullyBuried())
            return emerge(); // Enter the bounded contact approach before generic avoidance sweeps
          // into
          // the carcass. Waiting for 1.5 blocks can leave a descending hagfish orbiting
          // the food at a higher elevation: detour waypoints preserve its current Y.
          var body = getBoundingBox();
          var meal = corpse.getBoundingBox();
          double contactApproach =
              Math.max(
                  3,
                  Math.max(body.getXsize(), body.getZsize()) * .5
                      + Math.max(meal.getXsize(), meal.getZsize()) * .5
                      + .75);
          if (distanceToSqr(corpse) > contactApproach * contactApproach) {
            destination = corpse.position();
            visual(walkClip());
            return true;
          }
          return CoordinatedScene.begin(CoordinatedScene.Kind.HAGFISH_FEED, this, corpse, null);
        }
        if (ray() && burial() > 0) {
          entityData.set(BURIAL, (float) Math.max(0, burial() - dt / 40));
          visual("burrow_exit");
          return true;
        }
        if (!getBoundingBox().inflate(.25).intersects(foodTarget.getBoundingBox())) {
          destination = com.taremon.shores.biology.BodyContactApproach.destination(this, foodTarget);
          visual(walkClip());
          return true;
        }
        destination = null;
        handling += dt;
        if (ray() && foodTarget instanceof ArticulatedBody c && c.burial() > .5) {
          visual("excavate");
          if (handling >= 100) {
            handling = 0;
            c.exposeByExcavation();
          }
          return true;
        }
        if (ray() && foodTarget instanceof ForagingBody h && h.fullyBuried()) {
          visual("excavate");
          if (handling >= 100) {
            handling = 0;
            h.emerge();
          }
          return true;
        }
        visual(ray() ? "ventral_feed" : hag() ? "mouth_expand" : "nibble");
        if (handling < 60) return true;
        handling = 0;
        if (foodTarget instanceof CarcassEntity c) {
          double paid = c.consume(.16);
          eat(paid, .8);
          visual(hag() ? "knot" : "nibble");
          return paid > 0;
        }
        return edible(foodTarget)
            && foodTarget.hurt(damageSources().mobAttack(this), ray() ? .4f : .3f);
      }
      case "SURFACE", "BREATHE" -> {
        if (breathesAir()) {
          destination = null;
          air =
              unit(
                  air
                      + AtmosphericOxygen.inhale(
                          (ServerLevel) level(), a, blowhole(), Math.min(1 - air, dt * .035)));
          visual("blow");
          if (level() instanceof ServerLevel l) {
            var p = blowhole();
            for (int jet = 0; jet < 4; jet++) {
              l.sendParticles(
                  com.taremon.shores.ShoreContent.WHALE_SPOUT.get(),
                  p.x,
                  p.y + .025,
                  p.z,
                  0,
                  (jet - 1.5) * .05,
                  .75 + (jet % 2) * .12,
                  (jet % 2 - .5) * .08,
                  .65);
              l.sendParticles(
                  net.minecraft.core.particles.ParticleTypes.CLOUD,
                  p.x,
                  p.y + .5 + jet * .12,
                  p.z,
                  0,
                  0,
                  .8,
                  0,
                  .12);
            }
            l.sendParticles(
                net.minecraft.core.particles.ParticleTypes.SPLASH,
                p.x,
                p.y + .12,
                p.z,
                3,
                .04,
                .04,
                .04,
                .01);
          }
          if (air >= .99) {
            pipeline.accept(null, age);
            setAction("REST", "", "Atmospheric air replenished; resting afloat");
          }
          return true;
        }
        if (surface == null) return false;
        destination = surface;
        visual("surface");
        return true;
      }
      case "NURSE", "MOTHER_CALF" -> {
        var child = action.equals("NURSE") ? this : calf;
        var mom = action.equals("NURSE") ? mother : this;
        if (mom == null || child == null) return false;
        return CoordinatedScene.begin(CoordinatedScene.Kind.WHALE_NURSE, child, mom, null);
      }
      case "WHALE_TOUCH" -> {
        return social instanceof ForagingBody w
            && CoordinatedScene.begin(CoordinatedScene.Kind.WHALE_TOUCH, this, w, null);
      }
      case "WHALE_PLAY" -> {
        return calf != null
            && CoordinatedScene.begin(CoordinatedScene.Kind.WHALE_PLAY, calf, this, null);
      }
      case "INVESTIGATE", "BARBEL_PROBE" -> {
        if (action.equals("INVESTIGATE")
            && level() instanceof ServerLevel server
            && TargetKey.parse(target) instanceof TargetKey.EntityTarget key) {
          curiosity = server.getEntity(key.id());
          if (curiosity == null || !curiosity.isAlive() || distanceToSqr(curiosity) > 100)
            return false;
        }
        if (action.equals("INVESTIGATE") && curiosity != null && distanceToSqr(curiosity) > 1) {
          destination = curiosity.position();
          visual(walkClip());
          return true;
        }
        destination = null;
        handling += dt;
        visual("barbel_probe");
        if (handling >= 60) {
          var completed = pipeline.commitment;
          pipeline.outcome(
              new ActionOutcome(
                  completed.action(),
                  completed.target(),
                  ActionOutcome.Kind.SUCCESS,
                  (long) handling,
                  0,
                  .05,
                  0,
                  "completed physical contact investigation"),
              simulation.now(),
              getUUID());
          handling = 0;
          pipeline.accept(null, simulation.now());
          setAction("EXPLORE", "", "Contact investigation complete");
        }
        return true;
      }
      case "REFUGE" -> {
        destination = null;
        visual("rest");
        return structure > .5;
      }
      case "RUB_AGAINST_SURFACE" -> {
        var at =
            supports.stream()
                .min(Comparator.comparingDouble(v -> v.distanceToSqr(position())))
                .orElse(null);
        if (at == null) return false;
        if (at.distanceToSqr(position()) > 4) {
          destination = at.add(0, .4, 0);
          visual(walkClip());
          return true;
        }
        destination = null;
        visual("rub_against_surface");
        handling += dt;
        if (handling >= 80 && level() instanceof ServerLevel l) {
          handling = 0;
          for (var e :
              l.getEntitiesOfClass(
                  ModularBody.class,
                  getBoundingBox().inflate(.1),
                  v -> getUUID().equals(v.cycle.skinHost)))
            if (l.getBlockCollisions(this, e.getBoundingBox().inflate(.08)).iterator().hasNext()) {
              SettlementFilterFeeding.detach(e);
              e.hurt(damageSources().mobAttack(this), .1f);
            }
        }
        return true;
      }
      case "SOCIAL_CALL" -> {
        destination = null;
        visual("social_call");
        if (social != null) PsychologyAwareness.social(this, social);
        nextCall = age + 400;
        com.taremon.shores.audio.whale.WhaleCoordinator.request(this);
        return true;
      }
      case "BURROW_ENTER" -> {
        destination = null;
        if (ray()) {
          if (!softFloor()) return false;
          entityData.set(BURIAL, (float) Math.min(1, burial() + dt / 80));
          visual("burrow_enter");
          return true;
        }
        if (!hag()) return false;
        if (burrow == 0) {
          var site = burrowSite != null ? burrowSite : findBurrowSite();
          if (site == null) return false;
          var p = BlockPos.containing(site.add(0, -.1, 0));
          if (!granular(p) || !sedimentFits(p)) return false;
          if (position().distanceToSqr(site) > .25) {
            destination = site;
            visual(OrganismPhysics.inWater(this) ? "swim" : "crawl");
            return true;
          }
          burrow = 1;
          undergroundGoal = Vec3.atCenterOf(p).add(0, -.1, 0);
          setDeltaMovement(Vec3.ZERO);
        }
        visual("burrow_enter");
        return true;
      }
      case "BURIED_TRAVEL" -> {
        if (!fullyBuried()) return false;
        if (undergroundGoal == null && !tunnel.isEmpty())
          undergroundGoal = Vec3.atCenterOf(tunnel.removeFirst()).add(0, -.1, 0);
        visual("buried_travel");
        return undergroundGoal != null;
      }
      case "EMERGE" -> {
        return emerge();
      }
      case "THREAT_SLIME" -> {
        double paid = Math.min(metabolism.reserve, .03);
        if (paid <= 0) return false;
        metabolism.reserve -= paid;
        cell.add(CellResources.Resource.DETRITUS, paid);
        slimeUntil = age + 400;
        for (var e : sensed)
          if (e instanceof LivingEntity v && e.getUUID().equals(attacker) && distanceToSqr(e) < 2)
            v.addEffect(
                new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,
                    80,
                    1,
                    false,
                    false,
                    false));
        visual("threat_slime");
        pipeline.accept(null, age);
        choose(a);
        execute(a, 0);
        return true;
      }
      case "TAIL_DEFEND" -> {
        if (!(level() instanceof ServerLevel l) || attacker == null) return false;
        var e = l.getEntity(attacker);
        if (e == null || distanceToSqr(e) > 2) return false;
        tailUntil = age + 200;
        visual("tail_defend");
        boolean hit = e.hurt(damageSources().mobAttack(this), .5f);
        if (hit && e instanceof LivingEntity v)
          v.addEffect(
              new net.minecraft.world.effect.MobEffectInstance(
                  net.minecraft.world.effect.MobEffects.POISON, 80, 0));
        return true;
      }
      case "SELECT_NEST" -> {
        var p = findNest();
        if (p == null) return false;
        if (position().distanceToSqr(p) > .4) {
          destination = p.add(0, .1, 0);
          visual(walkClip());
        } else {
          destination = null;
          visual("nest_inspect");
        }
        return true;
      }
      case "FAN_EGGS" -> {
        var eggs = clutch();
        if (eggs == null) return false;
        if (distanceToSqr(eggs) > 1) {
          destination = eggs.position().add(0, .1, 0);
          visual(walkClip());
        } else {
          destination = null;
          visual("fan_eggs");
          eggs.fanBy(this);
        }
        return true;
      }
      default -> {
        return false;
      }
    }
  }

  @Override
  protected List<NormalizedUtility.Candidate> bodyCandidates(EcosystemData.Anchor a) {
    var r = new ArrayList<NormalizedUtility.Candidate>();
    if (hag() && burrow == 0) burrowSite = findBurrowSite();
    boolean food = false;
    if (!whale() && cell != null)
      for (var f : LocalFeeding.Food.values())
        if (LocalFeeding.plan(morph, f) != null && LocalFeeding.amount(a.biology, cellKey, f) > 0)
          food = true;
    if (whale()) {
      var mouthFood = mouthFoodCell(a);
      food = mouthFood != null && mouthFood.zoo > 0;
    }
    boolean individualMeal = whale() && foodTarget != null && edible(foodTarget);
    String feedingTarget = "cell:" + cellKey;
    if (whale()) {
      var mouth = mouthPoint();
      feedingTarget =
          individualMeal
              ? foodTarget.getUUID().toString()
              : "cell:"
                  + a.grid(level().dimension().location().toString())
                      .cellAt(mouth.x, mouth.y, mouth.z);
    }
    r.add(
        candidate(
            whale()
                ? (individualMeal ? "LUNGE_FEED" : "FILTER")
                : morph.zooid() ? "MICRO_FEED" : "FORAGE",
            feedingTarget,
            Genome17.Primary.RESOURCE,
            foodTarget != null && (hag() || fish()) ? .55 : 1,
            metabolism.feedingNeed(hunger),
            .025,
            0,
            0,
            .08,
            (food || whale() && foodTarget != null && edible(foodTarget)) && !nursingDependent(),
            "finite authorized food; species assimilation"));
    if (!morph.zooid() && !whale())
      r.add(
          candidate(
              ray() ? "VENTRAL_FEED" : foodTarget instanceof CarcassEntity ? "SCAVENGE" : "HUNT",
              foodTarget == null ? "" : foodTarget.getUUID().toString(),
              Genome17.Primary.RESOURCE,
              1,
              metabolism.feedingNeed(hunger),
              .04,
              .03,
              .1,
              .08,
              foodTarget != null && !fullyBuried() && (!baby() || ray()),
              "actually perceived or locally electro-sensed compatible prey"));
    if (whale()) {
      r.add(
          candidate(
                  "WHALE_TOUCH",
                  social == null ? "" : social.ecologicalId().toString(),
                  Genome17.Primary.CONDITION,
                  .65,
                  .55,
                  .02,
                  0,
                  .05,
                  .1,
                  social instanceof ForagingBody w && w.whale() && air > .5 && threatScore() < .25,
                  "safe perceived whale contact")
              .ambient(true));
      r.add(
          candidate(
                  "WHALE_PLAY",
                  calf == null ? "" : calf.getUUID().toString(),
                  Genome17.Primary.CONDITION,
                  .8,
                  .6,
                  .02,
                  0,
                  .05,
                  .1,
                  calf != null
                      && calf.hunger < .6
                      && air > .5
                      && calf.air > .5
                      && threatScore() < .25,
                  "safe own mother/calf play")
              .ambient(true));
      int colonies =
          level()
              .getEntitiesOfClass(
                  ModularBody.class,
                  getBoundingBox().inflate(1),
                  v -> getUUID().equals(v.cycle.skinHost))
              .stream()
              .mapToInt(v -> v.cycle.colony.nodes.size())
              .sum();
      r.add(
          candidate(
              "RUB_AGAINST_SURFACE",
              "",
              Genome17.Primary.CONDITION,
              .8,
              .7,
              .04,
              .03,
              .05,
              .1,
              colonies >= 6 && !supports.isEmpty(),
              "excessive actual colonization; release requires physical rubbing contact"));
      r.add(
          candidate(
                  "SURFACE",
                  "",
                  Genome17.Primary.SAFETY,
                  1,
                  Math.max(.15, 1 - air),
                  .02,
                  0,
                  0,
                  0,
                  surface != null || breathesAir(),
                  "atmospheric air; loaded surface and travel-time safety reserve")
              .interrupt(surfaceUrgent()));
      r.add(
          candidate(
              "NURSE",
              mother == null ? "" : mother.getUUID().toString(),
              Genome17.Primary.RESOURCE,
              1,
              metabolism.feedingNeed(hunger),
              .01,
              0,
              .05,
              0,
              nursingDependent() && mother != null,
              "actual own mother; paid milk"));
      r.add(
          candidate(
              "MOTHER_CALF",
              calf == null ? "" : calf.getUUID().toString(),
              Genome17.Primary.CONDITION,
              1,
              .85,
              .02,
              0,
              .05,
              0,
              calf != null && calf.nursingDependent(),
              "dependent own calf"));
      r.add(
          candidate(
                  "SOCIAL_CALL",
                  "",
                  Genome17.Primary.CONDITION,
                  .6,
                  .5,
                  .01,
                  0,
                  0,
                  0,
                  social != null && age >= nextCall,
                  "perceived companion")
              .ambient(true));
    }
    if (morph.zooid())
      r.add(
          candidate(
              "SHOAL",
              shoal.isEmpty() ? "" : shoal.getFirst().getUUID().toString(),
              Genome17.Primary.CONDITION,
              .95,
              .55 + .25 * (1 - condition) + .2 * super.threatScore(),
              .012,
              .01,
              shoal.isEmpty() ? 1 : unit(distanceTo(shoal.getFirst()) / 8.),
              .02,
              !shoal.isEmpty(),
              "perceived companions of the same morph; body-length separation"));
    if (hag()) {
      boolean observedMeal = foodTarget != null
          && (edible(foodTarget) || foodTarget instanceof CarcassEntity corpse && corpse.edible());
      r.add(
          candidate(
                  "BURROW_ENTER",
                  "",
                  Genome17.Primary.SAFETY,
                  1,
                  Math.max(threatScore(), (morph.deep() ? .35 : .65) * (1 - metabolism.feedingNeed(hunger))),
                  .02,
                  0,
                  0,
                  .05,
                  burrow == 0 && burrowSite != null,
                  "reachable connected granular substrate for the actual narrow body")
              .interrupt(threatScore() >= .7));
      r.add(
          candidate(
              "BURIED_TRAVEL",
              "",
              Genome17.Primary.ENVIRONMENT,
              1,
              .85,
              .03,
              0,
              0,
              0,
              fullyBuried() && (!tunnel.isEmpty() || undergroundGoal != null),
              "validated loaded granular path"));
      r.add(
          candidate(
                  "EMERGE",
                  "",
                  Genome17.Primary.SAFETY,
                  1,
                  Math.max(
                      Math.max(.4, hypoxia / 600),
                      observedMeal ? metabolism.feedingNeed(hunger) : 0),
                  .02,
                  0,
                  0,
                  0,
                  fullyBuried() && exitPoint() != null,
                  "adjacent physically clear exit")
              .nutritionAccess(observedMeal && hypoxia <= 500)
              .interrupt(
                  hypoxia > 500
                      || observedMeal && hunger > .6 && threatScore() < .3));
      r.add(
          candidate(
                  "THREAT_SLIME",
                  "",
                  Genome17.Primary.SAFETY,
                  1,
                  threatScore(),
                  .04,
                  0,
                  0,
                  0,
                  cell != null && !fullyBuried() && threatScore() > .7 && age >= slimeUntil,
                  "paid defensive mucus")
              .interrupt(threatScore() > .9));
    }
    if (ray()) {
      r.add(
          candidate(
              "BURROW_ENTER",
              "",
              Genome17.Primary.SAFETY,
              .8,
              Math.max(.45, threatScore()),
              .02,
              0,
              0,
              .05,
              softFloor() && burial() < 1,
              "partial burial only; eyes exposed"));
      var e = attacker != null && level() instanceof ServerLevel l ? l.getEntity(attacker) : null;
      r.add(
          candidate(
                  "TAIL_DEFEND",
                  "",
                  Genome17.Primary.SAFETY,
                  1,
                  threatScore(),
                  .05,
                  0,
                  0,
                  0,
                  e != null && distanceToSqr(e) < 2 && age < lastHitUntil && age >= tailUntil,
                  "actual recent attacker within reach")
              .interrupt(threatScore() > .9));
    }
    if (fish()) {
      r.add(
          candidate(
                  "INVESTIGATE",
                  curiosity == null ? "" : curiosity.getUUID().toString(),
                  Genome17.Primary.ENVIRONMENT,
                  .6,
                  curiosity == null ? 0 : .5,
                  .02,
                  .03,
                  .05,
                  .05,
                  curiosity != null && hunger < .8 && threatScore() < .3,
                  "visible novel individual; contact barbels")
              .ambient(true));
      r.add(
          candidate(
                  "BARBEL_PROBE",
                  "",
                  Genome17.Primary.RESOURCE,
                  .6,
                  .6,
                  .01,
                  0,
                  0,
                  .05,
                  sediment > .5,
                  "actual local sediment")
              .ambient(true));
      r.add(
          candidate(
              "REFUGE",
              "",
              Genome17.Primary.SAFETY,
              .8,
              threatScore(),
              .01,
              0,
              0,
              0,
              structure > .6 && threatScore() > .15,
              "actual local structural shelter"));
      r.add(
          candidate(
              "SELECT_NEST",
              "",
              Genome17.Primary.REPRODUCTION,
              .8,
              .7,
              .015,
              0,
              0,
              .05,
              !baby()
                  && lifeHistory.sex() == AnimalLifeHistory.Sex.MALE
                  && clutch() == null
                  && findNest() != null,
              "perceived hard refuge"));
      r.add(
          candidate(
              "FAN_EGGS",
              "",
              Genome17.Primary.REPRODUCTION,
              1,
              .95,
              .02,
              0,
              0,
              0,
              clutch() != null,
              "own actual attached clutch"));
    }
    return r;
  }

  @Override
  protected List<NormalizedUtility.Candidate> commonCandidates(EcosystemData.Anchor a) {
    var c = super.commonCandidates(a);
    if (morph.zooid())
      c =
          c.stream()
              .filter(
                  v ->
                      !v.action().equals("SOCIAL")
                          || social instanceof ForagingBody peer && peer.morph == morph)
              .toList();
    return fullyBuried()
        ? c.stream()
            .filter(
                v -> Set.of("REST", "RECOVER", "RELEASE_LARVAE", "GIVE_BIRTH").contains(v.action()))
            .toList()
        : c;
  }

  private boolean edible(Entity e) {
    if (e == this || !e.isAlive()) return false;
    if (whale())
      return PlanktonPrey.zooid(e)
          || e instanceof ModularBody c
              && c.morph() == CnidarianMorph.JELLYFISH
              && c.lifeMode() == ModularFeeding.LifeMode.MEDUSA
              && !c.hosted();
    if (morph.zooid()) return false;
    if (e instanceof ForagingBody v) return ray() ? v.hag() && !v.fullyBuried() : v.morph.zooid();
    if (e instanceof ArticulatedBody c) {
      if (c.burial() > .8) return ray();
      if (ray())
        return c.morph().bivalve()
            || c.morph().guild == ShoreGuilds.GASTROPOD
            || c.morph() == ShoreMorph.HERMIT_CRAB
            || c.morph().shrimp();
      if (c.morph() == ShoreMorph.URCHIN)
        return c.babyVisual() || c.healthScore() < .45 || c.metabolism.reserve < .1;
      return c.babyVisual() || c.morph().shrimp() || c.morph() == ShoreMorph.HERMIT_CRAB;
    }
    return PlanktonPrey.matches(e);
  }

  @Override
  protected int sensoryPriority(Entity e) {
    if (e.getUUID().toString().equals(target) || e.getUUID().equals(attacker)) return 0;
    if (edible(e) || hag() && e instanceof CarcassEntity c && c.edible()) return 1;
    return super.sensoryPriority(e);
  }

  @Override
  protected void senseBody(EcosystemData.Anchor a) {
    if (morph.zooid()) {
      shoal =
          sensed.stream()
              .filter(e -> e instanceof ForagingBody n && n.morph == morph)
              .map(e -> (ForagingBody) e)
              .toList();
      social = shoal.isEmpty() ? null : shoal.getFirst();
      isolationFear = shoal.isEmpty() ? .12 : 0;
    }
    foodTarget =
        sensed.stream()
            .filter(e -> !whale() && e instanceof CarcassEntity c && c.edible() || edible(e))
            .min(Comparator.comparingDouble(this::distanceToSqr))
            .orElse(null);
    if (fish() || ray())
      for (var e :
          level()
              .getEntities(
                  this,
                  getBoundingBox().inflate(ray() ? 1.5 : .35),
                  v ->
                      v instanceof CarcassEntity
                          || edible(v)
                          || ray() && v instanceof ForagingBody h && h.fullyBuried())) {
        if (!hasLineOfSight(e) && !(ray() && electrosense(e))) continue;
        if (foodTarget == null || distanceToSqr(e) < distanceToSqr(foodTarget)) foodTarget = e;
      }
    curiosity =
        sensed.stream()
            .filter(v -> v != foodTarget)
            .min(Comparator.comparingDouble(this::distanceToSqr))
            .orElse(null);
    if (whale()) {
      familyColony.observe(
          position(), habitat.score(), cell == null ? 0 : cell.zoo, threatScore(), age);
      mother =
          sensed.stream()
              .filter(v -> v instanceof ForagingBody e && e.whale() && e.getUUID().equals(motherId))
              .map(v -> (ForagingBody) v)
              .findFirst()
              .orElse(null);
      calf =
          sensed.stream()
              .filter(
                  v ->
                      v instanceof ForagingBody e
                          && e.whale()
                          && e.baby()
                          && getUUID().equals(e.motherId))
              .map(v -> (ForagingBody) v)
              .findFirst()
              .orElse(null);
      surface = findSurface(a);
    }
  }

  @Override
  protected void sense(ServerLevel l, EcosystemData.Anchor a) {
    var priorCell = cell;
    long priorKey = cellKey;
    super.sense(l, a);
    if (hag() && burrow > 0) {
      if (cell == null
          && priorCell != null
          && priorCell.aquatic
          && a.grid(l.dimension().location().toString()).cellAt(getX(), getY(), getZ())
              == priorKey) {
        cell = priorCell;
        cellKey = priorKey;
      }
      for (var d : Direction.values()) {
        var p = blockPosition().relative(d);
        if (l.hasChunkAt(p) && l.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) {
          long k = a.grid(l.dimension().location().toString()).cellAt(p.getX(), p.getY(), p.getZ());
          var c = a.biology.cached(k);
          if (c != null && c.known && c.oxygenKnown) {
            cell = c;
            cellKey = k;
            moisture = 1;
            break;
          }
        }
      }
      if (tunnel.isEmpty() && undergroundGoal == null) planTunnel();
      if (cell != null) senseBody(a);
    }
    double score = localSuitability(a, position());
    if (score >= 0)
      PsychologyAwareness.place(
          this,
          cellKey,
          habitat.score(),
          LocalFeeding.foodValue(
              morph,
              cell.phyto,
              a.biology.macroalgaeMass(cellKey),
              cell.detritus,
              cell.zoo,
              observedMass(position())),
          position());
  }

  @Override
  protected boolean perceivesEntity(Entity e) {
    if (hag() && e instanceof CarcassEntity corpse && corpse.edible()) {
      if (!fullyBuried()) return hasLineOfSight(e);
      var exit = exitPoint();
      return exit != null
          && level()
                  .clip(
                      new net.minecraft.world.level.ClipContext(
                          exit.add(0, .1, 0),
                          e.getBoundingBox().getCenter(),
                          net.minecraft.world.level.ClipContext.Block.COLLIDER,
                          net.minecraft.world.level.ClipContext.Fluid.NONE,
                          this))
                  .getType()
              == HitResult.Type.MISS;
    }
    return super.perceivesEntity(e);
  }

  private CellResources mouthFoodCell(EcosystemData.Anchor a) {
    var p = mouthPoint();
    if (a == null || !a.contains(p.x, p.y, p.z)) return null;
    var c =
        a.biology.cached(a.grid(level().dimension().location().toString()).cellAt(p.x, p.y, p.z));
    return c != null && c.known && c.aquatic ? c : null;
  }

  private double observedMass(Vec3 at) {
    var seen = new LinkedHashSet<Entity>(sensed);
    if (foodTarget != null) seen.add(foodTarget);
    double total = 0;
    for (var e : seen)
      if (edible(e) && e.position().distanceToSqr(at) <= 9) {
        if (e instanceof MetabolicBody n) total += n.bodyMass();
        else if (e instanceof ArticulatedBody c) total += c.bodyMass();
        else if (e instanceof ModularBody c) total += c.cycle.body;
      } else if (hag()
          && e instanceof CarcassEntity c
          && c.edible()
          && e.position().distanceToSqr(at) <= 64) total += c.mass();
    if (whale()) {
      var food = mouthFoodCell(anchor());
      if (food != null) total += food.zoo;
    }
    return total;
  }

  private double localSuitability(EcosystemData.Anchor a, Vec3 at) {
    if (!(level() instanceof ServerLevel l)
        || !a.contains(at.x, at.y, at.z)
        || !l.hasChunkAt(BlockPos.containing(at))) return -1;
    boolean refuge = hag() && burrow > 0 && at.distanceToSqr(position()) < .01;
    long k =
        refuge ? cellKey : a.grid(l.dimension().location().toString()).cellAt(at.x, at.y, at.z);
    var c = a.biology.cached(k);
    var env = a.environment(l);
    var f = env.cached(k);
    var d = env.cachedHabitatDepth(k);
    var light = env.cachedLight(k);
    if (c == null
        || !c.known
        || (morph != FaunaMorph.BLUE_WHALE && !c.oxygenKnown)
        || !f.temperature().available()
        || !f.moisture().available()
        || !d.available()) return -1;
    var input =
        new HabitatProfiles.Inputs(
                true,
                f.temperature().value(),
                refuge
                    ? Math.max(moisture, f.moisture().value())
                    : EcosystemWater.water(l, a, at.add(0, .05, 0)) ? 1 : f.moisture().value(),
                d.value(),
                c.salinity,
                c.oxygen,
                SubstrateLookup.mask(l.getBlockState(BlockPos.containing(at.add(0, -.08, 0)))),
                c.phyto,
                a.biology.macroalgaeMass(k),
                c.detritus,
                c.abiotic,
                c.zoo,
                light.available() ? light.value() : Double.NaN,
                a.biology.coralStructure(k),
                a.livingHabitat.at(l, a, k))
            .inEnvironment(env, k);
    var result =
        FaunaHabitat.evaluate(
            morph,
            baby() ? HabitatProfiles.Context.BABY : HabitatProfiles.Context.ADULT,
            input,
            genetics.profile(),
            observedMass(at));
    if (at.equals(position())) habitat = result;
    return HabitatSeeking.navigation(result);
  }

  @Override
  protected double habitatAt(EcosystemData.Anchor a, Vec3 at) {
    Double known = localHabitatSamples.get(at);
    if (known != null) return known;
    double result = PsychologyAwareness.seesPoint(this, at) ? localSuitability(a, at) : -1;
    if (localHabitatSamples.size() < 128) localHabitatSamples.put(at, result);
    return result;
  }

  @Override
  public double feedLocal(EcosystemData.Anchor a, double demand) {
    if (nursingDependent()) return 0;
    if (!whale()) return super.feedLocal(a, demand);
    var feeding = mouthFoodCell(a);
    if (feeding == null) return 0;
    double paid =
        feeding.consume(
            CellResources.Resource.ZOOPLANKTON,
            Math.min(demand, Math.max(0, 4 - metabolism.reserve) / .7));
    eat(paid, .7);
    return paid;
  }

  @Override
  protected void eat(double paid, double efficiency) {
    if (!whale()) {
      super.eat(paid, efficiency);
      return;
    }
    double stored = Math.min(Math.max(0, 4 - metabolism.reserve), paid * efficiency);
    metabolism.reserve += stored;
    waste += paid - stored;
    hunger = unit(hunger - paid * 1.5);
    lifeHistory.ingest(stored);
    foodPaid += paid;
    reserveGain += stored;
    if (nextDeposit <= 0) nextDeposit = age + 200;
  }

  public boolean sceneUrgent() {
    return surfaceUrgent() || threatScore() > .85 || !physiologicalActionInterrupt().isEmpty();
  }

  public Vec3 mammaryPoint() {
    return ColonialHost.toWorld(new Vec3(5 / 16., 6 / 16., 20 / 16.), position(), getYRot());
  }

  public void sceneEat(double paid) {
    eat(paid, .8);
  }

  public double nurse(ForagingBody child, double dt) {
    if (child == null
        || !whale()
        || !child.nursingDependent()
        || !getUUID().equals(child.motherId)
        || lifeHistory.sex() != AnimalLifeHistory.Sex.FEMALE
        || baby()
        || threatScore() > .85
        || mammaryPoint().distanceToSqr(child.mouthPoint()) > .12 * .12
        || !hasLineOfSight(child)
        || child.hunger < .2) return 0;
    double paid =
        Math.min(
            Math.max(0, metabolism.reserve - .02),
            Math.min(dt * .001, Math.max(0, 4 - child.metabolism.reserve) / .95));
    metabolism.reserve -= paid;
    child.eat(paid, .95);
    PsychologyAwareness.social(this, child);
    if (paid > 0) {
      familyColony.found(getUUID(), position(), habitat.score(), cell == null ? 0 : cell.zoo, age);
      child.familyColony.found(
          getUUID(), position(), habitat.score(), child.cell == null ? 0 : child.cell.zoo, age);
      familyColony.contact(child.getUUID(), age);
      child.familyColony.contact(getUUID(), age);
      familyColony.share(getUUID(), child.familyColony, age, false);
      condition = unit(condition + paid * .1);
      child.condition = unit(child.condition + paid * .15);
    }
    return paid;
  }

  private void deposit(EcosystemData.Anchor a) {
    var keys = new LinkedHashSet<Long>();
    for (var d : Direction.values()) {
      var p = blockPosition().relative(d);
      if (!level().hasChunkAt(p)
          || !level().getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) continue;
      long k =
          a.grid(level().dimension().location().toString()).cellAt(p.getX(), p.getY(), p.getZ());
      var c = a.biology.cached(k);
      if (c != null && c.known && c.aquatic) keys.add(k);
    }
    if (keys.isEmpty()) return;
    double remaining = waste;
    int n = keys.size();
    for (long k : keys) {
      double share = remaining / n--;
      remaining -= share;
      var c = a.biology.cell(k);
      c.add(CellResources.Resource.DETRITUS, share * .65);
      double salt = share * .05,
          accepted = a.oceanEnabled() ? c.hydrology.queueBiogenicSalt(c.salinity, salt) : 0;
      c.add(CellResources.Resource.ABIOTIC, share * .35 - accepted);
    }
    waste = 0;
    nextDeposit = age + 400;
  }

  private Vec3 blowhole() {
    return ColonialHost.toWorld(
        new Vec3(0, baby() ? 16.03125 / 16 : 32.02 / 16, baby() ? -20 / 16. : -45 / 16.),
        position(),
        getYRot());
  }

  private boolean breathesAir() {
    var point = blowhole();
    return level() instanceof ServerLevel l
        ? AtmosphericOxygen.exposed(l, anchor(), point)
        : !EcosystemWater.water(level(), point);
  }

  private int breathingScanColumn, breathingScanY = Integer.MIN_VALUE;

  private Vec3 findSurface(EcosystemData.Anchor a) {
    // A live air objective must not jump to the next scan column on every perception pass.
    // Revalidate its actual moving waterline and collision clearance before continuing the scan.
    if (surface != null && level() instanceof ServerLevel l && !routes.blocked(surface, age)) {
      var hole = blowhole().subtract(position());
      var water = EcosystemWater.near(l, a, surface.add(hole));
      if (water != null) {
        var retained = new Vec3(surface.x, water.top() - hole.y + .25, surface.z);
        if (a.contains(retained.x, retained.y, retained.z)
            && level().noCollision(this, getBoundingBox().move(retained.subtract(position())))
            && AtmosphericOxygen.exposed(l, a, retained.add(hole))) return retained;
      }
    }
    var origin = BlockPos.containing(blowhole());
    int bottom = Math.max(level().getMinBuildHeight(), origin.getY() - 3),
        top = Math.min(level().getMaxBuildHeight(), a.pos.getY() + a.geometry.maxBlockExclusive());
    if (breathingScanY < bottom || breathingScanY >= top) {
      breathingScanY = bottom;
      breathingScanColumn = 0;
    }
    for (int probes = surface == null ? 0 : 1; probes < 512 && top > bottom; probes++) {
      int column = breathingScanColumn, y = breathingScanY;
      // Finish the current vertical column before expanding laterally. A deep whale can
      // discover the air above it within the same 512-query budget, without a global scan.
      if (++breathingScanY >= top) {
        breathingScanY = bottom;
        breathingScanColumn = (breathingScanColumn + 1) % 25;
      }
      int ring = column == 0 ? 0 : 1 + (column - 1) / 8,
          spoke = column == 0 ? 0 : (column - 1) % 8;
      var p = new BlockPos(
          origin.getX() + (int) Math.round(Math.cos(spoke * Math.PI / 4) * ring * 3), y,
          origin.getZ() + (int) Math.round(Math.sin(spoke * Math.PI / 4) * ring * 3));
      if (!level().hasChunkAt(p) || !level().hasChunkAt(p.above())) continue;
      if (!level().getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)
          || !level().getFluidState(p.above()).isEmpty()
          || !level().getBlockState(p.above()).getCollisionShape(level(), p.above()).isEmpty()) continue;
      var water = EcosystemWater.surface((ServerLevel) level(), a, p);
      if (water == null) continue;
      var hole = blowhole().subtract(position());
      var v = new Vec3(ring == 0 ? getX() : p.getX() + .5 - hole.x,
          water.top() - hole.y + .25, ring == 0 ? getZ() : p.getZ() + .5 - hole.z);
      if (a.contains(v.x, v.y, v.z) && !routes.blocked(v, age)
          && level().noCollision(this, getBoundingBox().move(v.subtract(position())))) return v;
    }
    return null;
  }

  @Override
  protected boolean aquaticContact() {
    return whale() ? whaleWaterContact(position()) : super.aquaticContact();
  }

  /**
   * Native torso samples rather than requiring a cetacean's back to be submerged. The vanilla
   * source surface band (1/9 block) plus one voxel bridges surface contact, never an air block. At
   * least two flesh columns must contact water; a whale on dry land remains stranded.
   */
  private boolean whaleWaterContact(Vec3 at) {
    double angle = Math.toRadians(180 - getYRot());
    double c = Math.cos(angle), s = Math.sin(angle), size = baby() ? .5 : 1;
    int wet = 0;
    for (int i = 0; i < 5; i++) {
      double x = i == 1 ? -.65 * size : i == 2 ? .65 * size : 0;
      double z = i == 3 ? -1.5 * size : i == 4 ? 1.2 * size : 0;
      var point = at.add(x * c + z * s, -(1.0 / 9 + 1.0 / 16), z * c - x * s);
      var lowerTorso = at.add(x * c + z * s, .05, z * c - x * s);
      if ((EcosystemWater.water(level(), point) || EcosystemWater.water(level(), lowerTorso))
          && ++wet >= 2) return true;
    }
    return false;
  }

  @Override
  protected boolean validWater(ServerLevel l, EcosystemData.Anchor a, Vec3 p) {
    if (!whale()) return super.validWater(l, a, p);
    return (a == null || a.contains(p.x, p.y, p.z))
        && l.hasChunkAt(BlockPos.containing(p))
        && whaleWaterContact(p);
  }

  private boolean softFloor() {
    var p = BlockPos.containing(getX(), getY() - .03, getZ());
    return level().hasChunkAt(p)
        && (SubstrateLookup.mask(level().getBlockState(p))
                & (SubstrateTraits.GRANULAR.bit | SubstrateTraits.MUDDY.bit))
            != 0
        && OrganismPhysics.supported(this);
  }

  private boolean electrosense(Entity e) {
    if (distanceToSqr(e) > 2.25) return false;
    var from = getBoundingBox().getCenter();
    var to = e.getBoundingBox().getCenter();
    int n = Math.max(1, (int) Math.ceil(from.distanceTo(to) / .1));
    for (int i = 0; i <= n; i++) {
      var p = BlockPos.containing(from.lerp(to, (double) i / n));
      if (!level().hasChunkAt(p)) return false;
      var st = level().getBlockState(p);
      long mask = SubstrateLookup.mask(st);
      if (!st.getCollisionShape(level(), p).isEmpty()
          && ((mask & (SubstrateTraits.GRANULAR.bit | SubstrateTraits.MUDDY.bit)) == 0
              || (mask & SubstrateTraits.CONSOLIDATED.bit) != 0)) return false;
    }
    return true;
  }

  @Override
  public String clip() {
    int phase = level().isClientSide ? entityData.get(UNDER) : burrow;
    if (hag() && isAlive() && phase > 0)
      return phase == 1
          ? "burrow_enter"
          : phase == 3
              ? "emerge"
              : (level().isClientSide
                      ? nativeClip().equals("buried_travel")
                      : undergroundGoal != null || !tunnel.isEmpty())
                  ? "buried_travel"
                  : "rest";
    return super.clip();
  }

  @Override
  public boolean isInWall() {
    return morph != null && hag()
        ? BodyClearance.suffocating(this, p -> burrow > 0 && granular(p))
        : super.isInWall();
  }

  @Override
  protected void uncachedBody(EcosystemData.Anchor a, double dt) {
    if (!hag() || burrow == 1 || burrow == 3 || burrow == 0 && age >= lastHitUntil) return;
    choose(a);
    execute(a, dt);
  }

  private Vec3 findBurrowSite() {
    var a = anchor();
    if (a == null) return null;
    Vec3 best = null;
    double score = Double.POSITIVE_INFINITY;
    for (int r = 0; r <= 3; r++)
      for (int x = -r; x <= r; x++)
        for (int z = -r; z <= r; z++) {
          if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
          for (int down = 0; down <= 2; down++) {
            var p = blockPosition().offset(x, -down - 1, z);
            if (!granular(p) || !sedimentFits(p)) continue;
            var at = Vec3.atBottomCenterOf(p.above());
            double distance = position().distanceToSqr(at);
            if (distance >= score
                || distance > 12
                || !level().noCollision(this, getBoundingBox().move(at.subtract(position())))
                || level()
                        .clip(
                            new net.minecraft.world.level.ClipContext(
                                position().add(0, .1, 0),
                                at.add(0, .1, 0),
                                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                                net.minecraft.world.level.ClipContext.Fluid.NONE,
                                this))
                        .getType()
                    != HitResult.Type.MISS) continue;
            best = at;
            score = distance;
          }
        }
    return best;
  }

  private boolean granular(BlockPos p) {
    return anchor() != null
        && anchor().contains(p.getX() + .5, p.getY() + .5, p.getZ() + .5)
        && level().hasChunkAt(p)
        && (SubstrateLookup.mask(level().getBlockState(p)) & SubstrateTraits.GRANULAR.bit) != 0
        && (SubstrateLookup.mask(level().getBlockState(p)) & SubstrateTraits.CONSOLIDATED.bit) == 0;
  }

  private boolean sedimentFits(BlockPos p) {
    var target = Vec3.atCenterOf(p).add(0, -.1, 0);
    var box = getBoundingBox().move(target.subtract(position())).deflate(.002);
    for (var block :
        BlockPos.betweenClosed(
            BlockPos.containing(box.minX, box.minY, box.minZ),
            BlockPos.containing(box.maxX, box.maxY, box.maxZ))) if (!granular(block)) return false;
    return true;
  }

  private void planTunnel() {
    var start = blockPosition();
    if (!granular(start)) return;
    var parent = new LinkedHashMap<BlockPos, BlockPos>();
    var q = new ArrayDeque<BlockPos>();
    parent.put(start, null);
    q.add(start);
    BlockPos best = start;
    double score = -1e9;
    while (!q.isEmpty() && parent.size() < 96) {
      var p = q.removeFirst();
      double value = p.distSqr(start) * .06 - routes.penalty(Vec3.atCenterOf(p), age);
      if (hypoxia > 300)
        for (var d : Direction.values()) {
          var at = p.relative(d);
          if (level().hasChunkAt(at)
              && level().getFluidState(at).is(net.minecraft.tags.FluidTags.WATER)) value += 100;
        }
      if (value > score) {
        score = value;
        best = p;
      }
      for (var d : Direction.values()) {
        var at = p.relative(d);
        if (!parent.containsKey(at) && granular(at) && sedimentFits(at)) {
          parent.put(at, p);
          q.add(at);
        }
      }
    }
    var path = new ArrayDeque<BlockPos>();
    for (var p = best; !p.equals(start); p = parent.get(p)) path.addFirst(p);
    tunnel.addAll(path);
  }

  private Vec3 exitPoint() {
    for (var d : Direction.values()) {
      var p = blockPosition().relative(d);
      var v = Vec3.atCenterOf(p).add(0, -.1, 0);
      if (level().hasChunkAt(p)
          && level().noCollision(this, getBoundingBox().move(v.subtract(position())))) return v;
    }
    return null;
  }

  public boolean emerge() {
    var v = exitPoint();
    if (v == null) return false;
    undergroundGoal = v;
    burrow = 3;
    tunnel.clear();
    visual("emerge");
    return true;
  }

  public boolean prepareBuriedBirth() {
    if (!hag()) return false;
    var b = getBoundingBox().deflate(.002);
    for (var p :
        BlockPos.betweenClosed(
            BlockPos.containing(b.minX, b.minY, b.minZ),
            BlockPos.containing(b.maxX, b.maxY, b.maxZ))) if (!granular(p)) return false;
    burrow = 2;
    return true;
  }

  private boolean swept(Vec3 delta) {
    int n = Math.max(1, (int) Math.ceil(delta.length() / .03));
    for (int i = 1; i <= n; i++) {
      var b = getBoundingBox().move(delta.scale((double) i / n)).deflate(.002);
      for (var p :
          BlockPos.betweenClosed(
              BlockPos.containing(b.minX, b.minY, b.minZ),
              BlockPos.containing(b.maxX, b.maxY, b.maxZ))) {
        if (!level().hasChunkAt(p)) return false;
        var shape = level().getBlockState(p).getCollisionShape(level(), p);
        if (!shape.isEmpty() && !granular(p) || fullyBuried() && !granular(p)) return false;
      }
    }
    return true;
  }

  @Override
  protected void steer(double dt) {
    if (whale()
        && action.equals("SURFACE")
        && surface != null
        && level() instanceof ServerLevel l
        && anchor() != null) {
      var hole = blowhole().subtract(position());
      // Keep the lateral exit selected by findSurface; water over the current column does not
      // establish that the ascent there is clear. Only follow the tide at the selected exit.
      var water = EcosystemWater.near(l, anchor(), surface.add(hole));
      if (water != null) destination = new Vec3(surface.x, water.top() - hole.y + .25, surface.z);
    }
    if (ray() && burial() > 0 && destination != null) {
      entityData.set(BURIAL, (float) Math.max(0, burial() - dt / 40.));
      visual("burrow_exit");
      return;
    }
    if (!hag() || burrow == 0) {
      super.steer(dt);
      return;
    }
    destination = null;
    if (undergroundGoal == null) return;
    var diff = undergroundGoal.subtract(position());
    var delta = diff.length() < .025 * dt ? diff : diff.normalize().scale(.025 * dt);
    if (!swept(delta)) {
      routes.reject(undergroundGoal, age);
      tunnel.clear();
      undergroundGoal = null;
      if (burrow == 1) burrow = 0;
      pipeline.accept(null, age);
      return;
    }
    setPos(position().add(delta));
    setDeltaMovement(delta);
    energy = unit(energy - delta.length() * .0024);
    hunger = unit(hunger + delta.length() * .00048);
    if (undergroundGoal.distanceToSqr(position()) < .0016) {
      routes.visit(undergroundGoal, age);
      undergroundGoal = null;
      if (burrow == 1) {
        burrow = 2;
        planTunnel();
      } else if (burrow == 3) burrow = 0;
      pipeline.accept(null, age);
    }
  }

  private Vec3 separation(double dt) {
    if (OrganismObstacles.buried(this)) return Vec3.ZERO;
    Vec3 push = Vec3.ZERO;
    int count = 0;
    for (var other :
        level()
            .getEntities(
                this,
                getBoundingBox().inflate(.06),
                e ->
                    e.isAlive()
                        && !OrganismObstacles.buried(e)
                        && e instanceof com.taremon.anchorlib.biology.organism.BiologicalOrganism
                        && !SkinColonies.attachedTo(e, this)
                        && !OrganismObstacles.feedingContact(this, e))) {
      if (count++ >= 16) break;
      if (!getBoundingBox().intersects(other.getBoundingBox())
          || OrganismObstacles.feedingContact(this, other)) continue;
      Vec3 away = position().subtract(other.position());
      if (away.lengthSqr() < .0001) {
        double angle = Math.floorMod(getUUID().hashCode() ^ other.getUUID().hashCode(), 628) / 100.;
        away =
            new Vec3(Math.cos(angle), 0, Math.sin(angle))
                .scale(getUUID().compareTo(other.getUUID()) < 0 ? 1 : -1);
      }
      push = push.add(away.normalize());
    }
    if (push.lengthSqr() < 1e-9) return Vec3.ZERO;
    push = push.normalize().scale(.025 * dt);
    var a = anchor();
    return a != null && a.contains(getX() + push.x, getY() + push.y, getZ() + push.z)
        ? push
        : Vec3.ZERO;
  }

  /**
   * Surface buoyancy holds the exposed blowhole while breathing/resting; the spout never applies
   * force.
   */
  private boolean surfaceBuoyancy(double dt) {
    if (!(level() instanceof ServerLevel l)
        || anchor() == null
        || !Set.of("SURFACE", "BREATHE", "REST", "RECOVER").contains(action)
        || destination != null && !breathesAir()) return false;
    var water = EcosystemWater.near(l, anchor(), blowhole());
    if (water == null) return false;
    var hole = blowhole();
    if (hole.y < water.top() - 1 || hole.y > water.top() + .6) return false;
    var flow =
        com.taremon.anchorlib.biology.environment.FlowLocomotion.motion(
            this, this, anchor().environment(l), Vec3.ZERO, dt);
    double dy = Math.max(-.04 * dt, Math.min(.04 * dt, water.top() + .25 - hole.y));
    move(MoverType.SELF, new Vec3(flow.x, dy, flow.z));
    setDeltaMovement(Vec3.ZERO);
    return true;
  }

  @Override
  protected void physicalSupport(double dt) {
    if (whale()) {
      oralInflow(dt);
      if (surfaceBuoyancy(dt)) return;
    }
    if (hag() && burrow > 0) return;
    if (morph.freeSwimming() && aquaticContact()) {
      if (level() instanceof ServerLevel) {
        Vec3 push = separation(dt);
        if (push.lengthSqr() > 0) move(MoverType.SELF, push);
      }
      if (destination == null && anchor() != null && level() instanceof ServerLevel l) {
        var motion =
            com.taremon.anchorlib.biology.environment.FlowLocomotion.motion(
                this, this, anchor().environment(l), Vec3.ZERO, dt);
        move(MoverType.SELF, motion);
      }
      return;
    }
    super.physicalSupport(dt);
  }

  @Override
  public void tick() {
    super.tick();
    if (!level().isClientSide) {
      if (whale()) entityData.set(FEED_PHASE, (float) feedingPhase());
      entityData.set(UNDER, burrow);
      if (hag() && burrow > 0)
        visual(
            burrow == 1
                ? "burrow_enter"
                : burrow == 3
                    ? "emerge"
                    : undergroundGoal != null || !tunnel.isEmpty() ? "buried_travel" : "rest");
      if (level() instanceof ServerLevel l
          && anchor() != null
          && com.taremon.anchorlib.time.SimulationWorkGate.maintenance(
              l.getGameTime(), getUUID(), 20))
        algaeVisual(SkinColonies.algaeDescription(this, anchor()));
      if (metaStart >= 0) entityData.set(META, (float) Math.min(1, (age - metaStart) / 80.));
    }
    if (!level().isClientSide
        && hag()
        && burrow == 2
        && !granular(blockPosition())
        && level().hasChunkAt(blockPosition())
        && !level().getBlockCollisions(this, getBoundingBox()).iterator().hasNext()) {
      burrow = 0;
      tunnel.clear();
      undergroundGoal = null;
    }
  }

  @Override
  protected Vec3 facingMotion(Vec3 propulsion, Vec3 movement) {
    if (whale() && action.equals("LUNGE_FEED") && foodTarget != null && edible(foodTarget))
      return foodTarget.getBoundingBox().getCenter().subtract(position());
    return whale() && Set.of("SURFACE", "BREATHE").contains(action)
        ? propulsion
        : super.facingMotion(propulsion, movement);
  }

  @Override
  protected double arrivalDistanceSqr() {
    return whale() && Set.of("SURFACE", "BREATHE").contains(action)
        ? 1e-10
        : super.arrivalDistanceSqr();
  }

  @Override
  protected boolean requiresImmersion() {
    return super.requiresImmersion() && !(hag() && burrow > 0);
  }

  @Override
  protected double locomotionMultiplier() {
    return action.equals("LUNGE_FEED") ? 2 : whale() && action.equals("FLEE") ? 1.6 : 1;
  }

  @Override
  protected double fleeingAnimationMultiplier() {
    return whale() ? 1.6 : super.fleeingAnimationMultiplier();
  }

  @Override
  protected String walkClip() {
    return whale()
        ? (action.equals("LUNGE_FEED") ? "lunge_feed" : "idle_swim")
        : ray()
            ? "glide"
            : hag()
                ? (OrganismPhysics.inWater(this) ? "swim" : "crawl")
                : fish() ? "cruise" : "swim";
  }

  @Override
  protected boolean currentDriftEnabled() {
    return morph.zooid() || super.currentDriftEnabled();
  }

  @Override
  public LocomotionMode currentLocomotionMode() {
    return hag() && burrow > 0
        ? LocomotionMode.BENTHIC_CRAWL
        : morph.freeSwimming() ? LocomotionMode.AQUATIC : super.currentLocomotionMode();
  }

  @Override
  public boolean consuming(Entity e) {
    return super.consuming(e)
        || foodTarget == e && Set.of("HUNT", "VENTRAL_FEED", "EXCAVATE").contains(action);
  }

  @Override
  public boolean hurt(net.minecraft.world.damagesource.DamageSource s, float amount) {
    if (fullyBuried() && s.getEntity() != null) return false;
    if (s.getEntity() != null) attacker = s.getEntity().getUUID();
    return super.hurt(s, amount);
  }

  private EggClutchEntity clutch() {
    return guardedClutch != null
            && level() instanceof ServerLevel l
            && l.getEntity(guardedClutch) instanceof EggClutchEntity e
        ? e
        : null;
  }

  private Vec3 findNest() {
    if (nest != null && validNest(nest)) return nest;
    for (int y = -1; y <= 0; y++)
      for (int x = -1; x <= 1; x++)
        for (int z = -1; z <= 1; z++) {
          var p = blockPosition().offset(x, y, z);
          if (!level().hasChunkAt(p)) continue;
          var shape = level().getBlockState(p).getCollisionShape(level(), p);
          if (shape.isEmpty()
              || (SubstrateLookup.mask(level().getBlockState(p))
                      & (SubstrateTraits.ROUGH.bit | SubstrateTraits.CONSOLIDATED.bit))
                  == 0) continue;
          var v = new Vec3(p.getX() + .5, p.getY() + shape.bounds().maxY + .015, p.getZ() + .5);
          if (validNest(v) && PsychologyAwareness.seesPoint(this, v)) {
            nest = v;
            return v;
          }
        }
    return null;
  }

  private boolean validNest(Vec3 v) {
    var p = BlockPos.containing(v);
    var floor = BlockPos.containing(v.add(0, -.04, 0));
    return level().hasChunkAt(p)
        && level().hasChunkAt(floor)
        && level().getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)
        && !level().getBlockState(floor).getCollisionShape(level(), floor).isEmpty();
  }

  /** Same-morph safety drive is continuous, never a hard life/reproduction gate. */
  @Override
  public double threatScore() {
    double fear = Math.max(super.threatScore(), morph != null && morph.zooid() ? isolationFear : 0);
    return morph != null && hag() && fullyBuried() ? fear * .35 : fear;
  }

  @Override
  public boolean biologicalActionComplete() {
    return action.equals("SHOAL")
        ? age - actionSince >= 160
        : action.equals("THREAT_SLIME")
            ? age < slimeUntil
            : action.equals("BURROW_ENTER")
                ? burrow == 2
                : action.equals("EMERGE")
                    ? burrow == 0
                    : action.equals("BURIED_TRAVEL")
                        ? undergroundGoal == null && tunnel.isEmpty()
                        : super.biologicalActionComplete();
  }

  public Vec3 mouthPoint() {
    return ColonialHost.toWorld(
        hag()
            ? new Vec3(
                0,
                1 / 16.,
                morph.deep() ? (baby() ? -11 / 16. : -41 / 16.) : baby() ? -9 / 16. : -25 / 16.)
            : new Vec3(0, baby() ? 4 / 16. : 5 / 16., baby() ? -28 / 16. : -56 / 16.),
        position(),
        getYRot());
  }

  public double feedingPhase() {
    if (level().isClientSide) return entityData.get(FEED_PHASE);
    if (!whale()
        || nursingDependent()
        || !Set.of("LUNGE_FEED", "FORAGE", "FILTER", "MICRO_FEED").contains(action)
        || anchor() == null) return -1;
    // The physical mouth follows elapsed organism time, not the batched decision counter. At 3x
    // speed one maintenance interval is 60 units and can otherwise skip the entire open phase.
    boolean lunge = action.equals("LUNGE_FEED");
    long elapsed = Math.max(0, age - actionSince);
    return (elapsed % (lunge ? 80 : 40)) * (lunge ? 1 : 2);
  }

  public boolean entraining(Entity prey) {
    if (!oralInflowActive() || !edible(prey)) return false;
    var offset = prey.getBoundingBox().getCenter().subtract(mouthPoint());
    return offset.lengthSqr() < (baby() ? 1.75 * 1.75 : 9)
        && offset.normalize().dot(mouthPoint().subtract(position()).multiply(1, 0, 1).normalize())
            >= -.12;
  }

  public boolean oralInflowActive() {
    return whale()
        && !nursingDependent()
        && isAlive()
        && Set.of("LUNGE_FEED", "FORAGE", "FILTER", "MICRO_FEED").contains(action)
        && anchor() != null
        && !anchor().paused()
        && WhaleFeedingCycle.aperture(feedingPhase()) > .1;
  }

  private void oralInflow(double dt) {
    if (!oralInflowActive()
        || !(level() instanceof ServerLevel l)
        || !(dt > 0)
        || !EcosystemWater.water(l, mouthPoint())) return;
    var mouth = mouthPoint();
    var forward = mouth.subtract(position()).multiply(1, 0, 1).normalize();
    double reach = baby() ? 1.75 : 3;
    int examined = 0;
    for (var e : l.getEntities(this, new AABB(mouth, mouth).inflate(reach), this::edible)) {
      if (examined++ >= 32) break;
      var point = e.getBoundingBox().getCenter();
      if (!EcosystemWater.water(l, point)
          || l.clip(
                      new net.minecraft.world.level.ClipContext(
                          mouth,
                          point,
                          net.minecraft.world.level.ClipContext.Block.COLLIDER,
                          net.minecraft.world.level.ClipContext.Fluid.NONE,
                          this))
                  .getType()
              != HitResult.Type.MISS) continue;
      var step = WhaleInflow.motion(mouth, forward, point, reach, dt);
      var next = e.position().add(step);
      var a = anchor();
      if (a.contains(next.x, next.y, next.z)
          && l.hasChunkAt(BlockPos.containing(next))
          && l.noCollision(e, e.getBoundingBox().move(step))) e.move(MoverType.SELF, step);
      if (hunger > .03
          && age >= lastOralBite + 20
          && e.getBoundingBox().inflate(.3).contains(mouth)) {
        lastOralBite = age;
        bitePlankton(e, .35);
      }
    }
  }

  @Override
  public void ingestPreyTissue(double paid) {
    if (!whale() || planktonBite == null) {
      super.ingestPreyTissue(paid);
      return;
    }
    planktonBitePaid += paid;
    double old = hunger;
    eat(paid, .9);
    hunger = unit(old - paid * 3);
  }

  @Override
  protected long gestationTicks() {
    return whale() ? 28000 : ray() ? 8000 : hag() ? 4000 : fish() ? 60 : 800;
  }

  @Override
  protected void release(EcosystemData.Anchor a) {
    if (!(level() instanceof ServerLevel l)) return;
    if (whale() || ray()) {
      if (internalBrood == null) {
        if (!reproduction.fertilized
            || reproduction.gestation < gestationTicks()
            || reproduction.reservedMass <= 0) return;
        internalBrood =
            new BroodRecord(
                UUID.randomUUID(),
                getUUID(),
                reproduction.mate,
                whale() ? BroodRecord.Kind.WHALE : BroodRecord.Kind.RAY,
                genetics.genome(),
                reproduction.donor,
                whale() ? 1 : 2,
                reproduction.reservedMass,
                true);
        internalBrood.development = 1;
        reproduction.completed(age, internalBrood.id);
      }
      internalBrood
          .next(Map.of(morph, Math.max(.001, habitat.score())))
          .ifPresent(b -> FaunaBirth.spawn(l, a, internalBrood, b, getX(), getY(), getZ()));
      if (internalBrood.consumed >= internalBrood.eggs) internalBrood = null;
      visual("give_birth");
      return;
    }
    if (!reproduction.fertilized
        || reproduction.gestation < gestationTicks()
        || reproduction.reservedMass <= 0) return;
    if (hag() && !fullyBuried()) {
      setAction("BURROW_ENTER", "", "Protect large anchored eggs in sediment");
      return;
    }
    Vec3 at = position().add(0, hag() ? .02 : getBbHeight() + .05, 0);
    ForagingBody father = null;
    if (fish()) {
      var e = l.getEntity(reproduction.mate);
      if (!(e instanceof ForagingBody f) || f.findNest() == null) return;
      father = f;
      at = f.nest;
      if (position().distanceToSqr(at) > 1) {
        destination = at.add(0, .15, 0);
        visual(walkClip());
        return;
      }
    }
    var b =
        new BroodRecord(
            UUID.randomUUID(),
            getUUID(),
            reproduction.mate,
            morph.zooid()
                ? BroodRecord.Kind.ZOOID
                : hag() ? BroodRecord.Kind.HAGFISH : BroodRecord.Kind.FISH,
            genetics.genome(),
            reproduction.donor,
            hag() ? 2 : 4,
            reproduction.reservedMass,
            true);
    if (morph.deep()) b.retainMorph(morph);
    var eggs = ShoreContent.HERMIT_EGG_CLUTCH.get().create(l);
    if (eggs == null) return;
    eggs.initialize(a, b, BlockPos.containing(at.add(0, -.04, 0)), 1, at.x, at.y, at.z);
    if (morph.zooid()) {
      if (morph == FaunaMorph.ZOOID_COPEPOD || morph == FaunaMorph.ZOOID_KRILL) eggs.carryBy(this);
      else eggs.releasePelagic();
    }
    if (!hag() && !l.noCollision(eggs, eggs.getBoundingBox()) || !l.addFreshEntity(eggs)) {
      a.participants.remove(eggs.getUUID());
      return;
    }
    if (father != null) father.guardedClutch = eggs.getUUID();
    reproduction.completed(age, b.id);
    reproductiveEmission();
    visual("release_larvae");
  }

  @Override
  protected double heldMass() {
    return super.heldMass() + waste;
  }

  @Override
  protected void clearMass() {
    super.clearMass();
    waste = 0;
  }

  @Override
  public List<Socket> colonySockets() {
    return whale() ? (baby() ? CALF : WHALE) : ray() ? (baby() ? RAY_BABY : RAY) : List.of();
  }

  @Override
  public double colonyBurial() {
    return ray() ? burial() : 0;
  }

  private static List<Socket> whaleSockets(boolean baby) {
    var out = new ArrayList<Socket>();
    int[] zs = baby ? new int[] {-12, -2, 8} : new int[] {-24, -8, 8};
    for (int z = 0; z < zs.length; z++)
      for (int x : new int[] {-1, 1}) {
        double localZ = zs[z] / 16.;
        out.add(
            new Socket(
                "dorsal_" + z + "_" + x,
                new Vec3(
                    x * (baby ? 3 : 5) / 16.,
                    NativeFaunaAnatomy.whaleDorsalHeight(baby, localZ),
                    localZ),
                new Vec3(0, 1, 0),
                baby ? .18 : .3));
      }
    return List.copyOf(out);
  }

  private static List<Socket> raySockets(double s) {
    return List.of(
        new Socket(
            "left",
            new Vec3(-.22 * s, (s < 1 ? 3 / 16. : 6 / 16.) + .001, -.08 * s),
            new Vec3(0, 1, 0),
            .18 * s),
        new Socket(
            "right",
            new Vec3(.22 * s, (s < 1 ? 3 / 16. : 6 / 16.) + .001, -.08 * s),
            new Vec3(0, 1, 0),
            .18 * s));
  }

  @Override
  public com.google.gson.JsonObject inspectFields() {
    var j = super.inspectFields();
    j.add("Family colony", familyColony.inspect(age));
    j.addProperty("Atmospheric air", air);
    if (whale()) {
      j.addProperty("Full air duration (simulation ticks)", airCapacityTicks());
      j.addProperty(
          "Safe air remaining (simulation ticks)", Math.max(0, (air - .03) * airCapacityTicks()));
      j.addProperty("Surface safety budget (simulation ticks)", surfaceLeadTicks());
    }
    j.addProperty("Milk dependent", nursingDependent());
    if (whale()) j.addProperty("Oral inflow", oralInflowActive());
    if (morph.zooid()) {
      j.addProperty("Same-morph companions", shoal.size());
      j.addProperty("Isolation fear", isolationFear);
    }
    j.addProperty("Pending deposition", waste);
    j.addProperty("Metamorphosis", metamorphosis());
    j.addProperty("Underground travel", hag());
    j.addProperty("Burrow phase", burrow);
    j.addProperty("Partial burial", burial());
    j.addProperty(
        "Reproduction mode",
        whale()
            ? "Placental live birth; reserve-funded lactation"
            : ray()
                ? "Aplacental live birth; reserve-funded histotrophy"
                : fish()
                    ? "Attached eggs; paternal fanning"
                    : hag()
                        ? "Large filament-anchored eggs in granular sediment"
                        : "Carried/released eggs; common planuloid BABY");
    return j;
  }

  @Override
  public void remove(RemovalReason reason) {
    if (reason.shouldDestroy()) SkinColonies.release(this);
    super.remove(reason);
  }

  @Override
  public void addAdditionalSaveData(CompoundTag t) {
    super.addAdditionalSaveData(t);
    familyColony.save(t);
    t.putDouble("WhaleAir", air);
    t.putDouble("WhaleWaste", waste);
    t.putLong("NextDeposit", nextDeposit);
    t.putLong("NextCall", nextCall);
    t.putLong("MetaStart", metaStart);
    t.putInt("HagBurrow", burrow);
    t.putFloat("RayBurial", burial());
    t.putLongArray("HagRoute", tunnel.stream().mapToLong(BlockPos::asLong).toArray());
    if (undergroundGoal != null) point(t, "HagGoal", undergroundGoal);
    if (nest != null) point(t, "Nest", nest);
    if (guardedClutch != null) t.putUUID("GuardedClutch", guardedClutch);
    t.putLong("SlimeUntil", slimeUntil);
    t.putLong("TailUntil", tailUntil);
  }

  private static void point(CompoundTag t, String k, Vec3 p) {
    t.putDouble(k + "X", p.x);
    t.putDouble(k + "Y", p.y);
    t.putDouble(k + "Z", p.z);
  }

  private static Vec3 point(CompoundTag t, String k) {
    return t.contains(k + "X")
        ? new Vec3(t.getDouble(k + "X"), t.getDouble(k + "Y"), t.getDouble(k + "Z"))
        : null;
  }

  @Override
  public void readAdditionalSaveData(CompoundTag t) {
    super.readAdditionalSaveData(t);
    familyColony.load(t);
    air = t.contains("WhaleAir") ? unit(t.getDouble("WhaleAir")) : 1;
    waste = CellResources.safe(t.getDouble("WhaleWaste"));
    nextDeposit = t.getLong("NextDeposit");
    nextCall = t.getLong("NextCall");
    metaStart = t.contains("MetaStart") ? t.getLong("MetaStart") : -1;
    entityData.set(
        META,
        metaStart >= 0 ? (float) Math.min(1, (age - metaStart) / 80.) : super.baby() ? 0f : 1f);
    burrow = Math.max(0, Math.min(3, t.getInt("HagBurrow")));
    entityData.set(UNDER, burrow);
    if (hag() && burrow > 0)
      visual(
          burrow == 1
              ? "burrow_enter"
              : burrow == 3
                  ? "emerge"
                  : undergroundGoal != null || !tunnel.isEmpty() ? "buried_travel" : "rest");
    if (level() instanceof ServerLevel l
        && anchor() != null
        && com.taremon.anchorlib.time.SimulationWorkGate.maintenance(
            l.getGameTime(), getUUID(), 20))
      algaeVisual(SkinColonies.algaeDescription(this, anchor()));
    entityData.set(BURIAL, (float) unit(t.getFloat("RayBurial")));
    tunnel.clear();
    for (long p : t.getLongArray("HagRoute")) tunnel.add(BlockPos.of(p));
    undergroundGoal = point(t, "HagGoal");
    nest = point(t, "Nest");
    guardedClutch = t.hasUUID("GuardedClutch") ? t.getUUID("GuardedClutch") : null;
    slimeUntil = t.getLong("SlimeUntil");
    tailUntil = t.getLong("TailUntil");
    refreshDimensions();
  }
}
