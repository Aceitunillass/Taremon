package com.taremon.shores.biology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class OrganicTissueTest {
 @Test void serialBitesConserveFiniteBodyMassIncludingLastDamage(){double body=1,hp=10,total=0;for(int i=0;i<200;i++){double taken=OrganicTissue.removed(body,.05,hp);body-=taken;hp=Math.max(0,hp-.05);total+=taken;}assertEquals(1,total,1e-12);assertEquals(0,body,1e-12);}
 @Test void overkillCannotProduceMoreFoodThanRealTissue(){assertEquals(.2,OrganicTissue.removed(.2,100,1));assertEquals(0,OrganicTissue.removed(1,0,1));assertEquals(0,OrganicTissue.removed(1,Double.NaN,1));}
}
