package com.taremon.shores.fauna;

import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

/** Shared benthic body; diet plans specialize guild/morph rather than duplicating physiology. */
public final class BenthicBody extends MetabolicBody {
  private Entity foodTarget;
  private ForagingBody nearbyWhale;
  private net.minecraft.world.phys.Vec3 lastHostPosition, deckGoal;
  private long rideStarted = -1;

  private ForagingBody whaleHost() {
    return morph == FaunaMorph.SHORE_CRAB
            && attachment().mode() == com.taremon.anchorlib.attachment.AttachmentState.Mode.ENTITY
            && level() instanceof ServerLevel l
            && l.getEntity(attachment().target()) instanceof ForagingBody w
            && w.whale()
        ? w
        : null;
  }

  private net.minecraft.world.phys.Vec3 localDeck() {
    var host = whaleHost();
    return new net.minecraft.world.phys.Vec3(
        attachment().dx(),
        host == null
            ? attachment().dy()
            : NativeFaunaAnatomy.whaleDorsalHeight(host.baby(), attachment().dz()),
        attachment().dz());
  }

  private boolean deckFree(ForagingBody w, net.minecraft.world.phys.Vec3 local) {
    var at = ColonialHost.toWorld(local, w.position(), w.getYRot());
    var box = getBoundingBox().move(at.subtract(position()));
    var a = anchor();
    if (!(level() instanceof ServerLevel l)
        || a == null
        || !a.contains(box.minX, box.minY, box.minZ)
        || !a.contains(box.maxX, box.maxY, box.maxZ)
        || !l.hasChunksAt(
            net.minecraft.core.BlockPos.containing(box.minX, box.minY, box.minZ),
            net.minecraft.core.BlockPos.containing(box.maxX, box.maxY, box.maxZ))
        || l.getBlockCollisions(this, box).iterator().hasNext()) return false;
    return l.getEntities(
            this,
            box,
            e ->
                e != w
                    && (e instanceof com.taremon.anchorlib.biology.organism.EcologicalOrganism
                        || e instanceof LivingEntity))
        .isEmpty();
  }

  private net.minecraft.world.phys.Vec3 deckPoint(ForagingBody w) {
    if (w == null
        || !w.isAlive()
        || getBbWidth() > w.getBbWidth()
        || !Objects.equals(ecosystemId, w.anchorId())) return null;
    for (double z : new double[] {-.65, .4, -.15}) {
      var at =
          new net.minecraft.world.phys.Vec3(
              0, NativeFaunaAnatomy.whaleDorsalHeight(w.baby(), z), z);
      if (deckFree(w, at)) return at;
    }
    return null;
  }

  public boolean placeOnWhale(ForagingBody whale) {
    var local = deckPoint(whale);
    if (local == null) return false;
    setPos(ColonialHost.toWorld(local, whale.position(), whale.getYRot()));
    return boardWhale(whale);
  }

  private boolean boardWhale(ForagingBody w) {
    var local = deckPoint(w);
    if (local == null
        || position().distanceToSqr(ColonialHost.toWorld(local, w.position(), w.getYRot()))
            > .65 * .65) return false;
    attachment().attach(w.getUUID(), local.x, local.y, local.z);
    rideStarted = age;
    lastHostPosition = w.position();
    destination = null;
    pipeline.accept(null, age);
    setAction(
        "RIDE_WHALE",
        w.getUUID().toString(),
        "Physical contact with free dorsal space; existing attachment");
    return true;
  }

  private void leaveWhale(String why) {
    var w = whaleHost();
    var local = localDeck();
    attachment().detach();
    deckGoal = null;
    lastHostPosition = null;
    rideStarted = -1;
    destination = null;
    pipeline.accept(null, age);
    if (w != null) {
      var out =
          ColonialHost.toWorld(
              new net.minecraft.world.phys.Vec3(local.x < 0 ? -.25 : .25, 0, 0),
              net.minecraft.world.phys.Vec3.ZERO,
              w.getYRot());
      move(MoverType.SELF, out);
    }
    setAction("INSPECT", "", why);
    visual("swim");
  }

