package com.taremon.shores.test;

import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.GullBrood;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import java.util.UUID;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("taremon_visual077_qa")
@PrefixGameTestTemplate(false)
public final class VisualMotion077GameTests {
  @GameTest(template = "empty", timeoutTicks = 100)
  public static void allRestingShellBearersSinkWithoutPropulsionAndKeepTheirShell(
      GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    a.clock.rate(2);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    int tested = 0;
    for (var morph :
        new ShoreMorph[] {
          ShoreMorph.CLAM,
          ShoreMorph.MUSSEL,
          ShoreMorph.OYSTER,
          ShoreMorph.URCHIN,
          ShoreMorph.RAZOR_LIMPET,
          ShoreMorph.MUREX,
          ShoreMorph.TURBAN_SNAIL,
          ShoreMorph.HERMIT_CRAB
        }) {
      var animal = ShoreContent.CREATURES.get(morph).get().create(h.getLevel());
      animal.ecosystemId = a.id;
      animal.setPos(a.pos.getX() + .5, a.pos.getY() + 2.3, a.pos.getZ() + .5);
      h.getLevel().addFreshEntity(animal);
      var shell = ShoreContent.SHELL.get().create(h.getLevel());
      shell.kind(morph.shell.isEmpty() ? "mollusk_shell" : morph.shell);
      shell.step(shell.total());
      h.getLevel().addFreshEntity(shell);
      shell.attach(animal);
      h.assertTrue(animal.shellId != null, "Actual carried shell " + morph);
      animal.setState("REST", "rest", "QA passive physics");
      animal.setDeltaMovement(0, .1, 0);
      double start = animal.getY();
      int energy = animal.energy;
      for (int n = 0; n < 10; n++) animal.travel(net.minecraft.world.phys.Vec3.ZERO);
      h.assertTrue(
          animal.getY() < start - .05,
          "Resting shelled animal sinks instead of hovering "
              + morph
              + " delta="
              + (animal.getY() - start));
      h.assertTrue(
          animal.energy == energy, "Passive sinking pays no active movement energy " + morph);
      h.assertTrue(
          animal.shellId.equals(shell.getUUID()),
          "Carried shell identity survives sinking " + morph);
      shell.discard();
      animal.discard();
      tested++;
    }
    System.out.println(
        "SURFACE077_R2 resting_shell_bearers=" + tested + " sinking=passed energy=conserved");
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void nativeShellFallsPastAdjacentLedgeAndPreservesMissingOwner(GameTestHelper h)
      throws Exception {
    var a = Movement019GameTests.arena(h);
    var shell = ShoreContent.SHELL.get().create(h.getLevel());
    var anchor = ShellEntity.class.getDeclaredField("ecosystemId");
    anchor.setAccessible(true);
    anchor.set(shell, a.id);
    var owner = ShellEntity.class.getDeclaredField("owner");
    owner.setAccessible(true);
    var missing = UUID.randomUUID();
    owner.set(shell, missing);
    shell.kind("clam_shell");
    shell.step(shell.total());
    var ledge = a.pos.offset(1, 2, 0);
    h.getLevel()
        .setBlockAndUpdate(ledge, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
    shell.setPos(a.pos.getX() + .5, a.pos.getY() + 3.1, a.pos.getZ() + .5);
    double start = shell.getY();
    h.assertTrue(
        shell.getBoundingBox().maxX < ledge.getX(), "Native shell does not touch adjacent ledge");
    a.clock.rate(2);
    for (int i = 1; i <= 20; i++) {
      a.clock.advance(h.getLevel().getGameTime() + i, true);
      shell.tick();
    }
    h.assertTrue(
        shell.getY() < a.pos.getY() + 2.5 && shell.getY() < start,
        "Missing owner cannot suspend shell on oversized collision box");
    h.assertTrue(
        missing.equals(owner.get(shell)), "Unloaded owner's persistent identity is retained");
    h.getLevel()
        .setBlockAndUpdate(ledge, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
    shell.discard();
    System.out.println(
        "SURFACE077_R2 shell_native_support=passed missing_owner_fall=passed identity=retained");
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void emptyShellObeysPauseAndMovesOnEveryHalfSpeedTick(GameTestHelper h)
      throws Exception {
    var a = Movement019GameTests.arena(h);
    var shell = ShoreContent.SHELL.get().create(h.getLevel());
    var field = ShellEntity.class.getDeclaredField("ecosystemId");
    field.setAccessible(true);
    field.set(shell, a.id);
    shell.setPos(a.pos.getX() + .5, a.pos.getY() + 2.5, a.pos.getZ() + .5);
    double start = shell.getY();
    shell.tick();
    h.assertTrue(shell.getY() == start, "Paused Anchor holds free shell");
    a.clock.rate(1);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    shell.tick();
    double first = shell.getY();
    a.clock.advance(h.getLevel().getGameTime() + 2, true);
    shell.tick();
    h.assertTrue(
        first < start && shell.getY() < first,
        "Half-speed physical motion never waits for an integer age tick");
    h.assertTrue(
        Math.abs(first - start + .01) < 1e-6,
        "Existing one-times gravity integrated at half simulation speed");
    shell.discard();
    System.out.println("VISUAL077_SHELL pause=held half_speed=continuous");
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void carcassFallsContinuouslyAtHalfSpeedAndStopsOnPause(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var e = ShoreContent.CARCASS.get().create(h.getLevel());
    e.initialize(a.id, UUID.randomUUID(), ShoreMorph.CHONKY_SHRIMP, 1);
    e.setPos(a.pos.getX() + .5, a.pos.getY() + 2.5, a.pos.getZ() + .5);
    double start = e.getY();
    a.clock.rate(1);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    e.tick();
    double first = e.getY();
    a.clock.advance(h.getLevel().getGameTime() + 2, true);
    e.tick();
    double second = e.getY();
    h.assertTrue(
        first < start && second < first,
        "Remains do not alternate motion with integer decay ticks");
    a.clock.rate(0);
    e.tick();
    h.assertTrue(e.getY() == second, "Paused remains stay still");
    e.discard();
    System.out.println("VISUAL077_CARCASS half_speed=continuous pause=held");
    Movement019GameTests.done(h, a);
  }

  @GameTest(template = "empty", timeoutTicks = 80)
  public static void unsupportedNestFallsAtHalfSpeedWithoutIncubatingExtraEggs(GameTestHelper h) {
    var a = Movement019GameTests.arena(h);
    var e = ShoreContent.GULL_NEST.get().create(h.getLevel());
    e.initialize(
        a,
        new GullBrood(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            Genome17.baseline(),
            Genome17.baseline(),
            1,
            1));
    e.setPos(a.pos.getX() + .5, a.pos.getY() + 2.5, a.pos.getZ() + .5);
    e.tickCount = 1;
    a.clock.rate(1);
    a.clock.advance(h.getLevel().getGameTime() + 1, true);
    double start = e.getY();
    e.tick();
    double first = e.getY();
    a.clock.advance(h.getLevel().getGameTime() + 2, true);
    e.tick();
    h.assertTrue(first < start && e.getY() < first, "Nest physics runs at fractional speed");
    h.assertTrue(
        e.brood.hatched == 0 && e.brood.incubation == 0,
        "Falling without care cannot create or incubate chicks");
    e.discard();
    System.out.println("VISUAL077_NEST half_speed=continuous eggs=conserved");
    Movement019GameTests.done(h, a);
  }
}
