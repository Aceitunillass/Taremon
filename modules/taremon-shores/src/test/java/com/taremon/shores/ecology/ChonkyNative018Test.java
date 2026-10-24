package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
class ChonkyNative018Test {
 @Test void adultAndBabyFacesHaveExactlyOneTexturePixelPerWorldVoxelIncludingThinPlanes()throws Exception{NativeShrimpAssertions.pixels("chonky_shrimp");}
 @Test void articulatedVolumesRetainEveryCapWhileWalkingLegsRemainPlanar()throws Exception{NativeShrimpAssertions.surfaces("chonky_shrimp");}
}
