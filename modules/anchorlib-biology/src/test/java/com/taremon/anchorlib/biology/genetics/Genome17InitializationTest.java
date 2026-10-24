package com.taremon.anchorlib.biology.genetics;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Genome17InitializationTest {
  private void coldLoad(boolean locusFirst) throws Exception {
    String name = Genome17.class.getName();
    String baseline = System.getProperty("taremon.genomeInitBaselineJar");
    URL origin = baseline == null ? Genome17.class.getProtectionDomain().getCodeSource().getLocation() : Path.of(baseline).toUri().toURL();
    try (var loader = new URLClassLoader(new URL[]{origin}, Genome17.class.getClassLoader()) {
      @Override protected Class<?> loadClass(String n, boolean resolve) throws ClassNotFoundException {
        if (!n.equals(name) && !n.startsWith(name + "$")) return super.loadClass(n, resolve);
        synchronized (getClassLoadingLock(n)) {
          Class<?> found = findLoadedClass(n);
          if (found == null) found = findClass(n);
          if (resolve) resolveClass(found);
          return found;
        }
      }
    }) {
      Class.forName(locusFirst ? name + "$Locus" : name, true, loader);
      var loci = Class.forName(name + "$Locus", true, loader).getEnumConstants();
      assertNotNull(loci); assertEquals(17, loci.length);
      var type = Class.forName(name, true, loader);
      var genome = (Genome) type.getMethod("baseline").invoke(null);
      assertEquals(Genome17.SCHEMA, genome.schema());
      assertArrayEquals(Genome17.baseline().values(), genome.values());
      assertEquals(Genome17.baseline().save(), type.getMethod("save").invoke(genome));
    }
  }
  @Test void locusFirstColdInitializationIsSafeAndPreservesSchemaAndNbt() throws Exception { coldLoad(true); }
  @Test void genomeFirstColdInitializationPreservesTheSameResult() throws Exception { coldLoad(false); }
}
