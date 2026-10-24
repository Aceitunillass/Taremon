package com.taremon.shores.biology;

import java.util.*;

/** Sixteen real quarter-block sites per supporting face. Local, deterministic, no population cull. */
public final class AlgalSurfaceLayout {
  private record Face(long block, int face) {}
  public static int demand(double mass) { return mass > 0 ? Math.min(16, (int)Math.ceil(mass)) : 0; }
  public static int fallback(long seed, double mass) {
    int mask=0;
    for(int n=0;n<demand(mass);n++) mask |= 1 << Math.floorMod((int)seed+n*5,16);
    return mask;
  }
  /** Existing sites survive ordinary growth/shrinkage. Extra capacity is shared, never double-spent. */
  public static void allocate(Collection<SessileOrganism> organisms) {
    Map<Face,List<SessileOrganism>> groups=new HashMap<>();
    for(var o:organisms) if(o.kind==SessileOrganism.Kind.MACROALGAE && o.skinHost==null && o.health>0)
      groups.computeIfAbsent(new Face(o.support,o.face), k->new ArrayList<>()).add(o);
    for(var group:groups.values()) {
      group.sort(Comparator.comparing(o->o.id));
      int occupied=0;
      for(var o:group) {
        int retained=o.surfaceMask & ~occupied & ~o.blockedSurfaceMask & 65535;
        while(Integer.bitCount(retained)>demand(o.biomass)) retained &= retained-1;
        o.surfaceMask=retained;occupied|=retained;
      }
      // Round-robin claims give distinct morphs room rather than painting them on top of one another.
      for(int pass=0;pass<16 && occupied!=65535;pass++) for(var o:group) {
        if(Integer.bitCount(o.surfaceMask)>=demand(o.biomass)) continue;
        int bit=next(occupied | o.blockedSurfaceMask,o.surfaceMask,o.visualSeed);
        o.surfaceMask|=bit;occupied|=bit;
      }
      Map<UUID,Integer> capacity=new HashMap<>();
      for(var o:group) capacity.put(o.id,o.surfaceMask);
      for(int pass=0;pass<16 && occupied!=65535;pass++) for(var o:group) {
        if(occupied==65535) break;
        int mask=capacity.get(o.id), bit=next(occupied | o.blockedSurfaceMask,mask,o.visualSeed);
        capacity.put(o.id,mask|bit);occupied|=bit;
      }
      for(var o:group) o.spaceCapacity=Math.max(o.biomass,Integer.bitCount(capacity.get(o.id)));
    }
  }
  private static int next(int occupied,int own,long seed) {
    int best=0,score=Integer.MIN_VALUE;
    for(int n=0;n<16;n++) if((occupied & (1<<n))==0) {
      int adjacent=0;
      if(n%4>0 && (own&(1<<(n-1)))!=0)adjacent++;
      if(n%4<3 && (own&(1<<(n+1)))!=0)adjacent++;
      if(n>3 && (own&(1<<(n-4)))!=0)adjacent++;
      if(n<12 && (own&(1<<(n+4)))!=0)adjacent++;
      int value=adjacent*256+(int)(BiologyStore.mix(seed+n)&255);
      if(value>score){score=value;best=1<<n;}
    }
    return best;
  }
  public static boolean available(Collection<SessileOrganism> local,long block,int face) {
    int demand=0;
    for(var o:local) if(o.skinHost==null && o.support==block && o.face==face && o.health>0) {
      if(o.kind!=SessileOrganism.Kind.MACROALGAE)continue;
      demand+=demand(o.biomass);
      if(demand>=16)return false;
    }
    return true;
  }

  public static net.minecraft.world.phys.AABB plot(double x,double y,double z,int face,int site,double height) {
    float loX=-.5f+(site%4)*.25f,loZ=-.5f+(site/4)*.25f;
    var b=BiologyLayout.Bounds.of(BiologyVisuals.orient(
        new float[]{loX,.001f,loZ,loX+.25f,(float)height,loZ+.25f},face,(float)x,(float)y,(float)z));
    return new net.minecraft.world.phys.AABB(b.x0(),b.y0(),b.z0(),b.x1(),b.y1(),b.z1());
  }

