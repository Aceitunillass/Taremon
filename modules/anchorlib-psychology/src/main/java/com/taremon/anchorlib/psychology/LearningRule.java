package com.taremon.anchorlib.psychology;

@FunctionalInterface
public interface LearningRule {
  MemoryStrength learn(double previous, ExperienceEvent event);

  static LearningRule bounded(double rate) {
    if (rate <= 0 || rate > 1) throw new IllegalArgumentException("rate");
    return (previous, event) ->
        new MemoryStrength(previous + (event.outcome().value() - previous) * rate);
  }
}
