package com.taremon.anchorlib.environmentmodule;
import com.taremon.anchorlib.environmentmodule.client.MeteorSurface;
import com.taremon.anchorlib.environmentmodule.sky.PlanetoidModel;
import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import static org.junit.jupiter.api.Assertions.*;
class MeteorTextureTest {
 @Test void meteorTexelsMatchThePhysicalMoonTexelSizeWithDistinctMaterials()throws Exception{
  var small=ImageIO.read(getClass().getResourceAsStream("/assets/anchorlib_environment/textures/block/meteor_copper_iron.png"));var large=ImageIO.read(getClass().getResourceAsStream("/assets/anchorlib_environment/textures/block/meteor_lunar_gold.png"));var moon=ImageIO.read(getClass().getResourceAsStream("/assets/anchorlib_environment/textures/block/tidal_moon.png"));assertEquals(moon.getWidth(),small.getWidth());assertEquals(moon.getWidth(),large.getWidth());boolean copper=false,iron=false,gold=false,lunar=false;
  for(int y=0;y<8;y++)for(int x=0;x<8;x++){int a=small.getRGB(x,y),b=large.getRGB(x,y);copper|=(a>>16&255)>(a>>8&255)*1.3;iron|=Math.abs((a>>16&255)-(a>>8&255))<15;gold|=(b>>16&255)>(b&255)*1.5;lunar|=(b&255)>=(b>>16&255);}
  assertTrue(copper&&iron&&gold&&lunar);assertNotEquals(small.getRGB(0,0),large.getRGB(0,0));
  for(int satellite=0;satellite<2;satellite++)for(var voxel:PlanetoidModel.voxels(satellite))for(int face=0;face<6;face++){var a=MeteorSurface.uv(voxel,face,0);var b=MeteorSurface.uv(voxel,face,2);assertEquals(.25,b[0]-a[0]);assertEquals(.25,b[1]-a[1]);double meteorWorldTexel=(1./16)/((b[0]-a[0])*small.getWidth()),moonWorldTexel=.25/moon.getWidth();assertEquals(moonWorldTexel,meteorWorldTexel);assertEquals(MeteorSurface.TEXEL_BLOCK_SIZE,meteorWorldTexel);for(int corner=0;corner<4;corner++){var uv=MeteorSurface.uv(voxel,face,corner);assertTrue(uv[0]>=0&&uv[0]<=1&&uv[1]>=0&&uv[1]<=1);}}

 }
}