  /** Loaded local geometry, at most sixteen plots per support face; called on ecological updates. */
  public static int blocked(net.minecraft.server.level.ServerLevel l,
      com.taremon.shores.ecology.EcosystemData.Anchor a,
      SpatialEcosystem.Support s, boolean carpet) {
    var envelope=BiologyLayout.Bounds.of(BiologyVisuals.orient(new float[]{-.5f,.001f,-.5f,.5f,carpet?1/16f:1,.5f},
        s.face(),(float)s.x(),(float)s.y(),(float)s.z()));
    var around=new net.minecraft.world.phys.AABB(envelope.x0()+a.pos.getX(),envelope.y0()+a.pos.getY(),envelope.z0()+a.pos.getZ(),
        envelope.x1()+a.pos.getX(),envelope.y1()+a.pos.getY(),envelope.z1()+a.pos.getZ()).inflate(.001);
    var obstacles=new java.util.ArrayList<net.minecraft.world.phys.AABB>();
    for(var shape:l.getBlockCollisions(null,around)) obstacles.addAll(shape.toAabbs());
    for(var e:l.getEntities((net.minecraft.world.entity.Entity)null,around, e ->
        e instanceof com.taremon.shores.entity.PorousBody sponge && sponge.lifeMode()==0
        || e instanceof com.taremon.shores.entity.ModularBody cnidarian && !cnidarian.hosted()
            && cnidarian.lifeMode()==com.taremon.shores.biology.ModularFeeding.LifeMode.POLYP
        || e instanceof com.taremon.shores.reef.ReefEchinodermEntity reef && reef.settled())) {
      if(e instanceof com.taremon.shores.biology.CompoundCollisionBody body)
        obstacles.addAll(body.rigidCollisionBoxes());
      else obstacles.add(e.getBoundingBox());
    }
    for(var o:a.biology.organismsNear(s.x(),s.y(),s.z())) {
      if(o.kind!=SessileOrganism.Kind.CORAL || o.health<=0)continue;
      var v=new BiologyNetwork.Individual(o.id,(byte)1,o.visualSeed,(float)o.x,(float)o.y,(float)o.z,
          (byte)o.face,(float)o.biomass,1);
      var cell=new BiologyNetwork.Cell(a.geometry.index(o.cellKey),0,0,0,0,0,0,0,0,0,0,0,0,java.util.List.of(v)).inGeometry(a.geometry);
      for(var b:BiologyLayout.solid(cell,java.util.List::of))
        obstacles.add(new net.minecraft.world.phys.AABB(b.x0()+a.pos.getX(),b.y0()+a.pos.getY(),b.z0()+a.pos.getZ(),
            b.x1()+a.pos.getX(),b.y1()+a.pos.getY(),b.z1()+a.pos.getZ()));
    }
    int mask=0;
    for(int site=0;site<16;site++) {
      var box=plot(s.x(),s.y(),s.z(),s.face(),site,carpet?1./16:1).move(a.pos.getX(),a.pos.getY(),a.pos.getZ());
      if(!l.hasChunksAt(net.minecraft.core.BlockPos.containing(box.minX,box.minY,box.minZ),
          net.minecraft.core.BlockPos.containing(box.maxX,box.maxY,box.maxZ))
          || obstacles.stream().anyMatch(box::intersects))mask |= 1<<site;
    }
    return mask;
  }

  public static void refresh(net.minecraft.server.level.ServerLevel l,
      com.taremon.shores.ecology.EcosystemData.Anchor a,java.util.Collection<SessileOrganism> local) {
    var masks=new java.util.HashMap<String,Integer>();
    for(var o:local) if(o.kind==SessileOrganism.Kind.MACROALGAE && o.skinHost==null) {
      boolean carpet=o.algalMorph==AlgalMorph.CLADOPHORA;
      String key=o.support+":"+o.face+":"+carpet;
      o.blockedSurfaceMask=masks.computeIfAbsent(key,k->blocked(l,a,
          new SpatialEcosystem.Support(o.support,o.target,o.face,o.x,o.y,o.z),carpet));
    }
    allocate(local);
  }

  public static boolean available(java.util.Collection<SessileOrganism> local,long block,int face,int blocked) {
    int needed=0;
    for(var o:local) if(o.skinHost==null && o.support==block && o.face==face && o.health>0
        && o.kind==SessileOrganism.Kind.MACROALGAE) needed+=demand(o.biomass);
    return needed < 16-Integer.bitCount(blocked & 65535);
  }

  private AlgalSurfaceLayout(){}
}
