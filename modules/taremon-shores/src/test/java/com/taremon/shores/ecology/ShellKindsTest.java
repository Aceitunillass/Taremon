package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import java.util.*;
class ShellKindsTest{
 @Test void allGrowthAndPigmentPathsKeepTheSameClassification(){for(String kind:List.of("clam_shell","mussel_shell","oyster_shell","razor_limpet_shell","sea_urchin","murex_shell","mollusk_shell","turban_snail_shell"))for(String age:List.of("","baby_","matured_baby_"))for(String suffix:List.of("","_p1","_p2","_p3")){String visual=age+kind+suffix;assertEquals(kind,ShellKinds.canonical(visual));assertEquals(!suffix.isEmpty(),ShellKinds.hasVariant(visual));assertEquals(Set.of("clam_shell","mussel_shell","oyster_shell").contains(kind),ShellKinds.valves(visual));assertEquals(Set.of("clam_shell","mussel_shell","oyster_shell","razor_limpet_shell","sea_urchin").contains(kind),ShellKinds.patterned(visual));}}
}
