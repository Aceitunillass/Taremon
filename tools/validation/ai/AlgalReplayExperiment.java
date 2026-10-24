import com.taremon.shores.biology.*;
import net.minecraft.nbt.*;
import java.nio.file.*;
import java.util.*;
import com.google.gson.*;
/** Controlled physiological replay of recorded individuals/cells, not a full world run. */
public class AlgalReplayExperiment {
 public static void main(String[] args) throws Exception {
  var root=NbtIo.readCompressed(Path.of(args[0]),NbtAccounter.unlimitedHeap());
  var bio=root.getCompound("data").getList("Anchors",Tag.TAG_COMPOUND).getCompound(0).getCompound("Biology");
  var cells=new HashMap<Long,CellResources>();var list=bio.getList("Cells",Tag.TAG_COMPOUND);
  for(int i=0;i<list.size();i++){var t=list.getCompound(i);var c=CellResources.load(t);c.known=c.aquatic=c.oxygenKnown=true;c.waterVolume=Math.max(1,c.hydrology.referenceVolume);cells.put(t.getLong("Cell"),c);}
  var organisms=new ArrayList<SessileOrganism>();list=bio.getList("Individuals",Tag.TAG_COMPOUND);
  for(int i=0;i<list.size();i++)if(list.getCompound(i).getString("Kind").equals("MACROALGAE"))organisms.add(SessileOrganism.load(list.getCompound(i)));
  double initialMass=organisms.stream().mapToDouble(o->o.biomass).sum();double fixation=0;
  var rows=new JsonArray();var bean=(com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();long cpu=bean.getCurrentThreadCpuTime();
  for(int t=0;t<5600;t+=20){
   for(var o:organisms){if(o.health<=0)continue;var c=cells.get(o.cellKey);o.advance(c,20,0,.3,1,14./42,3);fixation+=o.producerFlux.externalFixation;}
   if(t%400==0||t==5580){var row=new JsonObject();row.addProperty("tick",t+20);row.addProperty("survivors",organisms.stream().filter(o->o.health>0&&o.biomass>=.001).count());row.addProperty("healthMean",organisms.stream().mapToDouble(o->o.health).average().orElse(0));row.addProperty("biomass",organisms.stream().mapToDouble(o->o.biomass).sum());rows.add(row);}
  }
  var out=new JsonObject();out.addProperty("componentCpuMs",(bean.getCurrentThreadCpuTime()-cpu)/1e6);out.addProperty("individuals",organisms.size());out.addProperty("initialPlantBiomass",initialMass);out.addProperty("externalFixation",fixation);out.addProperty("controlledLight",.3);out.addProperty("controlledTemperatureC",14);out.addProperty("controlledDepthMetres",3);out.addProperty("originalCellsAndIndividualPhysiology",true);out.addProperty("waterAndAttachmentAssumedValid",true);out.addProperty("fullWorldRun",false);out.add("samples",rows);System.out.println(out);
 }
}
