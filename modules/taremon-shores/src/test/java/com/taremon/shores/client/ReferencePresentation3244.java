package com.taremon.shores.client;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.environment.CellKey3D;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import java.util.*;
/** Unmodified 3.24.4 View methods, copied for equivalence only; excluded from install JAR. */
final class ReferencePresentation3244 {
 public static final class View {
  public volatile BiologyNetwork.Snapshot header;public double visualClock,time;public final Map<Integer,BiologyNetwork.Cell> cells=new java.util.concurrent.ConcurrentHashMap<>(),before=new HashMap<>();private final Map<Integer,Double> changedAt=new HashMap<>();public final BiologyLighting lighting=new BiologyLighting();public final BiologyRenderer renderer=new BiologyRenderer();
  public final Map<UUID,BiologyNetwork.Individual> movingPrevious=new HashMap<>();
  public final Set<Integer> receivedInStream=new HashSet<>();public final Set<Integer> loadedCells=new HashSet<>();public final Map<Integer,BiologyTransit> transits=new LinkedHashMap<>();public long lastTransferSequence;
  public List<BiologyLayout.Bounds> reservations(){return transits.values().stream().map(t->t.corridor).toList();}
  public double pending(int index,boolean zoo){return transits.values().stream().filter(t->t.event.to()==index&&t.event.zoo()==zoo).mapToDouble(t->t.remaining(visualClock)).sum();}
  public float[] flowData(double clock){float[] data=new float[BiologyTransit.LIMIT*4];for(var t:transits.values()){t.uniforms(data,clock);var c=cells.get(t.event.to());double pending=pending(t.event.to(),t.event.zoo()),mass=c==null?0:t.event.zoo()?c.zoo():c.phyto();data[t.slot*4+3]*=(float)(pending>0?Math.min(1,mass/pending):0);}return data;}
  public List<BiologyLayout.Bounds> colonies(BiologyVisuals.Seagrass grass){var all=new ArrayList<BiologyLayout.Bounds>();for(var c:cells.values())if(!c.individuals().isEmpty())all.addAll(BiologyLayout.solid(c,grass));return all;}
  public void validateTransits(BiologyVisuals.Seagrass grass){if(transits.isEmpty())return;var solids=colonies(grass);if(transits.values().removeIf(t->solids.stream().anyMatch(t.corridor::intersects)))renderer.invalidate();}
  public void receiveTransfers(List<BiologyNetwork.Transfer> events,BiologyVisuals.Seagrass grass){validateTransits(grass);if(events.isEmpty())return;var solids=colonies(grass);for(var event:events){if(event.sequence()<=lastTransferSequence)continue;lastTransferSequence=event.sequence();before.remove(event.from());before.remove(event.to());renderer.invalidate();int slot=0;while(slot<BiologyTransit.LIMIT&&transits.containsKey(slot))slot++;if(slot==BiologyTransit.LIMIT)continue;var reserved=new ArrayList<BiologyLayout.Bounds>(reservations());reserved.addAll(solids);var transit=BiologyTransit.route(event,slot,visualClock,cells.get(event.from()),cells.get(event.to()),grass,reserved);if(transit!=null)transits.put(slot,transit);}}
  private BiologyNetwork.Cell presented(BiologyNetwork.Cell c){if(c==null)return null;return new BiologyNetwork.Cell(c.index(),c.revision(),c.waterMask(),c.seed(),c.salinity(),c.oxygen(),(float)Math.max(0,c.phyto()-pending(c.index(),false)),(float)Math.max(0,c.zoo()-pending(c.index(),true)),c.detritus(),c.abiotic(),c.condition(),c.potential(),c.composition(),c.phytoCondition(),c.individuals(),c.phytoState(),c.zooState(),c.zooVariants()).inGeometry(c.geometry());}
  void beginBlend(int index,BiologyNetwork.Cell previous){if(previous!=null)before.put(index,previous);changedAt.put(index,visualClock);}
  public BiologyNetwork.Cell visible(int index){return visible(index,visualClock);}
  public BiologyNetwork.Cell visible(int index,double renderClock){var c=presented(cells.get(index));var old=before.get(index);if(c==null)return null;if(old==null)old=c;double f=Math.min(1,Math.max(0,(renderClock-changedAt.getOrDefault(index,renderClock))/20));if(f>=1)return c;var organisms=new ArrayList<BiologyNetwork.Individual>();for(var o:c.individuals()){var prev=before.containsKey(index)?old.individuals().stream().filter(v->v.id().equals(o.id())).findFirst().orElse(movingPrevious.get(o.id())):movingPrevious.get(o.id());organisms.add(prev==null?o:new BiologyNetwork.Individual(o.id(),o.kind(),o.seed(),mix(prev.x(),o.x(),f),mix(prev.y(),o.y(),f),mix(prev.z(),o.z(),f),o.face(),mix(prev.biomass(),o.biomass(),f),mix(prev.condition(),o.condition(),f),o.phenotype()));}return new BiologyNetwork.Cell(c.index(),c.revision(),c.waterMask(),c.seed(),c.salinity(),c.oxygen(),mix(old.phyto(),c.phyto(),f),mix(old.zoo(),c.zoo(),f),c.detritus(),c.abiotic(),c.condition(),c.potential(),c.composition(),mix(old.phytoCondition(),c.phytoCondition(),f),organisms,c.phytoState(),c.zooState(),c.zooVariants()).inGeometry(c.geometry());}
 }
 private static float mix(float a,float b,double f){return (float)(a+(b-a)*f);}
}
