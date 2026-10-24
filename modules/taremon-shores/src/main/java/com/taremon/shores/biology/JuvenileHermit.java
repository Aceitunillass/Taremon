package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Local bounded shell inspection. Each visible step is interruptible and survives reload. */
public final class JuvenileHermit {
  private JuvenileHermit() {}

  public static boolean decide(ArticulatedBody c) {
    if (c.morph() != ShoreMorph.HERMIT_CRAB
        || c.lifeHistory.stage() != AnimalLifeHistory.AgeStage.BABY
        || c.shell() != null) return false;
    var work = c.shellInspection;
    var level = (ServerLevel) c.level();
    ShellEntity shell =
        work.candidate == null
            ? null
            : level.getEntity(work.candidate) instanceof ShellEntity s ? s : null;
    if (shell == null
        || shell.owner != null
        || shell.spongeId != null
        || !shell.protectsHermit(c)) {
      work.reject(c.age);
      return false;
    }
    var cavity = com.taremon.shores.ecology.JuvenileShellCavity.cavity(shell.kind());
    if (cavity.isEmpty()) {
      work.reject(c.age);
      return false;
    }
    var fit = cavity.get();
    double yaw = Math.toRadians(-shell.getYRot());
    Vec3 inside =
        new Vec3(
            fit.x() * Math.cos(yaw) - fit.z() * Math.sin(yaw),
            fit.y(),
            fit.x() * Math.sin(yaw) + fit.z() * Math.cos(yaw));
    Vec3 entry =
        new Vec3(
            fit.entryX() * Math.cos(yaw) - fit.entryZ() * Math.sin(yaw),
            0,
            fit.entryX() * Math.sin(yaw) + fit.entryZ() * Math.cos(yaw));
    var phase = work.phase;
    Vec3 target = shell.position().add(inside);
    double radius =
        phase == ShellInspection.Phase.CIRCLE
            ? .35
            : phase == ShellInspection.Phase.EXIT
                ? .3
                : phase == ShellInspection.Phase.PARTIAL_ENTRY
                    ? .12
                    : phase == ShellInspection.Phase.ENTER ? 0 : .3;
    if (radius > 0) {
      if (phase == ShellInspection.Phase.CIRCLE) {
        double angle = Math.PI * .5 * Math.min(4, (c.age - work.started) / 80);
        target = target.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
      } else target = target.add(entry.scale(radius));
    }
    if (c.position().distanceToSqr(target) > .012) {
      c.inspectionMove(target);
      c.setState(
          "SHELL_" + phase,
          "inspect_shell",
          "Juvenile physically " + phase + "; no ownership before complete entry");
      return true;
    }
    c.reproductiveStop();
    c.setState(
        "SHELL_" + phase, "inspect_shell", "Inspect real cavity/coverage with a juvenile abdomen");
    if (c.age - work.started < (phase == ShellInspection.Phase.CIRCLE ? 320 : 40)) return true;
    if (phase == ShellInspection.Phase.EVALUATE) {
      if (!shell.protectsHermit(c)) {
        work.reject(c.age);
        return false;
      }
      c.energy = Math.max(0, c.energy - 8);
    }
    if (phase == ShellInspection.Phase.ENTER) {
      shell.attach(c);
      if (shell.getUUID().equals(c.shellId)) {
        c.log("JUVENILE_SHELL_OCCUPIED after complete physical entry " + shell.getUUID());
        work.candidate = null;
      } else work.reject(c.age);
      return true;
    }
    work.advance(c.age);
    return true;
  }
}
