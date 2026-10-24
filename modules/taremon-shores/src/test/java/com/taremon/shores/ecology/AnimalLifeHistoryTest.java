package com.taremon.shores.ecology;
import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory;
import org.junit.jupiter.api.Test;
import com.taremon.shores.genetics.*;import com.taremon.anchorlib.biology.genetics.*;
import net.minecraft.nbt.CompoundTag;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class AnimalLifeHistoryTest {
 @Test void weightedDrawIsNotArgmaxAndNeverSelectsZero(){var weights=Map.of(ShoreMorph.CLAM,.75,ShoreMorph.MUSSEL,.25,ShoreMorph.OYSTER,0.);var random=new Random(42);int clam=0,mussel=0;for(int i=0;i<10000;i++){var m=WeightedHatching.draw(weights,random).orElseThrow();assertNotEquals(ShoreMorph.OYSTER,m);if(m==ShoreMorph.CLAM)clam++;else mussel++;}assertTrue(clam>7200&&clam<7800);assertTrue(mussel>2200&&mussel<2800);assertTrue(WeightedHatching.draw(Map.of(),random).isEmpty());}
}
