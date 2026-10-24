package com.taremon.anchorlib.environmentmodule;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import com.taremon.anchorlib.environmentmodule.client.*;
class ShoreRetreatTest {
 @Test void highTideKeepsAStableCoastWhileBackwashShrinksTheFront(){double tide=.375,amp=.5;int peak=0,late=0;for(int d=1;d<=12;d++){double high=WaveWashMotion.shoreHeight(tide,amp,40,d),low=WaveWashMotion.shoreHeight(tide,amp,145,d);assertTrue(low<=high);assertEquals(0,high%.125,1e-9);if(high>0)peak++;if(low>0)late++;}assertTrue(late<peak);assertEquals(.375,WaveWashMotion.shoreHeight(tide,amp,0,1));}
 @Test void noDisconnectedDelayedOuterWave(){for(int tick=0;tick<160;tick++){double previous=Double.POSITIVE_INFINITY;for(int d=1;d<=16;d++){double h=WaveWashMotion.shoreHeight(.4,.6,tick,d);assertTrue(h<=previous);previous=h;}}}
 @Test void opalSparklesStayBoundedContinuousAndWorldAnchored(){var a=ShoreFoam.color(.2f,.4f,.6f,3,5,20);var b=ShoreFoam.color(.2f,.4f,.6f,3,5,20.001);for(int i=0;i<3;i++){assertTrue(a[i]>=0&&a[i]<=1);assertEquals(a[i],b[i],.001);}assertTrue(a[0]>.2f);assertArrayEquals(a,ShoreFoam.color(.2f,.4f,.6f,3,5,20));}
}
