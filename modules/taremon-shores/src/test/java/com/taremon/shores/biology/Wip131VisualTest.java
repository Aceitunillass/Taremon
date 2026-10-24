package com.taremon.shores.biology;
import com.google.gson.*;
import com.taremon.shores.client.GullPose;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.security.MessageDigest;
import static org.junit.jupiter.api.Assertions.*;
class Wip131VisualTest {
 private byte[] bytes(String name)throws Exception{try(var in=getClass().getResourceAsStream("/assets/taremon_shores/"+name)){return Objects.requireNonNull(in).readAllBytes();}}
 @Test void inheritedPatternsRetainNativeClamAndMusselConstructionAndOriginalPalette()throws Exception{
  try(var baseline=new java.util.zip.ZipFile("../../art/reference/shell-phenotypes-native.zip")){
   for(String kind:List.of("clam_shell","mussel_shell")){
    String path="shell_growth/"+kind+".json";var old=JsonParser.parseReader(new java.io.InputStreamReader(baseline.getInputStream(baseline.getEntry(path)))).getAsJsonObject();var now=JsonParser.parseString(new String(bytes(path),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();assertEquals(old.get("count"),now.get("count"));assertEquals(old.get("hermit_fit"),now.get("hermit_fit"));var before=old.getAsJsonArray("voxels");var after=now.getAsJsonArray("voxels");assertEquals(before.size(),after.size());
    var original=javax.imageio.ImageIO.read(baseline.getInputStream(baseline.getEntry("textures/entity/"+kind+".png")));var current=javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes("textures/entity/"+kind+".png")));
    if(kind.equals("clam_shell")){assertEquals(old,now,"Original clam geometry and UV must remain exact");assertArrayEquals(original.getRGB(0,0,128,128,null,0,128),current.getRGB(0,0,128,128,null,0,128));continue;}
    for(int i=0;i<before.size();i++){var f=before.get(i).getAsJsonObject();var g=after.get(i).getAsJsonObject();for(String field:List.of("from","to","rotation","pivot","source","upper","pearl"))assertEquals(f.get(field),g.get(field),kind+" geometry "+i+" "+field);
     for(var entry:f.getAsJsonObject("uv").entrySet()){var uv=entry.getValue().getAsJsonArray();var target=g.getAsJsonObject("uv").getAsJsonArray(entry.getKey());int x=(int)((uv.get(0).getAsDouble()+uv.get(2).getAsDouble())/2),y=(int)((uv.get(1).getAsDouble()+uv.get(3).getAsDouble())/2);assertEquals(original.getRGB(x,y),current.getRGB(target.get(0).getAsInt(),target.get(1).getAsInt()),kind+" original pigment "+i);assertEquals(1,target.get(2).getAsDouble()-target.get(0).getAsDouble());assertEquals(1,target.get(3).getAsDouble()-target.get(1).getAsDouble());}
    }
   }
  }
 }
 @Test void hollowJuvenileValvesFitTheNativeBodyAndHaveNoDuplicatePlanes()throws Exception{
  for(String name:List.of("clam","mussel","oyster")){
   var d=JsonParser.parseString(new String(bytes("shell_growth/baby_"+name+"_shell.json"),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();int cap=d.get("juvenile_count").getAsInt();var seen=new HashSet<String>();boolean lower=false,upper=false;
   for(int i=0;i<cap;i++){var q=d.getAsJsonArray("voxels").get(i).getAsJsonObject();var a=q.getAsJsonArray("from");var b=q.getAsJsonArray("to");int zero=0;for(int j=0;j<3;j++){double side=b.get(j).getAsDouble()-a.get(j).getAsDouble();assertEquals(Math.floor(side),side);if(side==0)zero++;}assertEquals(1,zero);assertEquals(1,q.getAsJsonObject("uv").size());assertTrue(seen.add(a+":"+b+":"+q.get("upper")));lower|=!q.get("upper").getAsBoolean();upper|=q.get("upper").getAsBoolean();}
   assertTrue(lower&&upper);var cavity=d.getAsJsonArray("juvenile_cavity");var geo=JsonParser.parseString(new String(bytes("geo/baby/"+name+".geo.json"),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
   for(var bone:geo.getAsJsonArray("bones")){var bd=bone.getAsJsonObject();if(!Set.of("body","mantle").contains(bd.get("name").getAsString()))continue;for(var raw:bd.getAsJsonArray("cubes")){var c=raw.getAsJsonObject();for(int j=0;j<3;j++){double a=c.getAsJsonArray("origin").get(j).getAsDouble()+(j==1?0:8),b=a+c.getAsJsonArray("size").get(j).getAsDouble();assertTrue(a>cavity.get(j).getAsDouble()&&b<cavity.get(j+3).getAsDouble(),name+" body clearance axis "+j);}}}
  }
 }
 @Test void maturedJuvenileShellUsesTheOriginalWip12Asset(){for(var entry:Map.of("baby_clam_shell",52,"baby_mussel_shell",42,"baby_oyster_shell",34).entrySet()){String k=entry.getKey();int cap=entry.getValue();assertEquals(k,com.taremon.shores.client.ShellVisual.kind(k,true,true,cap));assertEquals("matured_"+k,com.taremon.shores.client.ShellVisual.kind(k,true,false,cap));assertEquals("matured_"+k,com.taremon.shores.client.ShellVisual.kind(k,false,false,cap+1));}}
 @Test void flightWingsExtendOutwardAfterGeckoXReflection(){for(int t=0;t<160;t++){var p=GullPose.at("FLIGHT",t,false,false);float l=p.get("left_wing").z(),r=p.get("right_wing").z();assertTrue(l<0&&r>0);assertEquals(-l,r);assertTrue(-4+4*Math.sin(l)<-4);assertTrue(4+4*Math.sin(r)>4);}}
 @Test void cushionIsNativeAndEggsAreLargerSeparatedAndRestAboveIt(){var surfaces=GullGeometry.cushion();assertEquals(6,surfaces.size());double maxY=surfaces.stream().flatMapToDouble(s->java.util.stream.IntStream.range(0,4).mapToDouble(i->s.xyz()[i*3+1])).max().orElseThrow();assertEquals(.25,maxY,.001);var one=GullGeometry.nest(1);assertEquals(5,one.stream().mapToInt(GullGeometry.Pixel::x).max().orElseThrow()-one.stream().mapToInt(GullGeometry.Pixel::x).min().orElseThrow()+1);assertEquals(6,one.stream().mapToInt(GullGeometry.Pixel::y).max().orElseThrow()-one.stream().mapToInt(GullGeometry.Pixel::y).min().orElseThrow()+1);var eggs=GullGeometry.nest(2);assertTrue(eggs.stream().allMatch(p->p.y()/16.0>maxY));assertEquals(eggs.size(),eggs.stream().map(p->p.x()+":"+p.y()+":"+p.z()).distinct().count());assertTrue(eggs.stream().noneMatch(p->p.x()==0||p.x()==1));}
}
