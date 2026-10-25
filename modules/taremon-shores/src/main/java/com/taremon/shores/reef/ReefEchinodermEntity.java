package com.taremon.shores.reef;

import com.taremon.anchorlib.attachment.*;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** ECHINODERM body capability on the shared paid animal lifecycle. GAMEPLAY COMPOSITE anatomy. */
public final class ReefEchinodermEntity extends MetabolicBody
    implements com.taremon.shores.biology.CompoundCollisionBody, ColonialHost {
  private static final EntityDataAccessor<String> BRANCHES =
      SynchedEntityData.defineId(ReefEchinodermEntity.class, EntityDataSerializers.STRING);
  private static final EntityDataAccessor<Boolean> SETTLED =
      SynchedEntityData.defineId(ReefEchinodermEntity.class, EntityDataSerializers.BOOLEAN);
  private static final EntityDataAccessor<Integer>
      FACE = SynchedEntityData.defineId(ReefEchinodermEntity.class, EntityDataSerializers.INT),
      SYMBIONT_COLOR =
          SynchedEntityData.defineId(ReefEchinodermEntity.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Float>
      PIGMENT = SynchedEntityData.defineId(ReefEchinodermEntity.class, EntityDataSerializers.FLOAT),
      FLOW_X = SynchedEntityData.defineId(ReefEchinodermEntity.class, EntityDataSerializers.FLOAT),
      FLOW_Z = SynchedEntityData.defineId(ReefEchinodermEntity.class, EntityDataSerializers.FLOAT);
  public final ReefGrowth growth = new ReefGrowth();
  public UUID symbiontId;
  private String skinSocket = "";
  private long nextGrowth;
  private double photoReceived;
  private Entity prey;
  private String branchCache = "";
  private List<CoralShape.Unit> visualBranches = List.of(new CoralShape.Unit(0, 0, 0));

  public ReefEchinodermEntity(EntityType<? extends MetabolicBody> t, Level l) {
    super(t, l, FaunaMorph.REEF_ECHINODERM);
    bodyMass = ReefGrowth.UNIT_MASS;
    metabolism.reserve = .08;
  }

  protected void defineSynchedData(SynchedEntityData.Builder b) {
    super.defineSynchedData(b);
    b.define(BRANCHES, "0,0,0");
    b.define(SETTLED, false);
    b.define(FACE, 1);
    b.define(SYMBIONT_COLOR, 0);
    b.define(PIGMENT, 0f);
    b.define(FLOW_X, 0f);
    b.define(FLOW_Z, 0f);
  }

  public boolean settled() {
    return level().isClientSide
        ? entityData.get(SETTLED)
        : attachment.mode() != AttachmentState.Mode.DETACHED;
  }

  public int supportFace() {
    return entityData.get(FACE);
  }

  public float pigment() {
    return entityData.get(PIGMENT);
  }

  public int symbiontColor() {
    return entityData.get(SYMBIONT_COLOR);
  }

  public float flowX() {
    return entityData.get(FLOW_X);
  }

  public float flowZ() {
    return entityData.get(FLOW_Z);
  }

  public List<CoralShape.Unit> branches() {
    if (!level().isClientSide) return growth.units;
    var value = entityData.get(BRANCHES);
    if (!value.equals(branchCache)) {
      rigidPosition = null;
      var out = new ArrayList<CoralShape.Unit>();
      for (var part : value.split(";")) {
        var xyz = part.split(",");
        if (xyz.length == 3)
          out.add(
              new CoralShape.Unit(
                  Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2])));
      }
      visualBranches = List.copyOf(out);
      branchCache = value;
    }
    return visualBranches;
  }

  private void record(String message) {
    var a = anchor();
    if (a != null && level() instanceof ServerLevel l) {
      com.taremon.shores.inspection.ShoreObservations.observe(l, a, this);
      var subject = a.observations.subjects.get(getUUID());
      if (subject != null)
        com.taremon.shores.inspection.ShoreObservations.event(
            a, subject, "REEF_EVENT", message, false, true);
    }
  }

  private void syncReef() {
    rigidPosition = null;
    entityData.set(SETTLED, settled());
    entityData.set(
        BRANCHES,
        growth.units.stream()
            .map(u -> u.x() + "," + u.y() + "," + u.z())
            .collect(java.util.stream.Collectors.joining(";")));
    updateReefBounds();
  }

  public Vec3 local(Vec3 point) {
    return ModularBody.rotatePoint(supportFace(), point.x, point.y, point.z);
  }

  public Vec3 world(Vec3 point) {
    return ColonialHost.toWorld(local(point), position(), getYRot());
  }

  public AABB unitBounds(CoralShape.Unit u, double extra) {
    var center = world(new Vec3(u.x() * .25, u.y() * .25 + .125, u.z() * .25));
    return new AABB(
        center.x - .125 - extra,
        center.y - .125 - extra,
        center.z - .125 - extra,
        center.x + .125 + extra,
        center.y + .125 + extra,
        center.z + .125 + extra);
  }

  private List<AABB> rigidParts = List.of();
  private List<AABB> unionParts;
  private AABB unionBounds;
  private Vec3 rigidPosition;
  private float rigidYaw;
  private int rigidFace, rigidCount;

  @Override
  public List<AABB> rigidCollisionBoxes() {
    var units = branches();
    if (rigidPosition == null
        || !rigidPosition.equals(position())
        || rigidYaw != getYRot()
        || rigidFace != supportFace()
        || rigidCount != units.size()) {
      var boxes = new ArrayList<AABB>(units.size());
      double angle = Math.toRadians(getYRot());
      double radius = .125 * (Math.abs(Math.cos(angle)) + Math.abs(Math.sin(angle)));
      for (var u : units) {
        var center = world(new Vec3(u.x() * .25, u.y() * .25 + .125, u.z() * .25));
        boxes.add(
            new AABB(
                center.x - radius,
                center.y - .125,
                center.z - radius,
                center.x + radius,
                center.y + .125,
                center.z + radius));
      }
      rigidParts = List.copyOf(boxes);
      rigidPosition = position();
      rigidYaw = getYRot();
      rigidFace = supportFace();
      rigidCount = units.size();
    }
    return rigidParts;
  }

  /**
   * Entity.move in 1.21.1 translates the origin directly. Keep asymmetric native bounds; centring
   * them by adding empty space creates phantom floor support after detachment.
   */
  @Override
  protected AABB makeBoundingBox() {
    if (entityData != null && baby())
      return new AABB(
          getX() - .125, getY(), getZ() - .125, getX() + .125, getY() + .3125, getZ() + .1875);
    if (growth == null || entityData == null) return super.makeBoundingBox();
    var parts = rigidCollisionBoxes();
    if (unionParts != parts) {
      AABB aggregate = null;
      for (var box : parts) aggregate = aggregate == null ? box : aggregate.minmax(box);
      unionParts = parts;
      unionBounds = aggregate;
    }
    AABB b = unionBounds;
    if (b == null) return super.makeBoundingBox();
    if (!settled())
      b = new AABB(b.minX, getY(), b.minZ, b.maxX, Math.max(getY() + .25, b.maxY), b.maxZ);
    return b;
  }

  private void updateReefBounds() {
    setBoundingBox(makeBoundingBox());
  }

  @Override
  public void tick() {
    if (attachment.mode() == AttachmentState.Mode.ENTITY && level() instanceof ServerLevel l) {
      var host = l.getEntity(attachment.target());
      if (host != null) {
        if (SkinColonies.valid(host) && ((ColonialHost) host).socket(skinSocket) != null) {
          setPos(SkinColonies.point(host, ((ColonialHost) host).socket(skinSocket)));
          setYRot(host.getYRot());
        } else detachSkin();
      }
    }
    updateReefBounds();
    super.tick();
    if (!isRemoved()) updateReefBounds();
  }

  @Override
  protected List<Vec3> travelPoints() {
    return baby() && !settled() ? List.copyOf(swimPoints) : super.travelPoints();
  }

  @Override
  protected boolean requiresImmersion() {
    return baby() && !settled();
  }

  @Override
  public boolean mobile() {
    return !settled();
  }

  @Override
  public boolean canBeCollidedWith() {
    return isAlive() && settled() && attachment.mode() != AttachmentState.Mode.ENTITY;
  }

  @Override
  public boolean isPushable() {
    return !settled() && super.isPushable();
  }

  @Override
  public void push(Entity other) {
    if (!settled()) super.push(other);
  }

  @Override
  protected boolean maturationClearance() {
    return settled();
  }

  public boolean settleOnHost(ServerLevel l, Entity host, String id) {
    if (!settlementReady()) return false;
    if (!SkinColonies.valid(host) || SkinColonies.occupied(l, host, id, this)) return false;
    var s = ((ColonialHost) host).socket(id);
    if (s == null || !EcosystemWater.water(l, SkinColonies.point(host, s))) return false;
    skinSocket = id;
    attachment.attach(host.getUUID(), 0, 0, 0);
    setPos(SkinColonies.point(host, s));
    setYRot(host.getYRot());
    entityData.set(FACE, Direction.UP.ordinal());
    syncReef();
    return true;
  }

  public void moveSkinHost(Entity host) {
    attachment.attach(host.getUUID(), 0, 0, 0);
  }

  public void detachSkin() {
    attachment.detach();
    skinSocket = "";
    entityData.set(FACE, Direction.UP.ordinal());
    syncReef();
  }

  private boolean settlementReady() {
    return !baby() || lifeHistory.development() >= 1;
  }

  private boolean settleTouch(ServerLevel l) {
    if (!settlementReady()) return false;
    for (var host : l.getEntities(this, getBoundingBox().inflate(1), SkinColonies::valid))
      for (var s : ((ColonialHost) host).colonySockets())
        if (position().distanceToSqr(SkinColonies.point(host, s)) < .04
            && settleOnHost(l, host, s.id())) return true;
    return false;
  }

  public boolean settle(ServerLevel l, BlockPos support, Direction face) {
    if (!settlementReady()) return false;
    var a = anchor();
    if (a == null
        || !l.hasChunkAt(support)
        || CnidarianHabitat.support(
                CnidarianMorph.ANEMONE,
                com.taremon.anchorlib.environmentmodule.field.SubstrateLookup.mask(
                    l.getBlockState(support)))
            <= 0) return false;
    Vec3 at =
        Vec3.atCenterOf(support)
            .add(face.getStepX() * .502, face.getStepY() * .502, face.getStepZ() * .502);
    if (!l.getFluidState(BlockPos.containing(at)).is(net.minecraft.tags.FluidTags.WATER))
      return false;
    var old = position();
    int previous = supportFace();
    setPos(at);
    entityData.set(FACE, face.ordinal());
    setYRot(180);
    yBodyRot = yHeadRot = 180;
    var box = unitBounds(growth.units.getFirst(), 0);
    if (!l.noCollision(this, box) || !SessileClearance.free(l, a, box, getUUID())) {
      setPos(old);
      entityData.set(FACE, previous);
      return false;
    }
    attachment.substrate(support.asLong());
    destination = null;
    heading = null;
    setDeltaMovement(Vec3.ZERO);
    syncReef();
    record("REEF_SETTLEMENT loaded contact " + face);
    a.livingHabitat.invalidate();
    return true;
  }

  private boolean touchesPrey(Entity e) {
    for (var u : growth.units) {
      if (!unitBounds(u, .45).intersects(e.getBoundingBox())) continue;
      var start = world(new Vec3(u.x() * .25, u.y() * .25 + .3, u.z() * .25));
      if (level()
              .clip(
                  new net.minecraft.world.level.ClipContext(
                      start,
                      e.getBoundingBox().getCenter(),
                      net.minecraft.world.level.ClipContext.Block.COLLIDER,
                      net.minecraft.world.level.ClipContext.Fluid.NONE,
                      this))
              .getType()
          == HitResult.Type.MISS) return true;
    }
    return false;
  }

  @Override
  protected void senseBody(EcosystemData.Anchor a) {
    prey = null;
    if (level() instanceof ServerLevel l) {
      var flow =
          com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
              this,
              a.environment(l),
              com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC);
      entityData.set(FLOW_X, (float) flow.x());
      entityData.set(FLOW_Z, (float) flow.z());
    }
    for (var e : sensed)
      if (PlanktonPrey.matches(e) && touchesPrey(e)) {
        prey = e;
        break;
      }
  }

  @Override
  protected void advanceBiology(EcosystemData.Anchor a, double dt) {
    super.advanceBiology(a, dt);
    var sym = symbiont();
    if (sym != null && sym.state.mass > 0) {
      entityData.set(
          SYMBIONT_COLOR, sym.geneticState().genome().value(Genome17.Locus.PHENOTYPIC_VARIANT));
      entityData.set(PIGMENT, (float) sym.state.pigment);
    } else {
      if (level() instanceof ServerLevel l && symbiontId != null && l.getEntity(symbiontId) != null)
        symbiontId = null;
      entityData.set(PIGMENT, (float) (pigment() * Math.exp(-dt * .001)));
    }
    if (settled()
        && level() instanceof ServerLevel l
        && !OrganismPhysics.attachmentValid(this, attachment)) {
      attachment.detach();
      entityData.set(FACE, Direction.UP.ordinal());
      syncReef();
      record("REEF_SUPPORT_LOST retained paid branches");
    }
  }

  public ReefSymbiontEntity symbiont() {
    return level() instanceof ServerLevel l
            && symbiontId != null
            && l.getEntity(symbiontId) instanceof ReefSymbiontEntity s
        ? s
        : null;
  }

  public boolean acquire(ReefSymbiontEntity sym) {
    if (sym == null
        || sym.host != null
        || sym.state.mass <= 0
        || !Objects.equals(sym.anchorId(), anchorId())) return false;
    if (symbiontId != null) {
      var old = symbiont();
      if (old != null && !old.isRemoved()) return false;
      if (level() instanceof ServerLevel l && l.getEntity(symbiontId) == null) return false;
    }
    symbiontId = sym.getUUID();
    sym.host = getUUID();
    sym.setPos(position().add(0, .1, 0));
    record("SYMBIONT_ACQUIRED population=" + sym.getUUID() + " guild=PHYTOPLANKTON");
    return true;
  }

  public double receivePhotosynthate(ReefSymbiontEntity sym) {
    if (sym == null || !sym.getUUID().equals(symbiontId)) return 0;
    double paid = sym.state.transfer(metabolism);
    photoReceived += paid;
    lifeHistory.ingest(paid);
    hunger = unit(hunger - paid * 1.5);
    return paid;
  }

  public boolean growOne(ServerLevel l, EcosystemData.Anchor a) {
    if (!settled()
        || baby()
        || growth.units.size() >= ReefGrowth.MAX_UNITS
        || metabolism.reserve < ReefGrowth.UNIT_MASS
        || cell == null
        || cell.oxygen <= .08
        || healthScore() < .35
        || habitat.score() <= .15) return false;
    for (var u : growth.candidates(getUUID().getLeastSignificantBits())) {
      var box = unitBounds(u, .005);
      if (!a.contains(box.minX, box.minY, box.minZ)
          || !a.contains(box.maxX, box.maxY, box.maxZ)
          || !l.hasChunkAt(BlockPos.containing(box.getCenter()))
          || !l.getFluidState(BlockPos.containing(box.getCenter()))
              .is(net.minecraft.tags.FluidTags.WATER)
          || !l.noCollision(this, box)
          || !SessileClearance.free(l, a, box, getUUID())) continue;
      growth.units.add(u);
      metabolism.reserve -= ReefGrowth.UNIT_MASS;
      bodyMass += ReefGrowth.UNIT_MASS;
      nextGrowth = age + 160;
      syncReef();
      a.livingHabitat.invalidate();
      record("REEF_GROWTH native branch paid=" + ReefGrowth.UNIT_MASS);
      return true;
    }
    return false;
  }

  private Map<Long, CellResources> feedingSites(EcosystemData.Anchor a) {
    var out = new LinkedHashMap<Long, CellResources>();
    if (!(level() instanceof ServerLevel l)) return out;
    for (var u : growth.units) {
      var at = world(new Vec3(u.x() * .25, u.y() * .25 + .25, u.z() * .25));
      if (!a.contains(at.x, at.y, at.z) || !l.hasChunkAt(BlockPos.containing(at))) continue;
      long key = a.grid(l.dimension().location().toString()).cellAt(at.x, at.y, at.z);
      var resource = a.biology.cached(key);
      if (resource != null && resource.known && resource.aquatic) out.putIfAbsent(key, resource);
    }
    return out;
  }

  private void filterZooplankton(EcosystemData.Anchor a, double demand) {
    double paid = 0, before = metabolism.reserve, mineral = 0;
    for (var source : feedingSites(a).values()) {
      double amount =
          source.consume(CellResources.Resource.ZOOPLANKTON, Math.max(0, demand - paid));
      double abiotic = source.abiotic;
      metabolism.ingest(source, amount, .75);
      mineral += source.abiotic - abiotic;
      paid += amount;
      if (paid >= demand) break;
    }
    if (paid > 0) {
      foodPaid = paid;
      reserveGain = metabolism.reserve - before;
      recycled = mineral;
      lifeHistory.ingest(paid * .75);
      hunger = unit(hunger - paid * 1.5);
    }
  }

  @Override
  protected boolean stationaryDefense() {
    if (!settled()) return false;
    destination = null;
    pipeline.accept(null, simulation.now());
    setAction(
        "REEF_RETRACT",
        "",
        "Immediate substrate-bound defensive response; no cell sample required");
    visual("defensive_retraction");
    return true;
  }

  @Override
  protected List<NormalizedUtility.Candidate> commonCandidates(EcosystemData.Anchor a) {
    var out = super.commonCandidates(a);
    if (!settled()) return out;
    return out.stream()
        .filter(c -> !Set.of("COURT", "FLEE", "HABITAT", "EXPLORE", "SOCIAL").contains(c.action()))
        .toList();
  }

  @Override
  protected List<NormalizedUtility.Candidate> bodyCandidates(EcosystemData.Anchor a) {
    var out = new ArrayList<NormalizedUtility.Candidate>();
    out.add(
        candidate(
                "REEF_RETRACT",
                "",
                Genome17.Primary.SAFETY,
                1,
                threatScore(),
                .001,
                0,
                0,
                0,
                settled() && threatScore() > .1,
                "contact threat")
            .interrupt(threatScore() > .7));
    out.add(
        candidate(
            "FEED",
            "",
            Genome17.Primary.RESOURCE,
            1,
            NeedCurves.feed(hunger),
            .015,
            0,
            0,
            0,
            cell != null
                && (prey != null || feedingSites(a).values().stream().anyMatch(c -> c.zoo > 0)),
            "real local zooplankton/contact prey"));
    out.add(
        candidate(
            "REEF_GROW",
            "",
            Genome17.Primary.CONDITION,
            .8,
            .75,
            .01,
            0,
            0,
            0,
            settled() && !baby() && age >= nextGrowth && metabolism.reserve > ReefGrowth.UNIT_MASS,
            "paid loaded frontier"));
    out.add(
        candidate(
            "REEF_SETTLE",
            "",
            Genome17.Primary.ENVIRONMENT,
            1,
            .95,
            .02,
            0,
            0,
            0,
            !settled() && settlementReady() && OrganismPhysics.supported(this),
            "physical substrate contact"));
    out.add(
        candidate(
            "REEF_SPAWN",
            "",
            Genome17.Primary.REPRODUCTION,
            1,
            NeedCurves.reproduction(hunger, energy, condition, habitat.score()),
            .02,
            0,
            0,
            0,
            settled()
                && !baby()
                && !reproduction.fertilized
                && metabolism.reserve >= .12
                && lifeHistory.sex() != AnimalLifeHistory.Sex.MALE
                && mate != null
                && mate.morph().guild() == ShoreGuilds.ECHINODERM
                && distanceToSqr((Entity) mate) < 9,
            "nearby compatible paid cross fertilization"));
    out.add(
        candidate(
            "REEF_MAINTAIN",
            "",
            Genome17.Primary.CONDITION,
            .5,
            .55,
            .001,
            0,
            0,
            0,
            settled(),
            "tentacle care / current orientation"));
    return out;
  }

  @Override
  protected boolean executeBody(EcosystemData.Anchor a, double dt) {
    if (!Set.of("REEF_RETRACT", "FEED", "REEF_GROW", "REEF_SETTLE", "REEF_SPAWN", "REEF_MAINTAIN")
        .contains(action)) return false;
    destination = null;
    return switch (action) {
      case "REEF_RETRACT" -> {
        visual("defensive_retraction");
        yield true;
      }
      case "FEED" -> {
        handling += dt;
        visual(prey == null ? "feeding_extension" : "zooplankton_capture");
        if (handling >= 40) {
          double feedingTicks = handling;
          handling = 0;
          filterZooplankton(a, Math.min(.12, feedingTicks * .002 * growth.units.size()));
          if (prey != null && touchesPrey(prey)) prey.hurt(damageSources().mobAttack(this), .15f);
        }
        yield true;
      }
      case "REEF_GROW" -> {
        visual("growth");
        yield level() instanceof ServerLevel l && growOne(l, a);
      }
      case "REEF_SETTLE" -> {
        visual("reopen");
        yield level() instanceof ServerLevel l && settle(l, blockPosition().below(), Direction.UP);
      }
      case "REEF_SPAWN" -> {
        if (mate == null || reproduction.fertilized || metabolism.reserve < .12) yield false;
        metabolism.reserve -= .12;
        reproduction.reservedMass = .12;
        reproduction.fertilize(mate.geneticState().genome(), mate.ecologicalId(), false);
        reproductiveEmission();
        visual("court");
        yield true;
      }
      case "REEF_MAINTAIN" -> {
        visual(
            condition < .35
                ? "stress_contraction"
                : pigment() > .1 ? "symbiosis_recovery" : "current_orientation");
        yield true;
      }
      default -> false;
    };
  }

  @Override
  protected void steer(double dt) {
    if (baby() && !settlementReady() && settled()) {
      attachment.detach();
      skinSocket = "";
      entityData.set(FACE, Direction.UP.ordinal());
      syncReef();
    }
    if (!settled() && level() instanceof ServerLevel l) settleTouch(l);
    if (settled()) {
      destination = null;
      setDeltaMovement(Vec3.ZERO);
      return;
    }
    super.steer(dt);
  }

  @Override
  protected void physicalSupport(double dt) {
    if (baby() && !settled() && OrganismPhysics.inWater(this)) {
      if (destination == null && anchor() != null && level() instanceof ServerLevel server) {
        var drift =
            com.taremon.anchorlib.biology.environment.FlowLocomotion.motion(
                this, this, anchor().environment(server), Vec3.ZERO, dt);
        move(MoverType.SELF, drift);
      }
      setDeltaMovement(Vec3.ZERO);
      return;
    }
    if (settled() && !OrganismPhysics.attachmentValid(this, attachment)) {
      attachment.detach();
      entityData.set(FACE, Direction.UP.ordinal());
      syncReef();
      record("REEF_SUPPORT_LOST retained paid branches");
      var a = anchor();
      if (a != null) a.livingHabitat.invalidate();
    }
    super.physicalSupport(dt);
  }

  @Override
  protected boolean currentDriftEnabled() {
    return !settled();
  }

  @Override
  public boolean consuming(Entity e) {
    return super.consuming(e) || action.equals("FEED") && e == prey;
  }

  @Override
  public boolean biologicalActionComplete() {
    return action.startsWith("REEF_") ? age - actionSince >= 40 : super.biologicalActionComplete();
  }

  @Override
  public Set<com.taremon.anchorlib.biology.locomotion.LocomotionMode> locomotionModes() {
    return settled()
        ? Set.of(com.taremon.anchorlib.biology.locomotion.LocomotionMode.SESSILE)
        : super.locomotionModes();
  }

  @Override
  public com.taremon.anchorlib.biology.locomotion.LocomotionMode currentLocomotionMode() {
    return settled()
        ? com.taremon.anchorlib.biology.locomotion.LocomotionMode.SESSILE
        : com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC;
  }

  @Override
  public List<Socket> colonySockets() {
    if (!settled() || baby()) return List.of();
    var out = new ArrayList<Socket>();
    for (int i = 0; i < growth.units.size(); i++) {
      var u = growth.units.get(i);
      var above = new CoralShape.Unit(u.x(), u.y() + 1, u.z());
      if (growth.units.contains(above)) continue;
      out.add(
          new Socket(
              "reef_" + i,
              local(new Vec3(u.x() * .25, u.y() * .25 + .251, u.z() * .25)),
              local(new Vec3(0, 1, 0)),
              .13));
    }
    return List.copyOf(out);
  }

  public boolean occupied(String id, Entity self) {
    if (!(level() instanceof ServerLevel l)) return true;
    var candidate = socket(id);
    if (candidate == null) return true;
    var point = ColonialHost.toWorld(colonyLocalPoint(candidate), position(), getYRot());
    double own = self instanceof PorousBody ? .375 : .18;
    for (var e : l.getEntities(this, getBoundingBox().inflate(1))) {
      if (e == self) continue;
      if (e instanceof ModularBody c && getUUID().equals(c.cycle.skinHost)) {
        for (var other : c.cycle.skinSockets) {
          var slot = socket(other);
          if (slot != null
              && point.distanceToSqr(
                      ColonialHost.toWorld(colonyLocalPoint(slot), position(), getYRot()))
                  < Math.pow(own + .18, 2)) return true;
        }
      }
      if (e instanceof PorousBody sponge && getUUID().equals(sponge.cycle.host)) {
        var slot = socket(sponge.cycle.reefSocket);
        if (slot != null
            && point.distanceToSqr(
                    ColonialHost.toWorld(colonyLocalPoint(slot), position(), getYRot()))
                < Math.pow(own + .375, 2)) return true;
      }
    }
    return false;
  }

  public boolean followSponge(PorousBody s) {
    var socket = socket(s.cycle.reefSocket);
    if (socket == null) return false;
    var at = ColonialHost.toWorld(colonyLocalPoint(socket), position(), getYRot());
    s.setPos(at);
    var offset = at.subtract(position());
    s.attachment().attach(getUUID(), offset.x, offset.y, offset.z);
    return true;
  }

  public double habitatCover() {
    return settled() ? bodyMass() * healthScore() : 0;
  }

  @Override
  public com.google.gson.JsonObject inspectFields() {
    var j = super.inspectFields();
    j.addProperty("Reef branches", growth.units.size());
    j.addProperty("Settled", settled());
    j.addProperty("Symbiont population", Objects.toString(symbiontId, "none"));
    j.addProperty("Symbiont pigmentation", pigment());
    j.addProperty("Photosynthate received", photoReceived);
    j.addProperty("Independent photosynthesis", false);
    j.addProperty("Growth mass per branch", ReefGrowth.UNIT_MASS);
    return j;
  }

  @Override
  protected void createCarcass() {
    if (deathCredited || !(level() instanceof ServerLevel l)) return;
    var a = anchor();
    if (a == null) return;
    double mass = heldMass();
    var corpse = ShoreContent.CARCASS.get().create(l);
    if (corpse == null || mass <= 0) {
      returnMass();
      return;
    }
    corpse.initializeFauna(a.id, getUUID(), morph.key(), mass);
    corpse.setBaby(baby());
    corpse.visualPhenotype(visualPhenotype());
    corpse.reefBranches(
        branches().stream()
            .map(u -> u.x() + "," + u.y() + "," + u.z())
            .collect(java.util.stream.Collectors.joining(";")));
    corpse.setPos(position());
    corpse.setYRot(180);
    if (l.addFreshEntity(corpse)) {
      a.participants.register(corpse);
      SkinColonies.transfer(this, corpse);
      clearMass();
    } else returnMass();
  }

  @Override
  public void remove(RemovalReason reason) {
    if (reason.shouldDestroy() && level() instanceof ServerLevel l) {
      var sym = symbiont();
      if (sym != null) sym.host = null;
      var a = anchor();
      if (a != null) a.livingHabitat.invalidate();
    }
    super.remove(reason);
  }

  @Override
  public void addAdditionalSaveData(CompoundTag t) {
    super.addAdditionalSaveData(t);
    growth.save(t);
    t.putString("SkinSocket", skinSocket);
    t.putInt("ReefSupportFace", supportFace());
    t.putFloat("ReefPigment", pigment());
    t.putInt("ReefSymbiontColor", symbiontColor());
    if (symbiontId != null) t.putUUID("ReefSymbiont", symbiontId);
    t.putLong("ReefNextGrowth", nextGrowth);
    t.putDouble("ReefPhotosynthate", photoReceived);
  }

  @Override
  public void readAdditionalSaveData(CompoundTag t) {
    super.readAdditionalSaveData(t);
    growth.load(t);
    skinSocket = t.getString("SkinSocket");
    entityData.set(PIGMENT, t.getFloat("ReefPigment"));
    entityData.set(SYMBIONT_COLOR, t.getInt("ReefSymbiontColor"));
    entityData.set(
        FACE, t.contains("ReefSupportFace") ? Math.floorMod(t.getInt("ReefSupportFace"), 6) : 1);
    symbiontId = t.hasUUID("ReefSymbiont") ? t.getUUID("ReefSymbiont") : null;
    nextGrowth = t.getLong("ReefNextGrowth");
    photoReceived = CellResources.safe(t.getDouble("ReefPhotosynthate"));
    syncReef();
  }
}
