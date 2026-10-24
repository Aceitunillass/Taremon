package com.taremon.anchorlib.biology.organism;

import java.util.*;

/** Immutable, composable capability tags. One long; shared cached profiles, no per-tick sets. */
public record CreatureCapabilities(long bits) {
  public enum Tag {
    COLLECTIVE,
    COLONIAL,
    PHOTOSYNTHETIC,
    PATERNAL_INCUBATION,
    SUSTAINED_SWIM,
    SWIM,
    DIVE,
    FLY,
    WALK,
    CRAWL,
    CLIMB,
    FLOAT,
    BURROW,
    DIG,
    SESSILE,
    SEMI_SESSILE,
    PARASITIC,
    ANCHORED,
    FILTER_FEED,
    SHELL_BEARING,
    GRASP,
    TAIL_ANCHOR,
    MODULAR_GROWTH;
    private final com.taremon.anchorlib.identity.EcologicalCapability ecological =
        com.taremon.anchorlib.identity.EcologicalCapability.register(
            "anchorlib:" + name().toLowerCase(java.util.Locale.ROOT));

    public com.taremon.anchorlib.identity.EcologicalCapability ecological() {
      return ecological;
    }

    public long mask() {
      return ecological.mask();
    }
  }

  public static CreatureCapabilities fromModes(
      java.util.Set<com.taremon.anchorlib.biology.locomotion.LocomotionMode> modes) {
    long bits = 0;
    for (var mode : modes) {
      Tag tag =
          switch (mode) {
            case AQUATIC -> Tag.SWIM;
            case AERIAL -> Tag.FLY;
            case GROUND -> Tag.WALK;
            case BENTHIC_CRAWL -> Tag.CRAWL;
            case CLIMB -> Tag.CLIMB;
            case BURROW -> Tag.BURROW;
            case SESSILE -> Tag.SESSILE;
            case ANCHORED -> Tag.ANCHORED;
            case WATER_SURFACE -> Tag.FLOAT;
            default -> null;
          };
      if (tag != null) bits |= tag.mask();
    }
    return new CreatureCapabilities(bits);
  }

  public static CreatureCapabilities of(Tag... tags) {
    long bits = 0;
    for (var tag : tags) bits |= tag.mask();
    return new CreatureCapabilities(bits);
  }

  public boolean has(Tag tag) {
    return (bits & (tag.mask())) != 0;
  }

  public CreatureCapabilities with(Tag tag) {
    return new CreatureCapabilities(bits | (tag.mask()));
  }

  public List<String> labels() {
    return Arrays.stream(Tag.values()).filter(this::has).map(Enum::name).toList();
  }
}
