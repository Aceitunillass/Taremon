package com.taremon.shores.ecology;

/**
 * Soft-body fit profile. Entity shells are already baked onto the world 1/16-block grid; their
 * runtime scale stays one regardless of species or owner.
 */
public record MorphFit(
    float shellScale,
    float bodyY,
    float bodyZ,
    float shellAttachY,
    float enclosedBodyY,
    float enclosedBodyZ,
    float cirriY,
    float cirriZ) {
  public static float bodyScale(ShoreMorph m) {
    return 1f;
  }

  /** Exported coordinate frame only; never applied as a renderer scale. */
  public static float nativeFrame(ShoreMorph m) {
    return m.bivalve() ? 1.5f : m == ShoreMorph.HERMIT_CRAB || m == ShoreMorph.MUREX ? 2f : 1f;
  }

  public static MorphFit of(ShoreMorph m) {
    return switch (m) {
      // Native cavity floors differ. Values use the exported 1.5 coordinate frame, not a model
      // scale.
      case CLAM -> new MorphFit(1f, 2f / 24f, -5f / 16f, 0f, 0f, 0f, 0f, 0f);
      case MUSSEL -> new MorphFit(1f, 2f / 24f, -5f / 12f, 0f, 0f, 0f, 0f, 0f);
      case OYSTER -> new MorphFit(1f, 1f / 24f, -5f / 16f, 0f, 0f, 0f, 0f, 0f);
      case URCHIN -> new MorphFit(1f, 0f, -5f / 16f, 0f, 0f, 0f, 0f, 0f);
      case RAZOR_LIMPET -> new MorphFit(1f, 1f / 24f, -.5f, 0f, 0f, 0f, 0f, 0f);
      case CHONKY_SHRIMP, MANTIS_SHRIMP, PRAWN, CRAYFISH ->
          new MorphFit(1f, 0f, -.5f, 6.49f / 16f, 0f, 0f, 0f, 0f);
      default -> new MorphFit(1f, 0f, -.5f, 2f / 16f, 0f, 0f, 0f, 0f);
    };
  }

  public static float shellScale(String kind) {
    return 1f;
  }
}
