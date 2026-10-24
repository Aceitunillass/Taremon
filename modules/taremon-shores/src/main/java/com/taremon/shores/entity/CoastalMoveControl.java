package com.taremon.shores.entity;

import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class CoastalMoveControl extends MoveControl {
  private final ArticulatedBody creature;

  CoastalMoveControl(ArticulatedBody c) {
    super(c);
    creature = c;
  }

  void cancel() {
    creature.resetCurrentDrift();
    operation = Operation.WAIT;
    creature.setSpeed(0);
    creature.xxa = creature.yya = creature.zza = 0;
    var v = creature.getDeltaMovement();
    creature.setDeltaMovement(
        0, creature.isInWater() && creature.fullSwimmer() ? 0 : Math.min(0, v.y), 0);
  }

  @Override
  public void tick() {
    creature.xxa = 0;
    if (creature.propulsionBlocked()) {
      operation = Operation.WAIT;
      creature.setSpeed(0);
      creature.xxa = 0;
      creature.yya = 0;
      creature.zza = 0;
      return;
    }
    if (!creature.isInWater()) {
      boolean approaching = operation == Operation.MOVE_TO;
      super.tick();
      creature.setSpeed(
          creature.getSpeed()
              * (float)
                  (creature.simulationSpeed()
                      * com.taremon.shores.biology.EmersionLocomotion.speed(
                          creature.morph(), false)));
      if (approaching && creature.steeringTurnConstrained())
        projectToward(wantedX - creature.getX(), wantedZ - creature.getZ());
      return;
    }
    if (operation == Operation.MOVE_TO
        && com.taremon.shores.ecology.PursuitRules.canSteer(
            creature.getNavigation().isDone(), creature.directPursuitActive())) {
      double dx = wantedX - creature.getX(),
          dy = wantedY - creature.getY(),
          dz = wantedZ - creature.getZ(),
          distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (distance < .03) {
        cancel();
        return;
      }
      if (creature.horizontalCollision) {
        var step = new Vec3(dx, dy, dz).normalize().scale(Math.min(.25, distance));
        boolean bodyBlocked =
            com.taremon.shores.biology.OrganismObstacles.nearby(
                    creature, creature.getBoundingBox().expandTowards(step).inflate(.02))
                .stream()
                .anyMatch(
                    b ->
                        com.taremon.shores.biology.OrganismObstacles.hits(
                            creature.getBoundingBox(), step, b));
        if (bodyBlocked
            && creature.rerouteObstruction(new Vec3(wantedX, wantedY, wantedZ), speedModifier)) {
          operation = Operation.WAIT;
          return;
        }
      }
      var anchor = creature.anchor();
      var env =
          anchor == null || !(creature.level() instanceof net.minecraft.server.level.ServerLevel l)
              ? null
              : anchor.environment(l);
      Vec3 toward =
          com.taremon.anchorlib.biology.environment.FlowLocomotion.route(
              creature,
              com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
                  creature, env, creature.currentLocomotionMode()),
              new Vec3(dx, dy, dz));
      dx = toward.x;
      dy = toward.y;
      dz = toward.z;
      float yaw = (float) (Mth.atan2(dz, dx) * 180 / Math.PI) - 90;
      float requestedYaw = rotlerp(creature.getYRot(), yaw, 35);
      creature.setYRot(requestedYaw);
      boolean constrained = Math.abs(Mth.wrapDegrees(creature.getYRot() - requestedYaw)) > .01;
      creature.yBodyRot = creature.getYRot();
      var flow =
          com.taremon.anchorlib.biology.environment.FlowLocomotion.effect(
              creature, creature, env, toward);
      double stroke =
          creature.state().equals("SHELL_FLEE")
              ? com.taremon.shores.ecology.BivalveBehavior.propulsion(creature.stateAge())
              : 1;
      creature.setSpeed(
          (float)
              (speedModifier
                  * stroke
                  * (creature.currentDriftEnabled() ? 1 : flow.speed())
                  * creature.simulationSpeed()
                  * creature.getAttributeValue(Attributes.MOVEMENT_SPEED)));
      if (Math.hypot(dx, dz) < 1e-9) creature.zza = 0;
      else if (constrained) projectToward(dx, dz);
      if (!creature.currentDriftEnabled()
          && (flow.driftX() != 0 || flow.driftY() != 0 || flow.driftZ() != 0))
        creature.setDeltaMovement(
            creature
                .getDeltaMovement()
                .add(
                    flow.driftX() * creature.simulationSpeed(),
                    flow.driftY() * creature.simulationSpeed(),
                    flow.driftZ() * creature.simulationSpeed()));
      if (creature.shoreExitAssist() && creature.horizontalCollision) {
        Vec3 m = creature.getDeltaMovement();
        creature.setDeltaMovement(m.x, Math.max(m.y, .14), m.z);
      } else if (Math.abs(dy) > .05 && (creature.fullSwimmer() || creature.shortSwimmer())) {
        double accel = creature.verticalSwimAcceleration() * stroke * creature.simulationSpeed();
        creature.setDeltaMovement(creature.getDeltaMovement().add(0, accel * dy / distance, 0));
      } else if (creature.climbAssist()) {
        Vec3 m = creature.getDeltaMovement();
        creature.setDeltaMovement(m.x, Math.max(m.y, .08), m.z);
      }
    } else creature.setSpeed(0);
  }

  /** Preserve propulsion toward the route when the body cannot safely rotate in place. */
  private void projectToward(double dx, double dz) {
    double horizontal = Math.hypot(dx, dz);
    if (horizontal < 1e-9) { creature.xxa = creature.zza = 0; return; }
    double angle = Math.toRadians(creature.getYRot());
    creature.xxa = (float)((dx * Math.cos(angle) + dz * Math.sin(angle)) / horizontal * creature.getSpeed());
    creature.zza = (float)((dz * Math.cos(angle) - dx * Math.sin(angle)) / horizontal * creature.getSpeed());
  }
}
