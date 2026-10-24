package com.taremon.anchorlib.biology.genetics;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
/** Anchor-owned, server-thread confined sharing of immutable DNA and derived profiles.
 * Mutable fractions and population state remain independent. No static population retention. */
public final class PopulationGenomeRegistry {
 private record Entry(WeakReference<Genome17> genome, WeakReference<GeneticProfile> profile) {}
 private final WeakHashMap<Genome17,Entry> entries=new WeakHashMap<>();
 PopulationGenetics.Cohort cohort(Genome17 genome,double fraction,GeneticProfile supplied) {
  var entry=entries.get(genome);
  var shared=entry==null?null:entry.genome.get();
  var profile=entry==null?null:entry.profile.get();
  if(shared==null)shared=genome;
  if(profile==null)profile=supplied==null?GeneticProfile.of(shared):supplied;
  if(entry==null||entry.genome.get()==null||entry.profile.get()==null)
   entries.put(shared,new Entry(new WeakReference<>(shared),new WeakReference<>(profile)));
  return new PopulationGenetics.Cohort(shared,fraction,profile);
 }
 public int registeredGenomes(){return entries.size();}
}
