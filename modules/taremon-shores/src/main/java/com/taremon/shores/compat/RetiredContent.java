package com.taremon.shores.compat;

import com.taremon.shores.TaremonShores;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Saved registry IDs only. No creative entries, legacy models or tool behavior. */
public final class RetiredContent {
  public static final List<String> DECORATIONS =
      List.of(
          "clam_shell",
          "mussel_shell",
          "mollusk_shell",
          "sea_urchin",
          "murex_shell",
          "banded_dye_murex",
          "spiny_dye_murex",
          "dog_winkle_shell");
  private static final DeferredRegister.Blocks BLOCKS =
      DeferredRegister.createBlocks(TaremonShores.MOD_ID);
  private static final DeferredRegister.Items ITEMS =
      DeferredRegister.createItems(TaremonShores.MOD_ID);

  static {
    for (String id : DECORATIONS) {
      BLOCKS.register(id, Decoration::new);
      ITEMS.registerSimpleItem(id);
    }
    ITEMS.registerSimpleItem("cell_inspector");
  }

  private RetiredContent() {}

  public static void register(IEventBus bus) {
    BLOCKS.register(bus);
    ITEMS.register(bus);
    NeoForge.EVENT_BUS.addListener(RetiredDecorationMigration::loaded);
    NeoForge.EVENT_BUS.addListener(RetiredDecorationMigration::tick);
    NeoForge.EVENT_BUS.addListener(RetiredDecorationMigration::stopped);
  }

  public static boolean isRetired(Item item) {
    var id = BuiltInRegistries.ITEM.getKey(item);
    return id.getNamespace().equals(TaremonShores.MOD_ID)
        && (id.getPath().equals("cell_inspector") || DECORATIONS.contains(id.getPath()));
  }

  public static boolean isDecoration(BlockState state) {
    return state.getBlock() instanceof Decoration;
  }

  /** Preserve the source water that formerly shared a decorative block. */
  public static BlockState replacement(BlockState state) {
    if (!isDecoration(state)) return state;
    return state.getValue(BlockStateProperties.WATERLOGGED)
        ? Blocks.WATER.defaultBlockState()
        : Blocks.AIR.defaultBlockState();
  }

  private static final class Decoration extends Block implements SimpleWaterloggedBlock {
    private Decoration() {
      super(BlockBehaviour.Properties.of().noCollission().noOcclusion().strength(0));
      registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
      builder.add(BlockStateProperties.WATERLOGGED);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
      return state.getValue(BlockStateProperties.WATERLOGGED)
          ? Fluids.WATER.getSource(false)
          : Fluids.EMPTY.defaultFluidState();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
      return RenderShape.INVISIBLE;
    }
  }
}
