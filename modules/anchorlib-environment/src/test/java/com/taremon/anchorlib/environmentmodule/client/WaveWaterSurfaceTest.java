package com.taremon.anchorlib.environmentmodule.client;
import org.junit.jupiter.api.Test;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.core.BlockPos;
import java.lang.reflect.*;
import static org.junit.jupiter.api.Assertions.*;
class WaveWaterSurfaceTest {
 @Test void cachedCornerArithmeticMatchesTheActualVanillaRenderer()throws Exception{
  WeatherBufferLifecycleTest.bootstrap();var renderer=new LiquidBlockRenderer();var method=LiquidBlockRenderer.class.getDeclaredMethod("calculateAverageHeight",BlockAndTintGetter.class,net.minecraft.world.level.material.Fluid.class,float.class,float.class,float.class,BlockPos.class);method.setAccessible(true);
  for(int kind=0;kind<4;kind++){final int type=kind;var world=(BlockAndTintGetter)Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{BlockAndTintGetter.class},(o,m,args)->{if(m.getName().equals("getBlockState")){var p=(BlockPos)args[0];return (type>=2&&p.getY()==0||type==3&&p.getY()==1)?Blocks.WATER.defaultBlockState():type==1&&p.getY()==0?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState();}throw new UnsupportedOperationException(m.getName());});float diagonal=kind==0?0:kind==1?-1:kind==2?8/9f:1;
   for(float c:new float[]{1/9f,4/9f,8/9f})for(float a:new float[]{-1,0,1/9f,8/9f,1})for(float b:new float[]{-1,0,4/9f,8/9f,1})assertEquals(Float.floatToIntBits((float)method.invoke(renderer,world,Fluids.WATER,c,a,b,BlockPos.ZERO)),Float.floatToIntBits(WaveWaterSurface.corner(c,a,b,diagonal)));
  }assertEquals(1,WaveWaterSurface.corner(1,0,0,0));
 }
 @Test void anOuterVoidCornerNeedsARealSideStripBelowTheFlatWaveBase(){float own=8/9f;double corner=WaveWaterSurface.corner(own,0,0,0);assertTrue(own-corner>2./16);assertEquals(own*10/12,corner,1e-7);}
}
