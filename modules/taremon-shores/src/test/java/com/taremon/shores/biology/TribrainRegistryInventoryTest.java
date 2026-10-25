package com.taremon.shores.biology;

import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.ecology.ShoreGuilds;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;

/** CP01 discovery guard; does not claim that the registered organisms are migrated. */
class TribrainRegistryInventoryTest {
  @Test
  void everyRuntimeMorphHasOneAuditedInventoryRow() throws Exception {
    ShoreGuilds.bootstrap();
    Set<String> registered = new TreeSet<>();
    for (var guild : ShoreGuilds.REGISTRY.guilds())
      for (var morph : ShoreGuilds.REGISTRY.morphs(guild))
        assertTrue(registered.add(morph.id()), "Duplicate runtime Morph " + morph.id());
    var catalogue = Path.of("../../docs/tribrain-migration/AI_COVERAGE.csv");
    Set<String> documented = new TreeSet<>();
    for (String line : Files.readAllLines(catalogue)) {
      String id = line.split(",", 2)[0];
      if (id.startsWith("taremon_shores:"))
        assertTrue(documented.add(id), "Duplicate inventory Morph " + id);
    }
    assertFalse(registered.isEmpty());
    assertEquals(registered, documented,
        "Registry and audit differ: a new type needs an explicit controller/profile audit");
  }
}
