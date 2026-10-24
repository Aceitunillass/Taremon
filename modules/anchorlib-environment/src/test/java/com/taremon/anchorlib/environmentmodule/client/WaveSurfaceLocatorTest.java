package com.taremon.anchorlib.environmentmodule.client;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaveSurfaceLocatorTest {
 @Test void voidHeightmapDoesNotHideArtificialWater(){assertEquals(12,WaveSurfaceLocator.find(-65,0,30,y->true,y->y>=3&&y<=12));}
 @Test void staleLowAndHighHintsAndRoofDoNotHideSurface(){for(int hint:new int[]{-65,4,20,400})assertEquals(12,WaveSurfaceLocator.find(hint,0,30,y->true,y->y>=3&&y<=12));}
 @Test void validNaturalOceanHintKeepsConstantCost(){var reads=new AtomicInteger();assertEquals(12,WaveSurfaceLocator.find(12,0,30,y->true,y->{reads.incrementAndGet();return y>=3&&y<=12;}));assertEquals(2,reads.get());}
 @Test void realVolumeAndExposedTopAreRequired(){assertEquals(WaveSurfaceLocator.NONE,WaveSurfaceLocator.find(12,0,30,y->false,y->y==12));assertEquals(WaveSurfaceLocator.NONE,WaveSurfaceLocator.find(12,0,10,y->true,y->y>=3&&y<=12));assertEquals(WaveSurfaceLocator.NONE,WaveSurfaceLocator.find(-65,0,30,y->true,y->false));}
 @Test void actualWaterSurfaceIsIndependentOfWorldHeight(){for(int top:new int[]{-45,0,63,180,310})assertEquals(top,WaveSurfaceLocator.find(-65,Math.max(-64,top-10),Math.min(319,top+10),y->true,y->y>=top-5&&y<=top));}
}
