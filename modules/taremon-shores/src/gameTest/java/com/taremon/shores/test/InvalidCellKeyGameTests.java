package com.taremon.shores.test;

import com.taremon.anchorlib.environment.AnchorGeometry;
import com.taremon.anchorlib.environment.CellKey3D;
import com.taremon.shores.ecology.EcosystemData;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("taremon_pre1_validation")
@PrefixGameTestTemplate(false)
public final class InvalidCellKeyGameTests {
  @GameTest(template="empty", templateNamespace="taremon_pre1_validation", timeoutTicks=30)
  public static void outsidePerceptionDoesNotScanOrCreateBiologyCells(GameTestHelper h) {
    for (var geometry : new AnchorGeometry[]{AnchorGeometry.LEGACY, AnchorGeometry.CUBE_75, AnchorGeometry.CUBE_93}) {
      var a = new EcosystemData.Anchor(UUID.randomUUID(), h.absolutePos(new BlockPos(32,20,32)), geometry);
      var spatial = a.spatial(h.getLevel());
      for (long invalid : new long[]{-1L, Long.MIN_VALUE, Long.MIN_VALUE | CellKey3D.pack(1,0,0)})
        h.assertTrue(spatial.request(invalid) == null, "Invalid key never enters spatial scan: " + invalid);
      h.assertTrue(spatial.scans == 0 && a.biology.cells().isEmpty(), "No scan, alias or new biology state");
      h.assertTrue(a.biology.geometry().index(CellKey3D.pack(-1,-1,-1)) >= 0, "Real signed coordinates preserved");
    }
    h.succeed();
  }
}
