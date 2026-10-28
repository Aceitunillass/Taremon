package com.taremon.shores.test;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.time.SimulationClock;
import com.taremon.anchorlib.overlay.*;
import com.taremon.shores.overlay.ShoreOverlays;
import com.taremon.anchorlib.identity.Guild;
import com.taremon.shores.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import net.minecraft.core.BlockPos;
import com.taremon.anchorlib.environment.CellKey3D;
import com.taremon.shores.environment.*;
import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.shores.network.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_shores")
@PrefixGameTestTemplate(false)
public final class ShoreGameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h, boolean paused) {
    for (int x = 25; x <= 39; x++)
      for (int z = 25; z <= 39; z++) {
        h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        for (int y = 1; y <= 3; y++) h.setBlock(new BlockPos(x, y, z), Blocks.WATER);
      }
    var a =
        EcosystemData.get(h.getLevel())
            .add(
                h.absolutePos(new BlockPos(32, 1, 32)),
                com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Non-overlapping test Anchor must be accepted");
    if (paused) a.simulationRate(0);
    else TerrainFixture.resume(h.getLevel(), a, 2);
    for (int cy = 0; cy <= 2; cy++)
      for (int cx = -3; cx <= 3; cx++)
        for (int cz = -3; cz <= 3; cz++) a.biology.cell(CellKey3D.pack(cx, cy, cz)).phyto = 100;
    return a;
  }

