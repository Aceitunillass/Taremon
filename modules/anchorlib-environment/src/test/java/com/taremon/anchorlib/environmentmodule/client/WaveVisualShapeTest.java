package com.taremon.anchorlib.environmentmodule.client;
import com.taremon.anchorlib.environment.AnchorGeometry;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class WaveVisualShapeTest {
 @Test void foamIsOnlyTwoPixelsEvenOnTallWaterWalls(){for(double low:new double[]{-20,0,1,63})for(double h:new double[]{.0625,.125,.75,1.125,3})assertEquals(Math.min(h,2./16),low+h-WaveVisualShape.foamBottom(low,low+h),1e-12);}
 @Test void unsupportedTwoPixelFilmDoesNotGainAWholeBlock(){double base=63+8./9-.001;assertEquals(.125,base+.125-WaveVisualShape.washFloor(base,63,false),1e-12);assertEquals(64,WaveVisualShape.washFloor(base,63,true));}
 @Test void actualCubeBoundaryHasSymmetricSmoothDisplacementTransition(){var b=new WaveAnchorBounds(AnchorGeometry.CUBE_75,0,64,0);assertEquals(1,WaveVisualShape.edgeWeight(b,0,0));int min=b.geometry().minBlock(),max=b.geometry().maxBlockExclusive()-1;for(int d=0;d<4;d++)assertEquals(WaveVisualShape.edgeWeight(b,min+d,0),WaveVisualShape.edgeWeight(b,max-d,0));assertTrue(WaveVisualShape.edgeWeight(b,min,0)<WaveVisualShape.edgeWeight(b,min+1,0));assertEquals(0,WaveVisualShape.edgeWeight(b,min-1,0));}
 @Test void clippedLegacyFootprintAlsoFadesAtItsRealEdge(){var b=new WaveAnchorBounds(AnchorGeometry.LEGACY,0,3,0);assertEquals(0,WaveVisualShape.edgeWeight(b,11,29));assertTrue(WaveVisualShape.edgeWeight(b,8,29)<1);assertEquals(1,WaveVisualShape.edgeWeight(b,0,0));}
}
