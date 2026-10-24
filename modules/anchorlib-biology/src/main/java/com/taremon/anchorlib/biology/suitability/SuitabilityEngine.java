package com.taremon.anchorlib.biology.suitability;

import java.util.*;
import java.util.function.DoubleUnaryOperator;

/** Species supply ranges and physical gates; Biology owns limiting-factor evaluation. */
public final class SuitabilityEngine {
  public enum Context {
    BABY,
    ADULT,
    HATCHING,
    SETTLEMENT
  }

  public record Factor(String id, double value, DoubleUnaryOperator curve) {
    public Factor {
      Objects.requireNonNull(id);
      Objects.requireNonNull(curve);
    }

    public double score() {
      return unit(curve.applyAsDouble(value));
    }
  }

  public record Gate(String id, boolean allowed, String reason) {}

  public record Result(
      double score, String limiting, String hardGate, Map<String, Double> factors) {
    public com.google.gson.JsonObject inspect() {
      var out = new com.google.gson.JsonObject();
      out.addProperty("score", score);
      out.addProperty("limitingFactor", limiting);
      out.addProperty("hardGate", hardGate);
      var values = new com.google.gson.JsonObject();
      factors.forEach(values::addProperty);
      out.add("factors", values);
      return out;
    }
  }

  public static double unit(double x) {
    return Double.isFinite(x) ? Math.max(0, Math.min(1, x)) : 0;
  }

  public static double band(double value, double optimum, double width) {
    return width > 0 ? unit(1 - Math.abs(value - optimum) / width) : 0;
  }

  public static double abundance(double value, double halfSaturation) {
    return Double.isFinite(value) && value > 0 && halfSaturation > 0
        ? value / (value + halfSaturation)
        : 0;
  }

  public static Result evaluate(List<Gate> gates, List<Factor> factors) {
    for (var gate : gates)
      if (!gate.allowed()) return new Result(0, gate.id(), gate.reason(), Map.of());
    var values = new LinkedHashMap<String, Double>();
    for (var factor : factors)
      if (values.putIfAbsent(factor.id(), factor.score()) != null)
        throw new IllegalArgumentException("Duplicate suitability factor " + factor.id());
    return fromScores(values);
  }

  public static Result fromScores(Map<String, Double> scores) {
    var values = new LinkedHashMap<String, Double>();
    scores.forEach((id, value) -> values.put(id, unit(value)));
    var limiting = values.entrySet().stream().min(Map.Entry.comparingByValue());
    return limiting
        .map(e -> new Result(e.getValue(), e.getKey(), "", Collections.unmodifiableMap(values)))
        .orElseGet(() -> new Result(0, "unavailable", "profile has no factors", Map.of()));
  }

  /** Invalidate on dirty sensor events; a speed multiplier never multiplies sensor work. */
  public static final class Cache {
    private Result value;
    private long nextWorldTick;
    private boolean dirty = true;

    public boolean due(long worldTick) {
      return dirty || worldTick >= nextWorldTick;
    }

    public void update(Result result, long worldTick, int interval) {
      value = Objects.requireNonNull(result);
      nextWorldTick = worldTick + Math.max(1, interval);
      dirty = false;
    }

    public void invalidate() {
      dirty = true;
    }

    public Optional<Result> value() {
      return Optional.ofNullable(value);
    }
  }
}
