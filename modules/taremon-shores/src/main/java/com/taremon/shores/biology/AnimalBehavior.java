package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.anchorlib.ai.TargetKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import java.util.function.Consumer;

public final class AnimalBehavior {
  public static GoalExecution.Status pulse(
      Entity body,
      BiologicalOrganism animal,
      Vec3 destination,
      double reach,
      Runnable motor,
      Consumer<String> recover) {
    // A missing waypoint means the motor has not found an approach, not that contact
    // has already happened. Keep the shared progress watchdog alive for entity goals.
    Entity targetEntity = null;
    var targetKey = animal.decisionState().commitment.target();
    if (targetKey instanceof TargetKey.EntityTarget target
        && body.level() instanceof ServerLevel level) targetEntity = level.getEntity(target.id());
    double distance = destination == null ? 0 : body.position().distanceTo(destination);
    if (destination == null && targetEntity != null) {
      var a = body.getBoundingBox();
      var b = targetEntity.getBoundingBox();
      double dx = Math.max(0, Math.max(a.minX - b.maxX, b.minX - a.maxX)),
          dy = Math.max(0, Math.max(a.minY - b.maxY, b.minY - a.maxY)),
          dz = Math.max(0, Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ));
      distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
    final Entity observedTarget = targetEntity;
    return animal
        .decisionState()
        .brain
        .pulse(
            animal.ecologicalId(),
            (long) animal.ecologicalTime(),
            Math.max(0, distance - reach),
            () -> {
              if (!body.isAlive()) return "BODY_LOST";
              var key = animal.decisionState().commitment.target();
              if (key instanceof TargetKey.EntityTarget && body.level() instanceof ServerLevel
                  && (observedTarget == null || !observedTarget.isAlive())) return "TARGET_LOST";
              if (destination != null
                  && !body.level().hasChunkAt(net.minecraft.core.BlockPos.containing(destination)))
                return "DESTINATION_UNLOADED";
              return "READY";
            },
            motor,
            animal::biologicalActionComplete,
            recover);
  }

  private AnimalBehavior() {}
}
