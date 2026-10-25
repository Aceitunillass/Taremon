package com.taremon.shores.biology;

import com.taremon.anchorlib.environment.CellKey3D;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/** Read-only broad phase, owned by one clearance operation; never reused after movement or release. */
final class PropaguleQuery {
  private record Entry(UUID id, AABB bounds) {}
  private final Collection<SessilePropagule> organisms;
  private final BlockPos origin;
  private final Map<Long,List<Entry>> buckets = new HashMap<>();
  private boolean indexed, finite = true;
  private int queries;
  long indexedOrganisms, candidateVisits;

  PropaguleQuery(Collection<SessilePropagule> organisms,BlockPos origin) {
    this.organisms=organisms;this.origin=origin;
  }

  private static int bucket(double x) { return (int)Math.floor(x/4); }
  private static boolean representable(int x) { return x>=CellKey3D.MIN && x<=CellKey3D.MAX; }
  private AABB bounds(SessilePropagule p) {
    return new AABB(origin.getX()+p.x-.25,origin.getY()+p.y-.25,origin.getZ()+p.z-.25,
        origin.getX()+p.x+.25,origin.getY()+p.y+.25,origin.getZ()+p.z+.25);
  }
  private void index() {
    if(indexed)return;indexed=true;
    for(var p:organisms) {
      indexedOrganisms++;
      int x=bucket(p.x),y=bucket(p.y),z=bucket(p.z);
      if(!Double.isFinite(p.x+p.y+p.z)||!representable(x)||!representable(y)||!representable(z)) {
        finite=false;continue;
      }
      buckets.computeIfAbsent(CellKey3D.pack(x,y,z),k->new ArrayList<>()).add(new Entry(p.id,bounds(p)));
    }
  }

  private boolean scan(AABB world,UUID ignore) {
    for(var p:organisms) {
      candidateVisits++;
      if(!p.id.equals(ignore)&&world.intersects(bounds(p)))return true;
    }
    return false;
  }

  boolean intersects(AABB world,UUID ignore) {
    if(organisms.isEmpty())return false;
    // A one-point movement segment must not pay to build an index for the entire cohort.
    if(!indexed && ++queries<4)return scan(world,ignore);
    index();
    double x0=world.minX-origin.getX(),x1=world.maxX-origin.getX(),
        y0=world.minY-origin.getY(),y1=world.maxY-origin.getY(),
        z0=world.minZ-origin.getZ(),z1=world.maxZ-origin.getZ();
    // An extra bucket conservatively includes roundoff at translated boundary coordinates.
    int X0=bucket(x0-.25)-1,X1=bucket(x1+.25)+1,
        Y0=bucket(y0-.25)-1,Y1=bucket(y1+.25)+1,
        Z0=bucket(z0-.25)-1,Z1=bucket(z1+.25)+1;
    if(!finite||!Double.isFinite(x0+x1+y0+y1+z0+z1)
        ||!representable(X0)||!representable(X1)||!representable(Y0)||!representable(Y1)
        ||!representable(Z0)||!representable(Z1)
        ||((long)X1-X0+1)>16||((long)Y1-Y0+1)>16||((long)Z1-Z0+1)>16) {
      return scan(world,ignore);
    }
    for(int x=X0;x<=X1;x++)for(int y=Y0;y<=Y1;y++)for(int z=Z0;z<=Z1;z++) {
      var list=buckets.get(CellKey3D.pack(x,y,z));if(list==null)continue;
      for(var p:list) {
        candidateVisits++;
        if(!p.id.equals(ignore)&&world.intersects(p.bounds))return true;
      }
    }
    return false;
  }
}
