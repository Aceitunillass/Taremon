package com.taremon.shores.biology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.nio.file.*;
import com.google.gson.Gson;
class Wip12VisualTest {
 @Test void isolatedWaterUsesAllThreeAxesInsteadOfAnOrderedColumn() throws Exception {
  var base=BiologyTest.visual(0,1000);var c=new BiologyNetwork.Cell(base.index(),1,1<<13,719,.5f,0,0,1000,0,0,.7f,0,0,List.of());var layout=new BiologyLayout(c,VisualFixture.GRASS,List.of());var sites=new ArrayList<BiologyLayout.Site>();
  for(int i=0;i<22;i++){var site=layout.place(i%4,0,i,531);assertNotNull(site);sites.add(site);}
  for(int axis=0;axis<3;axis++){final int a=axis;assertTrue(sites.stream().map(s->a==0?s.x():a==1?s.y():s.z()).distinct().count()>4);}
  for(int i=0;i<sites.size();i++)for(int j=i+1;j<sites.size();j++)assertFalse(sites.get(i).bounds().intersects(sites.get(j).bounds()));
  var dir=Path.of("build/validation");Files.createDirectories(dir);Files.writeString(dir.resolve("wip12-isolated-water-faces.json"),new Gson().toJson(VisualFixture.cell(c)));
 }
 @Test void debrisMovesAndReservesItsSweptVolume(){var base=BiologyTest.visual(0,0);var c=new BiologyNetwork.Cell(base.index(),1,base.waterMask(),91,.5f,0,0,0,100,100,.7f,0,0,List.of());var face=VisualFixture.cell(c).stream().filter(f->f.group()>0).findFirst().orElseThrow();assertEquals(97,face.motion().type());var a=BiologyMotion.position(face.xyz()[0],face.xyz()[1],face.xyz()[2],face.motion(),0);var b=BiologyMotion.position(face.xyz()[0],face.xyz()[1],face.xyz()[2],face.motion(),15);assertFalse(Arrays.equals(a,b));}
 @Test void eggsHaveLongObservableDevelopmentAndPauseRetainsIt(){var b=new BroodRecord(new UUID(1,3),null,null,BroodRecord.Kind.HERMIT,com.taremon.anchorlib.biology.genetics.Genome17.baseline(),com.taremon.anchorlib.biology.genetics.Genome17.baseline(),4,1,true);b.advance(2400,1);assertEquals(.4,b.development,1e-9);assertTrue(b.next(Map.of(com.taremon.shores.ecology.ShoreMorph.HERMIT_CRAB,1.)).isEmpty());b.advance(0,1);assertEquals(.4,b.development,1e-9);b.advance(3600,1);assertEquals(BroodRecord.State.READY,b.state());}
 @Test void exportRuntimeEggsAndVisibleFertilization() throws Exception {var scenes=new LinkedHashMap<String,List<VisualFixture.Face>>();for(int time=0;time<80;time++){var faces=new ArrayList<VisualFixture.Face>();var pixels=new ArrayList<BiologyMesh.Pixel>();for(var p:ReproductionVisual.emission(time))pixels.add(new BiologyMesh.Pixel(1,p.x(),p.y(),p.z(),0xFF000000|p.color(),false));BiologyMesh.build(pixels,(g,c,xyz)->faces.add(new VisualFixture.Face(g,c,"white",new BiologyVisuals.Motion(0,0,0,0,0,0),xyz,new float[]{0,0,1,0,1,1,0,1})));scenes.put("emission_"+time,faces);}var faces=new ArrayList<VisualFixture.Face>();var pixels=new ArrayList<BiologyMesh.Pixel>();for(var p:ReproductionVisual.eggs(2,4,0))pixels.add(new BiologyMesh.Pixel(1,p.x(),p.y(),p.z(),0xFF000000|p.color(),false));BiologyMesh.build(pixels,(g,c,xyz)->faces.add(new VisualFixture.Face(g,c,"taremon_shores:entity/marine_egg_cluster",new BiologyVisuals.Motion(0,0,0,0,0,0),xyz,new float[]{0,0,1,0,1,1,0,1})));scenes.put("hermit_eggs",faces);var dir=Path.of("build/validation");Files.createDirectories(dir);Files.writeString(dir.resolve("wip12-reproductive-faces.json"),new Gson().toJson(scenes));assertNotEquals(ReproductionVisual.emission(0),ReproductionVisual.emission(20));assertTrue(com.taremon.shores.ecology.BivalveBehavior.opening("mussel_shell","COURTSHIP",false,0)>.3);}

}
