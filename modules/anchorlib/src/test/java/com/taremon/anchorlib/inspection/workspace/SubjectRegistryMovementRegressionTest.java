package com.taremon.anchorlib.inspection.workspace;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.time.Duration;

class SubjectRegistryMovementRegressionTest {
 private static final InspectableSubject.Kind KIND=InspectableSubject.Kind.BIOMASS_ORGANISM;
 private static UUID id(int n){return new UUID(160015,n);}
 @Test void fullSavedAnchorCanRefreshAllLivingSubjectsWithoutQuadraticEvictionScan(){
  assertTimeout(Duration.ofSeconds(5),()->{
   var registry=new SubjectRegistry();int populations=15625*2;
   for(int i=0;i<populations;i++)registry.update(id(i),"Plankton",KIND,true,true,i,97,0,0);
   for(int pass=1;pass<=20;pass++)for(int i=0;i<populations;i++)registry.update(id(i),"Plankton",KIND,true,true,i,97,0,pass);
   assertEquals(populations,registry.allLiving().size());
   for(int i=0;i<populations;i++){assertEquals("Plankton "+(i+1),registry.label(id(i)));assertEquals(20,registry.get(id(i)).revision());}
   var restored=new SubjectRegistry();restored.load(registry.save());assertEquals(populations,restored.allLiving().size());assertEquals(registry.label(id(populations-1)),restored.label(id(populations-1)));
  });
 }
 @Test void tombstoneEvictionKeepsRegistrationOrderEvenWhenDeathsArriveInReverse(){
  var registry=new SubjectRegistry();var reference=new ReferenceSubjectRegistry012();
  for(int i=0;i<4096;i++){registry.update(id(i),"Animal",KIND,true,true,0,0,0,0);reference.update(id(i),"Animal",KIND,true,true,0,0,0,0);}
  for(int i:new int[]{3000,2000,1000}){registry.update(id(i),"Animal",KIND,false,false,0,0,0,1);reference.update(id(i),"Animal",KIND,false,false,0,0,0,1);}
  registry.departed(id(1000),true);reference.departed(id(1000),true);
  registry.update(id(4096),"Animal",KIND,true,true,0,0,0,2);reference.update(id(4096),"Animal",KIND,true,true,0,0,0,2);
  assertNull(registry.get(id(1000)));assertNotNull(registry.get(id(3000)));assertEquals(reference.save(),registry.save());
 }
 @Test void indexedCleanupMatchesOriginalForUpdatesDeathsResurrectionsDepartureAndReload(){
  var registry=new SubjectRegistry();var reference=new ReferenceSubjectRegistry012();var random=new Random(160016);
  for(int i=0;i<6200;i++){registry.update(id(i),"Animal",KIND,true,true,0,0,0,0);reference.update(id(i),"Animal",KIND,true,true,0,0,0,0);}
  for(int i=1;i<=12000;i++){
   var uuid=id(random.nextInt(7000));boolean alive=random.nextInt(5)!=0;String type=random.nextBoolean()?"Animal":"Plankton";boolean loaded=random.nextBoolean();
   assertEquals(reference.update(uuid,type,KIND,alive,loaded,i,97,-i,i),registry.update(uuid,type,KIND,alive,loaded,i,97,-i,i));
   if(i%13==0){boolean outside=random.nextBoolean();registry.departed(uuid,outside);reference.departed(uuid,outside);}
   if(i%2000==0){assertEquals(reference.save(),registry.save());assertEquals(reference.allLiving(),registry.allLiving());assertEquals(reference.living(),registry.living());var saved=registry.save();registry.load(saved);reference.load(saved);}
  }
  assertEquals(reference.save(),registry.save());
 }
 @Test void reloadingClearsOldEvictionIndexAndPreservesRevivedSubjects(){
  var registry=new SubjectRegistry();registry.update(id(0),"Old",KIND,false,false,0,0,0,0);
  var replacement=new SubjectRegistry();replacement.update(id(1),"New",KIND,false,false,0,0,0,0);registry.load(replacement.save());
  registry.update(id(1),"New",KIND,true,true,0,0,0,1);
  for(int i=2;i<4200;i++)registry.update(id(i),"New",KIND,true,true,0,0,0,2);
  assertNotNull(registry.get(id(1)));assertNull(registry.get(id(0)));assertEquals(4199,registry.allLiving().size());
 }
}