  @Override
  protected List<NormalizedUtility.Candidate> commonCandidates(EcosystemData.Anchor a) {
    var c = super.commonCandidates(a);
    if (whaleHost() != null)
      c.removeIf(v -> v.action().equals("EXPLORE") || v.action().equals("HABITAT"));
    return c;
  }

  @Override
  protected void steer(double dt) {
    var w = whaleHost();
    if (w == null) {
      super.steer(dt);
      return;
    }
    var flow =
        com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
            this,
            anchor() == null ? null : anchor().environment((ServerLevel) level()),
            com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC);
    double speed =
        lastHostPosition == null ? 0 : w.position().distanceTo(lastHostPosition) / Math.max(1, dt);
    lastHostPosition = w.position();
    if (!w.isAlive()
        || flow.strength() > .75
        || speed > .065
        || age < lastHitUntil
        || !Set.of(
                "BOARD_WHALE",
                "RIDE_WHALE",
                "DECK_WALK",
                "REST",
                "RECOVER",
                "FORAGE",
                "GRAZE",
                "SCAVENGE",
                "REFUGE_HOLD",
                "BROOD",
                "INSPECT")
            .contains(action)
        || destination != null) {
      leaveWhale("Released whale grip: danger, strong current, fast host or independent goal");
      return;
    }
    var local = localDeck();
    if (action.equals("DECK_WALK") && deckGoal != null) {
      var diff = deckGoal.subtract(local);
      var step = diff.length() < .012 * dt ? diff : diff.normalize().scale(.012 * dt);
      var next = local.add(step);
      if (deckFree(w, next)) {
        local = next;
        attachment().attach(w.getUUID(), local.x, local.y, local.z);
        energy = unit(energy - step.length() * .003);
        hunger = unit(hunger + step.length() * .0006);
        visual(walkClip());
      }
      if (diff.lengthSqr() < .002) {
        deckGoal = null;
        pipeline.accept(null, age);
        setAction("RIDE_WHALE", w.getUUID().toString(), "Completed local deck walk");
      }
    }
    var at = ColonialHost.toWorld(local, w.position(), w.getYRot());
    if (!deckFree(w, local)) {
      leaveWhale("Dorsal contact obstructed by terrain or another organism");
      return;
    }
    setPos(at);
    setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
    setYRot(w.getYRot());
    yBodyRot = getYRot();
    yHeadRot = getYRot();
  }

  @Override
  protected void physicalSupport(double dt) {
    if (whaleHost() != null) return;
    super.physicalSupport(dt);
  }

  @Override
  public boolean isPushable() {
    return whaleHost() == null && super.isPushable();
  }

  @Override
  public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag t) {
    super.addAdditionalSaveData(t);
    t.putLong("WhaleRideSince", rideStarted);
  }

  @Override
  public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag t) {
    super.readAdditionalSaveData(t);
    rideStarted = t.contains("WhaleRideSince") ? t.getLong("WhaleRideSince") : -1;
    lastHostPosition = null;
    deckGoal = null;
  }

  @Override
  public com.google.gson.JsonObject inspectFields() {
    var j = super.inspectFields();
    if (morph == FaunaMorph.SHORE_CRAB) {
      var w = whaleHost();
      j.addProperty("Whale transport", w == null ? "None" : w.readableLabel());
      j.addProperty("Whale ride ticks", w == null ? 0 : Math.max(0, age - rideStarted));
    }
    return j;
  }

  public BenthicBody(EntityType<? extends MetabolicBody> t, Level l, FaunaMorph m) {
    super(t, l, m);
    if (m.deep()) refreshDimensions();
  }

  @Override
  public EntityDimensions getDefaultDimensions(Pose pose) {
    if (morph == FaunaMorph.DEEP_SEA_CUCUMBER && entityData != null)
      return EntityDimensions.scalable(baby() ? 10 / 16f : 18 / 16f, baby() ? 3 / 16f : 5 / 16f);
    return super.getDefaultDimensions(pose);
  }

  private net.minecraft.world.phys.AABB deepBounds(float yaw, boolean young) {
    double x = young ? 2 / 16. : 3 / 16.,
        z = young ? 5 / 16. : 9 / 16.,
        a = Math.toRadians(yaw),
        c = Math.abs(Math.cos(a)),
        s = Math.abs(Math.sin(a));
    double X = x * c + z * s, Z = x * s + z * c;
    return new net.minecraft.world.phys.AABB(
        getX() - X,
        getY(),
        getZ() - Z,
        getX() + X,
        getY() + (young ? 3 / 16. : 5 / 16.),
        getZ() + Z);
  }

  @Override
  protected net.minecraft.world.phys.AABB makeBoundingBox() {
    return morph == FaunaMorph.DEEP_SEA_CUCUMBER && entityData != null
        ? deepBounds(getYRot(), baby())
        : super.makeBoundingBox();
  }

  @Override
  public void setYRot(float yaw) {
    if (morph == FaunaMorph.DEEP_SEA_CUCUMBER && entityData != null)
      yaw = BodyClearance.turn(this, yaw, r -> deepBounds(r, baby()));
    super.setYRot(yaw);
    if (morph == FaunaMorph.DEEP_SEA_CUCUMBER && entityData != null)
      setBoundingBox(makeBoundingBox());
  }

  @Override
  protected boolean maturationClearance() {
    return morph != FaunaMorph.DEEP_SEA_CUCUMBER
        || level().noCollision(this, deepBounds(getYRot(), false));
  }

  private boolean prey(Entity e) {
    if (!e.isAlive() || !hasLineOfSight(e)) return false;
    if (e instanceof ArticulatedBody c)
      return c.burial() < .8 && (c.morph().bivalve() || c.morph().guild() == ShoreGuilds.GASTROPOD);
    return morph == FaunaMorph.SEA_STAR
        && (e instanceof PorousBody sp && sp.cycle.biomass > 0
            || e instanceof ModularBody cn
                && cn.morph() == CnidarianMorph.ANEMONE
                && cn.lifeMode() == ModularFeeding.LifeMode.POLYP
                && cn.cycle.body > 0);
  }

  @Override
  protected void senseBody(EcosystemData.Anchor a) {
    if (morph == FaunaMorph.SHORE_CRAB)
      nearbyWhale =
          sensed.stream()
              .filter(e -> e instanceof ForagingBody w && w.whale())
              .map(e -> (ForagingBody) e)
              .filter(w -> deckPoint(w) != null)
              .min(Comparator.comparingDouble(this::distanceToSqr))
              .orElse(null);
    foodTarget =
        sensed.stream()
            .filter(
                e ->
                    !morph.cucumber()
                        && (prey(e)
                            || e instanceof CarcassEntity c
                                && c.edible()
                                && (morph == FaunaMorph.SHORE_CRAB
                                    || !c.gull()
                                        && (c.fauna().isEmpty()
                                                && (c.morph().bivalve()
                                                    || c.morph().guild == ShoreGuilds.GASTROPOD)
                                            || c.fauna().contains("anemone")
                                            || c.fauna().contains("sponge")))))
            .min(
                Comparator.comparingDouble(
                    e ->
                        distanceToSqr(e)
                            + (e instanceof ArticulatedBody c && c.morph() == ShoreMorph.MUSSEL
                                ? -2
                                : 0)))
            .orElse(null);
  }

  @Override
  protected List<NormalizedUtility.Candidate> bodyCandidates(EcosystemData.Anchor a) {
    var c = new ArrayList<NormalizedUtility.Candidate>();
    boolean det = morph.cucumber() || morph == FaunaMorph.SHORE_CRAB;
    c.add(
        candidate(
            morph.cucumber() ? "DEPOSIT_FEED" : "FORAGE",
            "DETRITUS",
            Genome17.Primary.RESOURCE,
            .85,
            hunger,
            .025,
            0,
            0,
            .08,
            det && cell != null && cell.detritus > 0 && (!morph.cucumber() || sediment > .5),
            "real sediment detritus required"));
    c.add(
        candidate(
            "FILTER_PLANKTON",
            "PLANKTON",
            Genome17.Primary.RESOURCE,
            .8,
            hunger,
            .02,
            0,
            0,
            .08,
            !morph.deep()
                && morph.cucumber()
                && cell != null
                && (cell.phyto > 0
                    || cell.zoo > 0
                    || sensed.stream()
                        .anyMatch(
                            e ->
                                PlanktonPrey.zooid(e)
                                    && getBoundingBox()
                                        .inflate(.2)
                                        .intersects(e.getBoundingBox()))),
            "real local plankton required"));
    c.add(
        candidate(
            "GRAZE",
            "MACROALGAE",
            Genome17.Primary.RESOURCE,
            .8,
            hunger,
            .025,
            0,
            0,
            .08,
            morph == FaunaMorph.SHORE_CRAB
                && LocalFeeding.amount(a.biology, cellKey, LocalFeeding.Food.MACROALGAE) > 0,
            "real local algae required"));
    c.add(
        candidate(
            "HUNT",
            foodTarget == null ? "" : foodTarget.getUUID().toString(),
            Genome17.Primary.RESOURCE,
            1,
            hunger,
            .04,
            .06,
            foodTarget == null ? 1 : unit(Math.sqrt(distanceToSqr(foodTarget)) / 8),
            .1,
            !morph.cucumber() && foodTarget != null && prey(foodTarget),
            "accessible living mollusc required"));
    c.add(
        candidate(
            "SCAVENGE",
            foodTarget == null ? "" : foodTarget.getUUID().toString(),
            Genome17.Primary.RESOURCE,
            .95,
            hunger,
            .02,
            .01,
            foodTarget == null ? 1 : unit(Math.sqrt(distanceToSqr(foodTarget)) / 8),
            .04,
            !morph.cucumber() && foodTarget instanceof CarcassEntity,
            "finite carcass required"));
    if (morph == FaunaMorph.SHORE_CRAB) {
      var host = whaleHost();
      boolean riding = host != null;
      c.add(
          candidate(
              "BOARD_WHALE",
              nearbyWhale == null ? "" : nearbyWhale.getUUID().toString(),
              Genome17.Primary.ENERGY,
              1,
              Math.max(.75, NeedCurves.rest(energy)),
              .015,
              .05,
              nearbyWhale == null ? 1 : unit(Math.sqrt(distanceToSqr(nearbyWhale)) / 8),
              .05,
              !riding && nearbyWhale != null && threatScore() < .5,
              "perceived whale with physically clear dorsal contact"));
      c.add(
          candidate(
              "RIDE_WHALE",
              riding ? host.getUUID().toString() : "",
              Genome17.Primary.ENERGY,
              1,
              Math.max(.55, NeedCurves.rest(energy)),
              .001,
              0,
              0,
              0,
              riding,
              "passive host travel costs no locomotion energy"));
      c.add(
          candidate(
              "DECK_WALK",
              "",
              Genome17.Primary.ENVIRONMENT,
              .85,
              .65,
              .02,
              0,
              0,
              0,
              riding,
              "explore free dorsal space while keeping contact"));
      c.add(
          candidate(
              "LEAVE_WHALE",
              "",
              Genome17.Primary.ENVIRONMENT,
              1,
              unit(
                  .2
                      + Math.max(0, age - rideStarted) / 2400. * .65
                      + NeedCurves.habitat(habitat.score()) * .2),
              .015,
              .03,
              0,
              0,
              riding,
              "independent choice; local needs and time on host"));
    }
    c.add(
        candidate(
                "REFUGE_HOLD",
                "",
                Genome17.Primary.SAFETY,
                .8,
                baby() ? .65 : .35,
                .01,
                0,
                0,
                0,
                morph == FaunaMorph.SHORE_CRAB && structure > .6 && hunger < .7,
                "complex refuge and fed crab required")
            .ambient(true));
    return c;
  }

  @Override
  protected boolean executeBody(EcosystemData.Anchor a, double dt) {
    if (action.equals("BOARD_WHALE")) {
      if (nearbyWhale == null) return false;
      var local = deckPoint(nearbyWhale);
      if (local == null) return false;
      if (boardWhale(nearbyWhale)) return true;
      destination = ColonialHost.toWorld(local, nearbyWhale.position(), nearbyWhale.getYRot());
      visual(walkClip());
      return true;
    }
    if (action.equals("RIDE_WHALE")) {
      if (whaleHost() == null) return false;
      destination = null;
      visual("rest");
      energy = unit(energy + dt * .0005 * genetics.profile().recovery());
      condition = unit(condition + dt * .00002);
      return true;
    }
    if (action.equals("DECK_WALK")) {
      var w = whaleHost();
      if (w == null) return false;
      destination = null;
      if (deckGoal == null) {
        for (double z : new double[] {.4, -.65, -.15}) {
          var at =
              new net.minecraft.world.phys.Vec3(
                  0, NativeFaunaAnatomy.whaleDorsalHeight(w.baby(), z), z);
          if (at.distanceToSqr(localDeck()) > .04 && deckFree(w, at)) {
            deckGoal = at;
            break;
          }
        }
      }
      visual(deckGoal == null ? "rest" : walkClip());
      return true;
    }
    if (action.equals("LEAVE_WHALE")) {
      if (whaleHost() == null) return false;
      leaveWhale("Utility selected independent exploration or local needs");
      return true;
    }

    if (action.equals("REFUGE_HOLD")) {
      destination = null;
      visual("refuge_hold");
      energy = unit(energy + dt * .0007);
      return structure > .6;
    }
    if (action.equals("FILTER_PLANKTON") || action.equals("GRAZE")) {
      destination = null;
      handling += dt;
      if (handling < 40) {
        visual("forage");
        return true;
      }
      double paid = feedLocal(a, Math.min(.3, dt * .002));
      visual(morph.cucumber() ? "forage" : paid > 0 ? "feed" : "forage");
      return paid > 0;
    }
    if (action.equals("DEPOSIT_FEED") || action.equals("FORAGE")) {
      if (cell == null || cell.detritus <= 0 || morph.cucumber() && sediment <= .5) return false;
      destination = null;
      handling += dt;
      energy = unit(energy - dt * .00015);
      if (handling < 40) {
        visual(morph.cucumber() ? "deposit_feed" : "forage");
        return true;
      }
      double paid = feedLocal(a, Math.min(.3, dt * .002));
      visual(action.equals("DEPOSIT_FEED") ? "deposit_feed" : "forage");
      return paid > 0;
    }
    if (!Set.of("HUNT", "SCAVENGE").contains(action)
        || !(level() instanceof ServerLevel l)
        || target.isEmpty()) return false;
    Entity prey = l.getEntity(UUID.fromString(target));
    if (prey == null
        || !prey.isAlive()
        || prey instanceof com.taremon.shores.entity.ArticulatedBody hidden
            && hidden.seaSlugCamouflaged()
        || !hasLineOfSight(prey)) return false;
    if (!getBoundingBox().inflate(.25).intersects(prey.getBoundingBox())) {
      destination = com.taremon.shores.biology.BodyContactApproach.destination(this, prey);
      visual(walkClip());
      handling = 0;
      return true;
    }
    destination = null;
    handling += dt;
    energy = unit(energy - dt * .0003);
    long interval = morph == FaunaMorph.SEA_STAR ? 120 : 60;
    if (handling < interval) {
      visual("hunt_grip");
      return true;
    }
    handling -= interval;
    if (prey instanceof CarcassEntity c) {
      double paid = c.consume(Math.min(.25, dt * .003));
      eat(paid, .8);
      visual(paid > 0 ? "scavenge" : "idle");
      return paid > 0;
    }
    if (!prey(prey)) return false;
    if (prey instanceof PorousBody sponge) {
      double paid = Math.min(.025, sponge.cycle.biomass);
      sponge.cycle.biomass -= paid;
      eat(paid, .8);
      sponge.cycleStage(Math.max(1, Math.min(12, (int) (sponge.cycle.biomass / .06) + 1)));
      if (sponge.cycle.biomass <= 0) sponge.discard();
      a.livingHabitat.invalidate();
      visual("feed");
      return paid > 0;
    }
    boolean hit =
        prey.hurt(damageSources().mobAttack(this), morph == FaunaMorph.SEA_STAR ? .35f : .5f);
    if (hit && morph == FaunaMorph.SHORE_CRAB) clawStrike();
    visual(hit ? "feed" : "hunt_grip");
    return true;
  }
}
