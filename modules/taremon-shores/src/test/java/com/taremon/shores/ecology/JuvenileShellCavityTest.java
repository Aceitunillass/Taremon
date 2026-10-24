package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class JuvenileShellCavityTest {
 @Test void babyAssetsHaveRealClearEntryAndAProtectedCavity(){assertTrue(JuvenileShellCavity.fits("baby_mollusk_shell"));assertTrue(JuvenileShellCavity.fits("baby_murex_shell"));}
 @Test void solidCubeAndEmptySpaceAreNotProtectiveCavities(){var cube=new ArrayList<ShellGeometry.Voxel>();for(int x=0;x<7;x++)for(int y=0;y<7;y++)for(int z=0;z<7;z++)cube.add(new ShellGeometry.Voxel(cube.size(),(x+.5)/16.,(y+.5)/16.,(z+.5)/16.,false));assertFalse(JuvenileShellCavity.fits(cube));assertFalse(JuvenileShellCavity.fits(List.of()));}
}
