package com.taremon.shores.test;

import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.ArticulatedBody;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_shores")
@PrefixGameTestTemplate(false)
public final class ChonkyFamilyGameTests {
  private static EcosystemData.Anchor arena(GameTestHelper h) {
    var p = h.absolutePos(new BlockPos(32, 20, 32));
    for (int x = -8; x <= 8; x++)
      for (int z = -8; z <= 8; z++)
        for (int y = -1; y <= 2; y++)
          h.getLevel()
              .setBlock(
                  p.offset(x, y, z),
                  (y == -1 ? Blocks.STONE : Blocks.WATER).defaultBlockState(),
                  2);
    var a =
        EcosystemData.get(h.getLevel())
            .add(p, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    h.assertTrue(a != null, "Independent marine family arena");
    TerrainFixture.resume(h.getLevel(), a, 2);
    a.spatial(h.getLevel()).request(0);
    a.biology.cell(0).detritus = 1000;
    return a;
  }

  private static ArticulatedBody create(
      GameTestHelper h, EcosystemData.Anchor a, ShoreMorph morph) {
    var c = ShoreContent.CREATURES.get(morph).get().create(h.getLevel());
    c.ecosystemId = a.id;
    c.genetics.set(Genome17.baseline());
    c.setPos(a.pos.getX() + .5, a.pos.getY() + .3, a.pos.getZ() + .5);
    c.hunger = 100;
    c.energy = 1000;
    h.getLevel().addFreshEntity(c);
    EcosystemData.get(h.getLevel()).register(c);
    return c;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var c : List.copyOf(EcosystemData.get(h.getLevel()).loaded.values()))
      if (a.id.equals(c.ecosystemId)) c.discard();
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void juvenileFollowsMotherWithoutAdultTerritorialActions(GameTestHelper h) {
    var a = arena(h);
    var mother = create(h, a, ShoreMorph.CHONKY_SHRIMP);
    var baby = create(h, a, ShoreMorph.CHONKY_SHRIMP);
    baby.born(Genome17.baseline(), mother.getUUID(), .5);
    baby.hunger = 100;
    baby.energy = 1000;
    baby.setHealth(baby.getMaxHealth());
    baby.setPos(mother.getX() + 6, mother.getY(), mother.getZ());
    h.assertTrue(
        ChonkyFamily.decide(baby, a, 0) && baby.state().equals("BABY_FOLLOW"),
        "Healthy Mini Chonky selects follow outside its independent radius: " + baby.state());
    h.assertTrue(
        baby.territory.strength == 0 && !baby.lifeHistory.reproductive(0, 1, 1, 0, true),
        "Baby has neither adult territory nor reproductive eligibility");
    var loaded = ShoreContent.CREATURES.get(ShoreMorph.CHONKY_SHRIMP).get().create(h.getLevel());
    loaded.load(baby.saveWithoutId(new CompoundTag()));
    h.assertTrue(
        loaded.motherId.equals(mother.getUUID())
            && loaded.lifeHistory.stage() == AnimalLifeHistory.AgeStage.BABY
            && loaded.territory.owner.equals(loaded.getUUID()),
        "Mother identity, stage and correct territory owner survive actual NBT");
    loaded.discard();
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void parentalSizeDoesNotCreateFearButRealHarmStillDoes(GameTestHelper h) {
    var a = arena(h);
    var mother = create(h, a, ShoreMorph.CHONKY_SHRIMP);
    var baby = create(h, a, ShoreMorph.CHONKY_SHRIMP);
    baby.born(Genome17.baseline(), mother.getUUID(), .5);
    baby.setYRot(0); baby.yHeadRot = 0;
    mother.setPos(baby.position().add(0, 0, 1));
    h.assertTrue(com.taremon.shores.biology.PsychologyAwareness.visible(baby, mother), "Parent within actual perception");
    var calm = com.taremon.shores.biology.PsychologyAwareness.observe(baby, baby, List.of(mother));
    h.assertTrue(calm.fear() == 0, "A larger parent alone does not cause flight");
    com.taremon.shores.biology.PsychologyAwareness.attacked(baby, mother);
    var learned = com.taremon.shores.biology.PsychologyAwareness.observe(baby, baby, List.of(mother));
    h.assertTrue(learned.fear() > .08, "Parental identity never erases learned danger");
    done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 20)
  public static void motherInterceptsActualBroodAttackerAndPaysProtectiveCost(GameTestHelper h) {
    var a = arena(h);
    var mother = create(h, a, ShoreMorph.CHONKY_SHRIMP);
    var sex = new CompoundTag();
    sex.putString("Sex", "FEMALE");
    mother.lifeHistory.load(sex);
    mother.reproduction.brood = UUID.randomUUID();
    var baby = create(h, a, ShoreMorph.CHONKY_SHRIMP);
    baby.born(Genome17.baseline(), mother.getUUID(), .5);
    baby.setPos(mother.getX() + .4, mother.getY(), mother.getZ());
    var intruder = create(h, a, ShoreMorph.MUREX);
    intruder.setPos(mother.getX() + .6, mother.getY(), mother.getZ());
    baby.hurt(baby.damageSources().mobAttack(intruder), .1f);
    int energy = mother.energy;
    float health = intruder.getHealth();
    h.assertTrue(
        ChonkyFamily.decide(mother, a, 0) && mother.state().equals("MATERNAL_DEFEND"),
        "Real recent child damage triggers normalized maternal defense");
    h.assertTrue(
        mother.energy < energy && intruder.getHealth() < health && mother.territory.broodRisk > .9,
        "Physical protective attack and shove pay energy; brood vulnerability feeds owned territory");
    done(h, a);
  }
}
