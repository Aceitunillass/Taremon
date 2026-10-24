import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;
import java.lang.management.ManagementFactory;
import com.google.gson.*;

public class LearningExperiment {
 static volatile double sink;
 static volatile Object memory;
 static final GeneticProfile GENES=GeneticProfile.of(Genome17.baseline());
 static BiologicalSnapshot frame(long t){return new BiologicalSnapshot(new UUID(0,1),t,.8,.7,.8,1,0,.8,"ADULT",0,GENES,"",TargetKey.parse(""),0,"GROUND","","");}
 static ActionOutcome result(int arm, boolean good){return new ActionOutcome("FEED",new TargetKey.CellTarget(arm),ActionOutcome.Kind.SUCCESS,20,.002,good?.15:0,good?0:.06,"experiment: observed food or tissue loss");}
 static JsonObject trials(boolean enabled){
  double[] first=new double[32],reversal=new double[32],food=new double[32],damage=new double[32];int[] changes=new int[32];
  for(int seed=0;seed<32;seed++){
   var b=new AdaptiveExperience();b.observe(frame(0),UtilityEngine.Commitment.empty());var rng=new Random(seed);
   int[] chosen=new int[800];int changed=-1;
   for(int t=0;t<800;t++){
    b.observe(frame(t*20),UtilityEngine.Commitment.empty());
    int arm;
    double a=enabled?b.modifier("FEED",new TargetKey.CellTarget(0),frame(t*20),1):0;
    double c=enabled?b.modifier("FEED",new TargetKey.CellTarget(1),frame(t*20),1):0;
    if(Math.abs(a-c)<1e-9)arm=rng.nextInt(2);else arm=a>c?0:1;
    boolean good=arm==(t<400?0:1);chosen[t]=good?1:0;
    if(good)food[seed]+=.15;else damage[seed]+=.06;
    if(t>=300&&t<400)first[seed]+=chosen[t]/100.;if(t>=700)reversal[seed]+=chosen[t]/100.;
    if(enabled)b.outcome(result(arm,good),t*20);
    if(t>=420&&changed<0){int wins=0;for(int i=t-19;i<=t;i++)wins+=chosen[i];if(wins>=16)changed=t-400;}
    if(t==399&&enabled){var copy=new AdaptiveExperience();copy.load(b.save());b=copy;}
   }
   changes[seed]=changed;
  }
  var o=new JsonObject();o.addProperty("enabled",enabled);o.addProperty("seeds",32);o.addProperty("trialsPerSeed",800);
  o.addProperty("stableAccuracy",Arrays.stream(first).average().orElse(0));o.addProperty("reversedAccuracy",Arrays.stream(reversal).average().orElse(0));
  o.addProperty("foodMean",Arrays.stream(food).average().orElse(0));o.addProperty("damageMean",Arrays.stream(damage).average().orElse(0));
  o.addProperty("reversalWindowLatencyMean",Arrays.stream(changes).average().orElse(0));o.addProperty("retentionReloadAtTrial",400);
  return o;
 }
 static JsonObject bench(){
  var b=new AdaptiveExperience();var f=frame(20);b.observe(frame(0),UtilityEngine.Commitment.empty());
  for(int i=0;i<100;i++)b.outcome(result(i%8,true),i);
  for(int i=0;i<100000;i++)sink+=b.modifier("FEED",f,1);
  var bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();long tid=Thread.currentThread().threadId();
  double[] ns=new double[7],alloc=new double[7];
  for(int round=0;round<7;round++){
   long bytes=bean.getThreadAllocatedBytes(tid),cpu=bean.getCurrentThreadCpuTime();
   for(int i=0;i<200000;i++)sink+=b.modifier("FEED",f,1);
   ns[round]=(bean.getCurrentThreadCpuTime()-cpu)/200000.;alloc[round]=(bean.getThreadAllocatedBytes(tid)-bytes)/200000.;
  }
  Arrays.sort(ns);Arrays.sort(alloc);var o=new JsonObject();o.addProperty("scoreCpuNsMedian",ns[3]);o.addProperty("scoreAllocatedBytesPerOp",alloc[3]);
  long cpu=bean.getCurrentThreadCpuTime(),bytes=bean.getThreadAllocatedBytes(tid);
  var event=result(0,true);for(int i=0;i<100000;i++)b.outcome(event,i);
  o.addProperty("eventCpuNsPerOp",(bean.getCurrentThreadCpuTime()-cpu)/100000.);o.addProperty("eventAllocatedBytesPerOp",(bean.getThreadAllocatedBytes(tid)-bytes)/100000.);
  return o;
 }
 static JsonArray scaling() {
  var rows=new JsonArray();var bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
  for(int n:new int[]{100,1000,10000}) {
   var brains=new AdaptiveExperience[n];
   for(int i=0;i<n;i++){var b=brains[i]=new AdaptiveExperience();b.observe(frame(0),UtilityEngine.Commitment.empty());
    for(int j=0;j<24;j++)b.outcome(result(j%8,(j&1)==0),j);}
   memory=brains; var f=frame(100);var target=new TargetKey.CellTarget(2);long start=bean.getCurrentThreadCpuTime();
   for(int i=0;i<n;i++)for(int j=0;j<24;j++)sink+=brains[i].modifier("FEED",target,f,1);
   long cpu=bean.getCurrentThreadCpuTime()-start;
   var o=new JsonObject();o.addProperty("population",n);o.addProperty("allDecisionsCpuMs",cpu/1e6);
   o.addProperty("staggered200AnimalsCpuMs",cpu/1e6*200./n);o.addProperty("candidateScores",24*n);
   o.addProperty("perAnimalSavedBytes",brains[0].save().toString().length());rows.add(o);
  }
  return rows;
 }
 public static void main(String[]args){
  var root=new JsonObject();root.addProperty("java",System.getProperty("java.version"));root.addProperty("cpu",Runtime.getRuntime().availableProcessors());root.add("benchmark",bench());
  if(args.length==0||!args[0].equals("baseline")){root.add("withoutLearning",trials(false));root.add("withLearning",trials(true));root.add("scaling",scaling());}
  System.out.println(root);
 }
}
