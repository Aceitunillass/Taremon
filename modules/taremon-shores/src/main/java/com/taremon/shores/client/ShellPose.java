package com.taremon.shores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.taremon.shores.entity.ArticulatedBody;
import com.taremon.shores.ecology.ShoreMorph;
import com.taremon.shores.entity.ShellEntity;

/** Shared shell/body pivot: the narrow mussel tip stays on the substrate while anchoring. */
final class ShellPose {
  static void upright(ArticulatedBody e, PoseStack p, float partial) {
    if (e.morph() != ShoreMorph.MUSSEL) return;
    float angle = e.uprightAngle(partial), fraction = angle / 90f;
    p.translate(0, -.25 * fraction, -9f / 16f * fraction);
    p.translate(0, .25, 9f / 16f);
    p.mulPose(Axis.XP.rotationDegrees(angle));
    p.translate(0, -.25, -9f / 16f);
  }

  static void carried(ArticulatedBody e, ShellEntity shell, PoseStack p) {
    if (e.morph() == ShoreMorph.HERMIT_CRAB) {
      if (e.babyVisual()) {
        p.translate(1f / 256, 1f / 256, 1f / 256);
        return;
      }
      p.translate(0, -1f / 16, -.5f / 16);
      p.translate(0, 1f / 16, 0);
      p.mulPose(Axis.XP.rotationDegrees(10));
      p.translate(0, -1f / 16, 0);
      if (shell.fit().flipX() != 0) {
        p.translate(0, 6f / 16, 0);
        p.mulPose(Axis.XP.rotationDegrees(shell.fit().flipX()));
        p.translate(0, -6f / 16, 0);
      }
    }
  }
}
