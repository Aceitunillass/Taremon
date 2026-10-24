package com.taremon.anchorlib.environmentmodule;
import com.taremon.anchorlib.environmentmodule.client.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class BlockyVisualGeometryTest {
 @Test void cloudHeightDifferencesAndMissingCornerExposeWalls(){double high=CloudGeometry.height(0,0,3,3,0),low=CloudGeometry.height(1,0,3,3,0);assertEquals(.5,CloudGeometry.exposed(high,low));assertEquals(0,CloudGeometry.height(2,2,3,3,0));assertEquals(.5,CloudGeometry.exposed(.5,CloudGeometry.height(2,2,3,3,0)));assertEquals(0,CloudGeometry.exposed(low,high));}
 @Test void wavesUseExactlyTwoPixelLayersAndRetreat(){for(double h=-1;h<1;h+=.013){double y=BlockyWaveGeometry.layer(h);assertEquals(Math.rint(y*8),y*8);assertTrue(y>=0);}assertEquals(.125,BlockyWaveGeometry.STEP);assertEquals(.375,BlockyWaveGeometry.runup(.5,1));assertEquals(0,BlockyWaveGeometry.runup(.25,3));assertTrue(BlockyWaveGeometry.runup(.5,0)>BlockyWaveGeometry.runup(.25,0));}
 @Test void unrelatedColumnCannotInvalidateWaterSurface(){assertTrue(BlockyWaveGeometry.exposedWater(true,false));assertFalse(BlockyWaveGeometry.exposedWater(true,true));assertFalse(BlockyWaveGeometry.exposedWater(false,false));}
}
