package com.taremon.shores.client;

import com.taremon.shores.biology.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import java.util.*;

/** Packed sky/block light at actual animated sample positions, refreshed on bounded client ticks. */
public final class BiologyLighting {
  public static final int SAMPLE_BUDGET = 512, MAX_PROBES = 97 * 97 * 97;

  private record Key(int x, int y, int z) {}

  private static final class Probe {
    final float x, y, z;
    final BiologyVisuals.Motion motion;
    int light = -1;

    Probe(float x, float y, float z, BiologyVisuals.Motion m) {
      this.x = x;
      this.y = y;
      this.z = z;
      motion = m;
    }
  }

  /** Immutable geometry-to-probe mapping; mutable cached light arrays are never edited after publication. */
  static final class Batch {
    final List<Key> keys; final List<Probe> seeds; final int[] vertices;
    private BiologyLighting owner; private long revision=Long.MIN_VALUE;
    private int[] probeLights, vertexLights;
    Batch(List<Key> keys,List<Probe> seeds,int[] vertices) {this.keys=keys;this.seeds=seeds;this.vertices=vertices;}
  }

  private static net.minecraft.core.Direction rootFace(float x,float y,float z,BiologyVisuals.Motion m) {
    if(m.type()<1||m.type()>6)return null;
    var face=net.minecraft.core.Direction.from3DDataValue(m.type()-1);
    float height=(x-m.x())*face.getStepX()+(y-m.y())*face.getStepY()+(z-m.z())*face.getStepZ();
    return Math.abs(height)<1e-5f?face:null;
  }

  static Batch batch(List<BiologyGeometryCache.Face> faces) {return batch(faces,true);}
  static Batch registration(List<BiologyGeometryCache.Face> faces) {return batch(faces,false);}
  private static Batch batch(List<BiologyGeometryCache.Face> faces,boolean verticesNeeded) {
    var unique=new LinkedHashMap<Key,Integer>();var seeds=new ArrayList<Probe>();
    int[] vertices=new int[verticesNeeded?faces.size()*4:0];int vertex=0;
    for(var f:faces)for(int i=0;i<4;i++) {
      float x=f.xyz()[3*i],y=f.xyz()[3*i+1],z=f.xyz()[3*i+2];var m=f.motion();
      var root=rootFace(x,y,z,m);
      if(root!=null){x+=root.getStepX()/1024f;y+=root.getStepY()/1024f;z+=root.getStepZ()/1024f;}
      var key=new Key((int)Math.floor(x),(int)Math.floor(y),(int)Math.floor(z));
      var index=unique.get(key);
      if(index==null){index=unique.size();unique.put(key,index);seeds.add(new Probe(x,y,z,m));}
      if(verticesNeeded)vertices[vertex++]=index;
    }
    return new Batch(List.copyOf(unique.keySet()),List.copyOf(seeds),vertices);
  }

  void register(Batch batch) {
    if(BiologyRenderProfile.ENABLED)BiologyRenderProfile.probeRequests+=batch.keys.size();
    for(int i=0;i<batch.keys.size();i++) {
      var key=batch.keys.get(i);var p=probes.get(key);
      if(p==null&&probes.size()<MAX_PROBES) {
        p=previous.get(key);
        if(p==null){var seed=batch.seeds.get(i);p=new Probe(seed.x,seed.y,seed.z,seed.motion);}
        probes.put(key,p);
      }
      if(p==null)overflow=true;
    }
  }

  int[] lights(Batch batch) {
    if(batch.owner==this&&batch.revision==revision&&batch.vertexLights!=null)return batch.vertexLights;
    boolean changed=batch.owner!=this||batch.vertexLights==null;
    if(batch.probeLights==null)batch.probeLights=new int[batch.keys.size()];
    for(int i=0;i<batch.keys.size();i++) {
      var probe=probes.get(batch.keys.get(i));int value=probe==null?-1:probe.light;
      changed|=value!=batch.probeLights[i];batch.probeLights[i]=value;
    }
    if(changed) {
      int[] values=new int[batch.vertices.length];
      for(int i=0;i<values.length;i++)values[i]=batch.probeLights[batch.vertices[i]];
      batch.vertexLights=values;
    }
    batch.owner=this;batch.revision=revision;return batch.vertexLights;
  }

