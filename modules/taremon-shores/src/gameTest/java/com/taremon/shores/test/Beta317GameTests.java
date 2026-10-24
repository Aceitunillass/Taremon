package com.taremon.shores.test;
import com.taremon.shores.ecology.EcosystemData;import com.taremon.shores.overlay.ShoreOverlays;import com.taremon.anchorlib.environment.*;import net.minecraft.core.BlockPos;import net.minecraft.gametest.framework.*;import net.neoforged.neoforge.gametest.*;
@GameTestHolder("taremon_beta317_qa") @PrefixGameTestTemplate(false)
public final class Beta317GameTests {
 @GameTest(template="empty",templateNamespace="taremon_beta_qa",timeoutTicks=100)
 public static void newAnchorAndInspectorUse75WithoutShrinkingExisting93(GameTestHelper h){var data=EcosystemData.get(h.getLevel());var fresh=data.add(new BlockPos(50000,120,50000));var old=data.add(new BlockPos(50200,120,50000),AnchorGeometry.CUBE_93);h.assertTrue(fresh!=null&&old!=null,"Nonoverlapping native Anchors");h.assertTrue(fresh.geometry.equals(AnchorGeometry.CUBE_75)&&fresh.geometry.cellCount()==15625,"New Anchor uses actual 75 default");var overlay=ShoreOverlays.geometry(new ShoreOverlays.Context(h.getLevel(),fresh),"temperature");h.assertTrue(overlay.count()==15625&&overlay.box().sizeX()==75,"Inspector derives full 75 geometry");h.assertTrue(old.geometry.sideBlocks()==93&&old.geometry.cellCount()==29791,"Existing explicit geometry is preserved");data.remove(h.getLevel(),fresh.pos);data.remove(h.getLevel(),old.pos);h.succeed();}
}
