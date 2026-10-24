package com.taremon.shores.ecology;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ShellVoxelStateTest {
 @Test void partialHoleAndLivingConversionShareOnePersistentHistory(){var s=new ShellVoxelState();assertTrue(s.remove(4,100));assertFalse(s.remove(4,100));assertFalse(s.replace(4,100));assertTrue(s.replace(7,100));assertEquals(98,s.mineral(100));assertEquals(1,s.tissue(100));var tag=new CompoundTag();s.save(tag);var copy=new ShellVoxelState();copy.load(tag,100);assertFalse(copy.present(4,100));assertTrue(copy.living(7,100));assertEquals(s.synchronizedMask(),copy.synchronizedMask());}
 @Test void rendererMaskRoundtripAndGrowthCannotHealHoles(){var s=new ShellVoxelState();s.remove(3,10);s.replace(4,10);var copy=new ShellVoxelState();copy.synchronizedMask(s.synchronizedMask(),100);assertFalse(copy.present(3,100));assertTrue(copy.living(4,100));assertTrue(copy.present(20,100));assertFalse(copy.present(20,10));}
 @Test void actualShellBoreUsesExistingGeometryAndLocalVoxels(){for(String kind:java.util.List.of("clam_shell","mussel_shell","murex_shell")){var vox=ShellGeometry.voxels(kind);var selected=vox.stream().filter(v->!v.pearl()).findFirst().orElseThrow();var bore=ShellGeometry.bore(kind,selected.index());assertTrue(bore.contains(selected.index()));assertTrue(bore.size()<vox.size()/4);var state=new ShellVoxelState();for(int index:bore)state.remove(index,vox.size());assertEquals(vox.size()-bore.size(),state.mineral(vox.size()));}}
}
