package com.taremon.anchorlib.environmentmodule;
import com.taremon.anchorlib.environmentmodule.sky.PlanetoidModel;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PlanetoidModelTest {
 @Test void largerCometIsAnIrregularConnectedElevenPixelClump(){var model=PlanetoidModel.voxels(1);assertEquals(11,model.size());assertEquals(11,model.stream().distinct().count());assertTrue(model.size()>PlanetoidModel.voxels(0).size());var seen=new java.util.HashSet<PlanetoidModel.Voxel>();seen.add(model.getFirst());for(int pass=0;pass<model.size();pass++)for(var a:model)for(var b:java.util.List.copyOf(seen))if(Math.abs(a.x()-b.x())+Math.abs(a.y()-b.y())+Math.abs(a.z()-b.z())==1)seen.add(a);assertEquals(model.size(),seen.size());assertEquals(4,model.stream().mapToInt(PlanetoidModel.Voxel::x).max().getAsInt()-model.stream().mapToInt(PlanetoidModel.Voxel::x).min().getAsInt()+1);}
 @Test void sharedInternalFacesAreNotRendered(){var model=PlanetoidModel.voxels(0);assertEquals(1<<3,PlanetoidModel.hiddenFaces(model,model.get(0)));assertEquals(1<<2,PlanetoidModel.hiddenFaces(model,model.get(1)));}
}
