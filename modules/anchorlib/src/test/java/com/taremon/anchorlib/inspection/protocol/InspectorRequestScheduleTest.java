package com.taremon.anchorlib.inspection.protocol;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
class InspectorRequestScheduleTest {
 private final InspectorRequestSchedule.Page active=new InspectorRequestSchedule.Page("mind",0);
 @Test void foregroundWinsAndOnlyOneRequestCanBeOutstanding(){var q=new InspectorRequestSchedule();q.warm(List.of("biology","genome"));assertEquals(active,q.next(active,p->false,0,5));for(int t=1;t<20;t++)assertNull(q.next(active,p->false,t,5));assertEquals(active,q.next(active,p->false,20,5));}
 @Test void droppedWarmRequestIsRetriedInsteadOfDiscarded(){var q=new InspectorRequestSchedule();q.warm(List.of("biology"));var first=q.next(null,p->false,0,20);assertEquals(first,q.next(null,p->false,20,20));q.complete(first);assertNull(q.next(null,p->false,25,20));}
 @Test void switchingToUncachedMenuTakesNextAvailableSlot(){var q=new InspectorRequestSchedule();q.warm(List.of("biology"));var bg=q.next(null,p->false,0,20);q.complete(bg);assertEquals(active,q.next(active,p->false,5,5));}
 @Test void allAnchorPagesWarmWithoutStarvingActivePage(){var q=new InspectorRequestSchedule();q.warm(List.of("history","weather","individuals","trends","debug.ai"));var ready=new HashSet<InspectorRequestSchedule.Page>();for(int now=0;now<100;now++){var n=q.next(active,ready::contains,now,5);if(n!=null){ready.add(n);q.complete(n);}}assertTrue(ready.contains(active));for(String s:List.of("history","weather","individuals","trends"))assertTrue(ready.contains(new InspectorRequestSchedule.Page(s,0)));assertFalse(ready.contains(new InspectorRequestSchedule.Page("debug.ai",0)));}
 @Test void staticCachedGenomeDoesNotPoll(){var q=new InspectorRequestSchedule();assertNull(q.next(new InspectorRequestSchedule.Page("genome",0),p->true,100,0));}
 @Test void clearDiscardsOldSubjectAndInFlightState(){var q=new InspectorRequestSchedule();q.warm(List.of("biology"));q.next(active,p->false,0,5);q.clear();var other=new InspectorRequestSchedule.Page("genome",0);assertEquals(other,q.next(other,p->false,1,0));}
}
