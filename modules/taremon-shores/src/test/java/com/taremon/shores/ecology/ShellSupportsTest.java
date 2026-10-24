package com.taremon.shores.ecology;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ShellSupportsTest {
 @Test void genericDamageStartsAtTop(){String kind="murex_shell";var g=ShellGeometry.voxels(kind);var hits=ShellImpact.fracture(kind,new ShellVoxelState(),g.size(),4);assertEquals(g.stream().filter(v->!v.pearl()).mapToDouble(ShellGeometry.Voxel::y).max().getAsDouble(),g.get(hits.getFirst()).y(),1e-9);for(int i=1;i<hits.size();i++)assertTrue(g.get(hits.get(i-1)).y()>=g.get(hits.get(i)).y());}
 @Test void flatAndThickAttachedDetailsCannotFloatAfterAnchorRemoval(){for(String kind:List.of("murex_shell","banded_dye_murex","spiny_dye_murex")){int total=ShellGeometry.voxels(kind).size(),tested=0;for(int i=0;i<total;i++){int p=ShellSupports.parent(kind,i);if(p<0)continue;var mask=new ShellVoxelState();int before=mask.mineral(total);var removed=ShellSupports.remove(kind,mask,total,List.of(p));assertFalse(mask.present(i,total),kind+" detail "+i+" survived anchor "+p);assertEquals(removed.size(),before-mask.mineral(total));assertTrue(ShellSupports.remove(kind,mask,total,List.of(p)).isEmpty());tested++;}assertTrue(tested>0,kind);}}
 @Test void bivalveHingeAndGrowthIndicesStayIntact(){int total=ShellGeometry.voxels("clam_shell").size();var mask=new ShellVoxelState();assertEquals(List.of(1),ShellSupports.remove("clam_shell",mask,total,List.of(1)));assertTrue(mask.present(0,total));}
}
