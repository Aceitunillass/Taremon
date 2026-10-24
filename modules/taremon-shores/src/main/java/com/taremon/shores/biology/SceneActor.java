package com.taremon.shores.biology;

import net.minecraft.nbt.CompoundTag;

public interface SceneActor {
  CoordinatedScene scene();

  CompoundTag sceneVisual();

  void sceneVisual(CompoundTag value);

  void sceneStop();

  void scenePose(String clip, String reason);

  void sceneFinished();
}
