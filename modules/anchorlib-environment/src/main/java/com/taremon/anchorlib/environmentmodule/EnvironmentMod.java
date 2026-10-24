package com.taremon.anchorlib.environmentmodule;

import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.NeoForge;
import com.taremon.anchorlib.environmentmodule.sky.*;
import com.taremon.anchorlib.environmentmodule.field.*;

@Mod("anchorlib_environment")
public final class EnvironmentMod {
  public EnvironmentMod(IEventBus b, ModContainer container) {
    container.registerConfig(
        net.neoforged.fml.config.ModConfig.Type.COMMON,
        LocalSunConfig.SPEC,
        "taremon-shores-common.toml");
    EnvironmentContent.register(b);
    com.taremon.anchorlib.environmentmodule.structure.ConstructionPolicy.install();
    b.addListener(EnvironmentMod::items);
    b.addListener(LocalSunNetwork::register);
    b.addListener(com.taremon.anchorlib.environmentmodule.ocean.OceanNetwork::register);
    NeoForge.EVENT_BUS.addListener(
        com.taremon.anchorlib.environmentmodule.ocean.OceanNetwork::tick);
    b.addListener(com.taremon.anchorlib.environmentmodule.structure.StructureNetwork::register);
    NeoForge.EVENT_BUS.addListener(com.taremon.anchorlib.environmentmodule.ocean.OceanNetwork::login);
    NeoForge.EVENT_BUS.addListener(com.taremon.anchorlib.environmentmodule.ocean.OceanNetwork::logout);
    NeoForge.EVENT_BUS.addListener(com.taremon.anchorlib.environmentmodule.ocean.OceanNetwork::dimension);
    NeoForge.EVENT_BUS.addListener(LocalSunNetwork::login);
    NeoForge.EVENT_BUS.addListener(LocalSunNetwork::dimension);
    NeoForge.EVENT_BUS.addListener(LocalSunNetwork::tick);
    NeoForge.EVENT_BUS.addListener(EnvironmentEvents::chunkLoad);
    NeoForge.EVENT_BUS.addListener(EnvironmentEvents::chunkUnload);
    NeoForge.EVENT_BUS.addListener(EnvironmentEvents::unload);
    NeoForge.EVENT_BUS.addListener(EnvironmentEvents::tags);
    NeoForge.EVENT_BUS.addListener(EnvironmentEvents::reload);
  }

  private static void items(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent e) {
    if (e.getTabKey() == net.minecraft.world.item.CreativeModeTabs.FUNCTIONAL_BLOCKS) {
      e.accept(EnvironmentContent.LOCAL_SUN_ITEM.get());
      e.accept(EnvironmentContent.TIDAL_MOON.get());
    }
  }
}
