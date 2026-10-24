package com.taremon.shores.mixin;

import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.shores.biology.CompoundCollisionBody;
import com.taremon.shores.entity.CarcassEntity;
import com.taremon.shores.entity.ShellEntity;
import java.util.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keep vanilla local broad-phase queries; use actual modules for biological narrow-phase contact.
 */
@Mixin(EntityGetter.class)
public interface BiologicalCollisionMixin {
  @Inject(method = "getEntityCollisions", at = @At("HEAD"), cancellable = true)
  default void taremon$rigidOrganismParts(
      Entity mover, AABB area, CallbackInfoReturnable<List<VoxelShape>> result) {
    if (!(mover instanceof BiologicalOrganism
        || mover instanceof ShellEntity
        || mover instanceof CarcassEntity)) return;
    if (area.getSize() < 1e-7) {
      result.setReturnValue(List.of());
      return;
    }
    var found =
        ((EntityGetter) this)
            .getEntities(
                mover, area.inflate(1e-7), EntitySelector.NO_SPECTATORS.and(mover::canCollideWith));
    if (found.isEmpty()) {
      result.setReturnValue(List.of());
      return;
    }
    var query = area.inflate(1e-7);
    var shapes = new ArrayList<VoxelShape>(found.size());
    for (var other : found) {
      if (other instanceof CompoundCollisionBody body) {
        for (var part : body.rigidCollisionBoxes())
          if (part.intersects(query)) shapes.add(Shapes.create(part));
      } else shapes.add(Shapes.create(other.getBoundingBox()));
    }
    result.setReturnValue(shapes);
  }
}
