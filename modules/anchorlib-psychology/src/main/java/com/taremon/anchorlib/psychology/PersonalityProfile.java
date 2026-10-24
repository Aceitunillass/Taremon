package com.taremon.anchorlib.psychology;

/** Learned traits must be explicitly learned; innate Genome traits are never copied here. */
public final class PersonalityProfile {
  private final java.util.Map<String, MemoryStrength> traits = new java.util.LinkedHashMap<>();

  public java.util.Map<String, MemoryStrength> traits() {
    return java.util.Map.copyOf(traits);
  }

  public void learned(String trait, MemoryStrength value) {
    if (traits.size() >= 16 && !traits.containsKey(trait))
      throw new IllegalStateException("Trait budget");
    traits.put(trait, value);
  }
}
