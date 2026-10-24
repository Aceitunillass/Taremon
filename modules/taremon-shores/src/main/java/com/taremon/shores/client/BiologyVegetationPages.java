package com.taremon.shores.client;

import com.taremon.shores.client.BiologyGeometryCache.Face;
import java.util.*;
import net.minecraft.world.phys.AABB;

/** Pure, deterministic partitioning of opaque vegetation; never partitions translucent faces. */
final class BiologyVegetationPages {
  static final int TILE = 12, MAX_SPATIAL_PAGES = 128, MIN_SPATIAL_FACES = 1024;
  static final double SWAY_MARGIN = .35;
  record Page(int tile, int part, List<Face> faces, AABB bounds) {}

  static int tile(float x, float y, float z) {
    return ((int)Math.floor(x/TILE)&1023)
        | (((int)Math.floor(y/TILE)&1023)<<10)
        | (((int)Math.floor(z/TILE)&1023)<<20);
  }

  static AABB bounds(List<Face> faces) {
    double x=Double.POSITIVE_INFINITY,y=x,z=x,xx=-x,yy=-x,zz=-x;
    for(var f:faces) {
      // A flow offset is not bounded by the vegetation shader's local sway.
      if(f.motion().flow()>=0)return null;
      for(int i=0;i<4;i++) {
        x=Math.min(x,f.xyz()[3*i]);y=Math.min(y,f.xyz()[3*i+1]);z=Math.min(z,f.xyz()[3*i+2]);
        xx=Math.max(xx,f.xyz()[3*i]);yy=Math.max(yy,f.xyz()[3*i+1]);zz=Math.max(zz,f.xyz()[3*i+2]);
      }
    }
    return new AABB(x,y,z,xx,yy,zz).inflate(SWAY_MARGIN);
  }

  static List<Page> partition(List<Face> faces) {
    if(faces.isEmpty())return List.of();
    // Preserve the GLOBAL authored order as well as order inside a tile. Grouping
    // nonconsecutive equal tiles changes depth-tie winners even for opaque fronds.
    var parts=new LinkedHashMap<Integer,Integer>();var result=new ArrayList<Page>();
    if(faces.size()>=MIN_SPATIAL_FACES) {
      for(int start=0;start<faces.size();) {
        var first=faces.get(start);int key=tile(first.motion().x(),first.motion().y(),first.motion().z());
        int end=start+1;
        while(end<faces.size()&&end-start<BiologyRenderer.FACE_LIMIT) {
          var next=faces.get(end);
          if(tile(next.motion().x(),next.motion().y(),next.motion().z())!=key)break;
          end++;
        }
        int part=parts.getOrDefault(key,0);parts.put(key,part+1);
        var page=List.copyOf(faces.subList(start,end));result.add(new Page(key,part,page,bounds(page)));
        if(result.size()>MAX_SPATIAL_PAGES){result.clear();break;}
        start=end;
      }
    }
    if(result.isEmpty())for(int start=0,part=0;start<faces.size();start+=BiologyRenderer.FACE_LIMIT,part++) {
      var page=List.copyOf(faces.subList(start,Math.min(faces.size(),start+BiologyRenderer.FACE_LIMIT)));
      result.add(new Page(Integer.MIN_VALUE,part,page,bounds(page)));
    }
    return List.copyOf(result);
  }
  private BiologyVegetationPages(){}
}
