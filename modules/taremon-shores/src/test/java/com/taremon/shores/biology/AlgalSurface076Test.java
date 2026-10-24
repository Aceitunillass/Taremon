package com.taremon.shores.biology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
class AlgalSurface076Test {
  @Test void sharedFaceHasDisjointStableQuarterPlotsAndFiniteCapacity() {
    var plants=new ArrayList<SessileOrganism>();
    for(var morph:AlgalMorph.values()) {
      var o=MacroalgaeNight076Test.plant(morph);o.support=100;o.face=1;plants.add(o);
    }
    AlgalSurfaceLayout.allocate(plants);int occupied=0,total=0;
    var before=new HashMap<UUID,Integer>();
    for(var o:plants) {
      assertEquals(1,Integer.bitCount(o.surfaceMask));
      assertEquals(0,occupied&o.surfaceMask);occupied|=o.surfaceMask;
      total+=o.spaceCapacity;before.put(o.id,o.surfaceMask);
    }
    assertEquals(16,total);Collections.reverse(plants);AlgalSurfaceLayout.allocate(plants);
    for(var o:plants)assertEquals(before.get(o.id).intValue(),o.surfaceMask);
    for(var o:plants)o.biomass=o.spaceCapacity;
    AlgalSurfaceLayout.allocate(plants);occupied=0;
    for(var o:plants){assertEquals(0,occupied&o.surfaceMask);occupied|=o.surfaceMask;}
    assertEquals(65535,occupied);
    assertFalse(AlgalSurfaceLayout.available(plants,100,1));
    assertTrue(AlgalSurfaceLayout.available(plants,100,2));
  }
  @Test void overcrowdedLegacySaveNeverLosesOrganismsOrMassInLayout() {
    var plants=new ArrayList<SessileOrganism>();
    for(int n=0;n<30;n++) {
      var o=new SessileOrganism(new UUID(76,n),n,0,n,SessileOrganism.Kind.MACROALGAE);
      o.biomass=4;plants.add(o);
    }
    AlgalSurfaceLayout.allocate(plants);
    assertEquals(30,plants.size());assertEquals(120,plants.stream().mapToDouble(o->o.biomass).sum());
    assertEquals(16,plants.stream().mapToInt(o->Integer.bitCount(o.surfaceMask)).sum());
    for(var o:plants)assertEquals(4,o.spaceCapacity);
  }
  @Test void occupiedPlotsStopExpansionWithoutKillingOrCreatingMass() {
    var plants=new ArrayList<SessileOrganism>();
    for(int n=0;n<16;n++) {
      var o=new SessileOrganism(new UUID(76,n),n,0,n,SessileOrganism.Kind.MACROALGAE);
      plants.add(o);
    }
    AlgalSurfaceLayout.allocate(plants);var c=MacroalgaeNight076Test.water();
    for(var o:plants){o.advance(c,20,0,1,1,14./42,3);assertEquals(0,o.producerFlux.growth);assertTrue(o.health>.9);}
  }
  @Test void matureContinuousCoverMergesSheetsWithoutLosingAnyPlot() {
    for(var morph:AlgalMorph.values()) {
      var o=new BiologyNetwork.Individual(new UUID(76,0),(byte)0,76,0,0,0,(byte)1,16,1,(byte)0,1,(byte)morph.ordinal(),65535);
      int[] count={0};AlgalGeometry.emit(o,(g,c,t,m,x,u)->count[0]++);
      assertEquals(morph==AlgalMorph.CLADOPHORA?1:9,count[0]);
    }
  }
  @Test void croppedUvPreservesOneTexelPerNativePixelForEveryMorphAndPhenotype() {
    for(var morph:AlgalMorph.values())for(byte p=0;p<26;p++) {
      var o=new BiologyNetwork.Individual(new UUID(76,0),(byte)0,76,0,0,0,(byte)1,1,1,p,1,(byte)morph.ordinal(),1);
      var faces=new ArrayList<VisualFixture.Face>();
      AlgalGeometry.emit(o,(g,c,t,m,x,u)->faces.add(new VisualFixture.Face(g,c,t,m,x,u)));
      assertEquals(morph==AlgalMorph.CLADOPHORA?1:3,faces.size());
      for(var f:faces)for(int v=0;v<4;v++) {
        int w=(v+1)%4;double length=0,texels=0;
        for(int a=0;a<3;a++)length+=Math.pow(f.xyz()[v*3+a]-f.xyz()[w*3+a],2);
        for(int a=0;a<2;a++)texels+=Math.pow(f.uv()[v*2+a]-f.uv()[w*2+a],2);
        assertEquals(Math.sqrt(length),Math.sqrt(texels),1e-6);
      }
    }
  }
}
