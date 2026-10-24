package com.taremon.anchorlib.psychology;
import com.taremon.anchorlib.biology.extension.BiologyExtensions;
import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import com.taremon.anchorlib.biology.genetics.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class PsychologyContractsTest {
 @Test void noExperienceMeansNoInventedPersonalityOrSaveWrites(){var extension=new PsychologyExtension();var id=UUID.randomUUID();assertTrue(extension.inspect(id,0).isEmpty());assertTrue(extension.save(id).isEmpty());assertEquals(0,extension.utility(id,"FEED","",0));assertTrue(new PersonalityProfile().traits().isEmpty());}
 @Test void acquiredMemoryDecaysPersistsAndNeverMutatesGenome(){var original=Genome17.baseline();var memory=new ExperienceMemory(2,MemoryDecayPolicy.exponential(100));memory.observe(new ExperienceEvent(new MemoryKey("FEED","shore"),new MemoryStrength(1),0),LearningRule.bounded(.5));assertEquals(.5,memory.strength(new MemoryKey("FEED","shore"),0));assertEquals(.25,memory.strength(new MemoryKey("FEED","shore"),100));var restored=new ExperienceMemory(2,MemoryDecayPolicy.exponential(100));restored.load(memory.save());assertEquals(memory.entries(),restored.entries());assertEquals(Genome17.baseline(),original);}
 @Test void memoriesUseEventBudgetNotTickHistory(){var memory=new ExperienceMemory(3,MemoryDecayPolicy.exponential(100));for(int i=0;i<20;i++)memory.observe(new ExperienceEvent(new MemoryKey("route",""+i),new MemoryStrength(-1),i),LearningRule.bounded(1));assertEquals(3,memory.entries().size());}
 @Test void psychologicalModifiersCannotBypassHardGate(){var id=UUID.randomUUID();BiologyExtensions.register(new BiologyExtensions.Extension(){public String id(){return "test_gate";}public double utility(UUID owner,String action,String target,long now){return owner.equals(id)?999:0;}});var candidate=new NormalizedUtility.Candidate("COURT","",Genome17.Primary.REPRODUCTION,1,1,0,0,0,0,0,false,"BABY cannot reproduce");var result=NormalizedUtility.choose(List.of(candidate),GeneticProfile.of(Genome17.baseline()),"","",id,0);assertNull(result.chosen());assertEquals(0,result.evaluations().getFirst().score());assertEquals("BABY cannot reproduce",result.evaluations().getFirst().rejection());assertEquals(.30,BiologyExtensions.utility(id,"","",0));}
}
