package com.taremon.shores.client;
import com.taremon.anchorlib.environmentmodule.client.WaterVisualMaterial;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class WaterVisualMaterialTest {
 @Test void preservesFluidAlphaAndEveryTintChannel(){int tint=0xFF1257BE;assertEquals(1,WaterVisualMaterial.alpha(tint));assertEquals(0x12/255f,WaterVisualMaterial.red(tint));assertEquals(0x57/255f,WaterVisualMaterial.green(tint));assertEquals(0xBE/255f,WaterVisualMaterial.blue(tint));assertEquals(0x80/255f,WaterVisualMaterial.alpha(0x801257BE));}
 @Test void matchesVanillaLightCombinationWithoutFullbright(){assertEquals(0xB00090,WaterVisualMaterial.light(0x300090,0xB00020));assertEquals(0,WaterVisualMaterial.light(0,0));assertEquals(0xF000F0,WaterVisualMaterial.light(0xF00000,0xF0));}
}
