package com.taremon.anchorlib.environmentmodule.sky;

import com.taremon.anchorlib.environmentmodule.EnvironmentContent;
import com.taremon.anchorlib.environmentmodule.EnvironmentAnchor;
import com.taremon.anchorlib.environmentmodule.EnvironmentHosts;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class LocalSunBlockEntity extends BlockEntity
    implements net.minecraft.world.MenuProvider {
  private final net.minecraft.world.SimpleContainer modules =
      new net.minecraft.world.SimpleContainer(1) {
        public void setChanged() {
          super.setChanged();
          moduleChanged();
        }
      };

  public net.minecraft.world.Container modules() {
    return modules;
  }

  private void moduleChanged() {
    if (level instanceof ServerLevel server && profile != null) {
      var a =
          EnvironmentHosts.anchors(server).stream()
              .filter(
                  v ->
                      v.contains(
                          worldPosition.getX() + .5,
                          worldPosition.getY() + .5,
                          worldPosition.getZ() + .5))
              .findFirst()
              .orElse(null);
      LocalSunData.get(server)
          .moon(
              worldPosition.asLong(),
              !modules.isEmpty(),
              a == null ? server.getGameTime() : a.clock().now());
      setChanged();
      server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }
  }

  public net.minecraft.network.chat.Component getDisplayName() {
    return net.minecraft.network.chat.Component.literal("Local Sun — Orbital Module");
  }

  public net.minecraft.world.inventory.AbstractContainerMenu createMenu(
      int id,
      net.minecraft.world.entity.player.Inventory inv,
      net.minecraft.world.entity.player.Player player) {
    return new OrbitalMenu(id, inv, worldPosition);
  }

  private LocalSkyProfile profile;
  private boolean lightChecked;

  public LocalSunBlockEntity(BlockPos pos, BlockState state) {
    super(EnvironmentContent.LOCAL_SUN_ENTITY.get(), pos, state);
  }

  public LocalSkyProfile profile() {
    return profile;
  }

  public void initialize() {
    if (!(level instanceof ServerLevel server) || profile != null) return;
    var anchor =
        EnvironmentHosts.anchors(server).stream()
            .filter(
                a ->
                    a.contains(
                        worldPosition.getX() + .5,
                        worldPosition.getY() + .5,
                        worldPosition.getZ() + .5))
            .min(java.util.Comparator.comparingDouble(a -> a.pos().distSqr(worldPosition)))
            .orElse(null);
    BlockPos center = anchor == null ? worldPosition : anchor.pos();
    int length = LocalSunConfig.DAY_LENGTH.get();
    profile =
        new LocalSkyProfile(
            worldPosition.asLong(),
            center.getX() + .5,
            center.getZ() + .5,
            LocalSunConfig.RADIUS.get(),
            LocalSunConfig.TRANSITION.get(),
            length,
            anchor == null ? server.getGameTime() : 0,
            anchor == null ? length / 4 : 0,
            anchor != null);
    setChanged();
    LocalSunData.get(server).put(profile);
    server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
  }

  public void refresh() {
    if (level instanceof ServerLevel server && server.getGameTime() % 20 == 0) {
      initialize();
      if (!lightChecked) {
        server.getChunkSource().getLightEngine().checkBlock(worldPosition);
        lightChecked = true;
      }
      if (profile != null) {
        var migrated = LocalSunData.bind(server, profile);
        if (!profile.equals(migrated)) {
          profile = migrated;
          setChanged();
          server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        LocalSunData.get(server).put(profile);
      }
    }
  }

  @Override
  protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
    super.saveAdditional(tag, provider);
    if (profile != null) tag.put("LocalSky", LocalSunData.encode(profile));
    if (!modules.isEmpty()) tag.put("OrbitalModule", modules.getItem(0).save(provider));
  }

  @Override
  protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
    super.loadAdditional(tag, provider);
    profile = null;
    modules.setItem(
        0,
        net.minecraft.world.item.ItemStack.parseOptional(
            provider, tag.getCompound("OrbitalModule")));
    if (tag.contains("LocalSky")) {
      try {
        var p = LocalSunData.decode(tag.getCompound("LocalSky"));
        profile =
            new LocalSkyProfile(
                worldPosition.asLong(),
                p.centerX(),
                p.centerZ(),
                p.radius(),
                p.transitionRadius(),
                p.localDayLengthTicks(),
                p.epoch(),
                p.offset(),
                p.anchorBound(),
                p.geometry());
      } catch (IllegalArgumentException ignored) {
      }
    }
  }

  @Override
  public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
    return saveWithoutMetadata(provider);
  }

  @Override
  public ClientboundBlockEntityDataPacket getUpdatePacket() {
    return ClientboundBlockEntityDataPacket.create(this);
  }
}
