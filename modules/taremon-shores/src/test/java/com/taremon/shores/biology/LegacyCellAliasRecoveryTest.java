package com.taremon.shores.biology;

import com.taremon.anchorlib.environment.AnchorGeometry;
import com.taremon.anchorlib.environment.CellKey3D;
import java.util.UUID;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LegacyCellAliasRecoveryTest {
  @Test void canonicalAndHistoricalStocksSurviveExactlyOnceWithoutAcceptingLiveAliases() {
    for (var geometry : new AnchorGeometry[]{AnchorGeometry.LEGACY, AnchorGeometry.CUBE_75, AnchorGeometry.CUBE_93}) {
      long key = CellKey3D.pack(-1, 1, -1);
      var source = new BiologyStore(new UUID(0,1), geometry);
      source.cell(key).detritus = 7;
      var tag = source.save();
      var old = new CellResources(8); old.detritus = 2; old.phyto = 3;
      var row = old.save(); row.putLong("Cell", key | Long.MIN_VALUE);
      tag.getList("Cells", Tag.TAG_COMPOUND).add(row);
      var restored = new BiologyStore(new UUID(0,1), geometry); restored.load(tag, 0);
      assertEquals(1, restored.cells().size());
      assertEquals(9, restored.cell(key).detritus);
      assertEquals(3, restored.cell(key).phyto);
      assertThrows(IllegalArgumentException.class, () -> restored.cell(key | Long.MIN_VALUE));
      var saved = restored.save(); var twice = new BiologyStore(new UUID(0,1), geometry); twice.load(saved, 0);
      assertEquals(saved, twice.save());
    }
  }
}
