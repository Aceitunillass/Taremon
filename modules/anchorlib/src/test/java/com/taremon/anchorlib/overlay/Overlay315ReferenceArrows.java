package com.taremon.anchorlib.overlay;
import com.taremon.anchorlib.environment.CellKey3D;
/** Cached cross-plane arrows aligned with real XYZ vectors; shader animates their shaft gaps. */
final class Overlay315ReferenceArrows {
 @FunctionalInterface public interface Consumer{void quad(float[] xyz,int color,float[] uv);}
 public static int segments(double strength){return 1+(int)Math.round(Math.max(0,Math.min(1,strength))*8);}
 private static double[] cross(double[] a,double[] b){return new double[]{a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]};}
 private static double[] normalized(double[] a){double n=Math.sqrt(a[0]*a[0]+a[1]*a[1]+a[2]*a[2]);return new double[]{a[0]/n,a[1]/n,a[2]/n};}
 private static double[] point(double[] center,double[] direction,double along,double[] side,double offset){return new double[]{center[0]+direction[0]*along+side[0]*offset,center[1]+direction[1]*along+side[1]*offset,center[2]+direction[2]*along+side[2]*offset};}
 private static void bar(double[] start,double[] end,double[] side,double width,int color,float u0,float u1,float strength,Consumer out){float[] xyz=new float[12];for(int i=0;i<4;i++){var p=i==0||i==3?start:end;double sign=i<2?-1:1;for(int axis=0;axis<3;axis++)xyz[i*3+axis]=(float)(p[axis]+side[axis]*width*sign);}out.quad(xyz,color,new float[]{u0,strength,u1,strength,u1,strength,u0,strength});}
 public static void visit(ClientOverlayCache cache,Consumer out){if(cache.vectors()==null)return;var buffer=cache.vectors();var shape=cache.geometry();var metric=(VectorMetric<?>)cache.registry().metric(cache.selection().metric());for(int i=0;i<shape.count();i++){if(!buffer.available(i))continue;long key=shape.key(i);double[] center={CellKey3D.x(key)*shape.cellSize(),CellKey3D.y(key)*shape.cellSize(),CellKey3D.z(key)*shape.cellSize()};double[] flow={buffer.component(i,0),buffer.component(i,1),buffer.component(i,2)};double strength=Math.sqrt(flow[0]*flow[0]+flow[1]*flow[1]+flow[2]*flow[2]);int color=0xdc000000|metric.gradient().color(buffer.temperature(i))&0xffffff;
   if(strength<1./32767){double[] direction={1,0,0};for(double[] side:new double[][]{{0,1,0},{0,0,1}})bar(point(center,direction,-.045,side,0),point(center,direction,.045,side,0),side,.045,color,-1,-1,0,out);continue;}
   var direction=normalized(flow);var side=normalized(cross(direction,Math.abs(direction[1])<.9?new double[]{0,1,0}:new double[]{1,0,0}));var other=cross(direction,side);float intensity=(float)Math.min(1,strength);for(double[] plane:new double[][]{side,other}){bar(point(center,direction,-.85,plane,0),point(center,direction,.58,plane,0),plane,.032,color,0,segments(strength),intensity,out);for(int sign:new int[]{-1,1})bar(point(center,direction,.95,plane,0),point(center,direction,.5,plane,sign*.24),plane,.04,color,-1,-1,intensity,out);}
  }}
 private Overlay315ReferenceArrows(){}
}
