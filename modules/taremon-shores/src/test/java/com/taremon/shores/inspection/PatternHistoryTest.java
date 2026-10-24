package com.taremon.shores.inspection;
import com.taremon.anchorlib.biology.extension.BiologyExtensions.PatternNotice;
import java.util.*;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class PatternHistoryTest {
 private PatternNotice n(String type,boolean care){return new PatternNotice(type,UUID.randomUUID(),UUID.randomUUID(),List.of("EXPLORE","LOCATE_ANEMONES","FEED"),"SURVIVAL",.65,2,"Hunger decreased by 0.10",care);}
 @Test void sharedSentenceUsesEnglishNamesStepsPurposeAndValue(){String s=PatternHistory.detail(n("PATTERN_SHARED",false),"Crab 01","Crab 09");assertTrue(s.contains("Crab 01 told Crab 09"));assertTrue(s.contains("Explore → Locate anemones → Find food and eat"));assertTrue(s.contains("avoid starvation"));assertTrue(s.contains("Value 0.65"));assertFalse(s.contains("SURVIVAL"));}
 @Test void ownExperienceAndTeachingAreClearWithoutInventingConsecutiveTrials(){String a=PatternHistory.detail(n("PATTERN_REINFORCED",false),"Crab 01","Crab 01");assertTrue(a.contains("2 successful observations"));assertFalse(a.contains("consecutive"));assertTrue(PatternHistory.detail(n("PATTERN_TAUGHT",true),"Crab 01","Crab 09").contains("Crab 01 taught Crab 09"));}
}