  private Map<Key, Probe> probes = new LinkedHashMap<>(), previous = Map.of();
  private final ArrayDeque<Key> pending = new ArrayDeque<>();
  private boolean overflow;
  public long revision;
  public int samples;

  public void begin() {
    overflow = false;
    previous = probes;
    probes = new LinkedHashMap<>();
  }

  public void end() {
    var queued = new HashSet<Key>();
    pending.removeIf(k -> !probes.containsKey(k) || !queued.add(k));
    for (var k : probes.keySet()) if (queued.add(k)) pending.addLast(k);
    previous = Map.of();
  }

  public void clear() {
    probes.clear();
    previous = Map.of();
    pending.clear();
    overflow = false;
    revision++;
  }

  public int size() {
    return probes.size();
  }

  public boolean ready() {
    return !overflow && probes.values().stream().allMatch(p -> p.light >= 0);
  }

  public void refresh(java.util.function.ToIntFunction<float[]> sampler, int budget) {
    for (int n = 0; n < Math.min(budget, pending.size()); n++) {
      var k = pending.removeFirst();
      pending.addLast(k);
      var p = probes.get(k);
      int value = sampler.applyAsInt(new float[] {p.x, p.y, p.z});
      if (value >= 0 && value != p.light) {
        p.light = value;
        revision++;
      }
    }
  }

  public int request(float x, float y, float z, BiologyVisuals.Motion m) {
    if(BiologyRenderProfile.ENABLED)BiologyRenderProfile.probeRequests++;
    var face=rootFace(x,y,z,m);
    if(face!=null) {
      x+=face.getStepX()/1024f;y+=face.getStepY()/1024f;z+=face.getStepZ()/1024f;
    }
    var key = new Key((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
    var p = probes.get(key);
    if (p == null && probes.size() < MAX_PROBES) {
      p = previous.get(key);
      if (p == null) p = new Probe(x, y, z, m);
      probes.put(key, p);
    }
    if (p == null) overflow = true;
    return p == null ? -1 : p.light;
  }

  private boolean sample(BiologyClient.View view) {
    var mc = Minecraft.getInstance();
    if (mc.level == null || pending.isEmpty() || samples >= probes.size()) return false;
    var key = pending.remove();
    pending.add(key);
    var p = probes.get(key);
    var pos = BiologyMotion.position(p.x, p.y, p.z, p.motion, view.time % 24000);
    if (p.motion.flow() >= 0) {
      var transit = view.transits.get(p.motion.flow());
      if (transit != null) {
        var offset = transit.offset(view.visualClock);
        for (int a = 0; a < 3; a++) pos[a] += offset[a];
      }
    }
    var h = view.header;
    var block = BlockPos.containing(h.x() + pos[0], h.y() + pos[1], h.z() + pos[2]);
    int light = -1;
    if (mc.level.hasChunk(block.getX() >> 4, block.getZ() >> 4))
      light = LevelRenderer.getLightColor(mc.level, block);
    samples++;
    if(BiologyRenderProfile.ENABLED)BiologyRenderProfile.probeSamples++;
    if (light >= 0 && light != p.light) {
      p.light = light;
      revision++;
    }
    return true;
  }

  public static void tick(Collection<BiologyClient.View> views) {
    var list = views.stream().filter(v -> v.header != null && v.lighting.size() > 0).toList();
    if (list.isEmpty()) return;
    for (var v : list) v.lighting.samples = 0;
    int start = Math.floorMod((int) BiologyClient.ticks, list.size());
    for (int n = 0; n < SAMPLE_BUDGET; n++)
      list.get((n + start) % list.size()).lighting.sample(list.get((n + start) % list.size()));
  }
}
