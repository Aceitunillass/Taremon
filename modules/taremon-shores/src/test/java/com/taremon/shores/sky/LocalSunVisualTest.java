package com.taremon.shores.sky;
import com.taremon.anchorlib.environmentmodule.sky.*;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class LocalSunVisualTest {
 @Test void floatingCubeRemainsInsideItsRenderBounds(){double lo=1,hi=-1;for(int t=0;t<=360;t++){double y=LocalSunVisual.bob(t);assertTrue(Math.abs(y)<=.0750001);lo=Math.min(lo,y);hi=Math.max(hi,y);}assertEquals(-.075,lo,1e-8);assertEquals(.075,hi,1e-8);assertEquals(LocalSunVisual.bob(0),LocalSunVisual.bob(180),1e-8);}
 @Test void GlowRemainsVisibleAtNightAndRespondsContinuouslyToCloudOcclusion(){assertTrue(LocalSunVisual.glow(.1,1,0)>0);assertTrue(LocalSunVisual.glow(1,1,0)>LocalSunVisual.glow(.1,1,0));assertEquals(0,LocalSunVisual.glow(1,0,0));assertEquals(LocalSunVisual.glow(1,1,0)/2,LocalSunVisual.glow(1,.5,0),1e-10);assertTrue(LocalSunVisual.surface(.1)>0);}
 @Test void smallCubeIsTranslucentAndDimsContinuouslyAtNight(){assertEquals(.95,LocalSunVisual.opacity(1,1),1e-10);assertEquals(.82,LocalSunVisual.opacity(0,1),1e-10);assertEquals(0,LocalSunVisual.opacity(1,0));assertEquals(.885,LocalSunVisual.opacity(.5,1),1e-10);assertEquals(1,LocalSunVisual.surface(1));assertEquals(.88,LocalSunVisual.surface(0));assertEquals(8,LocalSunCube.HALF_PIXELS*2);assertEquals(6,LocalSunCube.FACES.size());}
}
