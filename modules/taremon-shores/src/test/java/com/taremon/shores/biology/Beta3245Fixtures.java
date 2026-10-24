package com.taremon.shores.biology;
import java.util.*;
import com.taremon.anchorlib.environment.*;
public final class Beta3245Fixtures {
 public static BiologyVisuals.Seagrass grass(){return VisualFixture.GRASS;}
 public static BiologyNetwork.Cell cell(AnchorGeometry geometry,int index,int frame){
  long k=geometry.keyAtIndex(index);float x=CellKey3D.x(k)*3,y=CellKey3D.y(k)*3,z=CellKey3D.z(k)*3;
  var organisms=new ArrayList<BiologyNetwork.Individual>();
  organisms.add(new BiologyNetwork.Individual(new UUID(17,index),(byte)1,7349+index,x+.2f,y,z+.1f,(byte)(frame/19%6),2+(frame/11)%5,.5f+frame%7*.05f,(byte)(index%5),.8f));
  if(index%3==0)organisms.add(new BiologyNetwork.Individual(new UUID(18,index),(byte)0,883L+(long)x,x,y,z,(byte)1,.8f,.75f));
  if(index%5==0)organisms.add(new BiologyNetwork.Individual(new UUID(19,index),(byte)2,583L+(long)x,x+(float)Math.sin(frame*.03)*.2f,y+.3f,z,(byte)1,.5f,.85f));
  var variants=java.util.stream.IntStream.range(0,26).mapToObj(i->i<4?.25f:0f).toList();
  return new BiologyNetwork.Cell(index,frame,0x7ffffff,314159L+index,.65f,.8f,frame%9+3,frame%5+3,1,1,.8f,.7f,.5f,.7f,organisms,new BiologyNetwork.State(.2f,.9f,.6f,(byte)(frame/13%PlanktonBehavior.Activity.values().length)),BiologyNetwork.State.DEFAULT,variants,geometry);
 }
 private Beta3245Fixtures(){}
}
