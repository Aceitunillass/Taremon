package com.taremon.anchorlib.environmentmodule.client;
import com.taremon.anchorlib.environment.AnchorGeometry;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EmptyCoastCache075Test {
 @Test void blockedShorePathsHaveAnEntryBoundEvenWhenTheyContainNoVertices(){
  var c=new CoastTopologyCache();var bounds=new WaveAnchorBounds(AnchorGeometry.CUBE_75,0,0,0);c.begin(1,bounds);
  var access=new CoastTopologyCache.Access(){public boolean open(BlockPos p){return false;}public boolean dynamic(BlockPos p){return false;}};
  // The same Anchor can contain many dry/blocked faces, each with a zero-length path.
  for(int y=-20;y<=20;y++)for(int z=-10;z<=10;z++)for(int x=-10;x<=10;x++)
   assertEquals(0,c.path(new BlockPos(x,y,z),0,1,access).positions().length);
  assertTrue(c.paths()<=CoastTopologyCache.MAX_PATHS);assertEquals(0,c.references());
  assertEquals(0,c.path(BlockPos.ZERO,0,1,access).positions().length);
 }
}
