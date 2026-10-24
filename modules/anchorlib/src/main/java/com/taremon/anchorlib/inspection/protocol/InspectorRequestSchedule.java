package com.taremon.anchorlib.inspection.protocol;
import java.util.*;
import java.util.function.Predicate;
/** One bounded request in flight. Uses client elapsed time, never ecological time. */
public final class InspectorRequestSchedule {
 public record Page(String section,int index) {}
 private final LinkedHashSet<Page> warm=new LinkedHashSet<>();
 private final LinkedHashMap<Page,Long> sent=new LinkedHashMap<>();
 private Page flight;private long flightAt,nextAt=Long.MIN_VALUE;
 public void warm(Collection<String> sections){for(String s:sections)if(!s.equals("overview")&&!s.startsWith("debug."))warm.add(new Page(s,0));}
 public Page next(Page active,Predicate<Page> cached,long now,int interval){
  if(flight!=null&&now-flightAt<20)return null;
  if(now<nextAt)return null;
  flight=null;warm.removeIf(cached);
  boolean ready=active!=null&&cached.test(active);
  long age=active==null?Long.MAX_VALUE:now-sent.getOrDefault(active,now-1000);
  Page choice;
  if(active!=null&&(!ready||age>=20&&interval>0))choice=active;
  else if(!warm.isEmpty())choice=warm.iterator().next();
  else if(active!=null&&interval>0&&age>=interval)choice=active;
  else return null;
  flight=choice;flightAt=now;nextAt=now+5;sent.put(choice,now);
  while(sent.size()>64)sent.remove(sent.keySet().iterator().next());
  return choice;
 }
 public void complete(Page page){if(page.equals(flight))flight=null;warm.remove(page);}
 public void clear(){warm.clear();sent.clear();flight=null;nextAt=Long.MIN_VALUE;}
}
