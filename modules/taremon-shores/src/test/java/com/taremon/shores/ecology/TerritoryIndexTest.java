package com.taremon.shores.ecology;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TerritoryIndexTest {
 @Test void overlappingClaimsRetainBothOwnersAndUseMaximum(){var index=new TerritoryIndex();var a=new TerritoryDescriptor(new UUID(0,1));var b=new TerritoryDescriptor(new UUID(0,2));a.strength=.6;b.strength=.8;index.update(a,0,0,0);index.update(b,0,0,0);assertEquals(2,index.overlaps(0,0,0,0,null).size());assertEquals(.8,index.pressure(0,0,0,0,null));assertEquals(.6,index.pressure(0,0,0,0,b.owner));index.prune(id->id.equals(a.owner));assertEquals(1,index.size());assertEquals(.6,index.pressure(0,0,0,0,null));}
 @Test void falloffAndOwnershipSurviveNbt(){var a=new TerritoryDescriptor(new UUID(3,4));a.strength=.9;a.commitment=.7;a.broodRisk=.8;var b=TerritoryDescriptor.load(a.save());assertEquals(a.owner,b.owner);assertEquals(.9,b.pressure(0,0,0));assertEquals(.225,b.pressure(3,0,0),1e-12);assertEquals(0,b.pressure(6,0,0));assertEquals(.7,b.commitment);assertEquals(.8,b.broodRisk);}
 @Test void movingOrUnloadingOwnerLeavesNoGhostPressure(){var index=new TerritoryIndex();var a=new TerritoryDescriptor(new UUID(0,1));a.strength=1;index.update(a,0,0,0);a.x=20;index.update(a,0,0,0);assertEquals(0,index.pressure(0,0,0,0,null));index.prune(id->false);assertEquals(0,index.size());assertEquals(0,index.pressure(com.taremon.anchorlib.environment.CellKey3D.pack(6,0,0),20,0,0,null));}
}
