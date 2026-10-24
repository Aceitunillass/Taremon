package com.taremon.shores.ecology;
import com.taremon.anchorlib.biology.reproduction.AnimalReproduction;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import org.junit.jupiter.api.Test;
import net.minecraft.nbt.CompoundTag;
import com.taremon.anchorlib.biology.genetics.Genome17;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class AnimalReproductionTest {
 @Test void fertilizationAndReservedMaterialSurviveLoad(){var r=new AnimalReproduction();r.reservedMass=1;r.fertilize(Genome17.baseline(),new UUID(1,2),false);r.gestation=300;var tag=new CompoundTag();r.save(tag);var copy=new AnimalReproduction();copy.load(tag);assertTrue(copy.fertilized);assertEquals(r.donor,copy.donor);assertEquals(r.mate,copy.mate);assertEquals(1,copy.reservedMass);assertEquals(300,copy.gestation);copy.completed(400,new UUID(3,4));assertFalse(copy.fertilized);assertEquals(0,copy.reservedMass);assertEquals(0,copy.cooldownUntil);}
 @Test void adultMaturityActiveGestationAndPaidReservesGateInitiation(){var life=new AnimalLifeHistory(false,1);var r=new AnimalReproduction();assertTrue(r.ready(0,life,1,0,.01,1,1,0));assertTrue(r.ready(5000,life,.1,.9,1,0,1,1));double payment=life.sex()==AnimalLifeHistory.Sex.FEMALE?.8:.2;assertFalse(r.ready(5000,life,.1,.9,1,0,payment-.0001,1));assertTrue(r.ready(5000,life,.1,.9,1,0,payment,1));life.newborn();assertFalse(r.ready(5000,life,.1,.9,1,0,1,1));}
 @Test void legacyCooldownDoesNotBlockAdultAndGestationStillDoes(){var r=new AnimalReproduction();var life=new AnimalLifeHistory(false,2);r.cooldownUntil=12000;assertTrue(r.ready(0,life,1,0,.01,1,1,0));r.reservedMass=1;r.fertilize(Genome17.baseline(),new UUID(1,2),false);assertFalse(r.ready(0,life,0,1,1,0,1,1));var t=new CompoundTag();r.save(t);var copy=new AnimalReproduction();copy.load(t);assertTrue(copy.fertilized);assertEquals(0,copy.cooldownUntil);}
 @Test void reproductiveModifiersAreContinuousAndStrictlyPositive(){for(double x=0;x<=1;x+=.01){double good=com.taremon.anchorlib.biology.ai.NeedCurves.reproductiveDampening(0,1,0,1);double hungry=com.taremon.anchorlib.biology.ai.NeedCurves.reproductiveDampening(x,1,0,1);assertTrue(hungry>0&&hungry<=good);assertEquals(1-.9*x,hungry,1e-12);assertEquals(.1+.9*x,com.taremon.anchorlib.biology.ai.NeedCurves.reproductiveDampening(0,x,0,1),1e-12);assertEquals(1-.9*x,com.taremon.anchorlib.biology.ai.NeedCurves.reproductiveDampening(0,1,x,1),1e-12);assertEquals(.1+.9*x,com.taremon.anchorlib.biology.ai.NeedCurves.reproductiveDampening(0,1,0,x),1e-12);}}
}
