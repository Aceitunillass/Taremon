package com.taremon.shores.fauna;

import com.taremon.shores.ecology.*;
import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.attachment.AttachmentState;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import java.util.*;

public final class TailAnchoringBody extends MetabolicBody {
  private net.minecraft.world.entity.Entity juvenilePrey;

  public TailAnchoringBody(EntityType<? extends MetabolicBody> t, Level l) {
    super(t, l, FaunaMorph.SEAHORSE);
  }

  @Override
  protected void senseBody(EcosystemData.Anchor a) {
    juvenilePrey =
        sensed.stream()
            .filter(com.taremon.shores.biology.PlanktonPrey::matches)
            .filter(e -> e.isAlive() && e != this)
            .min(Comparator.comparingDouble(this::distanceToSqr))
            .orElse(null);
    if (attachment.mode() == AttachmentState.Mode.SUBSTRATE) {
      var p = BlockPos.of(attachment.substrate());
      if (!level().hasChunkAt(p)
          || level().getBlockState(p).getCollisionShape(level(), p).isEmpty()) {
        attachment.detach();
        visual("tail_release");
      }
    }
  }

  @Override
  protected List<NormalizedUtility.Candidate> bodyCandidates(EcosystemData.Anchor a) {
    return List.of(
        candidate(
            "HUNT",
            juvenilePrey == null ? "" : juvenilePrey.getUUID().toString(),
            Genome17.Primary.RESOURCE,
            .8,
            hunger,
            .025,
            .01,
            juvenilePrey == null ? 1 : unit(distanceTo(juvenilePrey) / 8.),
            .05,
            juvenilePrey != null && isInWater(),
            "visible opalescent juvenile tissue required"),
        candidate(
            "SUCTION_FEED",
            "ZOOPLANKTON",
            Genome17.Primary.RESOURCE,
            1,
            hunger,
            .015,
            .01,
            0,
            .03,
            cell != null && cell.zoo > 0 && isInWater(),
            "real local zooplankton and water required"),
        candidate(
            "ANCHOR_TAIL",
            "",
            Genome17.Primary.ENERGY,
            .85,
            1 - energy,
            .01,
            0,
            0,
            0,
            structure > .6 && !supports.isEmpty(),
            "loaded complex support required"),
        candidate(
                "AMBUSH",
                "ZOOPLANKTON",
                Genome17.Primary.RESOURCE,
                .55,
                .45,
                .005,
                0,
                0,
                0,
                attachment.mode() == AttachmentState.Mode.SUBSTRATE
                    && hunger < .6
                    && cell != null
                    && cell.zoo > 0,
                "attached tail and prey stock required")
            .ambient(true),
        candidate(
                "HOVER",
                "",
                Genome17.Primary.ENERGY,
                .35,
                .35,
                .005,
                0,
                0,
                0,
                isInWater() && hunger < .65,
                "water and nonurgent hunger required")
            .ambient(true));
  }

  @Override
  protected boolean executeBody(EcosystemData.Anchor a, double dt) {
    switch (action) {
      case "HUNT" -> {
        if (juvenilePrey == null
            || !juvenilePrey.isAlive()
            || !com.taremon.shores.biology.PlanktonPrey.matches(juvenilePrey)
            || !hasLineOfSight(juvenilePrey)) return false;
        if (!getBoundingBox().inflate(.25).intersects(juvenilePrey.getBoundingBox())) {
          destination = juvenilePrey.getBoundingBox().getCenter();
          visual("swim");
          return true;
        }
        destination = null;
        handling += dt;
        if (handling < 40) {
          visual("hover");
          return true;
        }
        handling -= 40;
        visual("suction_feed");
        return juvenilePrey.hurt(damageSources().mobAttack(this), .3f);
      }
      case "ANCHOR_TAIL" -> {
        var support =
            supports.stream()
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(position())))
                .orElse(null);
        if (support == null || structure < .6) return false;
        if (support.distanceToSqr(position()) > 1) {
          destination = support;
          visual("swim");
          return true;
        }
        var pos = BlockPos.containing(support.x, support.y - .05, support.z);
        if (!level().hasChunkAt(pos)
            || level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty()) return false;
        attachment.substrate(pos.asLong());
        destination = null;
        visual("tail_anchor");
        energy = unit(energy + dt * .0007);
        return true;
      }
      case "AMBUSH", "HOVER" -> {
        destination = null;
        if (attachment.mode() == AttachmentState.Mode.SUBSTRATE) {
          var p = BlockPos.of(attachment.substrate());
          if (!level().hasChunkAt(p)
              || level().getBlockState(p).getCollisionShape(level(), p).isEmpty()) {
            attachment.detach();
            visual("tail_release");
            return false;
          }
        }
        visual("hover");
        energy = unit(energy + dt * .0004);
        return true;
      }
      case "SUCTION_FEED" -> {
        if (cell == null || cell.zoo <= 0 || !isInWater()) return false;
        destination = null;
        handling += dt;
        if (handling < 40) {
          visual("hover");
          return true;
        }
        double paid = feedLocal(a, Math.min(.25, dt * .003));
        energy = unit(energy - dt * .0001);
        visual(paid > 0 ? "suction_feed" : "hover");
        return paid > 0;
      }
      default -> {
        return false;
      }
    }
  }
}
