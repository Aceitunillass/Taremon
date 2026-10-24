package com.taremon.shores.ecology;
class ShrimpNative019Test {
 @org.junit.jupiter.params.ParameterizedTest @org.junit.jupiter.params.provider.ValueSource(strings={"chonky_shrimp","mantis_shrimp","prawn","crayfish"}) void adultAndBabyFacesHaveExactlyOneTexturePixelPerWorldVoxelIncludingThinPlanes(String selected)throws Exception{NativeShrimpAssertions.pixels(selected);}
 @org.junit.jupiter.params.ParameterizedTest @org.junit.jupiter.params.provider.ValueSource(strings={"chonky_shrimp","mantis_shrimp","prawn","crayfish"}) void articulatedVolumesRetainEveryCapWhileWalkingLegsRemainPlanar(String selected)throws Exception{NativeShrimpAssertions.surfaces(selected);}
}
