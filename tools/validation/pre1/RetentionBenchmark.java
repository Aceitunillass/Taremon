import java.util.*;
import java.lang.management.ManagementFactory;
public class RetentionBenchmark {
 static volatile int sink;
 static final com.sun.management.ThreadMXBean BEAN=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
 static long[] sample(Map<Integer,Integer> source,List<Integer> selected,boolean optimized){
  var map=new HashMap<>(source);long id=Thread.currentThread().threadId();long allocated=BEAN.getThreadAllocatedBytes(id),start=BEAN.getCurrentThreadCpuTime();
  var membership=new HashSet<>(selected); // Both versions already need this for geometry.retain.
  if(optimized)map.keySet().retainAll(membership);else map.keySet().retainAll(selected);
  long cpu=BEAN.getCurrentThreadCpuTime()-start,bytes=BEAN.getThreadAllocatedBytes(id)-allocated;
  if(!map.keySet().equals(membership))throw new AssertionError("Membership mismatch");
  sink=map.size();return new long[]{cpu,bytes};
 }
 public static void main(String[] args){
  System.out.println("cells,implementation,cpu_p50_ns,cpu_p95_ns,allocated_p50_bytes,samples");
  for(int n:new int[]{256,1024,3751,15625}){
   var map=new HashMap<Integer,Integer>();var selected=new ArrayList<Integer>();
   for(int i=0;i<n;i++){map.put(i,i);if(i%7!=0)selected.add(i);}
   for(int warm=0;warm<8;warm++){sample(map,selected,false);sample(map,selected,true);}
   long[][] times={new long[24],new long[24]},bytes={new long[24],new long[24]};
   for(int k=0;k<24;k++)for(int j=0;j<2;j++){int which=(k+j)%2;var v=sample(map,selected,which==1);times[which][k]=v[0];bytes[which][k]=v[1];}
   for(int i=0;i<2;i++){Arrays.sort(times[i]);Arrays.sort(bytes[i]);System.out.printf(Locale.ROOT,"%d,%s,%d,%d,%d,%d%n",n,i==0?"baseline-list":"pre1-shared-set",times[i][12],times[i][22],bytes[i][12],24);}
  }
 }
}
