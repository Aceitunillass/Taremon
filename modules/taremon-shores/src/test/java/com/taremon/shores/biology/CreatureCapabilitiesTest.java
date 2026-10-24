package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.organism.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.*;

class CreatureCapabilitiesTest {
  @Test
  void everyRegisteredAnimalProfileIsNonemptyAndCached() {
    ShoreGuilds.bootstrap();
    int count = 0;
    for (var m : ShoreMorph.values()) {
      assertNotEquals(0, CreatureProfiles.of(m).bits());
      assertSame(CreatureProfiles.of(m), CreatureProfiles.of(m));
      count++;
    }
    for (var m : FaunaMorph.values()) {
      assertNotEquals(0, CreatureProfiles.of(m).bits());
      count++;
    }
    for (var m : CnidarianMorph.values()) {
      assertNotEquals(0, CreatureProfiles.of(m).bits());
      count++;
    }
    assertTrue(CreatureProfiles.of(ShoreGuilds.GULL_MORPH).has(FLY));
    count++;
    assertTrue(CreatureProfiles.of(ShoreGuilds.BORING_SPONGE).has(SESSILE));
    count++;
    assertEquals(33, count);
  }

  @Test
  void capabilitiesCombineAcrossGuildAndNeverMeanOneExclusiveClass() {
    var mantis = CreatureProfiles.of(ShoreMorph.MANTIS_SHRIMP);
    assertTrue(mantis.has(SWIM) && mantis.has(WALK) && mantis.has(DIG) && mantis.has(BURROW));
    assertTrue(CreatureProfiles.of(ShoreGuilds.GULL_MORPH).has(WALK));
    assertFalse(CreatureProfiles.of(ShoreMorph.PRAWN).has(DIG));
    assertFalse(CreatureProfiles.of(ShoreGuilds.BORING_SPONGE).has(FLY));
  }

  @Test
  void savedColonyMigratesWithoutLosingTissueReserveOrLearning() {
    var old = new com.taremon.shores.ecology.PorousFilterFeeding();
    old.biomass = 2.4;
    old.metabolism.reserve = .8;
    var tag = new net.minecraft.nbt.CompoundTag();
    old.save(tag);
    tag.put("SpongeCycle", tag.get("FilterColony"));
    tag.remove("FilterColony");
    var copy = new com.taremon.shores.ecology.PorousFilterFeeding();
    copy.load(tag);
    assertEquals(old.mass(), copy.mass(), 1e-12);
    assertEquals(old.mode, copy.mode);
    var saved = new net.minecraft.nbt.CompoundTag();
    copy.save(saved);
    assertTrue(saved.contains("FilterColony"));
    assertFalse(saved.contains("SpongeCycle"));
  }

  @Test
  void collectiveAndColonialAreIndependentAndUseTheExistingMorphMaskRegistry() {
    var c = new CellResources(9);
    assertTrue(c.phytoBehavior instanceof com.taremon.anchorlib.biology.organism.Creature);
    assertTrue(c.zooBehavior.capabilities().has(COLLECTIVE));
    assertFalse(c.zooBehavior.capabilities().has(COLONIAL));
    assertTrue(c.phytoBehavior.capabilities().has(PHOTOSYNTHETIC));
    assertFalse(c.zooBehavior.capabilities().has(PHOTOSYNTHETIC));
    for (var m : CnidarianMorph.values())
      if (m != CnidarianMorph.JELLYFISH) {
        assertTrue(m.has(COLONIAL.ecological()));
        assertFalse(m.has(COLLECTIVE.ecological()));
      }
    for (var m : AlgalMorph.values()) {
      var o =
          new SessileOrganism(new java.util.UUID(1, 2), 1, 0, 7, SessileOrganism.Kind.MACROALGAE);
      o.algalMorph = m;
      assertSame(m, o.morph());
      assertTrue(o.capabilities().has(COLLECTIVE));
      assertTrue(o.capabilities().has(COLONIAL));
      assertTrue(m.has(COLLECTIVE.ecological()));
    }
    assertTrue(ShoreMorph.MANTIS_SHRIMP.has(DIG.ecological()));
    assertFalse(ShoreMorph.PRAWN.has(DIG.ecological()));
  }
}
