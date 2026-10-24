package com.taremon.anchorlib.biology.genetics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PopulationRegistry0797Test {
 @Test void sharesImmutableDataButNotPopulationState(){
  var r=new PopulationGenomeRegistry();var a=new PopulationGenetics(1,r);var b=new PopulationGenetics(2,r);
  a.reset(Genome17.baseline());b.reset(Genome17.baseline().with(Genome17.Locus.DRIVE_INTENSITY,5));
  assertSame(a.cohorts().getFirst().genome(),b.cohorts().getFirst().genome());
  assertSame(a.cohorts().getFirst().profile(),b.cohorts().getFirst().profile());
  var before=b.save();a.grow(3,10);assertEquals(before,b.save());
 }
 @Test void dictionaryPreservesEveryBitAndLegacyStillLoads(){
  var r=new PopulationGenomeRegistry();var a=new PopulationGenetics(3,r);a.cohorts();a.grow(2,10);
  var writer=new PopulationGenomeTable.Writer();var encoded=a.save(writer);
  var b=new PopulationGenetics(3,r);b.load(encoded,new PopulationGenomeTable.Reader(writer.save()));
  assertEquals(a.save(),b.save());a.grow(1.2,10);b.grow(1.2,10);assertEquals(a.save(),b.save());
  var legacy=new PopulationGenetics(4,r);legacy.load(a.save());assertEquals(a.save(),legacy.save());
 }
 @Test void invalidReferenceDoesNotPartiallyReplacePopulation(){
  var a=new PopulationGenetics(3);a.reset(Genome17.baseline());var before=a.save();
  var table=new PopulationGenomeTable.Writer();var tag=a.save(table);tag.putIntArray("GenomeIds",new int[]{7});
  assertThrows(IllegalArgumentException.class,()->a.load(tag,new PopulationGenomeTable.Reader(table.save())));assertEquals(before,a.save());
  assertThrows(IllegalArgumentException.class,()->a.load(tag));
 }
 @Test void pooledAndUnpooledSimulationRemainBitExactOverTransportGrowthAndReset(){
  var registry=new PopulationGenomeRegistry();var plain=new PopulationGenetics[]{new PopulationGenetics(1),new PopulationGenetics(2),new PopulationGenetics(3)};
  var shared=new PopulationGenetics[]{new PopulationGenetics(1,registry),new PopulationGenetics(2,registry),new PopulationGenetics(3,registry)};
  var random=new java.util.Random(79);
  for(int i=0;i<1000;i++) {
   int a=random.nextInt(3),b=(a+1+random.nextInt(2))%3;double weight=random.nextDouble();
   if(i%71==0){var g=Genome17.generate(random);plain[a].reset(g);shared[a].reset(g);}
   else if(i%3==0){plain[a].grow(weight*2,10);shared[a].grow(weight*2,10);}
   else{plain[a].mix(plain[b],weight);shared[a].mix(shared[b],weight);}
   for(int j=0;j<3;j++)assertEquals(plain[j].save(),shared[j].save(),"Step "+i+" population "+j);
  }
 }
}
