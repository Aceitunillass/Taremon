package com.taremon.shores.biology;
import java.util.UUID;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import net.minecraft.nbt.*;import net.minecraft.core.BlockPos;import com.taremon.shores.ecology.EcosystemData;import com.taremon.anchorlib.biology.genetics.*;
class RegistryStore0797Test {
 @Test void realCellsRoundTripThroughSharedDictionary(){
  var a=new BiologyStore(UUID.randomUUID());var c=a.cell(0);c.zoo=3;c.phyto=4;c.zooGenetics.reset(Genome17.baseline());c.phytoGenetics.reset(Genome17.baseline());
  assertSame(c.zooGenetics.cohorts().getFirst().genome(),c.phytoGenetics.cohorts().getFirst().genome());
  var tag=a.save();var b=new BiologyStore(UUID.randomUUID());b.load(tag,0);
  assertEquals(c.zoo,b.cell(0).zoo);assertEquals(c.phyto,b.cell(0).phyto);
  assertEquals(c.zooGenetics.save(),b.cell(0).zooGenetics.save());assertEquals(tag,b.save());
 }
 @Test void emptyCellSnapshotsDoNotCreateGenomes(){
  var a=new EcosystemData.Anchor(UUID.randomUUID(),BlockPos.ZERO);var c=a.biology.cell(0);var before=c.zooGenetics.save();
  for(int i=0;i<100;i++)assertEquals(0,BiologyNetwork.capture(a,0,c).zooVariants().stream().mapToDouble(Float::doubleValue).sum());
  assertEquals(before,c.zooGenetics.save());assertTrue(c.zooGenetics.inspectionCohorts().isEmpty());
  c.zoo=1;assertEquals(1,BiologyNetwork.capture(a,0,c).zooVariants().stream().mapToDouble(Float::doubleValue).sum(),1e-6);
 }
 @Test void ghostCellStocksAreRecoveredExactlyOnce(){
  var a=new BiologyStore(UUID.randomUUID());a.cell(0).detritus=7;var tag=a.save();var ghost=new CellResources(8);ghost.detritus=2;
  var row=ghost.save();row.putLong("Cell",Long.MIN_VALUE);tag.getList("Cells",Tag.TAG_COMPOUND).add(row);
  var b=new BiologyStore(UUID.randomUUID());b.load(tag,0);assertEquals(1,b.cells().size());assertEquals(9,b.cell(0).detritus);
  assertThrows(IllegalArgumentException.class,()->b.cell(Long.MIN_VALUE));var c=new BiologyStore(UUID.randomUUID());c.load(b.save(),0);assertEquals(9,c.cell(0).detritus);
 }
}
