package com.taremon.anchorlib.biology.ai;

import java.util.*;

/** Read-only reports from physiology/sensors. Assessing a signal never advances physiology. */
public record InstinctSignals(List<Signal> signals) {
  public static final InstinctSignals NONE = new InstinctSignals(List.of());

  public InstinctSignals {
    signals = List.copyOf(signals);
    var hazards = EnumSet.noneOf(Hazard.class);
    for (var signal : signals)
      if (!hazards.add(signal.hazard()))
        throw new IllegalArgumentException("Assess each physical hazard once per cycle");
  }

  public enum Hazard { RESPIRATION, HYDRATION, TEMPERATURE, DAMAGE, SUPPORT, ENERGY, NUTRITION }
  public enum Urgency { NORMAL, ELEVATED, URGENT, CRITICAL }

  public record Signal(
      Hazard hazard,
      Urgency urgency,
      double objectiveRisk,
      double timeToHarmTicks,
      Set<String> responseActions,
      String reason) {
    public Signal {
      Objects.requireNonNull(hazard);
      Objects.requireNonNull(urgency);
      Objects.requireNonNull(reason);
      if (!Double.isFinite(objectiveRisk) || objectiveRisk < 0 || objectiveRisk > 1)
        throw new IllegalArgumentException("Objective risk must be normalized");
      if (Double.isNaN(timeToHarmTicks) || timeToHarmTicks < 0)
        throw new IllegalArgumentException("Time to harm is nonnegative simulation ticks or +Infinity");
      responseActions = Set.copyOf(responseActions);
      if (responseActions.stream().anyMatch(String::isBlank))
        throw new IllegalArgumentException("Empty response action");
    }
  }

  /** Concurrent critical hazards use the earliest physical deadline, then objective risk. */
  public Optional<Signal> emergency() {
    return signals.stream().filter(s -> s.urgency() == Urgency.CRITICAL)
        .min(Comparator.comparingDouble(Signal::timeToHarmTicks)
            .thenComparing(Comparator.comparingDouble(Signal::objectiveRisk).reversed())
            .thenComparing(Signal::hazard));
  }

  /** Critical measured constraints cannot be downgraded by another decision component. */
  public InstinctSignals retainCriticalFrom(InstinctSignals physical) {
    if (physical.signals().stream().noneMatch(s -> s.urgency() == Urgency.CRITICAL)) return this;
    var merged = new EnumMap<Hazard,Signal>(Hazard.class);
    for (var signal : signals) merged.put(signal.hazard(),signal);
    for (var signal : physical.signals())
      if (signal.urgency() == Urgency.CRITICAL) merged.put(signal.hazard(),signal);
    return new InstinctSignals(List.copyOf(merged.values()));
  }
}
