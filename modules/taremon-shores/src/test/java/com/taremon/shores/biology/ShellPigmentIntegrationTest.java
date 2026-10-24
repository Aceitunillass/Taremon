package com.taremon.shores.biology;
import com.taremon.shores.genetics.ShellPhenotypes;
import com.google.gson.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ShellPigmentIntegrationTest {
 private static final String ROOT="/assets/taremon_shores/";
 private JsonObject data(String kind)throws Exception{try(var in=getClass().getResourceAsStream(ROOT+"shell_growth/"+kind+".json")){return JsonParser.parseString(new String(Objects.requireNonNull(in).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();}}
 @Test void everyInheritedBivalveAlleleResolvesAtEveryGrowthStage()throws Exception{for(String kind:List.of("clam_shell","mussel_shell","oyster_shell","razor_limpet_shell","sea_urchin")){
  var stages=new ArrayList<>(List.of(kind,"baby_"+kind));if(!kind.equals("razor_limpet_shell")&&!kind.equals("sea_urchin"))stages.add("matured_baby_"+kind);
  for(String stage:stages){var hashes=new HashSet<Integer>();for(char allele='A';allele<='Z';allele++){
   String texture=ShellPhenotypes.textureKind(stage,""+allele);try(var in=getClass().getResourceAsStream(ROOT+"textures/entity/"+texture+".png")){assertNotNull(in,texture);byte[] bytes=in.readAllBytes();hashes.add(Arrays.hashCode(bytes));var image=javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));assertEquals(128,image.getWidth());assertEquals(128,image.getHeight());}
  }assertEquals(4,hashes.size(),stage+" must have four distinct patterns");
   var one=javax.imageio.ImageIO.read(getClass().getResource(ROOT+"textures/entity/"+stage+"_p1.png"));var two=javax.imageio.ImageIO.read(getClass().getResource(ROOT+"textures/entity/"+stage+"_p2.png"));var differences=new HashSet<String>();for(int y=0;y<128;y++)for(int x=0;x<128;x++){int a=one.getRGB(x,y),b=two.getRGB(x,y);if((a>>>24)==0||(b>>>24)==0)continue;differences.add(((a>>16&255)-(b>>16&255))+":"+((a>>8&255)-(b>>8&255))+":"+((a&255)-(b&255)));}assertTrue(differences.size()>1,stage+" pigments must include pattern changes, not a uniform tint");}
 }}
 @Test void grownOysterUsesTheCorrectHingeWithoutLosingConstructionHistory()throws Exception{for(String kind:List.of("oyster_shell","matured_baby_oyster_shell","baby_oyster_shell")){var d=data(kind);double upper=-999,lower=-999;var voxels=d.getAsJsonArray("voxels");int limit=kind.equals("baby_oyster_shell")?d.get("juvenile_count").getAsInt():voxels.size();for(int i=0;i<limit;i++){var f=voxels.get(i).getAsJsonObject();if(f.get("pearl").getAsBoolean())continue;double rear=f.getAsJsonArray("to").get(2).getAsDouble();if(f.get("upper").getAsBoolean())upper=Math.max(upper,rear);else lower=Math.max(lower,rear);}assertEquals(lower,upper,kind+" rear valve edges must meet");assertEquals(upper,d.getAsJsonArray("hinge").get(2).getAsDouble());}assertEquals(882,data("matured_baby_oyster_shell").get("count").getAsInt());assertEquals(34,data("matured_baby_oyster_shell").get("juvenile_count").getAsInt());}
 @Test void phenotypeGeometryKeepsIndicesAndHasNativePixels()throws Exception{
  for(String kind:List.of("clam_shell","mussel_shell","oyster_shell","razor_limpet_shell","sea_urchin"))for(String prefix:List.of("","baby_","matured_baby_")){
   if(prefix.equals("matured_baby_")&&(kind.equals("sea_urchin")||kind.equals("razor_limpet_shell")))continue;
   String stage=prefix+kind;var base=data(stage);
   for(String allele:List.of("B","C","D")){
    String visual=ShellPhenotypes.geometryKind(stage,allele);assertEquals(ShellPhenotypes.textureKind(stage,allele),visual);var d=data(visual);assertEquals(base.get("count"),d.get("count"));assertEquals(base.get("hinge"),d.get("hinge"));assertEquals(base.get("juvenile_count"),d.get("juvenile_count"));
    var b=base.getAsJsonArray("voxels");var a=d.getAsJsonArray("voxels");assertEquals(b.size(),a.size());
    for(int n=0;n<a.size();n++){var f=a.get(n).getAsJsonObject();var old=b.get(n).getAsJsonObject();for(String k:List.of("from","to","source","upper","pearl","pivot","rotation"))assertEquals(old.get(k),f.get(k),visual+" fragment identity");
     var items=new ArrayList<JsonObject>();items.add(f);if(f.has("details"))for(var q:f.getAsJsonArray("details"))items.add(q.getAsJsonObject());
     for(var q:items){var uv=q==f?q.getAsJsonObject("uv"):new JsonObject();if(q!=f)uv.add(q.get("face").getAsString(),q.get("uv"));for(var e:uv.entrySet()){int i=e.getKey().equals("west")||e.getKey().equals("east")?2:0,j=e.getKey().equals("up")||e.getKey().equals("down")?2:1;var coords=e.getValue().getAsJsonArray();double w=q.getAsJsonArray("to").get(i).getAsDouble()-q.getAsJsonArray("from").get(i).getAsDouble(),h=q.getAsJsonArray("to").get(j).getAsDouble()-q.getAsJsonArray("from").get(j).getAsDouble();assertEquals(w,coords.get(2).getAsDouble()-coords.get(0).getAsDouble(),1e-8,visual+" native U");assertEquals(h,coords.get(3).getAsDouble()-coords.get(1).getAsDouble(),1e-8,visual+" native V");}}
    }
   }
  }
 }
}
