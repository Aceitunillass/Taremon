package com.taremon.shores.biology;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import java.util.*;
import org.junit.jupiter.api.Test;
class ReproductiveGuildTest {
 @Test void hatchingCannotCrossCrabAndSeahorseGuilds(){for(var m:FaunaMorph.values())assertTrue(HatchingEnvironment.eligible(ReproductiveGuild.broodKind(m),m));assertEquals(ShoreGuilds.SYNGNATHID,FaunaMorph.SEAHORSE.guild());assertFalse(HatchingEnvironment.eligible(BroodRecord.Kind.HERMIT,FaunaMorph.SEAHORSE));assertFalse(HatchingEnvironment.eligible(BroodRecord.Kind.SYNGNATHID,FaunaMorph.SHORE_CRAB));assertFalse(HatchingEnvironment.eligible(BroodRecord.Kind.SYNGNATHID,ShoreMorph.HERMIT_CRAB));}
 @Test void oldPouchMigrationPreservesBiomassIdentityAndConsumedBirths(){var b=new BroodRecord(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),BroodRecord.Kind.HERMIT,Genome17.baseline(),Genome17.baseline(),4,1,true);b.mass=.75;b.consumed=1;b.age=5500;b.development=.9;b.lastUnits=88;var m=b.withKind(BroodRecord.Kind.SYNGNATHID);assertEquals(b.id,m.id);assertEquals(b.mother,m.mother);assertEquals(b.father,m.father);assertEquals(b.maternal.save(),m.maternal.save());assertEquals(b.paternal.save(),m.paternal.save());assertEquals(b.mass,m.mass);assertEquals(b.age,m.age);assertEquals(b.consumed,m.consumed);assertEquals(b.lastUnits,m.lastUnits);var loaded=BroodRecord.load(m.save());assertEquals(BroodRecord.Kind.SYNGNATHID,loaded.kind);assertEquals(m.mass,loaded.mass);assertEquals(m.consumed,loaded.consumed);}
}
