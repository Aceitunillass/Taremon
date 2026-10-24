package com.taremon.shores.ecology;
import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.environment.*;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import java.util.*;
class MarineCellGridTest {
 MarineCellGrid grid(){return new MarineCellGrid(new GridScope("test:w",new UUID(0,1)),-17,50,13);}
 @Test void exact357By21Cells(){assertEquals(357,MarineCellGrid.horizontalCount());assertEquals(7497,MarineCellGrid.cellCount());var g=grid();int[] count={0};assertEquals(9261,g.visitCells(-10,-10,-10,10,10,10,10000,k->count[0]++));assertEquals(7497,count[0]);}
 @Test void indexedCellsAreUniqueAndIncludeAllLayers(){var keys=new HashSet<Long>();var ys=new HashSet<Integer>();for(int i=0;i<7497;i++){long k=MarineCellGrid.keyAtIndex(i);assertTrue(grid().containsCell(k));assertEquals(i,MarineCellGrid.index(k));keys.add(k);ys.add(CellKey3D.y(k));}assertEquals(7497,keys.size());assertEquals(21,ys.size());}
 @Test void onlyIntersectingSquaresArePresent(){for(int x=-11;x<=11;x++)for(int z=-11;z<=11;z++){double dx=Math.max(Math.abs(3*x)-1.5,0),dz=Math.max(Math.abs(3*z)-1.5,0);assertEquals(dx*dx+dz*dz<=900,MarineCellGrid.horizontal(x,z));}}
 @Test void everyOldDiskPointIsCovered(){var g=grid();for(double x=-30;x<=30;x+=.25)for(double z=-30;z<=30;z+=.25)if(x*x+z*z<=900)assertTrue(g.containsWorld(-16.5+x,50.5,13.5+z));}
 @Test void completeBoundaryCellsAreNeverClipped(){var g=grid();for(int i=0;i<7497;i++){long k=MarineCellGrid.keyAtIndex(i);for(int x=0;x<3;x++)for(int y=0;y<3;y++)for(int z=0;z<3;z++)assertTrue(g.containsWorld(g.layout().minX(k)+x+.5,g.layout().minY(k)+y+.5,g.layout().minZ(k)+z+.5));}}
 @Test void verticalMinus31AndPlus31Included(){var g=grid();assertTrue(g.containsWorld(-16.5,19.5,13.5));assertTrue(g.containsWorld(-16.5,81.5,13.5));assertFalse(g.containsWorld(-16.5,18.999,13.5));assertFalse(g.containsWorld(-16.5,82,13.5));}
 @Test void centralCellUsesAnchorNotWorldOrigin(){var g=grid();assertEquals(0,g.cellAt(-16.5,50.5,13.5));assertEquals(-18,g.layout().minX(0));assertEquals(49,g.layout().minY(0));assertEquals(12,g.layout().minZ(0));}
 @Test void yChangesIdentity(){var g=grid();assertNotEquals(g.cellAt(-16.5,50.5,13.5),g.cellAt(-16.5,53.5,13.5));}
 @Test void steppedContainsMatchesGridForBlockCenters(){var g=grid();for(int x=-35;x<=35;x++)for(int y=-35;y<=35;y++)for(int z=-35;z<=35;z++)assertEquals(g.containsWorld(-16.5+x,50.5+y,13.5+z),MarineCellGrid.contains(-17,50,13,-16.5+x,50.5+y,13.5+z));}
 @Test void overlapDetectsExpansionBeyondOld60(){assertTrue(MarineCellGrid.overlaps(0,0,0,61,0,0));assertTrue(MarineCellGrid.overlaps(0,0,0,0,62,0));assertFalse(MarineCellGrid.overlaps(0,0,0,63,0,0));assertFalse(MarineCellGrid.overlaps(0,0,0,0,63,0));}
 @Test void overlapIsSymmetricForOffLatticeAnchors(){for(int x=40;x<65;x++)for(int z=0;z<40;z+=7)assertEquals(MarineCellGrid.overlaps(-3,10,4,x,20,z),MarineCellGrid.overlaps(x,20,z,-3,10,4));}
 @Test void geometryLookupCannotReadWorld() throws Exception {var text=java.nio.file.Files.readString(java.nio.file.Path.of("../anchorlib/src/main/java/com/taremon/anchorlib/environment/MarineCellGrid.java"));assertFalse(text.contains("getChunk"));assertFalse(text.contains("getBlock"));}
}
