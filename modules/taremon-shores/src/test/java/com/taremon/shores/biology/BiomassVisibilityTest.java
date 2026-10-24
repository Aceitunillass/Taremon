package com.taremon.shores.biology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class BiomassVisibilityTest {
 @Test void normalWaterHasNoMicroscopicGeometry(){for(var kind:BiomassVisibility.Kind.values())assertEquals(0,BiomassVisibility.band(kind,.5));}
 @Test void dissolvedMatterAlwaysInvisible(){for(double value:new double[]{0,.5,.99,1,100,Double.NaN})assertEquals(0,BiomassVisibility.band(BiomassVisibility.Kind.DISSOLVED,value));}
 @Test void bloomsRemainVisibleAndBounded(){for(var kind:new BiomassVisibility.Kind[]{BiomassVisibility.Kind.PHYTO,BiomassVisibility.Kind.ZOO,BiomassVisibility.Kind.DETRITUS}){int previous=0;for(int i=0;i<=10000;i++){int band=BiomassVisibility.band(kind,i/10000.);assertTrue(band>=previous&&band<=8);previous=band;}assertTrue(BiomassVisibility.count(kind,previous)>0);}}
 @Test void thresholdNoiseDoesNotToggleVisibleState(){int off=0,on=1;for(int i=0;i<1000;i++){double value=.90+(i%2==0?.0001:-.0001);off=BiomassVisibility.stableBand(BiomassVisibility.Kind.PHYTO,value,off);on=BiomassVisibility.stableBand(BiomassVisibility.Kind.PHYTO,value,on);assertEquals(0,off);assertEquals(1,on);}assertEquals(0,BiomassVisibility.stableBand(BiomassVisibility.Kind.PHYTO,.85,on));assertTrue(BiomassVisibility.stableBand(BiomassVisibility.Kind.PHYTO,.95,off)>0);}
 @Test void actualRendererLeavesNormalWaterClearAndShowsBloomWithoutMutatingStocks(){var stock=new CellResources(91);stock.known=stock.aquatic=true;stock.phyto=20;stock.zoo=8;stock.detritus=8;stock.abiotic=40;var saved=stock.save();assertTrue(VisualFixture.cell(BiologyTest.visual(20,8)).isEmpty());var bloom=VisualFixture.cell(BiologyTest.visual(2000,2000));assertFalse(bloom.isEmpty());assertTrue(bloom.size()<=36);assertTrue(bloom.stream().allMatch(f->f.texture().equals("taremon_shores:block/biomass_haze")));assertEquals(saved,stock.save());}
}
