package com.taremon.shores.test;
import com.taremon.shores.ecology.EcosystemData;
import com.taremon.shores.entity.FlightBody;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
/** QA support for asynchronous real beak contact, without forcing scene clocks. */
final class GullFeedingFixture {
  private static final java.util.Map<java.util.UUID, java.util.List<net.minecraft.world.level.ChunkPos>>
      forcedChunks = new java.util.HashMap<>();

  static void prepare(GameTestHelper h, EcosystemData.Anchor a, FlightBody parent, FlightBody chick) {
    a.simulationRate(0);
    var at = chick.blockPosition();
    // Far-world fixtures need entity-ticking chunks, not just blocks loaded by setBlock.
    var chunk = new net.minecraft.world.level.ChunkPos(at);
    var forced = forcedChunks.computeIfAbsent(a.id, id -> new java.util.ArrayList<>());
    for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
      if (h.getLevel().setChunkForced(chunk.x + x, chunk.z + z, true))
        forced.add(new net.minecraft.world.level.ChunkPos(chunk.x + x, chunk.z + z));
      h.getLevel().getChunk(chunk.x + x, chunk.z + z);
    }
    // A later chunk arrival anywhere in the Anchor invalidates its whole structural
    // snapshot. Author that finite QA geometry before starting the contact clock.
    for (int x = (a.pos.getX() + a.geometry.minBlock()) >> 4;
        x <= (a.pos.getX() + a.geometry.maxBlockExclusive() - 1) >> 4; x++)
      for (int z = (a.pos.getZ() + a.geometry.minBlock()) >> 4;
          z <= (a.pos.getZ() + a.geometry.maxBlockExclusive() - 1) >> 4; z++)
        h.getLevel().getChunk(x, z);
    for (int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) for(int y=-1;y<=2;y++)
      h.getLevel().setBlock(at.offset(x,y,z),(y==-1?Blocks.STONE:Blocks.AIR).defaultBlockState(),2);
    chick.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);chick.setYRot(0);chick.yHeadRot=0;
    parent.setPos(chick.position().add(0,0,18/16.));parent.setYRot(180);parent.yHeadRot=180;
    TerrainFixture.resume(h.getLevel(),a,2);
  }
  static void cleanup(GameTestHelper h, EcosystemData.Anchor a) {
    var forced = forcedChunks.remove(a.id);
    if (forced != null) for (var chunk : forced)
      h.getLevel().setChunkForced(chunk.x, chunk.z, false);
  }
  private GullFeedingFixture(){}
}
