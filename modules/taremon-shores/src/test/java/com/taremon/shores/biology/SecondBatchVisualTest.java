package com.taremon.shores.biology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
class SecondBatchVisualTest {
 private static final Gson GSON=new Gson();
 private static List<VisualFixture.Face> faces(BiologyNetwork.Individual o){var out=new ArrayList<VisualFixture.Face>();BiologyVisuals.organism(o,VisualFixture.GRASS,(g,c,t,m,xyz,uv)->out.add(new VisualFixture.Face(g,c,t,m,xyz,uv)));return out;}
 @Test void exportProductionCoralAndPropagules() throws Exception {
  var scenes=new LinkedHashMap<String,List<VisualFixture.Face>>();
  for(int seed=0;seed<12;seed++)scenes.put("seeded_coral_"+seed,VisualFixture.organism(true,12,1,seed));
  for(int kind=2;kind<=3;kind++){var f=faces(new BiologyNetwork.Individual(new UUID(1,kind),(byte)kind,7,0,0,0,(byte)1,.5f,1));assertFalse(f.isEmpty());scenes.put(kind==2?"algae_propagule":"coral_planula",f);}
  var dir=Path.of("build/validation");Files.createDirectories(dir);Files.writeString(dir.resolve("second-batch-faces.json"),GSON.toJson(scenes));
 }
 @Test void propaguleMotionStaysInsideCollisionReservation(){for(int kind=2;kind<=3;kind++)for(float x:new float[]{0,.017f,.039f}){var o=new BiologyNetwork.Individual(new UUID(1,kind),(byte)kind,37,x,.021f,0,(byte)1,.5f,1);for(var face:faces(o))for(int time=0;time<240;time+=3)for(int i=0;i<4;i++){var p=BiologyMotion.position(face.xyz()[i*3],face.xyz()[i*3+1],face.xyz()[i*3+2],face.motion(),time);assertTrue(Math.abs(p[0]-o.x())<=.30&&Math.abs(p[1]-o.y())<=.30&&Math.abs(p[2]-o.z())<=.30);}}}
 @Test void exportActualServerSettlementTrajectoriesWhenAvailable() throws Exception {
  var dir=Path.of("build/validation");for(String kind:List.of("macroalgae","coral")){var input=dir.resolve("reproduction-"+kind+".json");if(!Files.exists(input))continue;var frames=JsonParser.parseString(Files.readString(input)).getAsJsonArray();var output=new JsonArray();boolean larva=false,child=false;for(var f:frames){var frame=f.getAsJsonObject();var mesh=new ArrayList<VisualFixture.Face>();int adults=0;for(var raw:frame.getAsJsonArray("individuals")){var o=GSON.fromJson(raw,BiologyNetwork.Individual.class);if(o.kind()>=2)larva=true;else adults++;mesh.addAll(faces(o));}if(adults>1)child=true;var v=new JsonObject();v.add("tick",frame.get("tick"));v.add("faces",GSON.toJsonTree(mesh));output.add(v);}assertTrue(larva&&child,"Real server trajectory contains paid larva and new colony");Files.writeString(dir.resolve("reproduction-"+kind+"-faces.json"),output.toString());}
 }
}
