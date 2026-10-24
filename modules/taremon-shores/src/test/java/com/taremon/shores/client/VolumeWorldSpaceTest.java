package com.taremon.shores.client;
import com.taremon.anchorlib.environment.MarineCellGrid;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
/** Reproduces the missing camera rotation without a window or OpenGL context. */
class VolumeWorldSpaceTest {
 private static void same(Vector3f expected,Vector3f actual){assertEquals(expected.x,actual.x,1e-4);assertEquals(expected.y,actual.y,1e-4);assertEquals(expected.z,actual.z,1e-4);}
 @Test void rotatedCameraUsesTheRealViewMatrixAndDoesNotMutateIt(){
  var view=new Matrix4f().rotateY((float)(Math.PI/2)).rotateX(.3f);var before=new Matrix4f(view);
  var local=new Vector3f(6,9,-3);var result=VolumeOverlayRenderer.worldTransform(view,103,80,-207,93.5,85.5,-187.5).transformPosition(new Vector3f(local));
  same(view.transformPosition(new Vector3f(16,4,-22)),result);assertEquals(before,view);
 }
 @Test void flyingFarAndChangingHeightStillPlacesTheSameWorldVoxel(){
  int ax=-200,ay=64,az=117;var cell=new Vector3f(-12,18,9);
  for(var camera:new Vector3d[]{new Vector3d(-200.5,70,120),new Vector3d(140,160,-70)}){
   var relative=VolumeOverlayRenderer.worldTransform(new Matrix4f(),ax,ay,az,camera.x,camera.y,camera.z).transformPosition(new Vector3f(cell));
   same(new Vector3f(ax+.5f+cell.x,ay+.5f+cell.y,az+.5f+cell.z),relative.add((float)camera.x,(float)camera.y,(float)camera.z));
  }
 }
 @Test void adjacentVerticalVoxelsRemainThreeBlocksApartFromEveryCamera(){
  var view=new Matrix4f().rotateX(.7f).rotateY(-1.2f);var matrix=VolumeOverlayRenderer.worldTransform(view,400,72,60,500,200,-40);
  var low=matrix.transformPosition(new Vector3f(0,0,0));var high=matrix.transformPosition(new Vector3f(0,3,0));assertEquals(3,low.distance(high),1e-4);
 }
 @Test void worldBoundsContainEveryCompleteVoxelAtNegativeAndDistantAnchors(){
  for(int origin:new int[]{-20000000,0,20000000}){
   var bounds=VolumeOverlayRenderer.bounds(origin,80,-origin);
   assertEquals(63,bounds.maxX-bounds.minX);assertEquals(63,bounds.maxY-bounds.minY);assertEquals(63,bounds.maxZ-bounds.minZ);
   for(int i=0;i<com.taremon.shores.network.QuantizedVolume.COUNT;i++){
    long key=com.taremon.anchorlib.environment.MarineCellGrid.keyAtIndex(i);
    double x=origin+.5+3*com.taremon.anchorlib.environment.CellKey3D.x(key),y=80.5+3*com.taremon.anchorlib.environment.CellKey3D.y(key),z=-origin+.5+3*com.taremon.anchorlib.environment.CellKey3D.z(key);
    for(int sign:new int[]{-1,1})assertTrue(bounds.contains(x+sign*1.47,y+sign*1.47,z+sign*1.47));
   }
  }
 }
 @Test void wholeVolumeFrustumBoundsRemainVisibleWhenFlyingAwayAndAround(){
  var projection=new Matrix4f().perspective((float)Math.toRadians(70),16f/9,.05f,1024);
  var bounds=VolumeOverlayRenderer.bounds(0,80,0);
  for(var camera:new Vector3d[]{new Vector3d(0,80,64),new Vector3d(0,80,128),new Vector3d(0,80,256),new Vector3d(180,260,210),new Vector3d(-180,120,-210)}){
   var view=new Matrix4f().lookAt(0,0,0,(float)-camera.x,(float)(80.5-camera.y),(float)-camera.z,0,1,0);
   var frustum=new net.minecraft.client.renderer.culling.Frustum(view,projection);frustum.prepare(camera.x,camera.y,camera.z);
   assertTrue(frustum.isVisible(bounds));assertEquals(63,bounds.maxY-bounds.minY);
  }
 }
}
