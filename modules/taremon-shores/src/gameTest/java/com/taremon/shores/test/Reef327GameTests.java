package com.taremon.shores.test;

import com.taremon.shores.reef.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.ShoreContent;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_reef327_qa")
@PrefixGameTestTemplate(false)
public final class Reef327GameTests {
  static EcosystemData.Anchor arena(GameTestHelper h) { return arena(h, 20); }

  static EcosystemData.Anchor arena(GameTestHelper h, int height) {
    return arena(h, height, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
  }

  static EcosystemData.Anchor arena(GameTestHelper h, int height, com.taremon.anchorlib.environment.AnchorGeometry geometry) {
    var p = h.absolutePos(new BlockPos(32, height, 32));
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, geometry);
    h.assertTrue(a != null, "Independent reef Anchor");
    a.simulationRate(0);
    for (int x = -4; x <= 4; x++)
      for (int z = -4; z <= 4; z++) {
        h.getLevel().setBlock(p.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
        for (int y = 0; y < 4; y++)
          h.getLevel().setBlock(p.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
      }
    return a;
  }

  static CellResources cell(GameTestHelper h, EcosystemData.Anchor a, Entity e) {
    var c =
        a.biology.cell(
            a.grid(h.getLevel().dimension().location().toString())
                .cellAt(e.getX(), e.getY(), e.getZ()));
    c.known = c.aquatic = c.oxygenKnown = true;
    c.oxygen = .8;
    c.abiotic = 10;
    c.zoo = 5;
    return c;
  }

  static ReefEchinodermEntity reef(GameTestHelper h, EcosystemData.Anchor a) {
    var e =
        (ReefEchinodermEntity)
            ShoreContent.FAUNA.get(FaunaMorph.REEF_ECHINODERM).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(a.pos.getX() + .5, a.pos.getY() + .002, a.pos.getZ() + .5);
    h.assertTrue(
        e.settle(h.getLevel(), a.pos.below(), Direction.UP),
        "Actual native hard-substrate settlement");
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    var c = cell(h, a, e);
    field(e, "cell", c);
    field(
        e,
        "cellKey",
        a.grid(h.getLevel().dimension().location().toString())
            .cellAt(e.getX(), e.getY(), e.getZ()));
    field(
        e,
        "habitat",
        FaunaHabitat.evaluate(
            FaunaMorph.REEF_ECHINODERM,
            HabitatProfiles.Context.ADULT,
            new HabitatProfiles.Inputs(
                true,
                .5,
                1,
                .4,
                .65,
                .8,
                com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.ROUGH.bit,
                0,
                0,
                1,
                10,
                5,
                1,
                0),
            e.genetics.profile()));
    return e;
  }

  static ReefSymbiontEntity sym(
      GameTestHelper h, EcosystemData.Anchor a, ReefEchinodermEntity host) {
    var e = ShoreContent.REEF_SYMBIONT.get().create(h.getLevel());
    e.setPos(host.position());
    e.initialize(a, .2);
    h.getLevel().addFreshEntity(e);
    h.assertTrue(host.acquire(e), "Actual distinct PHYTOPLANKTON organism acquires a host");
    return e;
  }

  static Object call(Object e, String name, Class<?>[] types, Object... values) {
    for (var c = e.getClass(); c != null; c = c.getSuperclass())
      try {
        var m = c.getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(e, values);
      } catch (NoSuchMethodException ignored) {
      } catch (ReflectiveOperationException ex) {
        throw new RuntimeException(ex);
      }
    throw new IllegalArgumentException(name);
  }

  static void field(Object e, String name, Object value) {
    for (var c = e.getClass(); c != null; c = c.getSuperclass())
      try {
        var f = c.getDeclaredField(name);
        f.setAccessible(true);
        f.set(e, value);
        return;
      } catch (NoSuchFieldException ignored) {
      } catch (ReflectiveOperationException ex) {
        throw new RuntimeException(ex);
      }
    throw new IllegalArgumentException(name);
  }

  static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var p : List.copyOf(a.participants.values())) if (p instanceof Entity e) e.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_reef327_qa", timeoutTicks = 30)
  public static void actualSpongeDietRecyclesDetritusAndPreservesSpecializedSkeletonFeed(
      GameTestHelper h) {
    var a = arena(h);
    var s = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    s.setPos(a.pos.getX() + .5, a.pos.getY() + .002, a.pos.getZ() + .5);
    s.initializeManual(a);
    h.getLevel().addFreshEntity(s);
    var c = cell(h, a, s);
    c.detritus = 1;
    c.phyto = 3;
    s.cycle.metabolism.reserve = 0;
    s.cycleStats(900, 900, 700);
    double before = c.mass() + s.cycle.mass();
    ExecutionFixture.advance(s, 20);
    s.cycle.tick(s, h.getLevel(), a, 20);
    h.assertTrue(
        s.cycle.detritusConsumed > 0 && s.cycle.abioticConsumed == 0 && c.phyto == 3,
        "Production cycle prefers real detritus without eating phytoplankton");
    h.assertTrue(
        Math.abs(before - c.mass() - s.cycle.mass()) < 1e-10,
        "Metabolism and respiration conserve matter");
    var bones = ShoreContent.CARCASS.get().create(h.getLevel());
    bones.initializeFauna(a.id, UUID.randomUUID(), "forager_fish", 1);
    var t = bones.saveWithoutId(new CompoundTag());
    t.putBoolean("Skeleton", true);
    bones.load(t);
    bones.setPos(s.position());
    h.getLevel().addFreshEntity(bones);
    s.cycleStats(900, 900, 700);
    double mass = bones.mass();
    ExecutionFixture.advance(s, 20);
    s.cycle.tick(s, h.getLevel(), a, 20);
    h.assertTrue(
        bones.mass() < mass && s.cycle.bonesConsumed > 0,
        "Real block-local bounded skeleton ingestion remains available");
    bones.discard();
    s.discard();
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_reef327_qa", timeoutTicks = 30)
  public static void symbiosisKeepsTwoIdentitiesGenomesAndAnExactlyPaidTransfer(GameTestHelper h) {
    var a = arena(h);
    var r = reef(h, a);
    var s = sym(h, a, r);
    var c = cell(h, a, r);
    r.metabolism.reserve = 0;
    double before = c.mass() + r.metabolism.reserve + s.state.mass;
    s.state.advance(c, 1, .5, 1, 20);
    double paid = r.receivePhotosynthate(s);
    h.assertTrue(
        paid > 0 && Math.abs(before - c.mass() - r.metabolism.reserve - s.state.mass) < 1e-10,
        "Photosynthetic organic transfer is debited from the real population");
    h.assertTrue(
        r.morph().guild() == ShoreGuilds.ECHINODERM
            && s.morph().guild() == ShoreGuilds.PHYTOPLANKTON
            && !r.getUUID().equals(s.getUUID()),
        "Different actual guilds/identities, not a host color multiplier");
    var rCopy =
        (ReefEchinodermEntity)
            ShoreContent.FAUNA.get(FaunaMorph.REEF_ECHINODERM).get().create(h.getLevel());
    rCopy.load(r.saveWithoutId(new CompoundTag()));
    var sCopy = ShoreContent.REEF_SYMBIONT.get().create(h.getLevel());
    sCopy.load(s.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        rCopy.symbiontId.equals(sCopy.getUUID())
            && sCopy.host.equals(rCopy.getUUID())
            && sCopy.geneticState().genome().equals(s.geneticState().genome()),
        "Bidirectional association and independent genome survive NBT");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_reef327_qa", timeoutTicks = 30)
  public static void realReefGrowthCostsReserveAndRejectsOccupiedTerrain(GameTestHelper h) {
    var a = arena(h);
    var r = reef(h, a);
    r.metabolism.reserve = 1;
    double mass = r.metabolism.reserve + r.bodyMass();
    h.assertTrue(r.growOne(h.getLevel(), a), "Native loaded frontier extends");
    h.assertTrue(
        r.branches().size() == 2 && Math.abs(r.metabolism.reserve + r.bodyMass() - mass) < 1e-12,
        "Growth converts reserve into actual structural tissue");
    r.metabolism.reserve = 0;
    h.assertTrue(!r.growOne(h.getLevel(), a), "No free growth without food reserves");
    var copy =
        (ReefEchinodermEntity)
            ShoreContent.FAUNA.get(FaunaMorph.REEF_ECHINODERM).get().create(h.getLevel());
    copy.load(r.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        copy.branches().equals(r.branches()) && copy.settled(),
        "Native branch topology/support persists");
    h.assertTrue(
        a.livingHabitat.at(
                h.getLevel(),
                a,
                a.grid(h.getLevel().dimension().location().toString())
                    .cellAt(r.getX(), r.getY(), r.getZ()))
            > 0,
        "Real derived refuge suitability");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_reef327_qa", timeoutTicks = 30)
  public static void reefActivelyCapturesRealZooplanktonWithoutIndependentPhotosynthesis(
      GameTestHelper h) {
    var a = arena(h);
    var r = reef(h, a);
    var c = cell(h, a, r);
    field(r, "hunger", 1.);
    r.metabolism.reserve = .1;
    double zoo = c.zoo, before = c.mass() + r.metabolism.reserve;
    call(r, "setAction", new Class[] {String.class, String.class, String.class}, "FEED", "", "");
    call(r, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 40.);
    h.assertTrue(
        c.zoo < zoo && r.metabolism.reserve > .1, "Actual captured zooplankton pays nutrition");
    h.assertTrue(
        Math.abs(before - c.mass() - r.metabolism.reserve) < 1e-12,
        "Assimilation/waste share the consumed mass");
    double reserve = r.metabolism.reserve;
    call(r, "advanceBiology", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(
        r.symbiontId == null && r.metabolism.reserve < reserve,
        "Host cannot photosynthesize by itself");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_reef327_qa", timeoutTicks = 30)
  public static void livingReefSurfacesSupportRealBarnaclesAndCompetingSponges(GameTestHelper h) {
    var a = arena(h);
    var r = reef(h, a);
    var socket = r.colonySockets().getFirst();
    var at = ColonialHost.toWorld(r.colonyLocalPoint(socket), r.position(), r.getYRot());
    var barnacle = ShoreContent.CNIDARIAN.get().create(h.getLevel());
    barnacle.setPos(at);
    barnacle.initialize(a, CnidarianMorph.BARNACLE_COLONY, false);
    barnacle.born(.08, CnidarianMorph.BARNACLE_COLONY);
    h.getLevel().addFreshEntity(barnacle);
    var settle = SettlementFilterFeeding.settlement(barnacle, h.getLevel(), a);
    h.assertTrue(settle != null, "Real larval contact with reef native surface");
    settle.run();
    h.assertTrue(r.getUUID().equals(barnacle.cycle.skinHost), "Persistent reef host relation");
    var sponge = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    sponge.setPos(at);
    sponge.initializeManual(a);
    sponge.cycle.newborn(.1);
    sponge.syncLifeMode();
    h.getLevel().addFreshEntity(sponge);
    h.assertTrue(
        r.occupied(socket.id(), sponge), "Existing colony competes for actual surface space");
    barnacle.discard();
    sponge.setPos(at.add(-.6, 0, 0));
    double approachReserve = sponge.cycle.metabolism.reserve;
    h.assertTrue(
        ReefEpibionts.seek(sponge, h.getLevel(), a, 20)
            && sponge.cycle.mode == PorousFilterFeeding.Mode.PROPAGULE
            && sponge.cycle.metabolism.reserve < approachReserve,
        "Approach uses real motion and pays the existing metabolic movement cost");
    sponge.setPos(at);
    h.assertTrue(
        ReefEpibionts.seek(sponge, h.getLevel(), a) && r.getUUID().equals(sponge.cycle.host),
        "Paid propagule colonizes exposed native reef after competition clears");
    h.assertTrue(r.followSponge(sponge), "Existing AttachmentState follows live host");
    var feeding = cell(h, a, sponge);
    feeding.detritus = 1;
    sponge.cycle.metabolism.reserve = .2;
    sponge.cycle.biomass = .1;
    sponge.cycleStats(900, 900, 700);
    double tissue = sponge.cycle.biomass, total = feeding.mass() + sponge.cycle.mass();
    sponge.cycle.tick(sponge, h.getLevel(), a, 20);
    h.assertTrue(
        sponge.cycle.biomass > tissue
            && Math.abs(total - feeding.mass() - sponge.cycle.mass()) < 1e-10,
        "Reef-hosted sponge grows paid tissue with the existing colony rule");
    sponge.discard();
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_reef327_qa", timeoutTicks = 30)
  public static void parentalSymbiontTransmissionDebitsRealPopulationAtBirth(GameTestHelper h) {
    var a = arena(h);
    var r = reef(h, a);
    var s = sym(h, a, r);
    var brood =
        new BroodRecord(
            UUID.randomUUID(),
            r.getUUID(),
            UUID.randomUUID(),
            BroodRecord.Kind.ECHINODERM,
            Genome17.baseline(),
            Genome17.baseline(),
            1,
            .12,
            true);
    brood.development = 1;
    var b = brood.next(Map.of(FaunaMorph.REEF_ECHINODERM, 1.)).orElseThrow();
    double before = s.state.mass;
    h.assertTrue(
        FaunaBirth.spawn(h.getLevel(), a, brood, b, r.getX() + 1, r.getY(), r.getZ()),
        "Existing paid echinoderm brood hatches native BABY");
    var child = (ReefEchinodermEntity) h.getLevel().getEntity(b.id());
    h.assertTrue(
        child != null && child.baby() && child.symbiontId != null,
        "Real newborn receives an independently identified population");
    var pop = child.symbiont();
    h.assertTrue(
        pop != null
            && Math.abs(before - s.state.mass - pop.state.mass) < 1e-12
            && s.getUUID().equals(pop.parent),
        "Vertical transmission splits mass and records population ancestry");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_reef327_qa", timeoutTicks = 30)
  public static void legacyCoralCompatibilityRetainsIdentityGenomeMassAndTopologySeed(
      GameTestHelper h) {
    var a = arena(h);
    long key =
        a.grid(h.getLevel().dimension().location().toString())
            .cellAt(a.pos.getX(), a.pos.getY(), a.pos.getZ());
    var old = a.biology.spawn(key, SessileOrganism.Kind.CORAL);
    old.biomass = 2.3;
    old.age = 15000;
    old.symbiontHealth = .47;
    var seed = CoralShape.units(old.visualSeed);
    var saved = a.biology.save();
    var copy = new BiologyStore(a.id, a.geometry);
    copy.load(saved, a.clock.now());
    var restored = copy.get(old.id);
    h.assertTrue(
        restored != null
            && restored.kind == SessileOrganism.Kind.CORAL
            && restored.biomass == old.biomass
            && restored.age == old.age
            && restored.symbiontHealth == old.symbiontHealth
            && restored.genetics.genome().equals(old.genetics.genome())
            && CoralShape.units(restored.visualSeed).equals(seed),
        "No deletion or speculative migration of existing saved colonies");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_reef327_qa", timeoutTicks = 30)
  public static void reefAndSymbiontExposeActualInspectorAndClockPauseState(GameTestHelper h) {
    var a = arena(h);
    var r = reef(h, a);
    var s = sym(h, a, r);
    com.taremon.shores.inspection.ShoreObservations.observe(h.getLevel(), a, r);
    com.taremon.shores.inspection.ShoreObservations.observe(h.getLevel(), a, s);
    var overview =
        com.taremon.shores.inspection.ShoreWorkspace.overview(h.getLevel(), a, s.getUUID());
    h.assertTrue(
        overview.toString().contains("Reef Symbiont")
            && overview.toString().contains("Population mass"),
        "Real individual/colony Inspector, not decorative data");
    long age = s.ecologicalAge();
    double mass = s.state.mass;
    s.tick();
    h.assertTrue(
        s.ecologicalAge() == age && s.state.mass == mass,
        "Paused simulation freezes population metabolism/time");
    var own = r.inspectFields();
    h.assertTrue(
        own.has("Reef branches") && !own.get("Independent photosynthesis").getAsBoolean(),
        "Host panel exposes actual biology");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_reef327_qa", timeoutTicks = 30)
  public static void nativeSettlementWorksOnAllSixFacesAndRejectsRealOverlap(GameTestHelper h) {
    var a = arena(h);
    var support = a.pos.above(1);
    h.getLevel().setBlock(support, Blocks.STONE.defaultBlockState(), 2);
    for (var face : Direction.values()) {
      var r =
          (ReefEchinodermEntity)
              ShoreContent.FAUNA.get(FaunaMorph.REEF_ECHINODERM).get().create(h.getLevel());
      r.ecosystemId = a.id;
      h.assertTrue(
          r.settle(h.getLevel(), support, face),
          "True contact without false support penetration on " + face);
      h.getLevel().addFreshEntity(r);
      a.participants.register(r);
      h.assertTrue(
          OrganismPhysics.attachmentValid(r, r.attachment()),
          "Same production attachment validity on " + face);
      var copy =
          (ReefEchinodermEntity)
              ShoreContent.FAUNA.get(FaunaMorph.REEF_ECHINODERM).get().create(h.getLevel());
      copy.ecosystemId = a.id;
      h.assertTrue(
          !copy.settle(h.getLevel(), support, face),
          "Reject a second overlapping colony on " + face);
      r.discard();
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_reef327_qa", timeoutTicks = 30)
  public static void actualSymbiontTickUsesCachedEffectiveLightAndContinuousRespiration(
      GameTestHelper h) {
    symbiontCycle(h, false);
  }

  static void symbiontCycle(GameTestHelper h, boolean naturalAssociation) {
    var a = arena(h);
    var r = reef(h, a);
    final double[] output = {1};
    var sampler =
        new com.taremon.anchorlib.environmentmodule.field.CellSampler() {
          public boolean loaded(long k) {
            return true;
          }

          public long worldTick() {
            return h.getLevel().getGameTime();
          }

          public boolean raining() {
            return false;
          }

          public boolean solarActive() {
            return true;
          }

          public double solarOutput() {
            return output[0];
          }

          public double surface(long k) {
            return a.pos.getY() + 4;
          }

          public com.taremon.anchorlib.environmentmodule.field.CellSources scan(long k) {
            return new com.taremon.anchorlib.environmentmodule.field.CellSources(
                1, 0, 0, 1, true, 0);
          }
        };
    var env =
        new com.taremon.anchorlib.environmentmodule.field.MarineEnvironment(
            a.grid(h.getLevel().dimension().location().toString()), sampler);
    field(a, "environment", env);
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(r.getX(), r.getY(), r.getZ());
    env.debugBudget();
    env.cell(key);
    h.assertTrue(
        env.cachedLight(key).available() && env.cachedLight(key).value() > 0,
        "Real cached Effective Light is available");
    var sym = ShoreContent.REEF_SYMBIONT.get().create(h.getLevel());
    for (int n = 0; n < 200; n++) {
      var id = new UUID(123, n);
      if (com.taremon.anchorlib.time.SimulationWorkGate.maintenance(
          h.getLevel().getGameTime(), id, 20)) {
        sym.setUUID(id);
        break;
      }
    }
    sym.setPos(r.position());
    sym.geneticState().set(Genome17.baseline()); // Deterministic behavioral fixture.
    sym.initialize(a, .2);
    h.getLevel().addFreshEntity(sym);
    if (!naturalAssociation) h.assertTrue(r.acquire(sym), "Contact population association");
    var c = cell(h, a, r);
    r.metabolism.reserve = 0;
    a.clock.restore(2, 6000);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    double before = c.mass() + sym.state.mass;
    sym.tick();
    if (naturalAssociation) {
      h.assertTrue(r.getUUID().equals(sym.host), "Healthy free symbiont must be allowed to associate at real contact");
      sym.tick(); // The newly linked host receives the following paid production pass.
    }
    h.assertTrue(
        sym.state.flux.growth > 0
            && r.metabolism.reserve > 0
            && sym.biologicalAction().equals("PHOTOSYNTHESIZE"),
        "Ordinary tick, Utility and production transfer use real light");
    h.assertTrue(
        Math.abs(
                before
                    - c.mass()
                    - a.participants.values().stream()
                        .filter(p -> p instanceof ReefSymbiontEntity)
                        .mapToDouble(p -> ((ReefSymbiontEntity) p).state.mass)
                        .sum()
                    - r.metabolism.reserve)
            < 1e-10,
        "Whole production path, including paid population division, closes the matter ledger");
    h.assertTrue(r.getUUID().equals(sym.host) && sym.getUUID().equals(r.symbiontId),
        "Real local association keeps both host/population identities");
    output[0] = 0;
    double oxygen = c.oxygen;
    sym.tick();
    h.assertTrue(
        sym.state.flux.growth == 0 && sym.state.flux.respiration > 0 && c.oxygen < oxygen,
        "Darkness stops fixation but never respiration");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_reef327_qa", timeoutTicks = 30)
  public static void growingReefCarcassRetainsNativeBranchesBoundsMassAndReload(GameTestHelper h) {
    var a = arena(h);
    var r = reef(h, a);
    r.metabolism.reserve = 1;
    h.assertTrue(r.growOne(h.getLevel(), a), "Paid structural growth");
    var origin = r.position();
    String topology = r.branches().toString();
    double held = r.bodyMass() + r.metabolism.reserve;
    r.die(h.getLevel().damageSources().generic());
    var remains =
        h
            .getLevel()
            .getEntitiesOfClass(CarcassEntity.class, new AABB(origin, origin).inflate(2))
            .stream()
            .filter(c -> r.getUUID().equals(c.source))
            .findFirst()
            .orElseThrow();
    h.assertTrue(
        Math.abs(remains.mass() - held) < 1e-10 && remains.reefUnits().toString().equals(topology),
        "One body retains every paid branch and reserve");
    var copy = ShoreContent.CARCASS.get().create(h.getLevel());
    copy.load(remains.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        copy.reefUnits().equals(remains.reefUnits()) && copy.getBoundingBox().getYsize() >= .25,
        "Native topology and physical bounds survive reload");
    var at = remains.position();
    remains.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(0, .2, 0));
    h.assertTrue(
        Math.abs(at.x - remains.getX()) < 1e-9 && Math.abs(at.z - remains.getZ()) < 1e-9,
        "Asymmetric colony never shifts its origin while falling");
    remains.discard();
    r.discard();
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_reef327_qa", timeoutTicks = 30)
  public static void supportLossReleasesWholePaidStructureWithoutOriginDrift(GameTestHelper h) {
    var a = arena(h);
    var r = reef(h, a);
    r.metabolism.reserve = 2;
    for (int i = 0; i < 6; i++)
      h.assertTrue(r.growOne(h.getLevel(), a), "Paid branching before support loss");
    var origin = r.position();
    int branches = r.branches().size();
    double held =
        r.bodyMass()
            + r.metabolism
                .reserve; /* Remove support under the entire randomly grown colony, not just its origin block. */
    for (var p :
        BlockPos.betweenClosed(
            BlockPos.containing(r.getBoundingBox().minX, a.pos.getY() - 1, r.getBoundingBox().minZ),
            BlockPos.containing(
                r.getBoundingBox().maxX, a.pos.getY() - 1, r.getBoundingBox().maxZ)))
      h.getLevel().setBlock(p, Blocks.WATER.defaultBlockState(), 2);
    call(r, "physicalSupport", new Class[] {double.class}, 20);
    h.assertTrue(
        !r.settled()
            && r.branches().size() == branches
            && Math.abs(held - r.bodyMass() - r.metabolism.reserve) < 1e-10,
        "Support loss neither deletes branches nor creates tissue");
    h.assertTrue(
        r.getY() < origin.y
            && Math.abs(r.getX() - origin.x) < 1e-9
            && Math.abs(r.getZ() - origin.z) < 1e-9,
        "Gravity moves whole colony: origin="
            + origin
            + " actual="
            + r.position()
            + " bounds="
            + r.getBoundingBox()
            + " supported="
            + OrganismPhysics.supported(r)
            + " delta="
            + r.getDeltaMovement()
            + " settled="
            + r.settled()
            + " rate="
            + a.clock.rate());
    done(h, a);
  }
}
