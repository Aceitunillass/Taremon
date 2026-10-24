package com.taremon.anchorlib.action;

/** ANY profile may match; every bit within a profile is required (ALL). Traits belong to consumers. */
public final class TraitRequirement {
  private final long[] profiles;

  private TraitRequirement(long[] profiles) {
    if (profiles.length == 0) throw new IllegalArgumentException("No profiles");
    this.profiles = profiles.clone();
  }

  public static TraitRequirement all(long traits) {
    return new TraitRequirement(new long[] {traits});
  }

  public static TraitRequirement any(long... allOfProfiles) {
    return new TraitRequirement(allOfProfiles);
  }

  public boolean matches(long actual) {
    for (long required : profiles) if ((actual & required) == required) return true;
    return false;
  }
}
