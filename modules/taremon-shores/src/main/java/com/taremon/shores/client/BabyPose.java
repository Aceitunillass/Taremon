package com.taremon.shores.client;

import com.taremon.shores.ecology.ShoreMorph;
import java.util.*;

/** State-driven native juvenile poses. Never drives biology or starts a scan. */
public final class BabyPose {
  /** Baked Gecko bones are shared by individuals; juvenile poses must start from authored data. */
  static void resetBones(Collection<software.bernie.geckolib.cache.object.GeoBone> bones) {
    for (var bone : bones) {
      var initial = bone.getInitialSnapshot();
      bone.updateRotation(initial.getRotX(), initial.getRotY(), initial.getRotZ());
      bone.updatePosition(initial.getOffsetX(), initial.getOffsetY(), initial.getOffsetZ());
      bone.updateScale(initial.getScaleX(), initial.getScaleY(), initial.getScaleZ());
      bone.setHidden(Boolean.TRUE.equals(bone.shouldNeverRender()));
      bone.setChildrenHidden(false);
    }
  }

  public record Part(float x, float y, float z, float offsetY, boolean hidden) {}

  public static Map<String, Part> at(
      ShoreMorph morph, String state, double time, boolean moving, boolean paused) {
    return at(morph, state, time, moving, paused, true);
  }

