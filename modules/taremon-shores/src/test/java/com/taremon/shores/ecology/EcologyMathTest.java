package com.taremon.shores.ecology;
import com.taremon.anchorlib.identity.Guild;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.taremon.shores.ecology.EcologyMath.*;
class EcologyMathTest {
 @Test void cylinderIncludesCapsAndExcludesCorners(){assertTrue(contains(30,30,0));assertFalse(contains(30,0,30));assertFalse(contains(0,30.001,0));assertFalse(contains(30.001,0,0));}
 @Test void overlapUsesBothAxes(){assertTrue(intersects(60,60,0));assertFalse(intersects(60.001,0,0));assertFalse(intersects(0,60.001,0));assertFalse(intersects(43,0,43));}
 @Test void guildBandsMatchCanonicalBoundaries(){int[][] t={{7,16,20},{4,8,10},{5,9,11},{2,4,5},{3,7,9},{2,5,7}};int i=0;for(Guild g:ShoreGuilds.values()){int[] a=t[i++];assertEquals(Band.LOW,band(g,a[0]-1));assertEquals(Band.HEALTHY,band(g,a[0]));assertEquals(Band.HIGH,band(g,a[1]));assertEquals(Band.OVERPOPULATION,band(g,a[2]));}}
 @Test void shortageIsProportionalAndCannotCreateFood(){var s=settle(45,0,60);assertEquals(0,s.food());assertEquals(45,s.withdrawn());assertEquals(.75,s.ratio(),1e-12);assertEquals(0,s.reserve(),1e-12);}
 @Test void fractionalRationsConservePaidBudgetAcrossWindows(){int food=1000;double reserve=0,used=0;java.util.Random random=new java.util.Random(817);for(int i=0;i<5000;i++){double demand=random.nextDouble()*.19;var s=settle(food,reserve,demand);used+=demand*s.ratio();food=s.food();reserve=s.reserve();assertTrue(reserve>=-1e-9&&reserve<1.0000001);assertEquals(1000-food,used+reserve,1e-8);}assertTrue(food>=0);}
 @Test void emptyBudgetPaysNothing(){var s=settle(0,0,1000);assertEquals(0,s.ratio());assertEquals(0,s.withdrawn());}

 @Test void criticalThresholdsExcludeChonkyAttrition(){assertEquals(25,critical(ShoreGuilds.BIVALVE));assertEquals(13,critical(ShoreGuilds.GASTROPOD));assertEquals(15,critical(ShoreGuilds.HERMIT_CRAB));assertEquals(Integer.MAX_VALUE,critical(ShoreGuilds.CHONKY_SHRIMP));}
 @Test void bakedWorldMeshDoesNotChangeVoxelSizeWithOwner(){for(ShoreMorph m:ShoreMorph.values())assertEquals(1f,MorphFit.of(m).shellScale(),1e-6);assertEquals(1f,MorphFit.bodyScale(ShoreMorph.RAZOR_LIMPET),1e-6);}
}
