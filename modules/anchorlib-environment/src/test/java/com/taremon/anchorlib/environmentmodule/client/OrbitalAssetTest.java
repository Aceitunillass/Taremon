package com.taremon.anchorlib.environmentmodule.client;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import com.google.gson.*;import java.nio.file.*;import javax.imageio.ImageIO;
class OrbitalAssetTest {
 @Test void orbitUsesNeutralOverlayInsteadOfDamageRed()throws Exception{String source=Files.readString(Path.of("src/main/java/com/taremon/anchorlib/environmentmodule/client/OrbitRenderer.java"));assertTrue(source.contains("OverlayTexture.NO_OVERLAY"));assertFalse(source.contains("setOverlay(0)"));}

 @Test void moonIsTexturedThreeDimensionalItem()throws Exception{var root=Path.of("src/main/resources/assets/anchorlib_environment");var model=JsonParser.parseString(Files.readString(root.resolve("models/item/tidal_moon.json"))).getAsJsonObject();assertEquals("minecraft:block/block",model.get("parent").getAsString());assertEquals(6,model.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces").size());var image=ImageIO.read(root.resolve("textures/block/tidal_moon.png").toFile());assertEquals(8,image.getWidth());var colors=new java.util.HashSet<Integer>();for(int y=0;y<8;y++)for(int x=0;x<8;x++){colors.add(image.getRGB(x,y));assertEquals(255,image.getRGB(x,y)>>>24);}assertTrue(colors.size()>10,"Actual crater/tonal texture, not snowball placeholder");}
}
