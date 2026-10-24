package com.taremon.anchorlib.environmentmodule;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import com.taremon.anchorlib.time.SimulationClock;
import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.environmentmodule.sky.*;
import com.taremon.anchorlib.environmentmodule.field.*;

public interface EnvironmentAnchor {
  UUID id();

  BlockPos pos();

  SimulationClock clock();

  DebugEnvironment debugEnvironment();

  MarineCellGrid grid(String dimension);

  MarineEnvironment environment(ServerLevel level);

  SolarClimate solar();

  void synchronizeSolar(ServerLevel level);

  boolean simulationLoaded();

  boolean contains(double x, double y, double z);

  default com.taremon.anchorlib.environmentmodule.structure.AnchorStructure structure() {
    return null;
  }

  default boolean prepareStructuralConsumers(ServerLevel level) {
    return true;
  }

  default com.taremon.anchorlib.environment.AnchorGeometry geometry() {
    return com.taremon.anchorlib.environment.AnchorGeometry.LEGACY;
  }

  default boolean oceanEnabled() {
    return false;
  }

  default double oceanSalinity(long key) {
    return Double.NaN;
  }

  default com.taremon.anchorlib.environmentmodule.ocean.Seawater.Kind oceanKind(long key) {
    return com.taremon.anchorlib.environmentmodule.ocean.Seawater.classify(
        oceanSalinity(key), null);
  }

  default double oceanVolume(long key) {
    return 0;
  }

  default void oceanSalinity(long key, double value) {}

  default int basinOrigin() {
    return 0;
  }

  default void synchronizeVisuals() {}

  default double marineSnow(long key) {
    return 0;
  }

  default void observeTerrain(BlockState state) {}

  default void clearTerrainSurvey() {}
}
