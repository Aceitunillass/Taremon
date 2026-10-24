package com.taremon.anchorlib.environmentmodule;
import com.taremon.anchorlib.environmentmodule.client.WaveWashMotion;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class WaveWashMotionTest {
 @Test void blockedFilmDrainsByPixelsRatherThanDisappearing(){double h=WaveWashMotion.relax(.5,0,2);assertEquals(.375,h);assertEquals(h,WaveWashMotion.pixel(h));assertEquals(0,WaveWashMotion.relax(.125,0,2));assertEquals(.5,WaveWashMotion.relax(.5,0,0));}
 @Test void swashAdvancesThenDrains(){assertEquals(0,WaveWashMotion.swash(0,0));assertEquals(1,WaveWashMotion.swash(40,0));assertTrue(WaveWashMotion.swash(80,0)>WaveWashMotion.swash(120,0));assertEquals(WaveWashMotion.swash(40,0),WaveWashMotion.swash(200,0));assertEquals(.125,WaveWashMotion.pixel(.18));}
 @Test void HigherTideReachesFurtherAndNoOvershoot(){assertTrue(WaveWashMotion.reach(.75)>WaveWashMotion.reach(.25));assertEquals(.5,WaveWashMotion.relax(0,.5,100));assertEquals(16,WaveWashMotion.reach(2));}
}
