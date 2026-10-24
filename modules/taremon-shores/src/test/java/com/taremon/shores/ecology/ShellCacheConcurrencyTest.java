package com.taremon.shores.ecology;
import com.taremon.shores.entity.ShellEntity;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ShellCacheConcurrencyTest {
 @Test void legacyHashMapReproducesTheUploadedConcurrentModificationCrash() throws Exception {
  var map=new HashMap<String,Integer>();var reading=new CountDownLatch(1);var otherFinished=new CountDownLatch(1);
  try(var pool=Executors.newSingleThreadExecutor()){
   var client=pool.submit(()->map.computeIfAbsent("sea_urchin",key->{reading.countDown();try{otherFinished.await();}catch(InterruptedException ex){throw new AssertionError(ex);}return 1;}));
   assertTrue(reading.await(5,TimeUnit.SECONDS));map.computeIfAbsent("murex_shell",key->2);otherFinished.countDown();
   var failure=assertThrows(ExecutionException.class,()->client.get(5,TimeUnit.SECONDS));assertInstanceOf(ConcurrentModificationException.class,failure.getCause());
  }
 }
 @Test void firstClientAndServerLookupsOfDifferentShellsAreAtomic() throws Exception {
  var names=List.of("sea_urchin","murex_shell","clam_shell","oyster_shell","mussel_shell","razor_limpet_shell","baby_sea_urchin","baby_murex_shell");
  var expected=new HashMap<String,Integer>();for(String name:names){var path=Path.of("src/main/resources/assets/taremon_shores/shell_growth/"+name+".json");expected.put(name,com.google.gson.JsonParser.parseString(Files.readString(path)).getAsJsonObject().get("count").getAsInt());}
  var field=ShellGrowthMetadata.class.getDeclaredField("CACHE");field.setAccessible(true);var cache=(Map<?,?>)field.get(null);
  assertInstanceOf(ConcurrentMap.class,cache,"Integrated server and render thread share this cache");
  try(var pool=Executors.newFixedThreadPool(16)){
   for(int round=0;round<20;round++){
    cache.clear();var start=new CountDownLatch(1);var jobs=new ArrayList<Future<?>>();
    for(int i=0;i<16;i++){final int slot=i;jobs.add(pool.submit(()->{try{start.await();for(int j=0;j<names.size();j++){var kind=names.get((slot+j)%names.size());assertEquals(expected.get(kind).intValue(),ShellGrowthMetadata.of(kind).count());assertFalse(ShellGeometry.voxels(kind).isEmpty());}}catch(InterruptedException e){throw new AssertionError(e);}}));}
    start.countDown();for(var job:jobs)job.get(10,TimeUnit.SECONDS);
   }
  }
 }
}
