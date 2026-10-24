package com.taremon.shores.ecology;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.taremon.shores.ecology.BivalveBehavior.*;
class BivalveBehaviorTest {
 @Test void filteringOpensMusselSlightlyAndRestClosesAllValves(){for(String st:new String[]{"FILTERING","BUILD_SHELL","HOLDFAST_FILTERING"})assertEquals(.044f,opening("mussel_shell",st,false,0),1e-6);for(String kind:new String[]{"clam_shell","mussel_shell","oyster_shell"})for(String st:new String[]{"IDLE","REST","SLEEP","REST_FILTERING","ACTION_RECOVERY","MOIST_REFUGE","RETRACTED"})assertEquals(0f,opening(kind,st,true,0));}

 @Test void severeFoodShortageRequiresBothThresholds(){assertFalse(starvationGape(699,600));assertFalse(starvationGape(700,599));assertTrue(starvationGape(700,600));assertEquals(1f,opening("mussel_shell","FILTERING",true,0));}
 @Test void dangerClosesEvenHungryShell(){for(String s:new String[]{"RETRACTING","RETRACTED","BURIED","BURROWING","HOLDFAST_RETRACTED"})assertEquals(0f,opening("mussel_shell",s,true,0));}
 @Test void normalEscapeRetainsShellEvenAfterDamage(){assertFalse(emergencyAbandon(.2,.1,0,200));assertFalse(emergencyAbandon(.8,.79,5,200));assertFalse(emergencyAbandon(.2,.1,3,79));assertTrue(emergencyAbandon(.2,.1,3,80));assertTrue(emergencyAbandon(.8,.8,3,0));}
 @Test void escapeClapsHaveVisibleAmplitudeForEveryBivalve(){for(String k:new String[]{"clam_shell","mussel_shell","oyster_shell"}){assertEquals(.12f,opening(k,"SHELL_FLEE",false,0),1e-6);assertEquals(1f,opening(k,"SHELL_FLEE",false,8),1e-6);assertEquals(.12f,opening(k,"SHELL_FLEE",false,16),1e-6);}}
}
