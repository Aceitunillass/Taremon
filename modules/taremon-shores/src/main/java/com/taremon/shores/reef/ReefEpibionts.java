package com.taremon.shores.reef;

import com.taremon.shores.entity.PorousBody;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.ColonialHost;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.*;
import java.util.*;

/** Surface competition uses the actual native reef branches and existing attachment relation. */
public final class ReefEpibionts {
  private ReefEpibionts() {}

  public static boolean seek(PorousBody sponge, ServerLevel l, EcosystemData.Anchor a) {
    return seek(sponge, l, a, 20);
  }

  public static boolean seek(PorousBody sponge, ServerLevel l, EcosystemData.Anchor a, int dt) {
    int checked = 0;
    for (var reef :
        l.getEntities(
            sponge,
            sponge.getBoundingBox().inflate(2),
            com.taremon.shores.biology.SkinColonies::valid)) {
      if (checked++ >= 8) break;
      if (!com.taremon.shores.biology.SkinColonies.valid(reef)) continue;
      var skin = (ColonialHost) reef;
      for (var socket : skin.colonySockets()) {
        if (com.taremon.shores.biology.SkinColonies.occupied(l, reef, socket.id(), sponge))
          continue;
        var at =
            ColonialHost.toWorld(skin.colonyLocalPoint(socket), reef.position(), reef.getYRot());
        if (!l.hasChunkAt(net.minecraft.core.BlockPos.containing(at))
            || !l.getFluidState(net.minecraft.core.BlockPos.containing(at))
                .is(net.minecraft.tags.FluidTags.WATER)) continue;
        if (sponge.position().distanceToSqr(at) > .04) {
          var movement = at.subtract(sponge.position()).normalize().scale(.018);
          var flow =
              com.taremon.anchorlib.biology.environment.FlowLocomotion.sample(
                  sponge,
                  a.environment(l),
                  com.taremon.anchorlib.biology.locomotion.LocomotionMode.AQUATIC);
          var response =
              com.taremon.anchorlib.biology.environment.FlowResponse.evaluate(
                  com.taremon.shores.biology.CurrentDrift.traits(true),
                  movement.x,
                  movement.y,
                  movement.z,
                  flow);
          sponge.setDeltaMovement(
              movement
                  .scale(response.speed())
                  .add(response.driftX(), response.driftY(), response.driftZ()));
          double paid = Math.min(sponge.cycle.metabolism.reserve, .0002 * dt);
          sponge.cycle.metabolism.reserve -= paid;
          a.biology
              .cell(
                  a.grid(l.dimension().location().toString())
                      .cellAt(sponge.getX(), sponge.getY(), sponge.getZ()))
              .add(com.taremon.shores.biology.CellResources.Resource.ABIOTIC, paid);
          return true;
        }
        sponge.cycle.host = reef.getUUID();
        sponge.cycle.reefSocket = socket.id();
        sponge.cycle.mode = PorousFilterFeeding.Mode.HOSTED;
        com.taremon.shores.biology.SkinColonies.followSponge(sponge);
        sponge.syncLifeMode();
        sponge.cycleRecord(
            "REEF_SURFACE_SETTLEMENT host=" + reef.getUUID() + " socket=" + socket.id());
        return true;
      }
    }
    return false;
  }
}
