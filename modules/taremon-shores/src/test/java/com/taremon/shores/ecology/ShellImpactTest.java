package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ShellImpactTest {
 @Test void safeDropDoesNotFractureAndBiggerVanillaDistanceBreaksMoreRealFragments(){var mask=new ShellVoxelState();int total=ShellGeometry.voxels("baby_murex_shell").size();assertTrue(ShellImpact.fracture("baby_murex_shell",mask,total,3).isEmpty());var small=ShellImpact.fracture("baby_murex_shell",mask,total,5);var large=ShellImpact.fracture("baby_murex_shell",mask,total,15);assertTrue(large.size()>small.size());for(int i:large)mask.remove(i,total);assertTrue(ShellImpact.fracture("baby_murex_shell",mask,total,15).stream().noneMatch(large::contains));}
}
