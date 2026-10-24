package com.taremon.shores.biology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.overlay.ShoreOverlays;
import com.taremon.anchorlib.overlay.*;
import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.time.SimulationClock;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.RegistryAccess;
import io.netty.buffer.Unpooled;
import java.util.*;
import java.nio.file.*;
import com.google.gson.*;
class BiologyTest {
 static final long KEY=0;
 CellResources cell(){var c=new CellResources(531);c.aquatic=true;c.known=true;return c;}
 @Test void quantitiesRemainUnboundedByOverlayNormalization(){var c=cell();c.add(CellResources.Resource.ABIOTIC,400);assertEquals(400,c.abiotic);assertTrue(CellResources.normalize(c.abiotic)<1);assertTrue(CellResources.normalize(c.abiotic)>.9);}
 @Test void requestsCannotDrivePoolsNegative(){var c=cell();for(var r:CellResources.Resource.values()){c.add(r,10);assertEquals(10,c.take(r,20));assertEquals(0,c.amount(r));c.add(r,-20);assertEquals(0,c.amount(r));}}
 @Test void localFilteringDebitsBothPrecursorPools(){var c=cell();c.phyto=12;c.detritus=8;c.zoo=9;assertEquals(10,c.filter(10));assertEquals(6,c.phyto);assertEquals(4,c.detritus);assertEquals(9,c.zoo);assertEquals(10,c.filter(100));assertEquals(0,c.food());}
 @Test void cellsNeverBorrowFoodFromAnotherPool(){var s=new BiologyStore(UUID.randomUUID());s.cell(0).phyto=10;s.cell(MarineCellGrid.keyAtIndex(0)).phyto=80;assertEquals(10,s.cell(0).filter(50));assertEquals(80,s.cell(MarineCellGrid.keyAtIndex(0)).phyto);}
 @Test void phytoGrowthPaysAbioticAndPreservesMass(){var c=cell();c.abiotic=40;c.phyto=10;double before=c.mass();c.advance(100,true,0,.5);assertTrue(c.phyto>10);assertTrue(c.phytoFlux.cost>0);assertEquals(before+c.phytoFlux.externalFixation,c.mass(),1e-8);}
 @Test void darknessCannotCausePrimaryGrowth(){var c=cell();c.abiotic=40;c.phyto=10;c.advance(100,true,1,.5);assertTrue(c.phyto<10);assertTrue(c.detritus>0);}
 @Test void unavailableDepthCannotProducePhyto(){var c=cell();c.abiotic=40;c.phyto=10;c.advance(100,true,Double.NaN,.5);assertTrue(c.phyto<10);}
 @Test void zooConsumesPhytoRatherThanNutrients(){var a=cell();a.phyto=100;a.zoo=10;var b=cell();b.phyto=100;a.advance(100,true,1,.5);b.advance(100,true,1,.5);assertTrue(a.phyto<b.phyto);assertTrue(a.zoo>10);assertTrue(a.abiotic>0&&b.abiotic>0);}
 @Test void dryMortalityTransfersLivingMassToDetritus(){var c=cell();c.phyto=10;c.zoo=10;double total=c.mass();c.advance(100,false,0,.5);assertTrue(c.detritus>0);assertEquals(total,c.mass(),1e-9);}
 @Test void onlyDetritusSlowlyRecyclesToAbiotic(){var c=cell();c.detritus=10;c.abiotic=20;double total=c.mass();c.advance(100,false,Double.NaN,.5);assertTrue(c.abiotic>0);assertTrue(c.detritus<10&&c.abiotic>20);assertEquals(total,c.mass(),1e-9);}
 @Test void pauseFreezesAllResourceProgress(){var c=cell();c.abiotic=10;c.phyto=20;c.zoo=5;c.detritus=3;var saved=c.save();c.advance(0,true,0,1);assertEquals(saved,c.save());}
 @Test void saltRelaxationIsContinuousAndClockAware(){var c=cell();c.advance(0,true,0,1);assertEquals(.5,c.salinity);c.advance(10,true,0,1);assertTrue(c.salinity>.5&&c.salinity<1);}
 @Test void manyIndividualsShareCellWithoutMerging(){var s=new BiologyStore(UUID.randomUUID());var a=s.spawn(0,SessileOrganism.Kind.MACROALGAE);var b=s.spawn(0,SessileOrganism.Kind.MACROALGAE);var coral=s.spawn(0,SessileOrganism.Kind.CORAL);assertEquals(3,s.at(0).size());assertNotEquals(a.id,b.id);assertNotEquals(b.visualSeed,coral.visualSeed);}
 @Test void individualPersistenceRetainsIdentityAndPhysiology(){UUID id=UUID.randomUUID();var s=new BiologyStore(id);var o=s.spawn(0,SessileOrganism.Kind.CORAL);o.age=800;o.health=.7;o.energy=.4;o.happiness=.5;o.biomass=3.7;o.maturity=.6;o.visualCondition=.8;o.support=123;o.face=1;s.cell(0).phyto=37;var copy=new BiologyStore(id);copy.load(s.save(),400);var n=copy.get(o.id);assertNotNull(n);assertEquals(o.save(),n.save());assertEquals(37,copy.cell(0).phyto);assertNotEquals(o.id,copy.spawn(0,SessileOrganism.Kind.CORAL).id);}
 @Test void eachDeathCreditsTheCorrectMassExactlyOnceAcrossSaveLoad(){for(var kind:SessileOrganism.Kind.values()){UUID id=UUID.randomUUID();var s=new BiologyStore(id);var o=s.spawn(0,kind);o.biomass=12;assertTrue(s.die(o.id));assertFalse(s.die(o.id));var copy=new BiologyStore(id);copy.load(s.save(),0);assertFalse(copy.die(o.id));assertEquals(12,copy.cell(0).detritus);assertTrue(copy.organisms().isEmpty());}}
 @Test void pigmentLagsPhysiologyAndStopsAtPause(){var o=new SessileOrganism(UUID.randomUUID(),1,0,1,SessileOrganism.Kind.MACROALGAE);o.health=.1;o.energy=.1;o.happiness=.1;var c=cell();o.advance(c,20,0);assertTrue(o.visualCondition<1);assertTrue(o.visualCondition>o.targetCondition);double pigment=o.visualCondition;o.advance(c,0,1);assertEquals(pigment,o.visualCondition);}
 @Test void simulationRatesScaleAgeWithoutAdditionalScans(){for(int rate:new int[]{0,1,2,4,6}){var clock=new SimulationClock();clock.rate(rate);var o=new SessileOrganism(UUID.randomUUID(),1,0,1,SessileOrganism.Kind.MACROALGAE);var c=cell();c.abiotic=10000;for(int tick=0;tick<100;tick++){clock.advance(tick,true);o.advance(c,clock.delta(),0);}assertEquals(100*rate/2.0,o.age,1e-9);}}
 @Test void maturityAloneCannotProduceSpontaneousOffspring(){var s=new BiologyStore(UUID.randomUUID());var o=s.spawn(0,SessileOrganism.Kind.MACROALGAE);o.maturity=1;o.biomass=0;assertFalse(o.recruitmentPrepared());o.biomass=4;assertTrue(o.recruitmentPrepared());s.cell(0).abiotic=100;s.cell(0).aquatic=true;s.advance(0,100,true,0,.5);assertEquals(1,s.organisms().size());}
 @Test void oxygenUsesGenericScalarInfrastructure(){var oxygen=(ScalarMetric<ShoreOverlays.Context>)ShoreOverlays.REGISTRY.metric("oxygen");assertNotNull(oxygen);assertFalse(oxygen.label().fallback().contains("unavailable"));assertNull(ShoreOverlays.REGISTRY.metric("nutrients"));}
 @Test void depthAndEffectiveLightAreSeparateMetrics(){assertNotNull(ShoreOverlays.REGISTRY.metric("depth"));assertNotNull(ShoreOverlays.REGISTRY.metric("light"));assertNull(ShoreOverlays.REGISTRY.metric("photosynthetic_light"));}
 static BiologyNetwork.Cell visual(float phyto,float zoo){return new BiologyNetwork.Cell(MarineCellGrid.index(0),1,0x7ffffff,234,.5f,0,phyto,zoo,0,0,.7f,.3f,.4f,List.of());}
 static List<String> pixels(BiologyNetwork.Cell c){return VisualFixture.cell(c).stream().map(f->f.texture()+":"+Arrays.toString(f.xyz())+":"+f.color()).toList();}
 @Test void suspendedVisualsAreDeterministicAndDensityTracksBiomass(){assertEquals(pixels(visual(10,10)),pixels(visual(10,10)));assertTrue(pixels(visual(2000,2000)).size()>pixels(visual(1,1)).size());assertEquals(0,pixels(visual(0,0)).size());assertEquals(1.0/16,BiologyVisuals.PIXEL);}
 @Test void coralGrowthRevealsStableUnitsWithoutScaling(){var all=BiologyVisuals.coralUnits();assertEquals(12,all.size());var a=VisualFixture.organism(true,1,1,57);var b=VisualFixture.organism(true,3,1,57);assertTrue(b.size()>a.size());assertEquals(.25,BiologyVisuals.CORAL_UNIT);for(var f:b)for(float v:f.xyz())assertEquals(0,v*16-Math.rint(v*16),1e-8);}
 @Test void salinityAloneDeterminesWaterModifier(){assertEquals(0x132F57,BiologyVisuals.salinityColor(0));assertEquals(0x087F87,BiologyVisuals.salinityColor(1));assertNotEquals(BiologyVisuals.salinityColor(.5),BiologyVisuals.salinityColor(1));assertNotEquals(BiologyVisuals.vegetation(0),BiologyVisuals.vegetation(1));}
 @Test void compactSnapshotRoundTripsCellsAndPersistentVisualIdentity(){var cell=visual(100,8);var packet=new BiologyNetwork.Snapshot(UUID.randomUUID(),"test:world",-90,40,13,456,1,true,false,List.of(cell));var b=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);try{BiologyNetwork.Snapshot.CODEC.encode(b,packet);assertTrue(b.readableBytes()<200);assertEquals(packet,BiologyNetwork.Snapshot.CODEC.decode(b));}finally{b.release();}}
 @Test void duplicateSavedIndividualCannotDuplicateLifeOrMass(){UUID id=UUID.randomUUID();var s=new BiologyStore(id);var o=s.spawn(0,SessileOrganism.Kind.CORAL);var t=s.save();t.getList("Individuals",Tag.TAG_COMPOUND).add(o.save());var c=new BiologyStore(id);c.load(t,0);assertEquals(1,c.organisms().size());c.die(o.id);assertEquals(1,c.cell(0).detritus);}
 @Test void exportActualBiologyGeometryForOffscreenValidation() throws Exception {var colors=new JsonArray();for(double salt:new double[]{0,.2,.4,.6,.8,1})colors.add(BiologyVisuals.lerp(0x3F76E4,BiologyVisuals.salinityColor(salt),.7));Path path=Path.of("build/validation/salinity-colors.json");Files.createDirectories(path.getParent());Files.writeString(path,new Gson().toJson(colors));}
}
