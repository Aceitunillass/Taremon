package com.taremon.shores.biology;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environmentmodule.sky.SolarClimate;
import com.taremon.shores.ecology.*;
import net.minecraft.core.*;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.buffer.Unpooled;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Same test compiled against each production version; output is compared byte-for-byte outside the JVM. */
class Beta3245GoldenTest {
 @Test void ecologyMealsSnapshotsAndReloadProduceDeterministicTrace()throws Exception{
  var output=Path.of("build/validation/beta3245/golden.bin");Files.createDirectories(output.getParent());
  try(var stream=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(output)))){
   for(var geometry:List.of(AnchorGeometry.LEGACY,AnchorGeometry.CUBE_75,AnchorGeometry.CUBE_93)){
    var a=new EcosystemData.Anchor(new UUID(7349,geometry.cellCount()),new BlockPos(0,96,0),geometry);
    for(int i=0;i<geometry.cellCount();i++){long key=geometry.keyAtIndex(i);var c=a.biology.cell(key);c.known=c.aquatic=c.oxygenKnown=true;c.waterVolume=27;c.phyto=3+i%13;c.zoo=2+i%7;c.abiotic=5+i%3;c.detritus=1+i%17;c.oxygen=.8;c.salinity=.65;
     if(i<128){var o=a.biology.spawn(key,i%2==0?SessileOrganism.Kind.CORAL:SessileOrganism.Kind.MACROALGAE);o.x=CellKey3D.x(key)*3+.5;o.y=CellKey3D.y(key)*3+.5;o.z=CellKey3D.z(key)*3+.5;o.biomass=2;}}
    long units=0;int cursor=0;
    for(int world=0;world<360;world++){
     int delta=world<30?0:world<90?1:world<180?2:world<270?6:0;units+=delta;
     for(int visit=0;visit<160;visit++){long key=geometry.keyAtIndex(cursor++%geometry.cellCount());var c=a.biology.cell(key);double dt=(units-c.lastUnits)/2.;c.lastUnits=units;if(delta==0)continue;
      a.biology.advance(key,dt,true,.1+(world%8)*.03,.65,.8,SolarClimate.Phase.DAY,.48);
      var neighbor=a.biology.cached(CellKey3D.neighbor(key,0,1));if(neighbor!=null)OxygenEcology.exchange(c,neighbor,dt);
     }
     if(world%20==0){long key=geometry.keyAtIndex((world*31)%geometry.cellCount());var requests=new ArrayList<LocalFeeding.FilterRequest>();for(var morph:ShoreMorph.values())for(boolean larval:new boolean[]{false,true})requests.add(new LocalFeeding.FilterRequest(morph,larval,.3));for(var meal:LocalFeeding.filterMeals(a.biology,key,requests)){stream.writeDouble(meal.mass());stream.writeDouble(meal.nutrition());stream.writeDouble(meal.assimilable());}}
     if(world%30==0){var cells=new ArrayList<BiologyNetwork.Cell>();for(int i=0;i<128;i++){long key=geometry.keyAtIndex((world*13+i)%geometry.cellCount());cells.add(BiologyNetwork.capture(a,key,a.biology.cell(key)));}var snapshot=new BiologyNetwork.Snapshot(a.id,"test:parity",0,96,0,units,delta/2f,world==0,false,cells,List.of(),geometry);var b=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);try{BiologyNetwork.Snapshot.CODEC.encode(b,snapshot);byte[] bytes=new byte[b.readableBytes()];b.getBytes(b.readerIndex(),bytes);stream.writeInt(bytes.length);stream.write(bytes);assertEquals(snapshot,BiologyNetwork.Snapshot.CODEC.decode(b));}finally{b.release();}}
    }
    var saved=a.biology.save();NbtIo.write(saved,stream);var reloaded=new BiologyStore(a.id,geometry);reloaded.load(saved,units);NbtIo.write(reloaded.save(),stream);
   }
  }
 }
}