  public static Map<String, Part> at(
      ShoreMorph morph,
      String state,
      double time,
      boolean moving,
      boolean paused,
      boolean settled) {
    var p = new LinkedHashMap<String, Part>();
    for (String bone :
        List.of(
            "root",
            "body",
            "head",
            "mantle",
            "veil",
            "frill",
            "foot",
            "abdomen",
            "tail",
            "left_leg",
            "right_leg",
            "left_claw",
            "right_claw",
            "left_feeler",
            "right_feeler",
            "eyes",
            "segment_1",
            "segment_2",
            "byssus",
            "left_velum",
            "right_velum",
            "left_raptorial_forearm",
            "right_raptorial_forearm")) p.put(bone, new Part(0, 0, 0, 0, false));
    double t = time;
    boolean rest =
        Set.of(
                    "SLEEP",
                    "REST",
                    "BURIED_REST",
                    "BURIED",
                    "BURROWING",
                    "REST_FILTERING",
                    "RETRACTING",
                    "HOLDFAST_RETRACTING",
                    "RETRACTED",
                    "HOLDFAST_RETRACTED",
                    "ACTION_RECOVERY",
                    "EXPLORATION_REST")
                .contains(state)
            || state.equals("BABY_REST")
            || state.equals("LARVAL_REST");
    boolean feed =
        Set.of(
                    "FILTERING",
                    "BUILD_SHELL",
                    "BURIED_FILTERING",
                    "GRAZE",
                    "FEED",
                    "FORAGE",
                    "FOODLESS_GAPE")
                .contains(state)
            || state.equals("BABY_FORAGE");
    boolean flee =
        Set.of("FLEE", "PANIC_RUN", "ESCAPE", "SHELL_FLEE", "AVOID_MOTHER").contains(state)
            || state.equals("BABY_AVOID");
    double speed = flee ? 1.2 : .6;
    float s = (float) Math.sin(t * speed), b = (float) Math.sin(t * .18);
    if (rest
        && (morph.bivalve()
            || morph == ShoreMorph.HERMIT_CRAB
            || (morph.guild == com.taremon.shores.ecology.ShoreGuilds.GASTROPOD
                && morph != ShoreMorph.TURBAN_SNAIL))
        && com.taremon.shores.ecology.ShelteredRest.hidden(state)) {
      for (String bone :
          List.of(
              "head",
              "mantle",
              "veil",
              "frill",
              "foot",
              "left_leg",
              "right_leg",
              "left_claw",
              "right_claw",
              "left_feeler",
              "right_feeler",
              "eyes",
              "segment_1",
              "segment_2")) p.put(bone, new Part(0, 0, 0, 0, true));
      return p;
    }
    if (rest) {
      p.put("veil", new Part(0, 0, 0, 0, true));
      p.put("head", new Part(.12f, referenceShrimp(morph) ? .006f : 0, 0, 0, false));
      // The snail already closes its eyes via Blink's closed texture. Hiding this
      // parent also hides its opaque pupils, leaving empty holes instead of eyelids.
      // The transparent snail shell must occlude anatomy by depth, never by hiding its parent bone.
      p.put("eyes", new Part(0, 0, 0, 0,
          morph != ShoreMorph.MANTIS_SHRIMP && morph != ShoreMorph.TURBAN_SNAIL));
      return p;
    }
    p.put("left_feeler", new Part(b * .22f, b * .36f, 0, 0, false));
    p.put("right_feeler", new Part(-b * .20f, -b * .32f, 0, 0, false));
    if (moving) {
      p.put("left_leg", new Part(s * .48f, 0, 0, 0, false));
      p.put("right_leg", new Part(-s * .48f, 0, 0, 0, false));
      p.put("foot", new Part(0, s * .10f, 0, 0, false));
    }
    if (feed) {
      p.put("head", new Part((float) Math.sin(t * .5) * .28f, 0, 0, 0, false));
      p.put("veil", new Part(0, 0, b * .28f, 0, false));
      p.put("mantle", new Part(b * .1f, 0, 0, 0, false));
      p.put("left_claw", new Part(s * .32f, 0, 0, 0, false));
      p.put("right_claw", new Part(-s * .32f, 0, 0, 0, false));
    }
    if (morph == ShoreMorph.TURBAN_SNAIL) {
      float stroke = moving || feed ? (float) Math.sin(t * .4) * .16f : 0;
      p.put("left_velum", new Part(stroke, 0, 0, 0, false));
      p.put("right_velum", new Part(-stroke, 0, 0, 0, false));
    }
    if (morph == ShoreMorph.MANTIS_SHRIMP) {
      float fold = feed ? s * .24f : 0;
      p.put("left_raptorial_forearm", new Part(0, fold, 0, 0, false));
      p.put("right_raptorial_forearm", new Part(0, -fold, 0, 0, false));
    }
    if (morph == ShoreMorph.RAZOR_LIMPET) {
      p.put("body", new Part(0, (float) Math.sin(t * .35) * .10f, 0, 0, false));
      p.put("segment_1", new Part(0, (float) Math.sin(t * .35 - 1) * .24f, 0, 0, false));
      p.put("segment_2", new Part(0, (float) Math.sin(t * .35 - 2) * .28f, 0, 0, false));
    }
    if (morph.shrimp()) {
      p.put("tail", new Part((float) Math.sin(t * .4) * .18f, 0, 0, 0, false));
      if (state.contains("PLAY") || state.contains("EXPLORE"))
        p.put("head", new Part(0, b * .25f, s * .08f, 0, false));
    }
    if (state.equals("STARTLE")) {
      float impulse = (float) (t < 1 ? t : t < 4 ? 1 : Math.max(0, 1 - (t - 4) / 5));
      p.put("head", new Part(-.32f * impulse, 0, 0, 0, false));
      p.put("left_feeler", new Part(-.55f * impulse, 0, 0, 0, false));
      p.put("right_feeler", new Part(-.48f * impulse, 0, 0, 0, false));
      p.put("veil", new Part(.34f * impulse, 0, 0, 0, false));
    }
    if (referenceShrimp(morph)) {
      var head = p.get("head");
      if (head.x() != 0 && head.y() == 0)
        p.put("head", new Part(head.x(), head.x() * .05f, head.z(), head.offsetY(), head.hidden()));
    }
    p.put("byssus", new Part(0, 0, 0, 0, morph != ShoreMorph.MUSSEL || moving || !settled));
    return p;
  }

  private static boolean referenceShrimp(ShoreMorph m) {
    return m == ShoreMorph.MANTIS_SHRIMP
        || m == ShoreMorph.CHONKY_SHRIMP
        || m == ShoreMorph.PRAWN
        || m == ShoreMorph.CRAYFISH;
  }
}
