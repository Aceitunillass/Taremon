package com.taremon.shores.ecology;

import java.util.concurrent.ConcurrentHashMap;
import software.bernie.geckolib.animation.RawAnimation;

/** Descriptions only. Controllers, bones, clocks and reset state remain per individual/module. */
public final class ImmutableAnimationClips {
  private static final ConcurrentHashMap<String, RawAnimation> PLAY = new ConcurrentHashMap<>(),
      HOLD = new ConcurrentHashMap<>(),
      LOOP = new ConcurrentHashMap<>();

  public static RawAnimation play(String clip) {
    return PLAY.computeIfAbsent(clip, c -> RawAnimation.begin().thenPlay(c));
  }

  public static RawAnimation hold(String clip) {
    return HOLD.computeIfAbsent(clip, c -> RawAnimation.begin().thenPlayAndHold(c));
  }

  public static RawAnimation loop(String clip) {
    return LOOP.computeIfAbsent(clip, c -> RawAnimation.begin().thenLoop(c));
  }

  private ImmutableAnimationClips() {}
}
