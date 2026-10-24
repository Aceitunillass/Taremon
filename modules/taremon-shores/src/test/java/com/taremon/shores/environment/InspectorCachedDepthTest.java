package com.taremon.shores.environment;
import com.taremon.anchorlib.environmentmodule.field.*;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class InspectorCachedDepthTest {
 @Test void peekCannotScanOrConsumeSurfaceBudget(){int[] calls={0};CellSampler sampler=new CellSampler(){public boolean loaded(long k){return true;}public CellSources scan(long k){throw new AssertionError("scan");}public long worldTick(){return 0;}public boolean raining(){return false;}public double surface(long k){calls[0]++;return 10;}};var c=new WaterSurfaceCache(sampler);assertTrue(Double.isNaN(c.cached(0)));assertEquals(0,calls[0]);assertEquals(10,c.get(0,false));assertEquals(1,calls[0]);for(int i=0;i<1000;i++)assertEquals(10,c.cached(0));assertEquals(1,calls[0]);c.invalidate(0);assertTrue(Double.isNaN(c.cached(0)));assertEquals(1,calls[0]);}
}