  private static ArticulatedBody spawn(
      GameTestHelper h, EcosystemData.Anchor a, ShoreMorph m, int x, int z) {
    ArticulatedBody c = h.spawn(ShoreContent.CREATURES.get(m).get(), x, 1, z);
    c.genetics.set(com.taremon.anchorlib.biology.genetics.Genome17.baseline());
    c.ecosystemId = a.id;
    EcosystemData.get(h.getLevel()).register(c);
    a.members.add(c);
    return c;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void shellIdentityAndPersistence(GameTestHelper h) {
    var a = arena(h, true);
    var maker = spawn(h, a, ShoreMorph.TURBAN_SNAIL, 30, 30);
    var hermit = spawn(h, a, ShoreMorph.HERMIT_CRAB, 31, 30);
    var shrimp = spawn(h, a, ShoreMorph.CHONKY_SHRIMP, 32, 30);
    maker.debugCreateShell();
    ShellEntity shell = maker.shell();
    maker.hunger = 100;
    maker.energy = 1000;
    shell.grow(maker);
    maker.hunger = 500;
    maker.energy = 500;
    shell.grow(maker);
    int quality = shell.quality();
    var identity = shell.getUUID();
    h.assertTrue(quality == 720, "Condition samples must average to quality 720");
    h.assertTrue(
        !shell.protectsHermit(),
        "Two-fragment shell must still fail the D16 geometry-derived Hermit protection threshold");
    shell.attach(hermit);
    h.assertTrue(
        identity.equals(maker.shellId) && hermit.shellId == null,
        "Insufficient shell must be rejected without corrupting ownership");
    int protectiveStep = shell.fit().minimumStep();
    shell.step(protectiveStep);
    h.assertTrue(
        shell.protectsHermit(),
        "Geometry-derived minimum step must make this reusable shell protective");
    shell.attach(hermit);
    h.assertTrue(
        maker.shellId == null && identity.equals(hermit.shellId),
        "Valid transfer must detach previous owner without replacement");
    shell.attach(shrimp);
    h.assertTrue(
        hermit.shellId == null && identity.equals(shrimp.shellId) && shell.quality() == quality,
        "Shell quality and identity must survive theft");
    CompoundTag nbt = shell.saveWithoutId(new CompoundTag());
    ShellEntity restored = ShoreContent.SHELL.get().create(h.getLevel());
    restored.load(nbt);
    h.assertTrue(
        restored.getUUID().equals(identity)
            && restored.owner.equals(shrimp.getUUID())
            && restored.quality() == quality
            && restored.step() == protectiveStep,
        "Shell UUID, owner, protective growth and quality must round-trip");
    shell.detach();
    h.assertTrue(
        shell.owner == null && shrimp.shellId == null && shell.quality() == quality,
        "Empty shell retains quality");
    h.assertTrue(
        EcosystemData.get(h.getLevel())
                .add(
                    a.pos.offset(60, 0, 0), com.taremon.anchorlib.environment.AnchorGeometry.LEGACY)
            == null,
        "Expanded cell footprints separated by only 60 blocks overlap");
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.assertTrue(
        maker.isAlive() && !shell.isRemoved() && maker.ecosystemId == null,
        "Breaking an Anchor must unassign without deleting creatures or shells");
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void pearlAndFoodlessStates(GameTestHelper h) {
    var a = arena(h, true);
    var oyster = spawn(h, a, ShoreMorph.OYSTER, 30, 30);
    oyster.debugCreateShell();
    oyster.shell().step(oyster.shell().total());
    oyster.setPearl(8300);
    oyster.filterTicks = 100;
    oyster.productionTicks = 100;
    int hunger = oyster.hunger;
    oyster.receiveNutrition(0, 0);
    h.assertTrue(
        oyster.pearlProgress == 8300 && oyster.hunger == hunger,
        "No unpaid pearl growth or hunger benefit");
    oyster.receiveNutrition(6, 1);
    h.assertTrue(
        oyster.pearlProgress == 8400 && oyster.state().equals("PEARL_REVEAL"),
        "Seven active minutes must complete a pearl");
    oyster.shell().step(1);
    oyster.setPearl(200);
    oyster.receiveNutrition(6, 1);
    h.assertTrue(
        oyster.pearlProgress == 200, "Incomplete shell pauses pearl production without reset");
    var mussel = spawn(h, a, ShoreMorph.MUSSEL, 31, 31);
    mussel.hunger = 700;
    mussel.filterTicks = 300;
    mussel.receiveNutrition(0, 0);
    h.assertTrue(
        !mussel.gaping(),
        "Three hundred foodless ticks alone do not meet the current severe-shortage threshold");
    mussel.receiveNutrition(0, 0);
    h.assertTrue(mussel.gaping(), "Hunger >=700 plus 600 unpaid filtering ticks trigger gape");
    mussel.filterTicks = 100;
    mussel.receiveNutrition(1, 1);
    h.assertTrue(!mussel.gaping(), "One hundred nourished filtering ticks end gape");
    CompoundTag t = oyster.saveWithoutId(new CompoundTag());
    var copy = ShoreContent.CREATURES.get(ShoreMorph.OYSTER).get().create(h.getLevel());
    copy.load(t);
    h.assertTrue(
        copy.pearlProgress == 200
            && copy.ecosystemId.equals(a.id)
            && copy.shellId.equals(oyster.shellId),
        "Persistent creature ecology and pearl state");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void defensiveVenomAndShellSafety(GameTestHelper h) {
    var a = arena(h, true);
    var urchin = spawn(h, a, ShoreMorph.URCHIN, 30, 30);
    var attacker = spawn(h, a, ShoreMorph.HERMIT_CRAB, 31, 30);
    urchin.hurt(h.getLevel().damageSources().mobAttack(attacker), 1);
    h.assertTrue(
        attacker.hasEffect(MobEffects.POISON), "Living Urchin physical defense applies Poison I");
    h.assertTrue(
        attacker.getEffect(MobEffects.POISON).getDuration() == 40
            && attacker.getEffect(MobEffects.POISON).getAmplifier() == 0,
        "Venom duration and amplifier must be exact");
    attacker.removeEffect(MobEffects.POISON);
    urchin.invulnerableTime = 0;
    urchin.hurt(h.getLevel().damageSources().mobAttack(attacker), 1);
    h.assertTrue(
        !attacker.hasEffect(MobEffects.POISON),
        "Defense cooldown prevents immediate repeated venom");
    urchin.debugCreateShell();
    var shell = urchin.shell();
    shell.step(shell.total());
    shell.detach();
    shell.hurt(h.getLevel().damageSources().mobAttack(attacker), 1);
    h.assertTrue(!attacker.hasEffect(MobEffects.POISON), "Empty shells never confer venom");
    var razor = spawn(h, a, ShoreMorph.RAZOR_LIMPET, 33, 30);
    float before = razor.getHealth();
    razor.hurt(h.getLevel().damageSources().mobAttack(attacker), 2);
    float expected = 2f * (float) TestBalance.RAZOR_HOLDFAST_DAMAGE_MULTIPLIER;
    h.assertTrue(
        razor.state().equals("HOLDFAST_RETRACTING")
            && Math.abs((before - razor.getHealth()) - expected) < .01f,
        "Razor-Limpet starts holdfast retraction and applies the current D18/D19 damage multiplier");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void freedomCheckRejectsAnEnclosure(GameTestHelper h) {
    var a = arena(h, true);
    var shrimp = spawn(h, a, ShoreMorph.CHONKY_SHRIMP, 32, 32);
    h.assertTrue(shrimp.hasFreedomToMove(), "Open submerged terrain permits trust evaluation");
    for (int x = 30; x <= 34; x++)
      for (int z = 30; z <= 34; z++)
        if (x == 30 || x == 34 || z == 30 || z == 34)
          for (int y = 1; y <= 4; y++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
    h.assertTrue(
        !shrimp.hasFreedomToMove(),
        "Four locally open adjacent blocks inside a pen are not freedom");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 520)
  public static void localizedDrillingAndReactiveOysterGuard(GameTestHelper h) {
    var a = arena(h, false);
    var m = spawn(h, a, ShoreMorph.MUREX, 28, 28);
    var mussel = spawn(h, a, ShoreMorph.MUSSEL, 29, 28);
    mussel.debugCreateShell();
    mussel.shell().step(mussel.shell().total());
    mussel.debugPaused = true;
    m.setPos(mussel.getX() - .35, mussel.getY(), mussel.getZ());
    m.hunger = 800;
    m.targetId = mussel.getUUID();
    m.setState("DRILLING", "drill", "Timing test");
    var oyster = spawn(h, a, ShoreMorph.OYSTER, 35, 35);
    oyster.debugCreateShell();
    oyster.shell().step(oyster.shell().total());
    var drill = spawn(h, a, ShoreMorph.MUREX, 34, 35);
    drill.hunger = 800;
    drill.targetId = oyster.getUUID();
    drill.setState("DRILLING", "drill", "Resource guard test");
    // This half measures response to the explicit hit at tick 30; the separate
    // mussel half still measures ordinary physical drilling without intervention.
    drill.debugPaused = true;
    var guard = spawn(h, a, ShoreMorph.CHONKY_SHRIMP, 36, 35);
    guard.resourceId = oyster.getUUID();
    guard.resourceCenter = oyster.blockPosition();
    guard.happiness = 900;
    guard.hunger = 100;
    boolean[] breached = {false};
    h.runAfterDelay(
        20,
        () -> {
            h.assertTrue(oyster.getHealth() == oyster.getMaxHealth(),
                "The guarded resource has not suffered damage before the explicit attack");
            h.assertTrue(
                guard.targetId == null, "Approach/drilling alone must not activate Oyster guard: "
                    + guard.state() + " " + guard.inspectionHistory());
        });
    h.runAfterDelay(
        30,
        () -> {
          oyster.hurt(h.getLevel().damageSources().mobAttack(drill), 1);
          h.assertTrue(
              drill.getUUID().equals(guard.targetId) && guard.state().equals("ALERT"),
              "Actual Oyster damage triggers reactive resource defense");
        });
    h.onEachTick(
        () -> {
          if (!breached[0] && mussel.getHealth() < mussel.getMaxHealth()) {
            h.assertTrue(
                mussel.shell().voxels.damaged(),
                "No tissue damage before a real persistent shell hole");
            breached[0] = true;
          }
        });
    h.runAfterDelay(
        480,
        () -> {
          h.assertTrue(
              mussel.shell().voxels.damaged(),
              "Physical contact produces localized persistent damage; state="
                  + m.state()
                  + " position="
                  + m.position()
                  + " prey="
                  + mussel.position()
                  + " history="
                  + m.inspectionHistory());
          h.assertTrue(
              mussel.shell().mineralFragments() > mussel.shell().total() / 2,
              "Drilling cannot erase the whole shell");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 280)
  public static void filteringNeedsWaterAndPauseFreezesAge(GameTestHelper h) {
    var a = arena(h, false);
    var mussel = spawn(h, a, ShoreMorph.MUSSEL, 32, 32);
    var mollusk = spawn(h, a, ShoreMorph.TURBAN_SNAIL, 34, 32);
    boolean[] debited = {false}, filtered = {false};
    h.onEachTick(
        () -> {
          if (a.lastConsumption > 0) debited[0] = true;
          if (mussel.actualFiltering()) filtered[0] = true;
        });
    h.runAfterDelay(
        45,
        () -> {
          h.assertTrue(mussel.isInWater(), "Mussel remains submerged during settlement");
          h.assertTrue(mollusk.foodDemand == 0, "Mollusk must never filter");
        });
    h.runAfterDelay(
        220,
        () -> {
          h.assertTrue(
              filtered[0], "Submerged, settled Mussel must filter during the observation window");
          h.assertTrue(
              debited[0], "Staggered settlement must eventually debit actual filtering demand");
          mussel.setPos(
              mussel.getX(), h.absolutePos(new BlockPos(32, 5, 32)).getY(), mussel.getZ());
          mussel.setNoGravity(true);
          a.simulationRate(0);
        });
    long[] age = {0};
    h.runAfterDelay(222, () -> age[0] = mussel.age);
    h.runAfterDelay(
        250,
        () -> {
          h.assertTrue(mussel.age == age[0], "Paused ecosystem must freeze ecological time");
          h.assertTrue(
              !mussel.actualFiltering(),
              "Paused animals cannot accrue filtering; emerged filtering is tested separately in D22");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 180)
  public static void buriedStatePersistsBeyondBurrowClip(GameTestHelper h) {
    var a = arena(h, false);
    a.simulationRate(0);
    h.setBlock(new BlockPos(30, 0, 30), Blocks.SAND);
    TerrainFixture.resume(h.getLevel(), a, 2);
    var clam = spawn(h, a, ShoreMorph.CLAM, 30, 30);
    clam.setState(
        "BURROWING",
        "burrow",
        "GameTest: exercise the mechanical transition independently of decision timing");
    h.runAfterDelay(
        70,
        () -> {
          h.assertTrue(
              com.taremon.shores.ecology.BurrowPose.buried(clam.state()) && clam.burial() >= .95,
              "BURROWING must terminate in the persistent BURIED logical state");
          h.assertTrue(
              clam.animation().equals(clam.actualFiltering() ? "filter_cirri" : "burrow"),
              "BURIED must keep the burrow hold pose instead of returning to idle");
          h.assertTrue(
              clam.actualFiltering(),
              "A submerged settled BURIED Clam must still be able to filter");
        });
    h.runAfterDelay(
        95,
        () -> {
          h.assertTrue(
              com.taremon.shores.ecology.BurrowPose.buried(clam.state()) && clam.burial() >= .95,
              "BURIED must outlive the authored clip and subsequent sensor cycles before ordinary emergence policy applies");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 160)
  public static void submergedAnchorSurvivesWater(GameTestHelper h) {
    var a = arena(h, true);
    BlockPos local = new BlockPos(32, 1, 32);
    h.setBlock(
        local,
        ShoreContent.ANCHOR
            .get()
            .defaultBlockState()
            .setValue(EcosystemAnchorBlock.WATERLOGGED, true));
    h.runAfterDelay(
        120,
        () -> {
          h.assertTrue(
              h.getBlockState(local).is(ShoreContent.ANCHOR.get()),
              "Flowing water must not wash away the invisible Anchor");
          h.assertTrue(
              EcosystemData.get(h.getLevel()).at(a.pos) == a,
              "Submerged Anchor must retain its saved ecosystem");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 350)
  public static void shellSnatchUsesSameShellAndPlayingCostsEnergy(GameTestHelper h) {
    var a = arena(h, false);
    var victim = spawn(h, a, ShoreMorph.TURBAN_SNAIL, 32, 32);
    var shrimp = spawn(h, a, ShoreMorph.CHONKY_SHRIMP, 32, 33);
    victim.debugCreateShell();
    var shell = victim.shell();
    shell.step(shell.total());
    shell.quality(650);
    var id = shell.getUUID();
    shrimp.setNoAi(true);
    victim.setNoAi(true);
    h.startSequence()
        .thenWaitUntil(() -> h.assertTrue(
            h.getLevel().getEntity(victim.getUUID()) == victim
                && h.getLevel().getEntity(shrimp.getUUID()) == shrimp
                && h.getLevel().getEntity(id) == shell,
            "The authored scene actors and prop must be visible to real server entity lookup"))
        .thenExecute(() -> {
    shrimp.energy = 900;
    var initialShellPosition = shell.position();
    float health = victim.getHealth();
    int beforeActivation = shrimp.energy;
    int activation = com.taremon.shores.ecology.ShelteredRest.activationCost(
        shrimp.biologicalAction(), "SCENE_SHELL_PLAY");
    h.assertTrue(com.taremon.shores.biology.CoordinatedScene.begin(
        com.taremon.shores.biology.CoordinatedScene.Kind.SHELL_PLAY, shrimp, victim, shell),
        "Real Chonky manipulation scene accepts an occupied shell");
    shrimp.scene().tick(shrimp, 1);
    h.assertTrue(beforeActivation - shrimp.energy == activation
            && shell.position().equals(initialShellPosition),
        "Scene alignment pays only the authored activation cost before prop manipulation");
    int initialEnergy = shrimp.energy;
    int paid = 0;
    boolean moved = false;
    for (int n = 0; n < 600 && shrimp.scene().active(); n++) {
      int before = shrimp.energy;
      shrimp.scene().tick(shrimp, 1);
      int cost = before - shrimp.energy;
      h.assertTrue(cost == 0 || cost == 1, "Each real manipulation step pays exactly one energy");
      paid += cost;
      moved |= shell.position().distanceToSqr(initialShellPosition) > 1e-6;
      h.assertTrue(id.equals(victim.shellId) && shrimp.shellId == null
          && victim.getUUID().equals(shell.owner) && shell.quality() == 650
          && victim.getHealth() == health,
          "Manipulation preserves shell identity, quality, original owner and occupant health");
    }
    h.assertTrue(moved && paid > 0 && paid <= 161 && shrimp.energy == initialEnergy - paid,
        "Finite scene physically manipulates the same shell and pays its real bounded action cost: moved="
            + moved + " paid=" + paid + " energy=" + shrimp.energy
            + " failure=" + shrimp.sceneManipulationFailure() + " shell=" + shell.getBoundingBox()
            + " occupant=" + victim.getBoundingBox());
    h.assertTrue(!shrimp.scene().active() && !victim.scene().active(),
        "Both actors release the finite interaction");
    shrimp.scene().tick(shrimp, 1);
    h.assertTrue(shrimp.energy == initialEnergy - paid,
        "An ended scene cannot replay payment or movement");
    var restored = ShoreContent.CREATURES.get(ShoreMorph.TURBAN_SNAIL).get().create(h.getLevel());
    restored.load(victim.saveWithoutId(new CompoundTag()));
    h.assertTrue(id.equals(restored.shellId) && !restored.scene().active(),
        "Ownership persists on reload without replaying choreography");
    done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 40)
  public static void incompleteEmptyShellDespawnsLikeAnItem(GameTestHelper h) {
    ShellEntity fragile = ShoreContent.SHELL.get().create(h.getLevel());
    fragile.kind("mollusk_shell");
    fragile.step(Math.max(1, (fragile.total() - 1) / 2));
    fragile.emptyAge = ShellEntity.INCOMPLETE_EMPTY_DESPAWN_TICKS - 1;
    BlockPos fragilePos = h.absolutePos(new BlockPos(3, 2, 3));
    fragile.setPos(fragilePos.getX() + .5, fragilePos.getY() + .5, fragilePos.getZ() + .5);
    h.getLevel().addFreshEntity(fragile);
    ShellEntity stable = ShoreContent.SHELL.get().create(h.getLevel());
    stable.kind("mollusk_shell");
    stable.step((stable.total() + 1) / 2);
    stable.emptyAge = ShellEntity.INCOMPLETE_EMPTY_DESPAWN_TICKS - 1;
    BlockPos stablePos = h.absolutePos(new BlockPos(5, 2, 3));
    stable.setPos(stablePos.getX() + .5, stablePos.getY() + .5, stablePos.getZ() + .5);
    h.getLevel().addFreshEntity(stable);
    h.runAfterDelay(
        3,
        () -> {
          h.assertTrue(
              fragile.isRemoved(),
              "An ownerless ShellEntity below 50% construction must despawn after 6000 loaded ticks");
          h.assertTrue(
              !stable.isRemoved() && stable.emptyAge == 0,
              "A ShellEntity at or above 50% construction must persist and stop the item-like despawn timer");
          h.succeed();
        });
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void chonkyTerritorialFightDealsRealDamage(GameTestHelper h) {
    var a = arena(h, false);
    ArticulatedBody first = spawn(h, a, ShoreMorph.CHONKY_SHRIMP, 31, 32),
        second = spawn(h, a, ShoreMorph.CHONKY_SHRIMP, 32, 32);
    spawn(h, a, ShoreMorph.CHONKY_SHRIMP, 33, 32);
    spawn(h, a, ShoreMorph.CHONKY_SHRIMP, 34, 32);
    spawn(h, a, ShoreMorph.CHONKY_SHRIMP, 35, 32);
    a.counts.put(ShoreGuilds.CHONKY_SHRIMP, 5);
    first.targetId = second.getUUID();
    second.targetId = first.getUUID();
    first.personality = "TERRITORIAL";
    second.personality = "TERRITORIAL";
    first.setState("TERRITORIAL_FIGHT", "attack", "GameTest forced contest");
    second.setState("TERRITORIAL_FIGHT", "attack", "GameTest forced contest");
    first.forceDecision();
    second.forceDecision();
    float before = first.getHealth() + second.getHealth();
    h.runAfterDelay(
        60,
        () -> {
          h.assertTrue(
              first.getHealth() + second.getHealth() < before
                  || first.excludedAnchorId != null
                  || second.excludedAnchorId != null
                  || !first.isAlive()
                  || !second.isAlive(),
              "Territorial conflict must produce real damage or a surrender/fatal outcome, not an instant score comparison");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 40)
  public static void expelledChonkyCanMigrateButNotRejoinOrigin(GameTestHelper h) {
    var a = arena(h, true);
    var data = EcosystemData.get(h.getLevel());
    var b =
        data.add(a.pos.offset(0, 63, 0), com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(b != null, "Second non-overlapping Anchor required for migration test");
    var shrimp = spawn(h, a, ShoreMorph.CHONKY_SHRIMP, 32, 32);
    long now = h.getLevel().getGameTime();
    shrimp.excludedAnchorId = a.id;
    shrimp.expelledUntil = now + 2400;
    shrimp.setPos(a.pos.getX() + 32.0, a.pos.getY() + .5, a.pos.getZ() + .5);
    data.register(shrimp);
    h.assertTrue(
        shrimp.ecosystemId == null,
        "Crossing the defeated Anchor boundary must clear affiliation while exclusion is active");
    shrimp.setPos(b.pos.getX() + .5, b.pos.getY() + .5, b.pos.getZ() + .5);
    data.register(shrimp);
    h.assertTrue(
        b.id.equals(shrimp.ecosystemId) && shrimp.excludedAnchorId == null,
        "A displaced Chonky must be adoptable by a different Anchor and clear the old exclusion");
    data.remove(h.getLevel(), a.pos);
    data.remove(h.getLevel(), b.pos);
    h.succeed();
  }

  /** Full Minecraft/NBT tests: must be run with runGameTestServer, not the offline math harness. */
  @GameTest(template = "empty", timeoutTicks = 170)
  public static void d19RatesAgePauseAndReload(GameTestHelper h) {
    var a = arena(h, false);
    var c = spawn(h, a, ShoreMorph.HERMIT_CRAB, 32, 32);
    a.simulationRate(6);
    long[] age = {0}, clock = {0};
    int[] decisions = {0}, paths = {0};
    h.runAfterDelay(
        10,
        () -> {
          age[0] = c.age;
          clock[0] = a.clock.units();
          decisions[0] = c.decisionPasses;
          paths[0] = c.pathfindingPasses;
        });
    h.runAfterDelay(
        50,
        () -> {
          h.assertTrue(c.age - age[0] == 120, "40 loaded ticks at 3x must add 120 age ticks");
          h.assertTrue(
              a.clock.units() - clock[0] == 240, "Anchor fixed-point clock must match rate");
          h.assertTrue(c.decisionPasses - decisions[0] <= 5, "Decision gate must cap passes at 3x");
          h.assertTrue(
              c.pathfindingPasses - paths[0] <= 80,
              "At most 16 explicit path attempts per decision window");
          a.simulationRate(0);
        });
    h.runAfterDelay(
        52,
        () -> {
          age[0] = c.age;
          clock[0] = a.clock.units();
        });
    h.runAfterDelay(
        80,
        () -> {
          h.assertTrue(c.age == age[0] && a.clock.units() == clock[0], "Pause freezes both clocks");
          CompoundTag saved = c.saveWithoutId(new CompoundTag());
          var restored =
              ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
          restored.load(saved);
          h.assertTrue(
              restored.age == c.age && restored.simulationNow() == c.simulationNow(),
              "Entity clock and ecological age round-trip through actual NBT");
          a.simulationRate(1);
        });
    h.runAfterDelay(
        84,
        () -> {
          h.assertTrue(
              a.clock.deltaUnits() == 1,
              "Half-speed rate must be active before measuring the integration window");
          age[0] = c.age;
          clock[0] = a.clock.units();
        });
    h.runAfterDelay(
        124,
        () -> {
          h.assertTrue(
              a.clock.units() - clock[0] == 40,
              "Forty fully observed world ticks at half speed add forty half-tick clock units");
          h.assertTrue(
              c.age - age[0] == 20,
              "The same stable half-speed window adds 20 ecological age ticks without catch-up");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void d19AnchorNbtAndLegacyMigration(GameTestHelper h) {
    var a = arena(h, false);
    var data = EcosystemData.get(h.getLevel());
    a.simulationRate(4);
    a.clock.restore(4, 12345);
    CompoundTag saved = data.save(new CompoundTag(), h.getLevel().registryAccess());
    try {
      var loader =
          EcosystemData.class.getDeclaredMethod(
              "load", CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
      loader.setAccessible(true);
      var copy = (EcosystemData) loader.invoke(null, saved, h.getLevel().registryAccess());
      var b = copy.anchors.get(a.id);
      h.assertTrue(
          b.clock.rate() == 4 && b.clock.units() == 12345,
          "Rate, fractional time and identity round-trip in SavedData");
      var list = saved.getList("Anchors", 10);
      for (int i = 0; i < list.size(); i++) {
        var tag = list.getCompound(i);
        if (tag.getUUID("Id").equals(a.id)) {
          tag.remove("SimulationRate");
          tag.remove("SimulationUnits");
          tag.putBoolean("Paused", true);
        }
      }
      copy = (EcosystemData) loader.invoke(null, saved, h.getLevel().registryAccess());
      h.assertTrue(copy.anchors.get(a.id).paused(), "D18 Paused flag migrates to rate zero");
      copy.advanceClocks(h.getLevel());
      h.assertTrue(
          copy.anchors.get(a.id).clock.now() == h.getLevel().getGameTime(),
          "Legacy epoch is rebased without jumping old deadlines");
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 25)
  public static void d20LegacyCreatureReadableIdentity(GameTestHelper h) {
    var a = arena(h, true);
    var c = spawn(h, a, ShoreMorph.HERMIT_CRAB, 32, 32);
    c.age = 731;
    c.hunger = 736;
    CompoundTag legacy = c.saveWithoutId(new CompoundTag());
    legacy.remove("ReadableNumber");
    legacy.remove("GuildId");
    legacy.remove("MorphId");
    legacy.putLong("SimulationUnits", 1473);
    var restored = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
    restored.load(legacy);
    h.assertTrue(
        restored.getUUID().equals(c.getUUID())
            && restored.ecosystemId.equals(a.id)
            && restored.age == 731
            && restored.hunger == 736,
        "D19.1 NBT preserves UUID, affiliation, age and raw needs");
    h.assertTrue(
        restored.simulationNow() == 736 && restored.morph().guild().equals(ShoreGuilds.HERMIT_CRAB),
        "Fractional clock and Guild survive migration");
    String label = restored.label();
    var saved = restored.saveWithoutId(new CompoundTag());
    h.assertTrue(
        saved.getLong("SimulationUnits") == 1473
            && saved.getString("MorphId").equals("taremon_shores:hermit_crab"),
        "D20 serializes explicit IDs without rounding logical time");
    var again = ShoreContent.CREATURES.get(ShoreMorph.HERMIT_CRAB).get().create(h.getLevel());
    again.load(saved);
    h.assertTrue(label.equals(again.label()), "Readable ID remains stable after reload");
    var next = spawn(h, a, ShoreMorph.HERMIT_CRAB, 33, 32);
    h.assertTrue(!next.label().equals(label), "Different UUIDs receive distinct readable IDs");
    var ids = com.taremon.anchorlib.identity.ReadableIds.get(h.getLevel());
    var directory = ids.save(new CompoundTag(), h.getLevel().registryAccess());
    var reload =
        com.taremon.anchorlib.identity.ReadableIds.load(directory, h.getLevel().registryAccess());
    h.assertTrue(
        reload.label(c.getUUID()).equals(label), "Saved directory resolves unloaded entities");
    h.assertTrue(
        reload.humanize("target=" + c.getUUID()).equals("target=" + label),
        "Normal references resolve readable names");
    h.assertTrue(
        com.taremon.anchorlib.biology.inspection.InspectorSnapshot.individual(restored)
                .get("hungerScore")
                .getAsDouble()
            == .736,
        "Core snapshot retains unrounded score precision");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 25)
  public static void d20AttachmentMigrationAndMissingTarget(GameTestHelper h) {
    var a = arena(h, true);
    var c = spawn(h, a, ShoreMorph.TURBAN_SNAIL, 32, 32);
    c.debugCreateShell();
    var shell = c.shell();
    var uuid = shell.getUUID();
    var legacy = shell.saveWithoutId(new CompoundTag());
    legacy.remove("Attachment");
    legacy.remove("ReadableNumber");
    var restored = ShoreContent.SHELL.get().create(h.getLevel());
    restored.load(legacy);
    h.assertTrue(
        restored.getUUID().equals(uuid) && restored.attachment().target().equals(c.getUUID()),
        "Legacy Owner becomes a generic attachment without changing shell UUID");
    var missing = java.util.UUID.randomUUID();
    var state = new com.taremon.anchorlib.attachment.AttachmentState();
    state.attach(missing, .25, .5, .75);
    var tag = new CompoundTag();
    state.save(tag);
    var copy = new com.taremon.anchorlib.attachment.AttachmentState();
    copy.load(tag);
    h.assertTrue(
        !com.taremon.anchorlib.attachment.AttachmentSync.follow(restored, copy)
            && copy.target().equals(missing)
            && copy.dx() == .25,
        "Unloaded attachment target is safe and relation persists");
    copy.substrate(new BlockPos(2, 3, 4).asLong());
    copy.save(tag);
    state.load(tag);
    h.assertTrue(
        state.mode() == com.taremon.anchorlib.attachment.AttachmentState.Mode.SUBSTRATE
            && state.substrate() == new BlockPos(2, 3, 4).asLong(),
        "Substrate relation round-trips");
    restored.detach();
    h.assertTrue(
        restored.attachment().mode()
            == com.taremon.anchorlib.attachment.AttachmentState.Mode.DETACHED,
        "Detach clears physical relation");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 25)
  public static void d20SessileSpongeIsCoreParticipant(GameTestHelper h) {
    var a = arena(h, true);
    var sponge = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    var pos = h.absolutePos(new BlockPos(32, 1, 32));
    sponge.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
    var legacy = sponge.saveWithoutId(new CompoundTag());
    legacy.remove("Attachment");
    legacy.remove("ReadableNumber");
    legacy.putUUID("Ecosystem", a.id);
    legacy.putInt("Hunger", 736);
    legacy.putInt("Energy", 812);
    legacy.putInt("LifeTicks", 411);
    legacy.putLong("SimulationUnits", 823);
    sponge.load(legacy);
    com.taremon.anchorlib.biology.organism.EcologicalOrganism organism = sponge;
    EcosystemData.get(h.getLevel()).register(sponge);
    h.assertTrue(
        !organism.mobile() && a.participants.get(sponge.getUUID()) == organism,
        "Sessile organism participates through generic index");
    h.assertTrue(
        organism.morph() == ShoreGuilds.BORING_SPONGE && organism.hungerScore() == .736,
        "Sponge uses registered Morph and normalized view");
    var saved = sponge.saveWithoutId(new CompoundTag());
    h.assertTrue(
        saved.getInt("Hunger") == 736
            && saved.getInt("Energy") == 812
            && saved.getLong("SimulationUnits") == 823,
        "D19.1 sponge needs and fractional exposure are untouched");
    h.assertTrue(
        sponge.attachment().mode()
            == com.taremon.anchorlib.attachment.AttachmentState.Mode.SUBSTRATE,
        "Legacy sponge infers surface attachment");
    var clone = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    clone.load(saved);
    h.assertTrue(
        clone.readableLabel().equals(sponge.readableLabel())
            && clone.getUUID().equals(sponge.getUUID()),
        "Sessile UUID and readable label survive reload");
    sponge.discard();
    a.participants.prune(a.id);
    h.assertTrue(
        a.participants.get(sponge.getUUID()) == null, "Removed sessile participant leaves index");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 25)
  public static void d21GridMigrationPreservesD20_1Biology(GameTestHelper h) {
    var a = arena(h, true);
    var c = spawn(h, a, ShoreMorph.TURBAN_SNAIL, 32, 32);
    c.hunger = 736;
    c.energy = 812;
    c.happiness = 643;
    c.age = 411;
    c.debugCreateShell();
    var shell = c.shell();
    shell.quality(743);
    String label = c.label();
    var legacy = c.saveWithoutId(new CompoundTag());
    legacy.putLong("SimulationUnits", 823);
    var copy = ShoreContent.CREATURES.get(ShoreMorph.TURBAN_SNAIL).get().create(h.getLevel());
    copy.load(legacy);
    h.assertTrue(
        copy.getUUID().equals(c.getUUID())
            && copy.ecosystemId.equals(a.id)
            && copy.shellId.equals(shell.getUUID())
            && copy.label().equals(label),
        "D20.1 identity, readable IDs, affiliation and shell survive D21 load");
    h.assertTrue(
        copy.hunger == 736
            && copy.energy == 812
            && copy.happiness == 643
            && copy.age == 411
            && copy.saveWithoutId(new CompoundTag()).getLong("SimulationUnits") == 823,
        "Universal stats, age and fractional time survive unchanged");
    CompoundTag shellNbt = shell.saveWithoutId(new CompoundTag());
    var restoredShell = ShoreContent.SHELL.get().create(h.getLevel());
    restoredShell.load(shellNbt);
    h.assertTrue(
        restoredShell.getUUID().equals(shell.getUUID())
            && restoredShell.owner.equals(c.getUUID())
            && restoredShell.quality() == 743
            && restoredShell.attachment().target().equals(c.getUUID()),
        "Shell ownership, attachment, quality and UUID unchanged");
    var sponge = ShoreContent.BORING_SPONGE.get().create(h.getLevel());
    var tag = sponge.saveWithoutId(new CompoundTag());
    tag.putUUID("Ecosystem", a.id);
    tag.putInt("Hunger", 745);
    tag.putInt("Energy", 823);
    tag.putInt("Happiness", 631);
    tag.putInt("LifeTicks", 211);
    sponge.load(tag);
    EcosystemData.get(h.getLevel()).register(sponge);
    h.assertTrue(
        sponge.hungerScore() == .745
            && sponge.energyScore() == .823
            && sponge.happinessScore() == .631
            && sponge.ecologicalAge() == 211
            && a.participants.get(sponge.getUUID()) == sponge,
        "Sessile organism retains D20.1 universal stats and lifecycle");
    String world = h.getLevel().dimension().location().toString();
    var grid = a.grid(world);
    h.assertTrue(
        grid.scope().anchor().equals(a.id) && grid.layout().size() == 3 && grid == a.grid(world),
        "Anchor owns one reusable context-scoped grid descriptor");
    var diagnostics = new com.google.gson.JsonObject();
    com.taremon.shores.network.GridDiagnostics.add(
        diagnostics, a, world, c.getX(), c.getY(), c.getZ());
    h.assertTrue(
        diagnostics.has("gridCellBounds") && diagnostics.get("gridWidth").getAsInt() == 3,
        "Inspector selected-object diagnostics use actual grid");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 25)
  public static void d21AnchorReloadAndIndependentGridScopes(GameTestHelper h) {
    var a = arena(h, true);
    a.clock.restore(6, 12345);
    a.food = 731;
    a.reserve = .31;
    long readable = a.readableNumber;
    var data = EcosystemData.get(h.getLevel());
    CompoundTag saved = data.save(new CompoundTag(), h.getLevel().registryAccess());
    try {
      var loader =
          EcosystemData.class.getDeclaredMethod(
              "load", CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
      loader.setAccessible(true);
      var copy = (EcosystemData) loader.invoke(null, saved, h.getLevel().registryAccess());
      var b = copy.anchors.get(a.id);
      String world = h.getLevel().dimension().location().toString();
      h.assertTrue(
          b.clock.rate() == 6
              && b.clock.units() == 12345
              && b.food == 731
              && b.reserve == .31
              && b.readableNumber == readable,
          "D20.1 saved Anchor clock, food, reserve and readable number remain intact");
      h.assertTrue(
          b.grid(world).scope().equals(a.grid(world).scope()) && b.grid(world) != a.grid(world),
          "Reload derives deterministic geometry without saved cell objects");
      var first = new com.taremon.anchorlib.environment.SparseCellStore<String>(a.grid(world), 2);
      var second = new com.taremon.anchorlib.environment.SparseCellStore<String>(b.grid(world), 2);
      long key = a.grid(world).cellAt(a.pos.getX() + .5, a.pos.getY() + .5, a.pos.getZ() + .5);
      first.materialize(key, k -> "state");
      h.assertTrue(second.get(key) == null, "Independent grid stores cannot leak state");
      var other = new EcosystemData.Anchor(java.util.UUID.randomUUID(), a.pos);
      h.assertTrue(
          !other.grid(world).scope().equals(a.grid(world).scope()),
          "Same coordinates do not collide between Anchor contexts");
      h.assertTrue(
          !new com.taremon.anchorlib.environment.GridScope("test:other_dimension", a.id)
              .equals(a.grid(world).scope()),
          "World/dimension context remains distinct");
      for (var entry : saved.getList("Anchors", 10))
        h.assertTrue(
            !((CompoundTag) entry).contains("EnvironmentalGrid"),
            "Geometry-only grid is not redundantly serialized");
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 25)
  public static void d21QueriesDoNotLoadChunksOrScaleWithClock(GameTestHelper h) {
    String world = h.getLevel().dimension().location().toString();
    var outside =
        new EcosystemData.Anchor(
            java.util.UUID.randomUUID(), new BlockPos(-29999984, 64, -29999984));
    var grid = outside.grid(world);
    int cx = Math.floorDiv(outside.pos.getX(), 16), cz = Math.floorDiv(outside.pos.getZ(), 16);
    h.assertTrue(
        !h.getLevel().getChunkSource().hasChunk(cx, cz), "Remote fixture chunk starts unloaded");
    long key = grid.cellAt(-29999984, 64, -29999984);
    h.assertTrue(CellKey3D.x(key) == 0, "Negative chunk-aligned coordinates use floor division");
    for (int rate : new int[] {0, 1, 2, 4, 6}) {
      outside.simulationRate(rate);
      for (int i = 0; i < 1000; i++) {
        grid.cellAt(-29999984, 64, -29999984);
        grid.containsCell(key);
      }
      int candidates = grid.visitCells(-10, -10, -10, 10, 10, 10, 7, k -> {});
      h.assertTrue(candidates == 7, "Explicit work budget is unchanged by simulation rate");
    }
    h.assertTrue(
        !h.getLevel().getChunkSource().hasChunk(cx, cz),
        "Grid lookup and bounded query never load or generate remote chunks");
    h.assertTrue(
        grid.containsWorld(-29999984 + 31.5, 64.5, -29999984 + .5)
            && !grid.containsWorld(-29999984 + 32, 64.5, -29999984 + .5),
        "Existing radius boundary is exact");
    h.succeed();
  }

  private static void environmentColumn(GameTestHelper h, int x, int z, int waterHeight) {
    for (int dx = 0; dx < 4; dx++)
      for (int dz = 0; dz < 4; dz++) {
        h.setBlock(new BlockPos(x + dx, 0, z + dz), Blocks.STONE);
        for (int y = 1; y <= waterHeight; y++)
          h.setBlock(new BlockPos(x + dx, y, z + dz), Blocks.WATER);
      }
  }

  @GameTest(template = "empty", timeoutTicks = 120)
  public static void d22WaterMoistureAndLazyBudget(GameTestHelper h) {
    var a = arena(h, true);
    var env = a.environment(h.getLevel());
    h.assertTrue(env.materialized() == 0, "Creating environment does not scan or create columns");
    BlockPos point = h.absolutePos(new BlockPos(32, 1, 32));
    long key = env.grid().cellAt(point.getX() + .5, point.getY() + .5, point.getZ() + .5);
    h.onEachTick(() -> env.cell(key));
    h.runAfterDelay(
        30,
        () -> {
          h.assertTrue(
              env.cell(key).moisture().available() && env.cell(key).moisture().value() >= .90,
              "Three layers of open water above solid ground are moist; deep solid ground does not dilute concentration");
          h.assertTrue(
              env.scansThisTick() <= PhysicalModel.NORMAL_SCANS,
              "All callers share a world-tick budget");
          h.assertTrue(
              env.materialized() < 20, "Only the local bounded neighborhood is materialized");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 2350)
  public static void d22MagmaIceAndBlockChangeInvalidation(GameTestHelper h) {
    var a = arena(h, false);
    var env = a.environment(h.getLevel());
    long key = 0;
    h.onEachTick(() -> env.cell(key));
    double[] hot = {0};
    BlockPos source = a.pos.above();
    h.runAfterDelay(
        20,
        () -> {
          h.assertTrue(
              env.cell(key).temperature().value() == .5, "Neutral before placing one magma");
          a.simulationRate(0);
          h.assertTrue(h.getLevel().setBlock(source, Blocks.MAGMA_BLOCK.defaultBlockState(), 2),
              "Paused fixture installs the actual magma source");
          TerrainFixture.resumeWhenReady(h, a, 2, () -> {});
          h.assertTrue(
              env.cell(key).temperature().value() == .5,
              "Flag-2 source change does not instantly reach equilibrium");
        });
    h.runAfterDelay(
        1600,
        () -> {
          hot[0] = env.cell(key).temperature().value();
          h.assertTrue(hot[0] > .55, "One magma makes visible local warming without moving query");
          a.simulationRate(0);
          h.assertTrue(h.getLevel().setBlock(source, Blocks.BLUE_ICE.defaultBlockState(), 2),
              "Paused fixture replaces magma with actual blue ice");
          TerrainFixture.resumeWhenReady(h, a, 2, () -> {
            System.out.println("QA_ICE_RESUMED clock=" + a.clock.now()
                + " rate=" + a.clock.rate() + " preparing=" + a.structure().preparing());
          });
        });
    h.runAfterDelay(
        2240,
        () -> {
          h.assertTrue(
              env.cell(key).temperature().value() < hot[0],
              "Blue ice cools the same evolving 3D cell; hot=" + hot[0]
                  + " current=" + env.cell(key).temperature().value()
                  + " source=" + h.getLevel().getBlockState(source)
                  + " sample=" + new WorldCellSampler(h.getLevel(), a).scan(key)
                  + " thermal=" + env.thermalDiagnostics(key)
                  + " paused=" + a.paused() + " clock=" + a.clock.now()
                  + " requestedRate=" + a.structure().savedRate()
                  + " preparing=" + a.structure().preparing()
                  + " terrain=" + a.structure().status()
                  + " dirty=" + a.structure().snapshot().dirty()
                  + " optics=" + env.visualOptics().progress()
                  + " environmentWork=" + env.workDiagnostics()
                  + " spatialWork=" + a.spatial(h.getLevel()).workDiagnostics());
          h.assertTrue(
              ScalarSources.heat(Blocks.LAVA.defaultBlockState())
                  > ScalarSources.heat(Blocks.MAGMA_BLOCK.defaultBlockState()),
              "Data intensity lava > magma");
          for (var b :
              new net.minecraft.world.level.block.Block[] {
                Blocks.ICE,
                Blocks.PACKED_ICE,
                Blocks.BLUE_ICE,
                Blocks.SNOW_BLOCK,
                Blocks.POWDER_SNOW
              })
            h.assertTrue(
                ScalarSources.cold(b.defaultBlockState()) > 0,
                "All approved cold sources remain tagged");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 120)
  public static void d22DepthDominanceAirAboveAndArtificialLight(GameTestHelper h) {
    for (int x = 28; x < 40; x++)
      for (int z = 28; z < 40; z++) {
        for (int y = -29; y <= 25; y++) h.setBlock(new BlockPos(x, y, z), Blocks.WATER);
        for (int y = 26; y <= 31; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
      }
    var a =
        EcosystemData.get(h.getLevel())
            .add(
                h.absolutePos(new BlockPos(32, 0, 32)),
                com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Independent Anchor accepted");
    a.simulationRate(0);
    var env = a.environment(h.getLevel());
    BlockPos at = h.absolutePos(new BlockPos(32, 1, 32));
    long key = env.grid().cellAt(at.getX() + .5, at.getY() + .5, at.getZ() + .5);
    h.onEachTick(() -> env.cell(key));
    h.runAfterDelay(
        30,
        () -> {
          var cell = env.cell(key);
          double surface = h.absolutePos(new BlockPos(32, 26, 32)).getY(),
              bottom = a.pos.getY() + .5 - 30;
          h.assertTrue(
              env.surface(key) == surface,
              "Dominant water surface below 4–5 blocks of Anchor air is local");
          h.assertTrue(
              env.depth(CellKey3D.pack(0, 8, 0), false).value() < .04, "Surface = zero depth");
          h.assertTrue(
              bottom < h.getLevel().getMinBuildHeight()
                  ? !env.depth(CellKey3D.pack(0, -10, 0), false).available()
                  : env.depth(CellKey3D.pack(0, -10, 0), false).value() == 1,
              "Connected water depth is deep; positions below world bounds remain unavailable");
          h.getLevel()
              .setBlock(
                  new BlockPos(
                      (int) env.grid().layout().minX(key),
                      h.absolutePos(new BlockPos(32, 30, 32)).getY(),
                      (int) env.grid().layout().minZ(key)),
                  Blocks.WATER.defaultBlockState(),
                  2);
          h.setBlock(new BlockPos(33, 10, 33), Blocks.SEA_LANTERN);
        });
    h.runAfterDelay(
        65,
        () -> {
          h.assertTrue(
              env.surface(key) == h.absolutePos(new BlockPos(32, 26, 32)).getY(),
              "One high water sample and artificial light cannot redefine depth");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void d22PhysicalSubstrateTargetAndCombination(GameTestHelper h) {
    var a = arena(h, true);
    h.setBlock(new BlockPos(30, 0, 30), Blocks.SAND);
    h.setBlock(new BlockPos(31, 0, 30), Blocks.MUD);
    h.setBlock(new BlockPos(32, 0, 30), Blocks.CALCITE);
    var level = h.getLevel();
    long
        sand =
            com.taremon.shores.environment.PhysicalAffordances.traits(
                level, h.absolutePos(new BlockPos(30, 0, 30))),
        mud =
            com.taremon.shores.environment.PhysicalAffordances.traits(
                level, h.absolutePos(new BlockPos(31, 0, 30))),
        calcite =
            com.taremon.shores.environment.PhysicalAffordances.traits(
                level, h.absolutePos(new BlockPos(32, 0, 30)));
    h.assertTrue(
        (sand & com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.GRANULAR.bit) != 0
            && (sand & com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.MUDDY.bit)
                == 0,
        "Granular is not muddy");
    h.assertTrue(
        (mud & com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.MUDDY.bit) != 0,
        "Mud is muddy");
    var future =
        com.taremon.anchorlib.action.TraitRequirement.all(
            com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.CONSOLIDATED.bit
                | com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.CALCAREOUS.bit);
    h.assertTrue(
        future.matches(calcite) && !future.matches(sand),
        "Target-specific multi-trait permission is reusable for any future action");
    h.assertTrue(
        !com.taremon.shores.environment.PhysicalAffordances.allows(
            level, h.absolutePos(new BlockPos(30, 0, 30)), future),
        "A consolidated neighbor in the same column cannot authorize an action on sand");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 1300)
  public static void d22EmergentPlatformFiltersUsingMoisture(GameTestHelper h) {
    var a = arena(h, true);
    var c = spawn(h, a, ShoreMorph.MUSSEL, 32, 32);
    BlockPos target = h.absolutePos(new BlockPos(32, 3, 32));
    c.setNoGravity(true);
    c.setNoAi(true);
    for (int y = 1; y <= 3; y++) h.setBlock(new BlockPos(32, y, 32), Blocks.STONE);
    h.getLevel().setBlock(target.above(), Blocks.AIR.defaultBlockState(), 2);
    c.setPos(target.getX() + .5, target.getY() + 1, target.getZ() + .5);
    h.assertTrue(h.getLevel().getBlockState(target).is(Blocks.STONE)
            && h.getLevel().getFluidState(target.above()).isEmpty(),
        "Emergent fixture actually builds its supporting platform while terrain editing is allowed");
    TerrainFixture.resume(h.getLevel(), a, 2);
    long feedingCell = a.grid(h.getLevel().dimension().location().toString())
        .cellAt(c.getX(), c.getY(), c.getZ());
    a.spatial(h.getLevel()).request(feedingCell);
    a.biology.cell(feedingCell).phyto = 100;
    c.setState("FILTERING", "filter_cirri", "D22 emergent physical platform");
    boolean[] filtered = {false}, paid = {false};
    h.onEachTick(
        () -> {
          if (c.actualFiltering()) filtered[0] = true;
          if (a.lastConsumption > 0) paid[0] = true;
        });
    h.runAfterDelay(
        1200,
        () -> {
          h.assertTrue(!c.isInWater(), "Creature really stands outside a water block");
          h.assertTrue(
              c.environmentMoisture().available() && c.environmentMoisture().value() >= .90,
              "Exact 3D cell is sufficiently moist");
          h.assertTrue(
              c.marofygna().value() > 0 && filtered[0] && paid[0],
              "Emergent filter gets actual paid food from the explicitly seeded local pool; filtered="
                  + filtered[0]
                  + " paid="
                  + paid[0]
                  + " state="
                  + c.state()
                  + " demand="
                  + c.foodDemand
                  + " food="
                  + a.food);
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 100)
  public static void d22DryCellUnavailableDepthAndMigration(GameTestHelper h) {
    for (int x = 28; x < 40; x++)
      for (int z = 28; z < 40; z++)
        for (int y = -29; y <= 31; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
    var a =
        EcosystemData.get(h.getLevel())
            .add(
                h.absolutePos(new BlockPos(32, 0, 32)),
                com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Anchor accepted");
    a.simulationRate(0);
    a.food = 713;
    var env = a.environment(h.getLevel());
    BlockPos at = h.absolutePos(new BlockPos(32, 1, 32));
    long key = env.grid().cellAt(at.getX() + .5, at.getY() + .5, at.getZ() + .5);
    h.onEachTick(() -> env.cell(key));
    h.runAfterDelay(
        30,
        () -> {
          var cell = env.cell(key);
          h.assertTrue(
              cell.moisture().value() < .9
                  && com.taremon.anchorlib.environmentmodule.field.PhysicalModel.marofygna(
                              cell.moisture(), a.food)
                          .value()
                      == 0,
              "Dry cells expose ecological zero food");
          h.assertTrue(
              !env.depth(key, false).available(),
              "No water surface is unavailable, not depth zero");
          var c = spawn(h, a, ShoreMorph.MUSSEL, 32, 32);
          CompoundTag t = c.saveWithoutId(new CompoundTag());
          t.putDouble("EmersionStress", 321.75);
          t.putString("MoistureState", "RAIN_AND_LOCAL_WATER");
          var copy = ShoreContent.CREATURES.get(ShoreMorph.MUSSEL).get().create(h.getLevel());
          copy.load(t);
          var saved = copy.saveWithoutId(new CompoundTag());
          h.assertTrue(
              saved.getDouble("EmersionStress") == 321.75
                  && saved.getString("MoistureState").equals("RAIN_AND_LOCAL_WATER"),
              "Legacy stress and moisture label survive round-trip");
          h.assertTrue(
              copy.getUUID().equals(c.getUUID())
                  && copy.ecosystemId.equals(a.id)
                  && copy.hunger == c.hunger
                  && copy.energy == c.energy
                  && copy.happiness == c.happiness,
              "D21 biology/IDs survive environmental migration");
          h.assertTrue(
              !EcosystemData.get(h.getLevel())
                  .save(new CompoundTag(), h.getLevel().registryAccess())
                  .toString()
                  .contains("waterSurface"),
              "Derived environment is rebuilt, not duplicated in save state");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void d22RemoteEnvironmentCannotLoadChunks(GameTestHelper h) {
    var a =
        new EcosystemData.Anchor(
            java.util.UUID.randomUUID(), new BlockPos(-29999984, 64, -29999984));
    var env = a.environment(h.getLevel());
    int cx = Math.floorDiv(a.pos.getX(), 16), cz = Math.floorDiv(a.pos.getZ(), 16);
    h.assertTrue(
        h.getLevel().getChunkSource().getChunkNow(cx, cz) == null, "Remote chunk starts absent");
    for (int n = 0; n < 1000; n++)
      h.assertTrue(
          !env.moisture(a.pos.getX() + .5, a.pos.getY() + .5, a.pos.getZ() + .5).available(),
          "Unknown remote environment is unavailable");
    h.assertTrue(
        h.getLevel().getChunkSource().getChunkNow(cx, cz) == null
            && env.materialized() == 0
            && env.scans() == 0,
        "Real sampler does not create state, load or generate chunks");
    com.taremon.anchorlib.environmentmodule.field.EnvironmentEvents.remove(h.getLevel(), a);
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 160)
  public static void d222HeatmapUsesFullCachedVolume(GameTestHelper h) {
    var a =
        EcosystemData.get(h.getLevel())
            .add(
                h.absolutePos(new BlockPos(32, 40, 32)),
                com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Full-height test anchor accepted");
    a.simulationRate(0);
    var env = a.environment(h.getLevel());
    int[] cursor = {0};
    h.onEachTick(
        () -> cursor[0] = EnvironmentalHeatmap.warm(h.getLevel(), a, cursor[0], "temperature"));
    h.runAfterDelay(
        100,
        () -> {
          var data = EnvironmentalHeatmap.capture(h.getLevel(), a, "temperature");
          int[] layers = new int[21];
          int available = 0;
          for (int i = 0; i < QuantizedVolume.COUNT; i++)
            if (data.available(i)) {
              available++;
              long k = com.taremon.anchorlib.environment.MarineCellGrid.keyAtIndex(i);
              layers[CellKey3D.y(k) + 10]++;
              h.assertTrue(
                  Math.abs(data.value(i) / 255.0 - env.cached(k).temperature().value())
                      <= 1.0 / 255,
                  "Same cached simulation field, presentation-only quantization");
            }
          for (int count : layers) h.assertTrue(count > 0, "Full volume contains all 21 Y layers");
          h.assertTrue(
              available > 6000 && data.full().length == 8435,
              "Compact full volume, no sampleY/player slice");
          h.assertTrue(env.scansThisTick() <= PhysicalModel.DEBUG_SCANS, "Shared debug budget");
          var diag =
              EnvironmentalDiagnostics.values(
                  h.getLevel(), a, a.pos.getX() + .5, a.pos.getY() + .5, a.pos.getZ() + .5);
          h.assertTrue(
              diag.get("maropynma").isJsonNull() && diag.get("parosynfa").isJsonNull(),
              "Reserved remain unavailable");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 1200)
  public static void d22RealDatapackReloadInvalidatesCache(GameTestHelper h) {
    var a = arena(h, true);
    var env = a.environment(h.getLevel());
    BlockPos point = h.absolutePos(new BlockPos(32, 1, 32));
    long key = env.grid().cellAt(point.getX() + .5, point.getY() + .5, point.getZ() + .5);
    java.util.concurrent.atomic.AtomicReference<java.util.concurrent.CompletableFuture<Void>>
        pending = new java.util.concurrent.atomic.AtomicReference<>();
    long[] before = {0};
    h.onEachTick(
        () -> {
          var cell = env.cell(key);
          var future = pending.get();
          if (future != null && future.isDone()) {
            h.assertTrue(
                !future.isCompletedExceptionally(),
                "Real server datapack reload completed successfully");
            if (!cell.moisture().available()) return;
            h.assertTrue(
                env.scans() > before[0],
                "Reload invalidates already materialized environmental sources");
            h.assertTrue(
                a.environment(h.getLevel()) == env && cell.moisture().value() >= .90,
                "Reload reuses the shared cache and rebuilds its water values");
            h.assertTrue(
                com.taremon.anchorlib.environmentmodule.field.SourceIntensities.get(
                        "cold_source",
                        net.minecraft.resources.ResourceLocation.parse("minecraft:blue_ice"),
                        -1)
                    == 1,
                "Datapack intensity resource is loaded independently of tags");
            done(h, a);
          }
        });
    // Let the other fixtures finish before a global server resource reload.
    h.runAfterDelay(
        360,
        () -> {
          h.assertTrue(env.cell(key).moisture().available(), "Cache is warm before reload");
          before[0] = env.scans();
          var server = h.getLevel().getServer();
          pending.set(server.reloadResources(server.getPackRepository().getSelectedIds()));
        });
  }

  @GameTest(template = "empty", timeoutTicks = 1250)
  public static void d222StationaryWaterPauseRemovalAndVerticalFood(GameTestHelper h) {
    var a =
        EcosystemData.get(h.getLevel())
            .add(
                h.absolutePos(new BlockPos(32, 40, 32)),
                com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Isolated elevated anchor");
    a.simulationRate(0);
    var env = a.environment(h.getLevel());
    long upper = CellKey3D.pack(0, 3, 0);
    a.biology.cell(0).phyto = 100;
    a.biology.cell(upper).phyto = 100;
    double[] paused = {0};
    for (int x = -2; x <= 2; x++)
      for (int y = -2; y <= 2; y++)
        for (int z = -2; z <= 2; z++)
          if (Math.abs(x) == 2 || Math.abs(y) == 2 || Math.abs(z) == 2)
            h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.STONE.defaultBlockState(), 2);
    h.onEachTick(
        () -> {
          env.cell(0);
          env.cell(upper);
          a.spatial(h.getLevel()).request(0);
          a.spatial(h.getLevel()).request(upper);
        });
    TerrainFixture.resume(h.getLevel(), a, 2);
    h.runAfterDelay(
        20,
        () -> {
          h.assertTrue(env.cached(0).moisture().value() == 0, "Initially dry cached cell");
          a.simulationRate(0);
          for (int x = -1; x <= 1; x++)
            for (int y = -1; y <= 1; y++)
              for (int z = -1; z <= 1; z++)
                h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
          h.assertTrue(
              env.cell(0).moisture().value() == 0, "Water placement cannot jump the current field");
          TerrainFixture.resumeWhenReady(h, a, 2, () -> {});
        });
    h.runAfterDelay(
        960,
        () -> {
          h.assertTrue(
              env.cached(0).moisture().value() > .90,
              "A water-filled local cell gradually humidifies its existing cached state");
          h.assertTrue(
              env.cached(upper).moisture().value() < .9,
              "Same XZ three cells above stays below the food threshold");
          var low = ShoreContent.CREATURES.get(ShoreMorph.MUSSEL).get().create(h.getLevel());
          var high = ShoreContent.CREATURES.get(ShoreMorph.MUSSEL).get().create(h.getLevel());
          low.ecosystemId = high.ecosystemId = a.id;
          low.setPos(a.pos.getX() + .5, a.pos.getY() + .5, a.pos.getZ() + .5);
          high.setPos(low.getX(), low.getY() + 9, low.getZ());
          h.assertTrue(
              low.marofygna().value() > 0 && high.marofygna().value() == 0,
              "Real creatures query their actual XYZ cell");
          a.simulationRate(0);
          paused[0] = env.cached(0).moisture().value();
          for (int x = -1; x <= 1; x++)
            for (int y = -1; y <= 1; y++)
              for (int z = -1; z <= 1; z++)
                h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        });
    h.runAfterDelay(
        1000,
        () -> {
          h.assertTrue(
              env.cached(0).moisture().value() == paused[0],
              "Source removed during Pause: current field stays frozen");
          TerrainFixture.resumeWhenReady(h, a, 6, () -> {});
        });
    h.runAfterDelay(
        1160,
        () -> {
          h.assertTrue(
              env.cached(0).moisture().value() < paused[0] && env.cached(0).moisture().value() > 0,
              "Resume 3x decays gradually, never snaps to dry");
          h.assertTrue(
              env.scansThisTick() <= PhysicalModel.NORMAL_SCANS,
              "3x shares the same world source budget");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 1650)
  public static void d222WetVerticalThermalCouplingAndRemoval(GameTestHelper h) {
    var a =
        EcosystemData.get(h.getLevel())
            .add(
                h.absolutePos(new BlockPos(32, 40, 32)),
                com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Elevated thermal anchor");
    a.simulationRate(0);
    var env = a.environment(h.getLevel());
    long wet = CellKey3D.pack(0, 1, 0),
        dry = CellKey3D.pack(1, 0, 0),
        far = CellKey3D.pack(0, 8, 0);
    double[] hot = {0};
    for (int x = -1; x <= 1; x++)
      for (int y = 2; y <= 4; y++)
        for (int z = -1; z <= 1; z++)
          h.getLevel().setBlock(a.pos.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
    h.onEachTick(
        () -> {
          env.cell(0);
          env.cell(wet);
          env.cell(dry);
          env.cell(far);
        });
    TerrainFixture.resume(h.getLevel(), a, 2);
    h.runAfterDelay(20, () -> {
      a.simulationRate(0);
      h.getLevel().setBlock(a.pos, Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
      TerrainFixture.resumeWhenReady(h, a, 2, () -> {});
    });
    h.runAfterDelay(
        1200,
        () -> {
          double local = env.cached(0).temperature().value(),
              w = env.cached(wet).temperature().value(),
              d = env.cached(dry).temperature().value();
          h.assertTrue(
              local > .52 && local < .8,
              "Calibrated single magma remains perceptible without local saturation");
          h.assertTrue(
              w > .5 && d > .5, "Vertical wet recipient conducts substantially more than dry air");
          h.assertTrue(
              w < local && Math.abs(env.cached(far).temperature().value() - .5) < .01,
              "Falloff and far sky neutrality");
          hot[0] = local;
          a.simulationRate(0);
          h.getLevel().setBlock(a.pos, Blocks.AIR.defaultBlockState(), 2);
          h.assertTrue(
              env.cell(0).temperature().value() == local,
              "Removal keeps the previous temperature until evolution");
          TerrainFixture.resumeWhenReady(h, a, 2, () -> {});
        });
    h.runAfterDelay(
        1520,
        () -> {
          h.assertTrue(
              env.cached(0).temperature().value() < hot[0]
                  && env.cached(0).temperature().value() > .5,
              "Thermal source removal cools gradually");
          done(h, a);
        });
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void d222ExpandedOverlapAndLegacyConflicts(GameTestHelper h) {
    var data = new EcosystemData();
    BlockPos p = h.absolutePos(new BlockPos(32, 40, 32));
    var a = data.add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(
        data.add(p.offset(61, 0, 0), com.taremon.anchorlib.environment.AnchorGeometry.LEGACY)
                == null
            && data.add(p.offset(62, 0, 0), com.taremon.anchorlib.environment.AnchorGeometry.LEGACY)
                == null,
        "Expansion overlap rejected beyond old diameter 60");
    h.assertTrue(
        data.add(p.offset(0, 62, 0), com.taremon.anchorlib.environment.AnchorGeometry.LEGACY)
            == null,
        "Vertical overlap at 62 rejected");
    var touching =
        data.add(p.offset(0, 63, 0), com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(touching != null, "Half-open volumes touching at 63 have no overlapping blocks");
    data.anchors.remove(touching.id);
    var legacy = new EcosystemData.Anchor(java.util.UUID.randomUUID(), p.offset(61, 0, 0));
    legacy.food = 713;
    legacy.clock.restore(4, 9876);
    data.anchors.put(legacy.id, legacy);
    var saved = data.save(new CompoundTag(), h.getLevel().registryAccess());
    try {
      var loader =
          EcosystemData.class.getDeclaredMethod(
              "load", CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
      loader.setAccessible(true);
      var copy = (EcosystemData) loader.invoke(null, saved, h.getLevel().registryAccess());
      h.assertTrue(
          copy.anchors.size() == 2
              && copy.anchors.get(a.id).geometryConflict
              && copy.anchors.get(legacy.id).geometryConflict,
          "Conflicting legacy anchors retained and reported");
      h.assertTrue(
          copy.anchors.get(legacy.id).food == 713
              && copy.anchors.get(legacy.id).clock.units() == 9876,
          "Food, clock and UUID preserved");
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void d222BinaryVolumeCodecRoundTrip(GameTestHelper h) {
    var q = new QuantizedVolume();
    for (int layer = 0; layer < 21; layer++) q.set(layer * 357, true, layer / 20.0);
    var id = java.util.UUID.randomUUID();
    var p =
        new OverlayNetwork.Snapshot(
            "taremon_shores",
            id,
            h.getLevel().dimension().location().toString(),
            -35,
            80,
            -103,
            "temperature",
            OverlayMetric.Family.CELL_SCALAR,
            73,
            21,
            true,
            ShoreOverlays.CELLS,
            q.full());
    var buffer =
        new net.minecraft.network.RegistryFriendlyByteBuf(
            io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
    try {
      OverlayNetwork.Snapshot.CODEC.encode(buffer, p);
      h.assertTrue(
          buffer.readableBytes() < 70000 && q.full().length == 8435,
          "Scalar body unchanged, with generic shape metadata only on full frames");
      var copy = OverlayNetwork.Snapshot.CODEC.decode(buffer);
      h.assertTrue(
          copy.anchor().equals(id) && copy.y() == 80 && copy.revision() == 73 && copy.full(),
          "Anchor origin XYZ, metric and revision survive codec");
      var restored = QuantizedVolume.full(copy.bytes());
      for (int layer = 0; layer < 21; layer++)
        h.assertTrue(
            restored.available(layer * 357) && restored.value(layer * 357) == q.value(layer * 357),
            "Every vertical layer retained, no slice");
      q.set(20 * 357, false, 0);
      byte[] delta = q.delta(restored);
      h.assertTrue(
          delta.length == 4 && !QuantizedVolume.apply(restored, delta).available(20 * 357),
          "Availability-removal delta updates exact Y cell");
    } finally {
      buffer.release();
    }
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void d223SubstrateTagsAndExactBlocks(GameTestHelper h) {
    var origin = h.absolutePos(new BlockPos(32, 40, 32));
    var a = new EcosystemData.Anchor(java.util.UUID.randomUUID(), origin);
    var c = new ShoreOverlays.Context(h.getLevel(), a);
    var states =
        new net.minecraft.world.level.block.Block[] {
          Blocks.SAND,
          Blocks.MUD,
          Blocks.STONE,
          Blocks.COBBLESTONE,
          Blocks.SPONGE,
          Blocks.CALCITE,
          Blocks.OAK_LOG,
          Blocks.AIR,
          Blocks.WATER,
          Blocks.DIAMOND_BLOCK,
          Blocks.TUBE_CORAL_BLOCK
        };
    for (int i = 0; i < states.length; i++)
      h.getLevel().setBlock(origin.offset(i, 0, 0), states[i].defaultBlockState(), 2);
    var metric =
        (CategoricalMetric<ShoreOverlays.Context>) ShoreOverlays.REGISTRY.metric("substrate");
    var box = new BlockBox(0, 0, 0, states.length, 1, 1);
    var cache = ShoreOverlays.REGISTRY.blockCache(c, metric, box, i -> true);
    int chunks = h.getLevel().getChunkSource().getLoadedChunksCount();
    cache.warm(h.getLevel().getGameTime(), 2048);
    var data = cache.snapshot();
    int[] expected = {1, 2, 4, 12, 80, 36, 68, 0, 0, 0, 124};
    for (int i = 0; i < states.length; i++) {
      h.assertTrue(
          data.mask(i) == expected[i], "Exact physical block mask " + i + ": " + data.mask(i));
      for (var filter : metric.categories())
        h.assertTrue(
            filter.matches(data.mask(i)) == ((expected[i] & filter.bit()) != 0),
            "Each of seven filters includes exactly its trait");
    }
    h.assertTrue(
        cache.reads() == states.length && cache.complete(),
        "One bounded block survey, not cell averages");
    h.assertTrue(
        chunks == h.getLevel().getChunkSource().getLoadedChunksCount(),
        "Overlay never loads a chunk");
    long reads = cache.reads();
    cache.warm(h.getLevel().getGameTime() + 1, 2048);
    h.assertTrue(cache.reads() == reads, "Idle overlay never rescans the volume");
    ShoreOverlays.REGISTRY.removeContext(c);
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 30)
  public static void d223SubstrateCommandInvalidationAndSparseDelta(GameTestHelper h) {
    var origin = h.absolutePos(new BlockPos(32, 40, 32));
    var a = new EcosystemData.Anchor(java.util.UUID.randomUUID(), origin);
    var c = new ShoreOverlays.Context(h.getLevel(), a);
    h.getLevel().setBlock(origin, Blocks.SAND.defaultBlockState(), 2);
    var metric =
        (CategoricalMetric<ShoreOverlays.Context>) ShoreOverlays.REGISTRY.metric("substrate");
    var cache =
        ShoreOverlays.REGISTRY.blockCache(c, metric, new BlockBox(0, 0, 0, 2, 1, 1), i -> true);
    cache.warm(h.getLevel().getGameTime(), 2048);
    var before = cache.snapshot();
    long reads = cache.reads();
    h.getLevel().setBlock(origin, Blocks.MUD.defaultBlockState(), 2);
    h.assertTrue(
        cache.pending() == 1, "Actual ServerLevel hook invalidates the exact cached block");
    cache.warm(h.getLevel().getGameTime() + 1, 1);
    var after = cache.snapshot();
    byte[] delta = after.delta(before);
    h.assertTrue(
        delta.length == 4 && BlockBuffer.apply(before, delta).mask(0) == 2,
        "One compact block replacement delta");
    h.assertTrue(cache.reads() == reads + 1, "No global rescan after block edit");
    h.getLevel().setBlock(origin, Blocks.AIR.defaultBlockState(), 2);
    cache.warm(h.getLevel().getGameTime() + 2, 1);
    h.assertTrue(cache.snapshot().mask(0) == 0, "Air deletes the old highlight");
    ShoreOverlays.REGISTRY.removeContext(c);
    h.succeed();
  }
}

