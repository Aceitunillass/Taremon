package com.taremon.anchorlib.biology.genetics;

import java.io.*;
import java.nio.file.*;
import java.lang.management.ManagementFactory;
import net.minecraft.nbt.*;

/** Whole saved-data I/O audit on a disposable copy. Never opens or ticks a world. */
public final class IncidentSaveAudit {
  static final class Counter extends OutputStream {
    long count;
    @Override public void write(int b) { count++; }
    @Override public void write(byte[] bytes,int from,int length) { count+=length; }
  }
  public static void main(String[] args) throws Exception {
    Path source=Path.of(args[0]), destination=Path.of(args[1]);
    if(source.toAbsolutePath().equals(destination.toAbsolutePath()))throw new IllegalArgumentException("Use a copy");
    long start=System.nanoTime();
    var nbt=NbtIo.readCompressed(source,NbtAccounter.unlimitedHeap());
    double readMs=(System.nanoTime()-start)/1e6;
    var countBefore=new Counter(); NbtIo.write(nbt,new DataOutputStream(countBefore));
    int populations=0;
    start=System.nanoTime();
    for(var rawAnchor:nbt.getCompound("data").getList("Anchors",Tag.TAG_COMPOUND)) {
      var anchor=(CompoundTag)rawAnchor;
      for(var rawCell:anchor.getCompound("Biology").getList("Cells",Tag.TAG_COMPOUND)) {
        var cell=(CompoundTag)rawCell;
        for(String field:new String[]{"PhytoGenetics","ZooGenetics"}) {
          var population=new PopulationGenetics(cell.getLong("Seed"));
          population.load(cell.getCompound(field)); cell.put(field,population.save());populations++;
        }
      }
    }
    double conversionMs=(System.nanoTime()-start)/1e6;
    var countAfter=new Counter(); NbtIo.write(nbt,new DataOutputStream(countAfter));
    start=System.nanoTime();NbtIo.writeCompressed(nbt,destination);
    double writeMs=(System.nanoTime()-start)/1e6;
    System.out.printf(java.util.Locale.ROOT,
        "WHOLE_SAVE_AUDIT populations=%d beforeRaw=%d afterRaw=%d beforeGzip=%d afterGzip=%d readOldMs=%.3f conversionMs=%.3f writeNewMs=%.3f%n",
        populations,countBefore.count,countAfter.count,Files.size(source),Files.size(destination),readMs,conversionMs,writeMs);
  }
}
