package com.taremon.anchorlib.environmentmodule;
import com.taremon.anchorlib.environmentmodule.sky.WaveSideUv;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class WaveSideUvTest {
 @Test void twoPixelLayerUsesTwoTexturePixelsAndNotAnEntireBlock(){assertEquals(2,WaveSideUv.height(.125,false)*16,1e-9);assertEquals(2,WaveSideUv.height(.125,true)*32,1e-9);assertEquals(16,WaveSideUv.width(true)*32,1e-9);assertEquals(16,WaveSideUv.width(false)*16,1e-9);}
}
