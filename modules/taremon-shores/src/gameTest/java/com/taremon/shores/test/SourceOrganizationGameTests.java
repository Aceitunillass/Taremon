package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.ShoreCreativeTab;
import com.taremon.shores.compat.RetiredContent;
import com.taremon.shores.compat.RetiredDecorationMigration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("taremon_cleanup_qa")
@PrefixGameTestTemplate(false)
public final class SourceOrganizationGameTests {
    @GameTest(template="empty", timeoutTicks=40)
    public static void retiredIdsLoadButAreAbsentFromCreative(GameTestHelper h) {
        var items = ShoreCreativeTab.items();
        for (var id : RetiredContent.DECORATIONS) {
            var key = ResourceLocation.fromNamespaceAndPath("taremon_shores", id);
            var block = BuiltInRegistries.BLOCK.get(key);
            h.assertTrue(RetiredContent.isDecoration(block.defaultBlockState()), "Saved block ID resolves: " + id);
            h.assertTrue(!items.contains(BuiltInRegistries.ITEM.get(key)), "No retired creative entry: " + id);
            for (boolean wet : new boolean[]{false, true}) {
                var state = block.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, wet);
                var saved = NbtUtils.writeBlockState(state);
                var restored = NbtUtils.readBlockState(h.getLevel().holderLookup(net.minecraft.core.registries.Registries.BLOCK), saved);
                h.assertTrue(restored == state, "Old palette state survives decode: " + id);
                h.assertTrue(RetiredContent.replacement(restored).is(wet ? Blocks.WATER : Blocks.AIR), "Correct migration: " + id);
            }
        }
        var oldLens = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("taremon_shores", "cell_inspector"));
        h.assertTrue(RetiredContent.isRetired(oldLens) && !items.contains(oldLens), "Cell Inspector is compatibility-only");
        h.assertTrue(items.contains(ShoreContent.FAUNA_INSPECTOR.get()), "Current inspector remains available");
        h.succeed();
    }

    @GameTest(template="empty", timeoutTicks=40)
    public static void loadedDecorationsMigrateOnceWithoutDestroyingWaterOrLivingShells(GameTestHelper h) {
        var dry = h.absolutePos(new BlockPos(2, 2, 2));
        var wet = dry.above();
        var key = ResourceLocation.fromNamespaceAndPath("taremon_shores", "clam_shell");
        var block = BuiltInRegistries.BLOCK.get(key);
        var level = h.getLevel();
        level.setBlockAndUpdate(dry, block.defaultBlockState());
        level.setBlockAndUpdate(wet, block.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        var shell = ShoreContent.SHELL.get().create(level);
        shell.kind("mollusk_shell");shell.step(shell.total());shell.setPos(dry.getX()+.5,dry.getY()+1,dry.getZ()+.5);
        level.addFreshEntity(shell);
        var identity = shell.getUUID();
        var chunk = level.getChunkAt(dry);
        RetiredDecorationMigration.loaded(new ChunkEvent.Load(chunk, false));
        h.runAfterDelay(2, () -> {
            h.assertTrue(level.getBlockState(dry).isAir(), "Dry decoration removed");
            h.assertTrue(level.getBlockState(wet).is(Blocks.WATER), "Source water preserved");
            h.assertTrue(RetiredDecorationMigration.migrateLoadedChunk(level, chunk) == 0, "Migration is idempotent");
            h.assertTrue(!shell.isRemoved() && identity.equals(shell.getUUID()), "Live shell entity is preserved");
            shell.discard();h.succeed();
        });
    }
}
