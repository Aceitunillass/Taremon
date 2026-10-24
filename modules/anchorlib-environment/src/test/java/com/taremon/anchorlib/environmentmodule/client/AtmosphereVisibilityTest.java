package com.taremon.anchorlib.environmentmodule.client;
import net.minecraft.world.level.material.FogType;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AtmosphereVisibilityTest {
 @Test void atmosphereOnlyPassesNeverBypassImmersedVisibility(){
  assertTrue(AtmosphereVisibility.visible(FogType.NONE));
  for(var medium: new FogType[]{FogType.WATER,FogType.LAVA,FogType.POWDER_SNOW})assertFalse(AtmosphereVisibility.visible(medium));
 }
}
