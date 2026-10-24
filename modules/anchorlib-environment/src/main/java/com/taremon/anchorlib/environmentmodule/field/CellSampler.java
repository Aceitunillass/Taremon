package com.taremon.anchorlib.environmentmodule.field;

public interface CellSampler {
  default boolean maintenanceStructure() {
    return true;
  }

  default boolean canScanStructure() {
    return true;
  }

  default boolean thermalEnabled() {
    return true;
  }

  default FlowClimate flowClimate() {
    return new FlowClimate(
        0, 0, 0, 0, solarActive() ? Math.max(0, solarOutput()) : 0, temperatureBias(), 0);
  }

  default boolean oceanManaged() {
    return false;
  }

  default double oceanForce() {
    return 1;
  }

  default boolean oceanEnabled() {
    return false;
  }

  default double salinity(long key) {
    return Double.NaN;
  }

  default com.taremon.anchorlib.environmentmodule.ocean.Seawater.Kind waterKind(long key) {
    return com.taremon.anchorlib.environmentmodule.ocean.Seawater.classify(salinity(key), null);
  }

  default double volume(long key) {
    return 0;
  }

  default void salinity(long key, double value) {}

  default int basinOrigin() {
    return 0;
  }

  default int oceanBoundary(long key, int waterMask) {
    return 0;
  }

  boolean loaded(long key);

  CellSources scan(long key);

  long worldTick();

  boolean raining();

  default boolean solarActive() {
    return false;
  }

  default double debugTemperatureOffset() {
    return 0;
  }

  default double debugLightMultiplier() {
    return 1;
  }

  default double temperatureBias() {
    return 0;
  }

  default double rainMoisture() {
    return 0;
  }

  default double solarOutput() {
    return Double.NaN;
  }

  default double exposure(long key, CellSources sources) {
    return sources.rainExposed() ? 1 : 0;
  }

  default double lightExposure(long key, CellSources sources) {
    return exposure(key, sources);
  }

  default double externalLightExposure(long key) {
    return 1;
  }

  default DominantWaterBody waterBody(long stackKey) {
    return null;
  }

  default int minY(long key) {
    return Integer.MIN_VALUE;
  }

  default double surface(long stackKey) {
    return Double.NaN;
  }
}
