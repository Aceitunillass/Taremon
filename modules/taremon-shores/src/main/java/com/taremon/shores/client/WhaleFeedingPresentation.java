package com.taremon.shores.client;

import com.taremon.shores.fauna.ForagingBody;
import software.bernie.geckolib.model.GeoModel;
import java.util.*;

/** One continuous gape for the actual server feeding cycle, independent of clip changes. */
public final class WhaleFeedingPresentation {
  private static final class Clock {
    double phase, at;
  }

  private static final Map<ForagingBody, Clock> clocks = new WeakHashMap<>();

  public static double aperture(double phase) {
    return com.taremon.shores.biology.WhaleFeedingCycle.aperture(phase);
  }

  public static void apply(GeoModel<?> model, ForagingBody e, float partial) {
    double phase = e.feedingPhase();
    if (phase < 0) {
      clocks.remove(e);
      return;
    }
    double now = e.tickCount + partial;
    var c =
        clocks.computeIfAbsent(
            e,
            x -> {
              var v = new Clock();
              v.phase = phase;
              v.at = now;
              return v;
            });
    if (c.phase != phase) {
      c.phase = phase;
      c.at = now;
    }
    double p =
        Math.min(
            79,
            c.phase
                + Math.max(0, now - c.at)
                    * e.speed()
                    * (e.visualAction().equals("LUNGE_FEED") ? 1 : 2));
    float open = (float) aperture(p);
    model.getBone("jaw").ifPresent(b -> b.setRotX(-(float) Math.toRadians(26) * open));
    model.getBone("throat").ifPresent(b -> b.setScaleY(1 + .5f * open));
  }

  private WhaleFeedingPresentation() {}
}
