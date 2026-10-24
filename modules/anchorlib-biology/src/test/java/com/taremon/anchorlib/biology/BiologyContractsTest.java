package com.taremon.anchorlib.biology;
import com.taremon.anchorlib.biology.inspection.InspectorSnapshot;
import com.taremon.anchorlib.ai.ActionBudget;
import com.taremon.anchorlib.biology.organism.EcologicalOrganism;
import com.taremon.anchorlib.identity.*;import com.taremon.anchorlib.biology.organism.*;import com.taremon.anchorlib.biology.inspection.*;import com.taremon.anchorlib.biology.ai.*;import org.junit.jupiter.api.Test;import java.util.*;import static org.junit.jupiter.api.Assertions.*;
class BiologyContractsTest {
 private record Form(String id,Guild guild,String displayName,long capabilities) implements Morph {}
 @Test void everyEcologicalOrganismExposesUniversalNeedsAndInspectorSnapshot(){var g=new Guild("test:organisms");var m=new Form("test:organism",g,"Organism",0);UUID id=UUID.randomUUID();var organism=new EcologicalOrganism(){public UUID ecologicalId(){return id;}public UUID anchorId(){return null;}public double ecologicalX(){return 0;}public double ecologicalY(){return 0;}public double ecologicalZ(){return 0;}public boolean ecologicallyActive(){return true;}public Morph morph(){return m;}public long ecologicalAge(){return 12;}public double ecologicalTime(){return 4.5;}public double ecologicalRate(){return 1;}public boolean mobile(){return false;}public double hungerScore(){return .12;}public double energyScore(){return .73;}public double happinessScore(){return .64;}public String readableLabel(){return "Organism #1";}};var snapshot=InspectorSnapshot.individual(organism);assertEquals(.12,snapshot.get("hungerScore").getAsDouble());assertEquals(.73,snapshot.get("energyScore").getAsDouble());assertEquals(.64,snapshot.get("happinessScore").getAsDouble());}
 @Test void actionBudgetsAcceptConsumerLimits(){var limits=new ActionBudget.Limits(3,.5f,.1f,20,200,950,990,100);assertEquals("",ActionBudget.reason(limits,500,350,200,250,10,10,10,1,300));assertEquals("hunger budget exceeded",ActionBudget.reason(limits,500,450,200,300,10,10,10,1,300));}
}
