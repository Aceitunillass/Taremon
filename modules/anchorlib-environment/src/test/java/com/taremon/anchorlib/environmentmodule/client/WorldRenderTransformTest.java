package com.taremon.anchorlib.environmentmodule.client;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import org.joml.*;
class WorldRenderTransformTest {
 @Test void cameraRotationAffectsAnchoredClouds(){var view=new Matrix4f().rotateY((float)java.lang.Math.PI/2);var input=new Matrix4f(view);var result=WorldRenderTransform.anchored(view,10,25,0,0,0,0).transformPosition(new Vector3f(0,0,0));assertEquals(0,result.x,1e-5);assertEquals(25,result.y,1e-5);assertEquals(-10,result.z,1e-5);assertEquals(input,view);}
 @Test void walkingCameraMovesCloudByInverseDisplacement(){var a=WorldRenderTransform.anchored(new Matrix4f(),100,25,100,96,0,96).transformPosition(new Vector3f(.0625f,0,0));var b=WorldRenderTransform.anchored(new Matrix4f(),100,25,100,97,0,96).transformPosition(new Vector3f(.0625f,0,0));assertEquals(1,a.x-b.x,1e-6);assertEquals(a.y,b.y);assertEquals(a.z,b.z);}
 @Test void distantWorldCoordinatesKeepMinecraftPixelPrecision(){double origin=28000000;var result=WorldRenderTransform.anchored(new Matrix4f(),origin,100,origin,origin,100,origin).transformPosition(new Vector3f(.0625f,0,.0625f));assertEquals(.0625,result.x,1e-8);assertEquals(.0625,result.z,1e-8);}
}
