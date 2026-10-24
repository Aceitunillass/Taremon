package com.taremon.anchorlib.biology.genetics;
import java.util.*;
import net.minecraft.nbt.*;
/** Save-local dictionary; IDs never refer to another save or session. */
public final class PopulationGenomeTable {
 private PopulationGenomeTable(){}
 public static final class Writer {
  private final Map<Genome17,Integer> ids=new LinkedHashMap<>();
  public int id(Genome17 genome){return ids.computeIfAbsent(genome,k->ids.size());}
  public int size(){return ids.size();}
  public CompoundTag save(){var t=new CompoundTag();t.putInt("Version",1);
   byte[] bytes=new byte[Math.multiplyExact(ids.size(),Genome17.LOCUS_COUNT)];
   ids.forEach((g,i)->g.writePacked(bytes,i*Genome17.LOCUS_COUNT));t.putByteArray("Genomes",bytes);return t;}
 }
 public static final class Reader {
  private final Genome17[] genomes;
  public Reader(CompoundTag t){
   if(t.getInt("Version")!=1||!t.contains("Genomes",Tag.TAG_BYTE_ARRAY))throw new IllegalArgumentException("Invalid genome dictionary");
   byte[] bytes=t.getByteArray("Genomes");
   if(bytes.length%Genome17.LOCUS_COUNT!=0)throw new IllegalArgumentException("Truncated genome dictionary");
   genomes=new Genome17[bytes.length/Genome17.LOCUS_COUNT];
   for(int i=0;i<genomes.length;i++)genomes[i]=Genome17.readPacked(bytes,i*Genome17.LOCUS_COUNT);
  }
  public Genome17 genome(int id){if(id<0||id>=genomes.length)throw new IllegalArgumentException("Missing genome reference "+id);return genomes[id];}
  public int size(){return genomes.length;}
 }
}
