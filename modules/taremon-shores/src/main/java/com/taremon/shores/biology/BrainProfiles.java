package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.ai.BrainProfile;
import com.taremon.anchorlib.identity.Morph;
import java.util.*;

/** Explicit provisional type presets; no per-individual learned or saved consciousness value. */
public final class BrainProfiles {
  private static final Map<String, BrainProfile> PROFILES;
  static {
    var profiles = new LinkedHashMap<String, BrainProfile>();
    define(profiles, "taremon_shores:clam", .50);
    define(profiles, "taremon_shores:mussel", .50);
    define(profiles, "taremon_shores:oyster", .50);
    define(profiles, "taremon_shores:urchin", .50);
    define(profiles, "taremon_shores:razor_limpet", .50);
    define(profiles, "taremon_shores:turban_snail", .50);
    define(profiles, "taremon_shores:murex", .50);
    define(profiles, "taremon_shores:hermit_crab", .50);
    define(profiles, "taremon_shores:chonky_shrimp", .50);
    define(profiles, "taremon_shores:sea_slug", .50);
    define(profiles, "taremon_shores:mantis_shrimp", .50);
    define(profiles, "taremon_shores:prawn", .50);
    define(profiles, "taremon_shores:crayfish", .50);
    define(profiles, "taremon_shores:sea_star", .50);
    define(profiles, "taremon_shores:sea_cucumber", .50);
    define(profiles, "taremon_shores:shore_crab", .50);
    define(profiles, "taremon_shores:seahorse", .50);
    define(profiles, "taremon_shores:forager_fish", .50);
    define(profiles, "taremon_shores:hagfish", .50);
    define(profiles, "taremon_shores:zooid_copepod", .50);
    define(profiles, "taremon_shores:zooid_ostracod", .50);
    define(profiles, "taremon_shores:zooid_krill", .50);
    define(profiles, "taremon_shores:zooid_sea_butterfly", .50);
    define(profiles, "taremon_shores:blue_whale", .50);
    define(profiles, "taremon_shores:stingray", .50);
    define(profiles, "taremon_shores:reef_echinoderm", .50);
    define(profiles, "taremon_shores:deep_hagfish", .50);
    define(profiles, "taremon_shores:deep_sea_cucumber", .50);
    define(profiles, "taremon_shores:anemone", .50);
    define(profiles, "taremon_shores:jellyfish", .50);
    define(profiles, "taremon_shores:barnacle_colony", .50);
    define(profiles, "taremon_shores:phytoplankton", .50, BrainProfile.MemoryMode.ASSOCIATIVE);
    define(profiles, "taremon_shores:zooplankton", .50, BrainProfile.MemoryMode.ASSOCIATIVE);
    define(profiles, "taremon_shores:reef_symbiont", .50, BrainProfile.MemoryMode.ASSOCIATIVE);
    define(profiles, "taremon_shores:ulva", .50, BrainProfile.MemoryMode.ASSOCIATIVE);
    define(profiles, "taremon_shores:fucus", .50, BrainProfile.MemoryMode.ASSOCIATIVE);
    define(profiles, "taremon_shores:palmaria", .50, BrainProfile.MemoryMode.ASSOCIATIVE);
    define(profiles, "taremon_shores:codium", .50, BrainProfile.MemoryMode.ASSOCIATIVE);
    define(profiles, "taremon_shores:dictyota", .50, BrainProfile.MemoryMode.ASSOCIATIVE);
    define(profiles, "taremon_shores:corallina", .50, BrainProfile.MemoryMode.ASSOCIATIVE);
    define(profiles, "taremon_shores:cladophora", .50, BrainProfile.MemoryMode.ASSOCIATIVE);
    define(profiles, "taremon_shores:branching_coral_prototype", .50, BrainProfile.MemoryMode.ASSOCIATIVE);
    define(profiles, "taremon_shores:gull", .50);
    define(profiles, "taremon_shores:boring_sponge", .50, BrainProfile.MemoryMode.ASSOCIATIVE);
    PROFILES = Collections.unmodifiableMap(profiles);
  }

  private static void define(Map<String, BrainProfile> profiles, String id, double consciousness) {
    define(profiles, id, consciousness, BrainProfile.MemoryMode.CONTEXTUAL);
  }

  private static void define(Map<String, BrainProfile> profiles, String id, double consciousness,
      BrainProfile.MemoryMode memoryMode) {
    if (profiles.putIfAbsent(id, new BrainProfile(id, consciousness, true, memoryMode)) != null)
      throw new IllegalArgumentException("Duplicate brain profile: " + id);
  }

  public static BrainProfile of(Morph morph) {
    var profile = PROFILES.get(Objects.requireNonNull(morph).id());
    if (profile == null) throw new IllegalArgumentException("Missing brain profile: " + morph.id());
    return profile;
  }

  public static Set<String> registeredIds() { return PROFILES.keySet(); }

  private BrainProfiles() {}
}
