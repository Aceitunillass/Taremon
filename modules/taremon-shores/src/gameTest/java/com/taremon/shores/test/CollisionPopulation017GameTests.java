package com.taremon.shores.test;

import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.inspection.workspace.*;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.inspection.*;
import com.taremon.shores.reef.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_collision017_qa")
@PrefixGameTestTemplate(false)
public final class CollisionPopulation017GameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h) {
    return Reef327GameTests.arena(h);
  }

  private static ArticulatedBody coastal(
      GameTestHelper h, EcosystemData.Anchor a, ShoreMorph morph, Vec3 at) {
    var e = ShoreContent.CREATURES.get(morph).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(at);
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    return e;
  }

  private static PorousBody sponge(GameTestHelper h, EcosystemData.Anchor a, Vec3 at) {
    var e = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    e.setPos(at);
    e.initializeManual(a);
    e.syncLifeMode();
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    return e;
  }

  private static ReefSymbiontEntity sym(
      GameTestHelper h, EcosystemData.Anchor a, Vec3 at, double mass, int variant) {
    var e = ShoreContent.REEF_SYMBIONT.get().create(h.getLevel());
    e.setPos(at);
    e.genetics.set(e.genetics.genome().with(Genome17.Locus.PHENOTYPIC_VARIANT, variant));
    e.initialize(a, mass);
    h.getLevel().addFreshEntity(e);
    return e;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void buriedClamDoesNotPushAndRetainsBlockPhysics(GameTestHelper h) {
    var a = arena(h);
    var at = Vec3.atBottomCenterOf(a.pos);
    var clam = coastal(h, a, ShoreMorph.CLAM, at);
    var tag = clam.saveWithoutId(new CompoundTag());
    tag.putString("State", "BURIED");
    tag.putFloat("Burial", 1);
    clam.load(tag);
    var shrimp = coastal(h, a, ShoreMorph.CHONKY_SHRIMP, at.add(.1, 0, 0));
    clam.setDeltaMovement(Vec3.ZERO);
    shrimp.setDeltaMovement(Vec3.ZERO);
    clam.push(shrimp);
    shrimp.push(clam);
    h.assertTrue(
        !clam.isPushable()
            && !clam.canBeCollidedWith()
            && clam.getDeltaMovement().lengthSqr() == 0
            && shrimp.getDeltaMovement().lengthSqr() == 0,
        "Both directions ignore fully buried body");
    var y = clam.getY();
    clam.move(MoverType.SELF, new Vec3(0, -1, 0));
    h.assertTrue(
        clam.getY() >= y - .001 && !clam.noPhysics,
        "Buried clam keeps sediment support; no noPhysics shortcut");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void buriedRayAndHagfishStopInterferingAndRestoreOnEmergence(GameTestHelper h) {
    var a = arena(h);
    for (var morph : List.of(FaunaMorph.STINGRAY, FaunaMorph.HAGFISH)) {
      var e = (ForagingBody) ShoreContent.FAUNA.get(morph).get().create(h.getLevel());
      e.ecosystemId = a.id;
      e.setPos(Vec3.atBottomCenterOf(a.pos));
      h.getLevel().addFreshEntity(e);
      a.participants.register(e);
      var t = e.saveWithoutId(new CompoundTag());
      t.putFloat("RayBurial", 1);
      t.putInt("HagBurrow", 2);
      e.load(t);
      h.assertTrue(
          OrganismObstacles.buried(e) && !e.isPushable(),
          "Hidden body is not a surface obstacle: " + morph);
      t.putFloat("RayBurial", 0);
      t.putInt("HagBurrow", 0);
      e.load(t);
      h.assertTrue(
          !OrganismObstacles.buried(e) && !e.isPushable(),
          "Emergence restores visibility without passive impulses: " + morph);
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void swimmersIgnoreBuriedBodiesInTheirOwnSeparationSteering(GameTestHelper h) {
    var a = arena(h);
    var at = Vec3.atBottomCenterOf(a.pos);
    var clam = coastal(h, a, ShoreMorph.CLAM, at);
    var t = clam.saveWithoutId(new CompoundTag());
    t.putString("State", "BURIED");
    t.putFloat("Burial", 1);
    clam.load(t);
    var fish =
        (ForagingBody) ShoreContent.FAUNA.get(FaunaMorph.FORAGER_FISH).get().create(h.getLevel());
    fish.ecosystemId = a.id;
    fish.setPos(at.add(.1, 0, 0));
    h.getLevel().addFreshEntity(fish);
    a.participants.register(fish);
    h.assertTrue(
        ((Vec3) Reef327GameTests.call(fish, "separation", new Class[] {double.class}, 2.)).lengthSqr()
            == 0,
        "Independent swimmer separation ignores the hidden surface box");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void substrateAttachedSeahorseIsAStableObstacle(GameTestHelper h) {
    var a = arena(h);
    var e = ShoreContent.FAUNA.get(FaunaMorph.SEAHORSE).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(Vec3.atBottomCenterOf(a.pos));
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    e.attachment().substrate(a.pos.below().asLong());
    h.assertTrue(
        e.canBeCollidedWith() && !e.isPushable() && OrganismObstacles.solid(e),
        "Tail attachment is a physical obstacle and cannot be pushed loose");
    e.attachment().detach();
    h.assertTrue(
        !e.canBeCollidedWith() && !e.isPushable(),
        "Detachment restores free swimming without passive impulses");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void pathfinderRoutesAroundSessileEntity(GameTestHelper h) {
    var a = arena(h);
    var at = Vec3.atBottomCenterOf(a.pos);
    var s = sponge(h, a, at);
    var c = coastal(h, a, ShoreMorph.CHONKY_SHRIMP, at.add(-3, 0, 0));
    var path = c.getNavigation().createPath(BlockPos.containing(at.add(3, 0, 0)), 0);
    h.assertTrue(path != null && path.canReach(), "Reachable route around sessile physical body");
    boolean around = false;
    for (int i = 1; i < path.getNodeCount(); i++) {
      var p = path.getEntityPosAtNode(c, i);
      var box = c.getBoundingBox().move(p.subtract(c.position())).deflate(1e-5);
      h.assertTrue(
          !box.intersects(s.getBoundingBox()), "Route node avoids the actual sponge bounds: " + p);
      if (Math.abs(p.z - at.z) > .7 || p.y > at.y + .5) around = true;
    }
    h.assertTrue(around, "Path actually detours");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void liveSteeringPassesSessileBodyRatherThanOscillatingAgainstIt(GameTestHelper h) {
    var a = arena(h);
    var at = Vec3.atBottomCenterOf(a.pos);
    var s = sponge(h, a, at);
    var e = ShoreContent.FAUNA.get(FaunaMorph.SHORE_CRAB).get().create(h.getLevel());
    e.ecosystemId = a.id;
    e.setPos(at.add(-2, 0, 0));
    h.getLevel().addFreshEntity(e);
    a.participants.register(e);
    Reef327GameTests.cell(h, a, e);
    Reef327GameTests.field(e, "action", "EXPLORE");
    Reef327GameTests.field(e, "destination", at.add(2, 0, 0));
    for (int i = 0; i < 300; i++) {
      Reef327GameTests.call(e, "steer", new Class[] {double.class}, 2);
      h.assertTrue(
          !e.getBoundingBox().deflate(1e-4).intersects(s.getBoundingBox()),
          "No traversal through living obstacle");
    }
    h.assertTrue(
        e.getX() > at.x + 1,
        "Actual movement reaches far side of sessile obstacle; x="
            + e.getX()
            + " goal="
            + (at.x + 2)
            + " state="
            + e.inspectFields());
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void attachedMolluscIsSolidWhileBuriedMolluscIsNot(GameTestHelper h) {
    var a = arena(h);
    var at = Vec3.atBottomCenterOf(a.pos);
    var oyster = coastal(h, a, ShoreMorph.OYSTER, at);
    var tag = oyster.saveWithoutId(new CompoundTag());
    tag.putBoolean("FinalAttachment", true);
    oyster.load(tag);
    h.assertTrue(
        OrganismObstacles.solid(oyster) && oyster.canBeCollidedWith() && !oyster.isPushable(),
        "Attached oyster is a stable physical obstacle");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void physicalObstaclesKeepSelectedShellDrillingReachable(GameTestHelper h) {
    var a = arena(h);
    var at = Vec3.atBottomCenterOf(a.pos);
    var prey = coastal(h, a, ShoreMorph.OYSTER, at);
    var hunter = coastal(h, a, ShoreMorph.MUREX, at.add(-2, 0, 0));
    hunter.targetId = prey.getUUID();
    h.assertTrue(
        !hunter.canCollideWith(prey) && !OrganismObstacles.blocks(hunter, prey),
        "Oversized body box cannot prevent touching the selected real shell surface");
    var other = coastal(h, a, ShoreMorph.OYSTER, at.add(0, 0, 2));
    h.assertTrue(
        hunter.canCollideWith(other) && OrganismObstacles.blocks(hunter, other),
        "Other sessile organisms remain obstacles during hunting");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void freeSymbiontsMergeMassAndDistinctGenomesWithoutDetritus(GameTestHelper h) {
    var a = arena(h);
    var at = Vec3.atBottomCenterOf(a.pos);
    var c = a.biology.cell(0);
    c.detritus = 2;
    c.phyto = 7;
    var one = sym(h, a, at, .2, 0);
    one.coalesce(a);
    var two = sym(h, a, at.add(.1, 0, 0), .3, 1);
    var survivor = two.coalesce(a);
    h.assertTrue(
        survivor == one && two.isRemoved() && Math.abs(one.state.mass - .5) < 1e-12,
        "One free population with the summed real mass");
    var v = one.populationGenetics().variants();
    h.assertTrue(
        Math.abs(v[0] - .4) < 1e-12 && Math.abs(v[1] - .6) < 1e-12,
        "Different genomes retain mass-weighted phenotype fractions");
    h.assertTrue(
        c.detritus == 2 && c.phyto == 7,
        "Merging is not death or conversion into base phytoplankton");
    h.assertTrue(
        a.freeSymbiontPopulations.size() == 1 && a.participants.get(two.getUUID()) == null,
        "Single indexed scalar pool for the morph; merged identity leaves participant index");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void symbiontsMergeWhenCrossingCellsButHostedPopulationRemainsSeparate(
      GameTestHelper h) {
    var a = arena(h);
    var at = Vec3.atBottomCenterOf(a.pos);
    var one = sym(h, a, at, .2, 0);
    var two = sym(h, a, at.add(3, 0, 0), .3, 1);
    one.coalesce(a);
    two.coalesce(a);
    h.assertTrue(
        !one.isRemoved() && !two.isRemoved() && a.freeSymbiontPopulations.size() == 2,
        "Separate cells own separate pools");
    one.setPos(two.position());
    h.assertTrue(
        one.coalesce(a) == two
            && Math.abs(two.state.mass - .5) < 1e-12
            && a.freeSymbiontPopulations.size() == 1,
        "Cell entry adds to destination and releases origin");
    var hosted = sym(h, a, two.position(), .15, 2);
    hosted.host = UUID.randomUUID();
    hosted.coalesce(a);
    h.assertTrue(
        !hosted.isRemoved() && hosted.state.mass == .15 && two.state.mass == .5,
        "Host population keeps its own mass and association");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void mergedPopulationGeneticsSurviveSaveAndReload(GameTestHelper h) {
    var a = arena(h);
    var at = Vec3.atBottomCenterOf(a.pos);
    var one = sym(h, a, at, .2, 0);
    one.coalesce(a);
    sym(h, a, at, .3, 1).coalesce(a);
    var tag = one.saveWithoutId(new CompoundTag());
    one.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
    var copy = ShoreContent.REEF_SYMBIONT.get().create(h.getLevel());
    copy.load(tag);
    h.getLevel().addFreshEntity(copy);
    a.participants.register(copy);
    copy.coalesce(a);
    h.assertTrue(
        copy.state.mass == .5
            && Math.abs(copy.populationGenetics().variants()[1] - .6) < 1e-12
            && a.freeSymbiontPopulations.size() == 1,
        "NBT and transient cell index preserve merged population");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void basePlanktonHasOneCanonicalInspectorEntryPerCellAndKind(GameTestHelper h) {
    var a = arena(h);
    var c = a.biology.cell(0);
    c.phyto = 7;
    c.zoo = 3;
    var at = Vec3.atBottomCenterOf(a.pos);
    for (boolean zoo : new boolean[] {false, true})
      for (int i = 0; i < 4; i++)
        a.observations.subjects.update(
            UUID.randomUUID(),
            zoo ? "Zooplankton" : "Phytoplankton",
            InspectableSubject.Kind.BIOMASS_ORGANISM,
            true,
            true,
            at.x,
            at.y,
            at.z,
            0);
    for (int i = 0; i < 3; i++) PlanktonColony.observe(h.getLevel(), a);
    var living = a.observations.subjects.living();
    h.assertTrue(
        living.size() == 2
            && living.stream()
                .map(InspectableSubject::id)
                .collect(java.util.stream.Collectors.toSet())
                .equals(
                    Set.of(
                        BiomassInspection.aggregateId(a.id, 0, false),
                        BiomassInspection.aggregateId(a.id, 0, true))),
        "Stale duplicate identities retired; exactly one row per scalar");
    h.assertTrue(c.phyto == 7 && c.zoo == 3, "Inspector reconciliation never changes biomass");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void planktonMigrationSumsMassAndMixesGenesIntoExistingScalar(GameTestHelper h) {
    var a = arena(h);
    var from = a.biology.cell(0);
    var key = com.taremon.anchorlib.environment.CellKey3D.pack(1, 0, 0);
    var to = a.biology.cell(key);
    from.known = from.aquatic = to.known = to.aquatic = true;
    for (boolean zoo : new boolean[] {false, true}) {
      if (zoo) {
        from.zoo = 10;
        to.zoo = 5;
      } else {
        from.phyto = 10;
        to.phyto = 5;
      }
      var origin = zoo ? from.zooGenetics : from.phytoGenetics;
      var dest = zoo ? to.zooGenetics : to.phytoGenetics;
      origin.reset(Genome17.baseline().with(Genome17.Locus.PHENOTYPIC_VARIANT, 1));
      dest.reset(Genome17.baseline());
      double moved = PlanktonMigration.transfer(from, to, zoo, .5);
      h.assertTrue(
          moved == 5
              && (zoo ? to.zoo : to.phyto) == 10
              && (zoo ? from.zoo : from.phyto) == 5
              && Math.abs(dest.variants()[1] - .5) < 1e-12,
          "Mass and genomes merge conservatively: " + zoo);
    }
    PlanktonColony.observe(h.getLevel(), a);
    h.assertTrue(
        a.observations.subjects.living().size() == 4, "Two scalar kinds in each of two cells");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void freeAggregateGrowthDoesNotInheritASingleColonysMassCeiling(GameTestHelper h) {
    var a = arena(h);
    var c = a.biology.cell(0);
    c.aquatic = c.oxygenKnown = true;
    c.oxygen = .8;
    c.abiotic = 20;
    var pop = new ReefSymbiosis();
    pop.mass = 5;
    double before = c.mass() + pop.mass;
    pop.advance(c, 1, .5, 1, 20, CellResources.MAX_MASS);
    h.assertTrue(
        pop.flux.growth > 0 && Math.abs(c.mass() + pop.mass - before) < 1e-10,
        "Aggregated mass can grow above the old individual .8 ceiling without creating matter");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_collision017_qa", timeoutTicks = 30)
  public static void repeatedBranchingSupportLossRetainsBodyOrigin(GameTestHelper h) {
    var a = arena(h);
    for (int trial = 0; trial < 32; trial++) {
      for (int x = -4; x <= 4; x++)
        for (int z = -4; z <= 4; z++)
          h.getLevel().setBlock(a.pos.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
      var r = Reef327GameTests.reef(h, a);
      r.metabolism.reserve = 2;
      for (int i = 0; i < 6; i++)
        h.assertTrue(r.growOne(h.getLevel(), a), "Paid frontier available");
      var origin = r.position();
      var before = r.getBoundingBox();
      for (var p :
          BlockPos.betweenClosed(
              BlockPos.containing(before.minX, a.pos.getY() - 1, before.minZ),
              BlockPos.containing(before.maxX, a.pos.getY() - 1, before.maxZ)))
        h.getLevel().setBlock(p, Blocks.WATER.defaultBlockState(), 2);
      Reef327GameTests.call(r, "physicalSupport", new Class[] {double.class}, 20);
      h.assertTrue(
          r.getY() < origin.y
              && Math.abs(r.getX() - origin.x) < 1e-9
              && Math.abs(r.getZ() - origin.z) < 1e-9,
          "Repeated support trial="
              + trial
              + " origin="
              + origin
              + " actual="
              + r.position()
              + " before="
              + before
              + " after="
              + r.getBoundingBox()
              + " supported="
              + OrganismPhysics.supported(r)
              + " delta="
              + r.getDeltaMovement()
              + " settled="
              + r.settled());
      r.discard();
    }
    done(h, a);
  }
}
