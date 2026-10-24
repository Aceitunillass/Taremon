package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import com.taremon.shores.reef.*;
import net.minecraft.core.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_pr011_qa")
@PrefixGameTestTemplate(false)
public final class WhaleBreathing011GameTests {
  static Object call(Object o, String n, Class<?>[] t, Object... v) {
    return Prerelease01GameTests.call(o, n, t, v);
  }

  static void set(Object o, String n, Object v) {
    Prerelease01GameTests.set(o, n, v);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void ownReefCannotPushItsWhaleUnderwaterButForeignAnimalsStillSeparate(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var w = Prerelease01GameTests.whale(h, a);
    var reef =
        (ReefEchinodermEntity)
            ShoreContent.FAUNA.get(FaunaMorph.REEF_ECHINODERM).get().create(h.getLevel());
    reef.ecosystemId = a.id;
    h.assertTrue(
        reef.settleOnHost(h.getLevel(), w, w.colonySockets().getFirst().id()),
        "Real reef skin settlement");
    h.getLevel().addFreshEntity(reef);
    h.assertTrue(
        w.getBoundingBox().intersects(reef.getBoundingBox()),
        "Dorsal organism contacts the host collision bounds");
    var push = (Vec3) call(w, "separation", new Class[] {double.class}, 1.);
    h.assertTrue(
        push.lengthSqr() == 0, "Own attached reef must not push its host downward: " + push);
    reef.detachSkin();
    reef.setPos(w.position().add(0, .5, 0));
    push = (Vec3) call(w, "separation", new Class[] {double.class}, 1.);
    h.assertTrue(
        push.lengthSqr() > 0, "An independent overlapping animal still causes physical separation");
    reef.discard();
    w.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void airUsesTheConfiguredDayForBothAgesAndRetainsSaveCompatibility(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    for (boolean baby : List.of(false, true)) {
      var w = Prerelease01GameTests.whale(h, a);
      if (baby) w.born(w.genetics.genome(), null, null, 12);
      set(w, "cell", Reef327GameTests.cell(h, a, w));
      set(a, "solar", new com.taremon.anchorlib.environmentmodule.sky.SolarClimate(a, 11200));
      double duration = ((Number) call(w, "airCapacityTicks", new Class[] {})).doubleValue();
      h.assertTrue(
          Math.abs(duration - 11200 * w.genetics.profile().metabolism()) < 1e-8,
          "One configured Anchor day with the existing genetic efficiency, baby=" + baby);
      call(w, "respire", new Class[] {double.class}, duration * .5);
      h.assertTrue(
          Math.abs(w.inspectFields().get("Atmospheric air").getAsDouble() - .5) < 1e-10,
          "Half a local endurance duration consumes half the reserve");
      var copy =
          (ForagingBody) ShoreContent.FAUNA.get(FaunaMorph.BLUE_WHALE).get().create(h.getLevel());
      copy.load(w.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
      h.assertTrue(
          Math.abs(copy.inspectFields().get("Atmospheric air").getAsDouble() - .5) < 1e-10,
          "Existing normalized WhaleAir NBT survives reload");
      call(w, "respire", new Class[] {double.class}, duration * .5);
      h.assertTrue(
          w.inspectFields().get("Atmospheric air").getAsDouble() < 1e-10, "Air remains finite");
      w.discard();
    }
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void actualUtilityStartsAnAscentBeforeTwelvePercentAndCompletesRefill(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var w = Prerelease01GameTests.whale(h, a);
    set(w, "cell", Reef327GameTests.cell(h, a, w));
    set(w, "air", .25);
    set(w, "surface", w.position().add(0, 25, 0));
    set(w, "action", "REST");
    call(w, "choose", new Class[] {EcosystemData.Anchor.class}, a);
    h.assertTrue(
        w.biologicalAction().equals("SURFACE"),
        "Travel budget interrupts other actions before the former 12% emergency, action="
            + w.biologicalAction());
    set(w, "air", .8);
    call(w, "choose", new Class[] {EcosystemData.Anchor.class}, a);
    h.assertTrue(
        w.biologicalAction().equals("SURFACE"),
        "A breathing trip remains committed until inhalation finishes");
    w.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void deepWaterSurfaceSearchCoversTheRealAnchorHeight(GameTestHelper h) {
    var a = Reef327GameTests.arena(h, 80, com.taremon.anchorlib.environment.AnchorGeometry.CUBE_75);
    for (int x = -2; x <= 2; x++)
      for (int z = -2; z <= 2; z++)
        for (int y = -35; y < 4; y++)
          h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
    var w = Prerelease01GameTests.whale(h, a);
    w.setPos(w.position().add(0, -35, 0));
    var at = (Vec3) call(w, "findSurface", new Class[] {EcosystemData.Anchor.class}, a);
    h.assertTrue(
        at != null && at.y > w.getY() + 32,
        "A surface above the old 32-block cutoff is found within the existing 512-query budget");
    w.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void colonizedWhaleReachesAirBesideAWallDuringStormHighTide(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    for (int z = -3; z <= 3; z++)
      for (int y = 0; y <= 7; y++)
        h.getLevel().setBlock(a.pos.offset(-1, y, z), Blocks.STONE.defaultBlockState(), 2);
    TerrainFixture.ready(h.getLevel(), a);
    TerrainFixture.moon(h.getLevel(), a);
    var data = com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(h.getLevel());
    var profile = data.forAnchor(h.getLevel(), a);
    data.orbital(profile.sunPosition()).basinOrigin = 1;
    a.debugEnvironment.tide =
        com.taremon.anchorlib.environmentmodule.sky.DebugEnvironment.TideOverride.HIGH;
    a.debugEnvironment.waves =
        com.taremon.anchorlib.environmentmodule.sky.DebugEnvironment.WaveOverride.STORM;
    var w = Prerelease01GameTests.whale(h, a);
    w.setPos(w.position().add(2, 0, 0));
    w.setYRot(0);
    w.setPos(w.getX() + a.pos.getX() + .02 - w.getBoundingBox().minX, w.getY(), w.getZ());
    h.assertTrue(
        h.getLevel().noCollision(w, w.getBoundingBox()),
        "Whale starts next to, not inside, the solid wall; box="
            + w.getBoundingBox()
            + " yaw="
            + w.getYRot());
    set(w, "cell", Reef327GameTests.cell(h, a, w));
    set(w, "air", .2);
    var reef =
        (ReefEchinodermEntity)
            ShoreContent.FAUNA.get(FaunaMorph.REEF_ECHINODERM).get().create(h.getLevel());
    reef.ecosystemId = a.id;
    h.assertTrue(
        reef.settleOnHost(h.getLevel(), w, w.colonySockets().getFirst().id()),
        "Actual attached reef");
    h.getLevel().addFreshEntity(reef);
    h.assertTrue(SkinColonies.introduceSponge(h.getLevel(), w), "Additional real sponge");
    var sp =
        h.getLevel().getEntitiesOfClass(PorousBody.class, w.getBoundingBox().inflate(3)).getFirst();
    boolean recovered = false;
    double start = w.getY();
    for (int n = 0; n < 450; n++) {
      a.clock.restore(6, 16000 * 2L + n * 6L);
      a.clock.advance(h.getLevel().getGameTime() + n + 1, true);
      if (n % 20 == 0) {
        set(w, "surface", call(w, "findSurface", new Class[] {EcosystemData.Anchor.class}, a));
        call(w, "respire", new Class[] {double.class}, 60.);
        call(w, "choose", new Class[] {EcosystemData.Anchor.class}, a);
        call(w, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 60.);
      }
      call(w, "steer", new Class[] {double.class}, 3);
      call(w, "physicalSupport", new Class[] {double.class}, 3);
      reef.tick();
      SkinColonies.followSponge(sp);
      h.assertTrue(
          !h.getLevel()
              .getBlockCollisions(w, w.getBoundingBox().deflate(.001))
              .iterator()
              .hasNext(),
          "Ascent never disables terrain collision");
      if (w.inspectFields().get("Atmospheric air").getAsDouble() > .9) {
        recovered = true;
        break;
      }
    }
    h.assertTrue(
        recovered && w.getY() > start + .5,
        "Real colonized whale reaches exposed blowhole and refills during moving high tide, action="
            + w.biologicalAction()
            + " air="
            + w.inspectFields().get("Atmospheric air")
            + " position="
            + w.position());
    h.assertTrue(
        SkinColonies.attachedTo(reef, w) && SkinColonies.attachedTo(sp, w),
        "Attached organisms remain attached, not deleted to permit ascent");
    reef.discard();
    sp.discard();
    w.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void whaleRemainsAfloatDuringBreathingAndSurfaceRestWithoutSpoutRecoil(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    TerrainFixture.ready(h.getLevel(), a);
    TerrainFixture.moon(h.getLevel(), a);
    var data = com.taremon.anchorlib.environmentmodule.sky.LocalSunData.get(h.getLevel());
    data.orbital(data.forAnchor(h.getLevel(), a).sunPosition()).basinOrigin = 1;
    a.debugEnvironment.tide =
        com.taremon.anchorlib.environmentmodule.sky.DebugEnvironment.TideOverride.HIGH;
    a.debugEnvironment.waves =
        com.taremon.anchorlib.environmentmodule.sky.DebugEnvironment.WaveOverride.STORM;
    var w = Prerelease01GameTests.whale(h, a);
    set(w, "cell", Reef327GameTests.cell(h, a, w));
    set(w, "air", .6);
    a.clock.restore(6, 32000);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    var env = a.environment(h.getLevel());
    env.debugBudget();
    for (int x = -2; x <= 2; x++)
      for (int z = -2; z <= 2; z++) {
        var q = a.pos.offset(x, 3, z);
        long k =
            a.grid(h.getLevel().dimension().location().toString())
                .cellAt(q.getX() + .5, q.getY() + .5, q.getZ() + .5);
        var c = env.cell(k);
        set(c, "known", true);
        set(c, "sourceDirty", false);
      }
    var surface = (Vec3) call(w, "findSurface", new Class[] {EcosystemData.Anchor.class}, a);
    h.assertTrue(surface != null, "Real tidal surface");
    w.setPos(surface);
    set(w, "surface", surface);
    set(w, "action", "SURFACE");
    var before = w.position();
    call(w, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(
        w.position().equals(before) && w.getDeltaMovement().lengthSqr() == 0,
        "Water spout has no recoil or force on the whale");
    h.assertTrue(
        w.biologicalAction().equals("REST"),
        "Refill ends in optional surface rest, not a forced dive");
    set(w, "destination", null);
    for (int n = 0; n < 160; n++) {
      a.clock.restore(6, 16000 * 2L + n * 6L);
      a.clock.advance(h.getLevel().getGameTime() + n + 1, true);
      long key =
          a.grid(h.getLevel().dimension().location().toString())
              .cellAt(w.getX(), w.getY(), w.getZ());
      var c = env.cell(key);
      set(c, "known", true);
      set(c, "sourceDirty", false);
      var values = (double[]) Prerelease01GameTests.get(c, "values");
      values[6] = values[14] = -.8;
      call(w, "physicalSupport", new Class[] {double.class}, 3);
      h.assertTrue(
          (boolean) call(w, "breathesAir", new Class[] {}),
          "Exposed blowhole stays above moving water despite downward flow, tick="
              + n
              + " root="
              + w.position()
              + " hole="
              + call(w, "blowhole", new Class[] {})
              + " surface="
              + EcosystemWater.near(h.getLevel(), a, (Vec3) call(w, "blowhole", new Class[] {}))
              + " action="
              + w.biologicalAction()
              + " goal="
              + Prerelease01GameTests.get(w, "destination"));
    }
    w.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void jellyHasAnAttackableRayHitboxAndDamageFeedback(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var at = Vec3.atCenterOf(a.pos).add(0, .5, 0);
    h.assertTrue(
        CnidarianSpawnItem.spawnJelly(h.getLevel(), at),
        "A jelly can be introduced into water without a floor");
    var jelly =
        h.getLevel().getEntitiesOfClass(ModularBody.class, new AABB(at, at).inflate(2)).getFirst();
    h.assertTrue(
        jelly.isPickable()
            && jelly.isAttackable()
            && jelly.getBoundingBox().clip(at.add(0, .8, -2), at.add(0, .8, 2)).isPresent(),
        "Player ray intersects a real selectable body");
    double condition = jelly.cycle.condition;
    var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
    player.setPos(at.add(0, 0, -1));
    player.attack(jelly);
    h.assertTrue(
        jelly.cycle.condition < condition && jelly.hurtFlashing(),
        "Actual player attack removes condition and starts the visible damage flash");
    jelly.handleEntityEvent((byte) 2);
    h.assertTrue(
        jelly.hurtFlashing(),
        "Client damage event supplies renderer overlay even though this is not a vanilla LivingEntity");
    jelly.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void underwaterEggUseWorksWithoutTargetingSubstrateAndRejectsOverlap(
      GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var at = Vec3.atCenterOf(a.pos).add(0, .5, 0);
    h.assertTrue(
        CnidarianSpawnItem.spawnJelly(h.getLevel(), at), "First midwater placement succeeds");
    h.assertTrue(
        !CnidarianSpawnItem.spawnJelly(h.getLevel(), at),
        "Identical occupied midwater placement is rejected");
    var player = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
    player.setPos(a.pos.getX() + 2.5, a.pos.getY() + .05, a.pos.getZ() - 2.5);
    player.setYRot(0);
    player.setXRot(0);
    player.baseTick();
    player.baseTick();
    var aim = WaterEggPlacement.ahead(h.getLevel(), player);
    h.assertTrue(aim != null, "Immersed player aims into nearby water");
    player.setItemInHand(
        net.minecraft.world.InteractionHand.MAIN_HAND,
        new net.minecraft.world.item.ItemStack(ShoreContent.JELLYFISH_EGG.get()));
    var result =
        ShoreContent.JELLYFISH_EGG
            .get()
            .use(h.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
    h.assertTrue(
        result.getResult().consumesAction(),
        "Actual jelly introduction item has water use, rather than only useOn(block)");
    for (var e :
        h.getLevel()
            .getEntitiesOfClass(
                ModularBody.class,
                new AABB(Vec3.atCenterOf(a.pos), Vec3.atCenterOf(a.pos)).inflate(6))) e.discard();
    Reef327GameTests.done(h, a);
  }

  static BenthicBody crab(GameTestHelper h, EcosystemData.Anchor a, ForagingBody w) {
    var c = (BenthicBody) ShoreContent.FAUNA.get(FaunaMorph.SHORE_CRAB).get().create(h.getLevel());
    c.ecosystemId = a.id;
    c.setPos(
        ColonialHost.toWorld(
            new Vec3(0, NativeFaunaAnatomy.whaleDorsalHeight(w.baby(), -.65), -.65),
            w.position(),
            w.getYRot()));
    h.getLevel().addFreshEntity(c);
    a.participants.register(c);
    set(c, "cell", Reef327GameTests.cell(h, a, c));
    set(c, "energy", .55);
    set(c, "hunger", .1);
    set(c, "sensed", List.of(w));
    call(c, "senseBody", new Class[] {EcosystemData.Anchor.class}, a);
    call(c, "choose", new Class[] {EcosystemData.Anchor.class}, a);
    h.assertTrue(
        c.biologicalAction().equals("BOARD_WHALE"),
        "Actual Utility selects available transport; action=" + c.biologicalAction());
    h.assertTrue(
        (boolean)
                call(
                    c,
                    "executeBody",
                    new Class[] {EcosystemData.Anchor.class, double.class},
                    a,
                    20.)
            && SkinColonies.attachedTo(c, w),
        "Utility execution attaches through the existing physical relation");
    return c;
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void crabRidesWalksFeedsAndSavesWithoutPushingItsWhale(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    var w = Prerelease01GameTests.whale(h, a);
    var c = crab(h, a, w);
    var push = (Vec3) call(w, "separation", new Class[] {double.class}, 1.);
    h.assertTrue(push.lengthSqr() == 0, "Whale never repels its attached crab");
    w.setDeltaMovement(Vec3.ZERO);
    c.setDeltaMovement(Vec3.ZERO);
    w.push(c);
    c.push(w);
    h.assertTrue(
        w.getDeltaMovement().lengthSqr() == 0 && c.getDeltaMovement().lengthSqr() == 0,
        "Vanilla entity push also ignores the attached pair");
    double energy = c.energyScore();
    w.setPos(w.position().add(.028, 0, 0));
    call(c, "steer", new Class[] {double.class}, 1);
    h.assertTrue(
        SkinColonies.attachedTo(c, w) && c.energyScore() == energy,
        "Passive transport translates the crab without locomotion charge");
    set(c, "action", "DECK_WALK");
    call(c, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    var at = c.position();
    call(c, "steer", new Class[] {double.class}, 1);
    h.assertTrue(
        c.position().distanceToSqr(at) > 1e-7
            && c.energyScore() < energy
            && SkinColonies.attachedTo(c, w),
        "Active deck walk moves relative to the whale and pays its own cost");
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(c.getX(), c.getY(), c.getZ());
    var cell = a.biology.cell(key);
    cell.known = cell.aquatic = cell.oxygenKnown = true;
    cell.detritus = 5;
    set(c, "cell", cell);
    set(c, "cellKey", key);
    set(c, "action", "FORAGE");
    set(c, "handling", 40.);
    set(c, "hunger", .9);
    double detritus = cell.detritus;
    call(c, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(
        cell.detritus < detritus && c.hungerScore() < .9,
        "Riding crab uses actual local diet and finite food");
    var copy =
        (BenthicBody) ShoreContent.FAUNA.get(FaunaMorph.SHORE_CRAB).get().create(h.getLevel());
    copy.load(c.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
    h.assertTrue(
        SkinColonies.attachedTo(copy, w) && copy.attachment().dz() == c.attachment().dz(),
        "Host identity and local deck coordinates survive reload");
    c.discard();
    w.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void crabLetsGoForFastHostsStrongCurrentsAndItsOwnChoice(GameTestHelper h) {
    var a = Reef327GameTests.arena(h);
    TerrainFixture.ready(h.getLevel(), a);
    TerrainFixture.moon(h.getLevel(), a);
    var w = Prerelease01GameTests.whale(h, a);
    var c = crab(h, a, w);
    w.setPos(w.position().add(.2, 0, 0));
    call(c, "steer", new Class[] {double.class}, 1);
    h.assertTrue(!SkinColonies.attachedTo(c, w), "Rapid host movement releases the grip");
    c.discard();
    c = crab(h, a, w);
    var env = a.environment(h.getLevel());
    env.debugBudget();
    long key =
        a.grid(h.getLevel().dimension().location().toString()).cellAt(c.getX(), c.getY(), c.getZ());
    var cell = env.cell(key);
    set(cell, "known", true);
    set(cell, "sourceDirty", false);
    var values = (double[]) Prerelease01GameTests.get(cell, "values");
    values[5] = values[13] = .95;
    call(c, "steer", new Class[] {double.class}, 1);
    h.assertTrue(!SkinColonies.attachedTo(c, w), "Strong ocean current releases the grip");
    c.discard();
    values[5] = values[13] = 0;
    c = crab(h, a, w);
    set(c, "action", "LEAVE_WHALE");
    call(c, "executeBody", new Class[] {EcosystemData.Anchor.class, double.class}, a, 20.);
    h.assertTrue(!SkinColonies.attachedTo(c, w), "The crab can also choose to leave independently");
    c.discard();
    w.discard();
    Reef327GameTests.done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_pr01_qa", timeoutTicks = 30)
  public static void successfulAirwaypointsRemainReusableButFailedRoutesAreAvoided(GameTestHelper h) {
    var a=Reef327GameTests.arena(h);var w=Prerelease01GameTests.whale(h,a);
    var first=(Vec3)call(w,"findSurface",new Class[]{EcosystemData.Anchor.class},a);
    h.assertTrue(first!=null,"Actual clear surface exists");
    var memory=(com.taremon.shores.fauna.FaunaRouteMemory)Prerelease01GameTests.get(w,"routes");
    long age=((Number)Prerelease01GameTests.get(w,"age")).longValue();
    set(w,"surface",first);
    for(int i=0;i<6;i++){
      var retained=(Vec3)call(w,"findSurface",new Class[]{EcosystemData.Anchor.class},a);
      h.assertTrue(retained!=null && retained.x==first.x && retained.z==first.z,"Perception retains the same clear air exit instead of cycling across columns");
    }
    memory.visit(first,age);set(w,"breathingScanY",Integer.MIN_VALUE);
    var repeated=(Vec3)call(w,"findSurface",new Class[]{EcosystemData.Anchor.class},a);
    h.assertTrue(first.equals(repeated),"Visited atmosphere is not depleted food; reuse the safe air waypoint");
    memory.reject(first,age);set(w,"breathingScanY",Integer.MIN_VALUE);
    var alternative=(Vec3)call(w,"findSurface",new Class[]{EcosystemData.Anchor.class},a);
    h.assertTrue(alternative==null||!memory.blocked(alternative,age),"A failed route remains excluded");
    w.discard();Reef327GameTests.done(h,a);
  }
}
