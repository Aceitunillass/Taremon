package com.taremon.shores.biology;

import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.identity.*;
import com.taremon.shores.ecology.ShoreGuilds;
import java.util.*;
import org.junit.jupiter.api.Test;

class BrainProfilesTest {
  @Test void allRuntimeTypesHaveExplicitImmutableProvisionalProfiles() {
    ShoreGuilds.bootstrap();
    Set<String> ids = new TreeSet<>();
    for (var guild : ShoreGuilds.REGISTRY.guilds()) {
      for (var morph : ShoreGuilds.REGISTRY.morphs(guild)) {
        ids.add(morph.id());
        var profile = BrainProfiles.of(morph);
        assertEquals(morph.id(), profile.morphId());
        assertEquals(.50, profile.consciousness());
        assertTrue(profile.provisional());
        assertSame(profile, BrainProfiles.of(morph));
      }
    }
    assertEquals(ids, BrainProfiles.registeredIds());
    assertThrows(UnsupportedOperationException.class, () -> BrainProfiles.registeredIds().clear());
  }

  @Test void unknownTypesRequireAnExplicitDesignPreset() {
    Morph unconfigured = new Morph() {
      public String id() { return "test:new_animal"; }
      public Guild guild() { return ShoreGuilds.GULL; }
      public String displayName() { return "Unconfigured"; }
    };
    assertThrows(IllegalArgumentException.class, () -> BrainProfiles.of(unconfigured));
  }
}
