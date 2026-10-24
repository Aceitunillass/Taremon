package com.taremon.anchorlib.environmentmodule.field;
import com.taremon.anchorlib.environment.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
class SurfaceHabitat019Test {
 MarineEnvironment environment(double surface){var grid=new MarineCellGrid(new GridScope("qa",UUID.randomUUID()),0,0,0,AnchorGeometry.LEGACY);return new MarineEnvironment(grid,new CellSampler(){public boolean loaded(long k){return true;}public long worldTick(){return 1;}public boolean raining(){return false;}public double surface(long k){return surface;}public CellSources scan(long k){return new CellSources(1,0,0,1,true,0);}});}
 @Test void metresDoNotUseTheUnitIntervalScalar(){var env=environment(55);env.depth(0,false);assertTrue(env.cachedWaterDepthMetres(0).available());assertEquals(54.5*com.taremon.anchorlib.environmentmodule.ocean.Seawater.METRES_PER_BLOCK,env.cachedWaterDepthMetres(0).value(),1e-9);assertTrue(env.cachedWaterDepthMetres(0).value()>40);}
 @Test void aWaterBodyIntersectingASurfaceCellRemainsAValidHabitat(){var env=environment(3);long k=CellKey3D.pack(0,1,0);assertFalse(env.depth(k,false).available());assertTrue(env.habitatDepth(k,false).available());assertEquals(0,env.cachedHabitatDepth(k).value());assertEquals(0,env.cachedWaterDepthMetres(k).value());}
 @Test void missingSurfaceRemainsExplicitlyUnavailable(){var env=environment(Double.NaN);assertFalse(env.habitatDepth(0,false).available());assertFalse(env.cachedWaterDepthMetres(0).available());}
 @Test void aDedicatedPhysicalLengthRetainsItsUnits(){assertEquals(5000,WaterDepthMetres.available(5000).value());assertThrows(IllegalArgumentException.class,()->WaterDepthMetres.available(-1));assertThrows(IllegalArgumentException.class,()->WaterDepthMetres.available(Double.NaN));assertTrue(Double.isNaN(WaterDepthMetres.UNAVAILABLE.value()));assertEquals(1,ScalarValue.available(5000).value());}
}
