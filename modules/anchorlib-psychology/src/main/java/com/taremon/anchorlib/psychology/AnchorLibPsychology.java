package com.taremon.anchorlib.psychology;

import net.neoforged.fml.common.Mod;

@Mod("anchorlib_psychology")
public final class AnchorLibPsychology {
  public AnchorLibPsychology() {
    LearningPolicy.load(
        net.neoforged.fml.loading.FMLPaths.CONFIGDIR
            .get()
            .resolve("anchorlib-psychology-learning.properties"));
    com.taremon.anchorlib.biology.extension.BiologyExtensions.register(new PsychologyExtension());
  }
}
