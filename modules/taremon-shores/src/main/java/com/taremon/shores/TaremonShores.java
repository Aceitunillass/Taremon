package com.taremon.shores;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(TaremonShores.MOD_ID)
public final class TaremonShores {
  public static final String MOD_ID = "taremon_shores";
  public static final String BUILD_ID = "0.7.9.7-OPT-20261022";

  public TaremonShores(IEventBus bus, net.neoforged.fml.ModContainer container) {
    org.slf4j.LoggerFactory.getLogger(TaremonShores.class)
        .info("TAREMON_SHORES_BUILD {}", container.getModInfo().getVersion());
    com.taremon.shores.environment.ShoreEnvironmentIntegration.install();
    com.taremon.shores.ecology.ShoreGuilds.bootstrap();
    com.taremon.shores.overlay.ShoreOverlays.bootstrap();
    ShoreContent.register(bus);
    com.taremon.shores.compat.RetiredContent.register(bus);
    com.taremon.shores.audio.ShoreSounds.register(bus);
    container.registerConfig(
        net.neoforged.fml.config.ModConfig.Type.CLIENT,
        com.taremon.shores.audio.ShoreAudioConfig.SPEC);
    com.taremon.shores.audio.whale.WhaleLanguage.get();
    com.taremon.shores.audio.FaunaAudio.install();
    ShoreEvents.register(bus);
  }
}
