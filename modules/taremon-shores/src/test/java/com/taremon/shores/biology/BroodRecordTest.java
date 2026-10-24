package com.taremon.shores.biology;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.shores.ecology.*;
import com.taremon.shores.genetics.*;import com.taremon.anchorlib.biology.genetics.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class BroodRecordTest {
 BroodRecord brood(boolean sexual){return new BroodRecord(new UUID(1,2),new UUID(3,4),null,BroodRecord.Kind.CHONKY,Genome17.baseline(),Genome17.baseline(),4,1,sexual);}
 @Test void noArbitraryAssignmentBeforeReadyOrWithoutHabitat(){var b=brood(true);assertTrue(b.next(Map.of(ShoreMorph.CHONKY_SHRIMP,1.)).isEmpty());b.advance(2400,0);assertTrue(b.next(Map.of(ShoreMorph.CHONKY_SHRIMP,1.)).isEmpty());b.advance(6000,1);assertTrue(b.next(Map.of(ShoreMorph.CHONKY_SHRIMP,0.)).isEmpty());}
 @Test void hatchingIsStablePerIndexAndCannotRepeatAcrossSaveLoad(){var b=brood(true);b.advance(6000,1);var weights=Map.of(ShoreMorph.CHONKY_SHRIMP,1.);var first=b.next(weights).orElseThrow();assertEquals(first,b.next(weights).orElseThrow());assertEquals(.25,first.mass());b.consume(first);var copy=BroodRecord.load(b.save());var next=copy.next(weights).orElseThrow();assertEquals(1,next.index());assertNotEquals(first.id(),next.id());assertThrows(IllegalStateException.class,()->copy.consume(first));assertEquals(.75,copy.mass);}
 @Test void facultativeCloningDoesNotCreatePenaltyGenes(){var b=brood(false);b.advance(6000,1);var baby=b.next(Map.of(ShoreMorph.CHONKY_SHRIMP,1.)).orElseThrow();for(var locus:Genome17.Locus.values())assertTrue(locus.valid(baby.genome().value(locus)));assertEquals(b.maternal,BroodRecord.load(b.save()).maternal);}
}
