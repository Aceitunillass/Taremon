package com.taremon.shores.biology;

import com.taremon.anchorlib.identity.Morph;
import com.taremon.anchorlib.biology.organism.CreatureCapabilities;
import static com.taremon.anchorlib.biology.organism.CreatureCapabilities.Tag.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import java.util.*;

/** Biological capability catalogue shared by body adapters. Not a second species registry.
 * Tags describe implemented affordances, not claims about every member of a real taxon. */
public final class CreatureProfiles {
  private static final Map<String, CreatureCapabilities> PROFILES = new HashMap<>();

  static {
    for (var m : ShoreMorph.values()) {
      var modes = CreatureCapabilities.fromModes(ShoreSpeciesProfiles.of(m).modes());
      var tags = EnumSet.of(ANCHORED);
      for (var tag : CreatureCapabilities.Tag.values()) if (modes.has(tag)) tags.add(tag);
      if (m == ShoreMorph.CHONKY_SHRIMP || m == ShoreMorph.PRAWN || m == ShoreMorph.SEA_SLUG)
        tags.add(SUSTAINED_SWIM);
      if (m.shrimp() || m == ShoreMorph.SEA_SLUG) tags.add(SWIM);
      if (m.bivalve() || m == ShoreMorph.MANTIS_SHRIMP) tags.add(BURROW);
      if (m.bivalve()) tags.add(FILTER_FEED);
      if (!m.shell.isEmpty() || m == ShoreMorph.HERMIT_CRAB) tags.add(SHELL_BEARING);
      if (m.shrimp() || m == ShoreMorph.HERMIT_CRAB) tags.add(GRASP);
      if (m == ShoreMorph.MANTIS_SHRIMP) tags.add(DIG);
      put(m, tags);
    }
    for (var m : FaunaMorph.values()) {
      var tags = EnumSet.of(ANCHORED);
      if (m.freeSwimming()) {
        tags.add(SUSTAINED_SWIM);
        tags.add(SWIM);
        tags.add(DIVE);
      } else {
        tags.add(CRAWL);
        tags.add(WALK);
      }
      if (m.zooid()) tags.add(FLOAT);
      if (m == FaunaMorph.SEAHORSE) {
        tags.add(TAIL_ANCHOR);
        tags.add(PATERNAL_INCUBATION);
      }
      if (m == FaunaMorph.STINGRAY || m.hagfish()) tags.add(BURROW);
      if (m == FaunaMorph.BLUE_WHALE || m == FaunaMorph.REEF_ECHINODERM) tags.add(FILTER_FEED);
      if (m == FaunaMorph.REEF_ECHINODERM) {
        tags.add(MODULAR_GROWTH);
        tags.add(COLONIAL);
        tags.add(SEMI_SESSILE);
      }
      put(m, tags);
    }
    PROFILES.put("taremon_shores:gull", CreatureCapabilities.of(FLY, WALK, FLOAT, ANCHORED, GRASP));
    PROFILES.put(
        "taremon_shores:anemone",
        CreatureCapabilities.of(CRAWL, SEMI_SESSILE, ANCHORED, MODULAR_GROWTH, COLONIAL));
    PROFILES.put("taremon_shores:jellyfish", CreatureCapabilities.of(SWIM, FLOAT, ANCHORED));
    PROFILES.put(
        "taremon_shores:barnacle_colony",
        CreatureCapabilities.of(SESSILE, ANCHORED, FILTER_FEED, MODULAR_GROWTH, COLONIAL));
    PROFILES.put(
        "taremon_shores:boring_sponge",
        CreatureCapabilities.of(SESSILE, ANCHORED, FILTER_FEED, MODULAR_GROWTH, COLONIAL));
  }

  private static void put(Morph m, EnumSet<CreatureCapabilities.Tag> tags) {
    PROFILES.put(m.id(), CreatureCapabilities.of(tags.toArray(CreatureCapabilities.Tag[]::new)));
  }

  public static CreatureCapabilities of(Morph m) {
    var value = PROFILES.get(m.id());
    if (value == null)
      throw new IllegalArgumentException("Missing creature capabilities: " + m.id());
    return value;
  }

  private CreatureProfiles() {}
}
