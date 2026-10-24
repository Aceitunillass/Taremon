package com.taremon.anchorlib.ai;

/** Measured CPU counters, independent of agent semantics. */
public final class DecisionTelemetry {
  private long decisions,
      nanos,
      proposals,
      paths,
      events,
      sensorNanos,
      sensorQueries,
      sensorCandidates;
  private long fullNanos, fullDecisions;
  private int maxProposals;

  public void decision(long elapsed, int count, int pathRequests) {
    decisions++;
    nanos += Math.max(0, elapsed);
    proposals += count;
    paths += pathRequests;
    maxProposals = Math.max(maxProposals, count);
  }

  public void fullDecision(long elapsed) {
    fullNanos += Math.max(0, elapsed);
    fullDecisions++;
  }

  public long fullNanos() {
    return fullNanos;
  }

  public long fullDecisions() {
    return fullDecisions;
  }

  public void event() {
    events++;
  }

  public void path() {
    paths++;
  }

  public void sensor(long elapsed, int count) {
    sensorNanos += Math.max(0, elapsed);
    sensorQueries++;
    sensorCandidates += count;
  }

  public long sensorQueries() {
    return sensorQueries;
  }

  public long sensorCandidates() {
    return sensorCandidates;
  }

  public long sensorNanos() {
    return sensorNanos;
  }

  public long cpuNanos() {
    return nanos;
  }

  public long proposals() {
    return proposals;
  }

  public long events() {
    return events;
  }

  public long decisions() {
    return decisions;
  }

  public double averageProposals() {
    return decisions == 0 ? 0 : proposals / (double) decisions;
  }

  public int maxProposals() {
    return maxProposals;
  }

  public double averageCpuMicros() {
    return decisions == 0 ? 0 : nanos / (1000. * decisions);
  }

  public long pathRequests() {
    return paths;
  }
}
