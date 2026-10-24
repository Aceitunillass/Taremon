import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import com.taremon.anchorlib.biology.genetics.*;
import java.lang.management.ManagementFactory;
import java.lang.reflect.*;
import com.google.gson.*;

/** Standalone development benchmark. Not packaged in a production JAR. */
public final class AiKernelBenchmark {
  public static volatile double blackhole;
  public static void main(String[] args) throws Throwable {
    var bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
    var gene=GeneticProfile.of(Genome17.baseline());
    var cs=new NormalizedUtility.Candidate[24];
    for(int i=0;i<cs.length;i++)cs[i]=new NormalizedUtility.Candidate("FORAGE","cell:"+i,
        Genome17.Primary.RESOURCE,.5+i/50.,.1+i/30.,.01,.1,.02,.05,0,true,"");
    var mh=java.lang.invoke.MethodHandles.lookup();
    java.lang.invoke.MethodHandle method;
    String kernel=args[0];
    if(kernel.equals("preview")) method=mh.findStatic(NormalizedUtility.class,"preview",
        java.lang.invoke.MethodType.methodType(double.class,NormalizedUtility.Candidate.class,GeneticProfile.class));
    else method=mh.findStatic(AiKernelBenchmark.class,"detailed",
        java.lang.invoke.MethodType.methodType(double.class,NormalizedUtility.Candidate.class,GeneticProfile.class));
    double sum=0;
    for(int i=0;i<30000;i++)sum+=(double)method.invokeExact(cs[i%24],gene);
    var results=new JsonArray();int n=30000;
    for(int repeat=0;repeat<7;repeat++){
      long cpu=bean.getCurrentThreadCpuTime(),allocation=bean.getThreadAllocatedBytes(Thread.currentThread().threadId()),wall=System.nanoTime();
      for(int i=0;i<n;i++)sum+=(double)method.invokeExact(cs[i%24],gene);
      var row=new JsonObject();row.addProperty("nsPerOp",(System.nanoTime()-wall)/(double)n);row.addProperty("cpuNsPerOp",(bean.getCurrentThreadCpuTime()-cpu)/(double)n);row.addProperty("bytesPerOp",(bean.getThreadAllocatedBytes(Thread.currentThread().threadId())-allocation)/(double)n);results.add(row);
    }
    blackhole=sum;var out=new JsonObject();out.addProperty("kernel",kernel);out.addProperty("iterationsPerSample",n);out.addProperty("warmup",30000);out.addProperty("checksum",sum);out.add("samples",results);System.out.println(out);
  }
  public static double detailed(NormalizedUtility.Candidate c,GeneticProfile g){return NormalizedUtility.evaluate(c,g,false).score();}
}
