package com.taremon.shores.client;

import com.taremon.shores.entity.ShellEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;

/** A shell's light origin can enter a wall while most fragments stay outside it. */
final class ShellLighting {
  static int sample(ShellEntity shell, int original, float partial) {
    var level = shell.level();
    var origin = BlockPos.containing(shell.getLightProbePosition(partial));
    if (!level.getBlockState(origin).canOcclude()) return original;
    int block = LightTexture.block(original), sky = LightTexture.sky(original);
    for (var d : Direction.values()) {
      BlockPos p = origin.relative(d);
      if (!level.hasChunkAt(p) || level.getBlockState(p).canOcclude()) continue;
      int actual = LevelRenderer.getLightColor(level, p);
      block = Math.max(block, LightTexture.block(actual));
      sky = Math.max(sky, LightTexture.sky(actual));
    }
    return LightTexture.pack(block, sky);
  }
}
