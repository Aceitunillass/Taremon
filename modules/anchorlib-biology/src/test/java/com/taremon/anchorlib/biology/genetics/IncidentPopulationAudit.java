package com.taremon.anchorlib.biology.genetics;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.lang.management.ManagementFactory;
import net.minecraft.nbt.*;

/** Explicit audit against an anonymous extraction; not part of routine unit tests. */
public final class IncidentPopulationAudit {
  static long bytes(CompoundTag tag) throws IOException {
    var stream = new ByteArrayOutputStream();
    try (var out = new DataOutputStream(stream)) { NbtIo.write(tag, out); }
    return stream.size();
  }
  public static void main(String[] args) throws Exception {
    long oldBytes=0, newBytes=0, cohortCount=0;
    int count;
    var warm = new PopulationGenetics(7); warm.cohorts();
    for(int i=0;i<1000;i++) { bytes(warm.save()); bytes(PopulationStorage0797Test.legacy(warm)); }
    long started=System.nanoTime();
    var bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
    long thread=Thread.currentThread().threadId();
    long oldAllocation=0,newAllocation=0,oldNanos=0,newNanos=0;
    try(var in=new DataInputStream(Files.newInputStream(Path.of(args[0])))) {
      count=in.readInt();
      for(int p=0;p<count;p++) {
        long seed=in.readLong(), births=in.readLong(); double division=in.readDouble();
        int n=in.readInt(); byte[] data=in.readNBytes(n*25);
        if(data.length!=n*25)throw new EOFException();
        var legacy=new CompoundTag(); legacy.putInt("PopulationGeneticsVersion",1);
        legacy.putLong("Births",births); legacy.putDouble("DivisionMass",division);
        var list=new ListTag(); var buf=ByteBuffer.wrap(data);
        for(int i=0;i<n;i++) {
          var genome=Genome17.readPacked(data,buf.position()); buf.position(buf.position()+17);
          var row=new CompoundTag();row.put("Genome17",genome.save());row.putDouble("Fraction",buf.getDouble());list.add(row);
        }
        legacy.put("Cohorts",list);
        var old=new LegacyPopulationGenetics0795(seed);old.load(legacy);
        var fixed=new PopulationGenetics(seed);fixed.load(legacy);
        long before=bean.getThreadAllocatedBytes(thread),t=System.nanoTime();
        var oldSaved=old.save();oldNanos+=System.nanoTime()-t;
        oldAllocation+=bean.getThreadAllocatedBytes(thread)-before;
        before=bean.getThreadAllocatedBytes(thread);t=System.nanoTime();
        var newSaved=fixed.save();newNanos+=System.nanoTime()-t;
        newAllocation+=bean.getThreadAllocatedBytes(thread)-before;
        oldBytes+=bytes(oldSaved);newBytes+=bytes(newSaved);
        var restored=new PopulationGenetics(seed);restored.load(newSaved);
        var a=old.inspectionCohorts();var b=restored.inspectionCohorts();
        if(a.size()!=n||b.size()!=n)throw new AssertionError("Cohort count "+p);
        for(int i=0;i<n;i++) {
          if(!a.get(i).genome().equals(b.get(i).genome())
              || Double.doubleToLongBits(a.get(i).fraction())!=Double.doubleToLongBits(b.get(i).fraction())
              || !a.get(i).profile().equals(b.get(i).profile()))
            throw new AssertionError("Genetic mismatch "+p+":"+i);
        }
        if(!newSaved.equals(restored.save()))throw new AssertionError("State mismatch "+p);
        cohortCount+=n;
      }
      if(in.read()!=-1)throw new AssertionError("Trailing data");
    }
    System.out.printf(java.util.Locale.ROOT,
        "INCIDENT_AUDIT populations=%d cohorts=%d oldNBT=%d newNBT=%d oldSaveAllocated=%d newSaveAllocated=%d oldSaveMs=%.3f newSaveMs=%.3f totalSeconds=%.3f%n",
        count,cohortCount,oldBytes,newBytes,oldAllocation,newAllocation,oldNanos/1e6,newNanos/1e6,(System.nanoTime()-started)/1e9);
  }
}
