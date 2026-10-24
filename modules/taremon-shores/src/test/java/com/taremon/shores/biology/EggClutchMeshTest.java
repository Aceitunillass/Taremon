package com.taremon.shores.biology;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class EggClutchMeshTest {
 private static String signature(List<EggClutchMesh.Face> faces){var s=new StringBuilder();for(var f:faces)s.append(Arrays.toString(f.xyz())).append(Arrays.toString(f.uv())).append(f.color());return s.toString();}
 @Test void realBroodsRemainVolumetricStableAndBounded(){for(int kind:new int[]{0,1,2,3,8})for(boolean carried:new boolean[]{false,true})for(int count:new int[]{1,4,12,24}){
  var faces=EggClutchMesh.faces(kind,count,2,91,carried);assertFalse(faces.isEmpty());assertEquals(signature(faces),signature(EggClutchMesh.faces(kind,count,2,91,carried)));assertTrue(faces.size()<=24*60);
  var planes=new HashSet<String>();float minY=Float.MAX_VALUE,maxY=-Float.MAX_VALUE;
  for(var face:faces){var pts=new ArrayList<String>();for(int i=0;i<12;i+=3){pts.add(face.xyz()[i]+":"+face.xyz()[i+1]+":"+face.xyz()[i+2]);minY=Math.min(minY,face.xyz()[i+1]);maxY=Math.max(maxY,face.xyz()[i+1]);for(int j=0;j<3;j++)assertEquals(Math.rint(face.xyz()[i+j]*16),face.xyz()[i+j]*16,1e-6);}Collections.sort(pts);assertTrue(planes.add(pts.toString()),"No coincident reverse or internal face");for(float uv:face.uv())assertTrue(uv>=0&&uv<=1);}
  assertTrue(maxY-minY>=2f/16,"Carried eggs must also have volume");
 }}
 @Test void maturationChangesEmbryosWithoutChangingTheShape(){for(int kind:new int[]{1,2,3}){var fresh=EggClutchMesh.faces(kind,12,0,91,true);var late=EggClutchMesh.faces(kind,12,3,91,true);assertEquals(fresh.size(),late.size());for(int i=0;i<fresh.size();i++)assertArrayEquals(fresh.get(i).xyz(),late.get(i).xyz());assertNotEquals(signature(fresh),signature(late));}assertTrue(EggClutchMesh.faces(1,0,0,0,false).isEmpty());}
 @Test void exportProductionMeshForOffscreenPreview()throws Exception{var cases=new LinkedHashMap<String,List<EggClutchMesh.Face>>();cases.put("gastropod_fresh",EggClutchMesh.faces(1,4,0,91,false));cases.put("gastropod_developing",EggClutchMesh.faces(1,4,3,91,false));cases.put("hermit_carried",EggClutchMesh.faces(2,6,0,91,true));cases.put("shrimp_carried",EggClutchMesh.faces(3,6,2,91,true));cases.put("hagfish_capsules",EggClutchMesh.faces(8,4,2,91,false));var out=java.nio.file.Path.of("build/validation/shells-brood-mesh.json");java.nio.file.Files.createDirectories(out.getParent());java.nio.file.Files.writeString(out,new com.google.gson.Gson().toJson(cases));}
}
