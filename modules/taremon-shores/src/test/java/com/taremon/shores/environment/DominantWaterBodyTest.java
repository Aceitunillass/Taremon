package com.taremon.shores.environment;
import com.taremon.anchorlib.environmentmodule.field.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DominantWaterBodyTest {
 static class Stack {
  boolean[] water=new boolean[9*40],source=new boolean[9*40],air=new boolean[9*40],exposed=new boolean[9*40];
  void pool(int bottom,int top,boolean sky){for(int y=bottom;y<top;y++)for(int p=0;p<9;p++){int i=y*9+p;water[i]=source[i]=true;if(y==top-1){air[i]=true;exposed[i]=sky;}}}
  DominantWaterBody build(){return new DominantWaterBody(0,40,water,source,air,exposed);}
 }
 @Test void singleBlockPondHasItsOwnSurfaceAndVolume(){var s=new Stack();s.pool(5,6,true);var p=s.build().at(4);assertEquals(6,p.surfaceY());assertEquals(1,p.meanDepth());assertEquals(1,p.exposure());}
 @Test void deepPoolHasGreaterVolumePerExposedSurface(){var s=new Stack();s.pool(5,17,true);var p=s.build().at(5);assertEquals(17,p.surfaceY());assertEquals(12,p.meanDepth());assertEquals(p,s.build().at(14));}
 @Test void caveAndAquiferAreIndependentOfTheSeaAbove(){var s=new Stack();s.pool(1,5,false);s.pool(10,20,true);var body=s.build();assertEquals(5,body.at(1).surfaceY());assertEquals(0,body.at(1).exposure());assertEquals(20,body.at(12).surfaceY());assertEquals(1,body.at(12).exposure());}
 @Test void smallHighPocketCannotOverrideTheQueriedBody(){var s=new Stack();s.pool(1,10,true);s.water[25*9]=s.source[25*9]=s.air[25*9]=true;assertEquals(10,s.build().at(4).surfaceY());assertEquals(26,s.build().at(24).surfaceY());}
 @Test void waterfallIsConnectedButDoesNotVoteForFalseSurface(){var s=new Stack();s.pool(1,10,true);for(int y=10;y<30;y++){s.water[y*9]=true;s.air[y*9]=true;}assertEquals(10,s.build().at(4).surfaceY());assertTrue(s.build().at(4).mixing()>0);}
 @Test void steppedConnectedBodyUsesSurfaceCoverage(){var s=new Stack();s.pool(1,10,true);for(int p=0;p<3;p++){s.air[9*9+p]=false;for(int y=10;y<12;y++)s.water[y*9+p]=s.source[y*9+p]=true;s.air[11*9+p]=s.exposed[11*9+p]=true;}assertEquals(10,s.build().at(4).surfaceY());}
 @Test void fullyFloodedPocketDoesNotInventSurface(){var s=new Stack();s.pool(1,10,false);java.util.Arrays.fill(s.air,false);assertFalse(s.build().at(4).available());}
 @Test void cellsOutsideWaterDoNotBorrowAnotherBody(){var s=new Stack();s.pool(1,10,true);assertFalse(s.build().at(25).available());}
 @Test void malformedOrUnboundedSamplesAreRejected(){assertThrows(IllegalArgumentException.class,()->new DominantWaterBody(0,513,new boolean[0],new boolean[0],new boolean[0],new boolean[0]));}
}
