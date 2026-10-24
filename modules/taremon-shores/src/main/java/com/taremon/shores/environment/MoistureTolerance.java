package com.taremon.shores.environment;

import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.shores.ecology.ShoreMorph;
import java.util.EnumMap;

/** Existing dry resistance expressed as organism data; no species branches in the stress integrator. */
public record MoistureTolerance(double comfort, double dryRate, double shelteredMultiplier) {
  private static final EnumMap<ShoreMorph, MoistureTolerance> DATA =
      new EnumMap<>(ShoreMorph.class);

  static {
    for (var m : ShoreMorph.values()) DATA.put(m, new MoistureTolerance(.90, 2, 1));
    DATA.put(ShoreMorph.CLAM, new MoistureTolerance(.90, 4, 1));
    DATA.put(ShoreMorph.MUSSEL, new MoistureTolerance(.90, 3, .15));
    DATA.put(ShoreMorph.OYSTER, new MoistureTolerance(.90, 3, 1));
    DATA.put(ShoreMorph.URCHIN, new MoistureTolerance(.90, 1, .15));
    DATA.put(ShoreMorph.HERMIT_CRAB, new MoistureTolerance(.80, 1, 1));
    DATA.put(ShoreMorph.CHONKY_SHRIMP, new MoistureTolerance(.9, 4, 1));
    DATA.put(ShoreMorph.MANTIS_SHRIMP, new MoistureTolerance(.9, 5, 1));
    DATA.put(ShoreMorph.PRAWN, new MoistureTolerance(.95, 6, 1));
    DATA.put(ShoreMorph.CRAYFISH, new MoistureTolerance(.85, 2, 1));
  }

  public static MoistureTolerance of(ShoreMorph morph) {
    return DATA.get(morph);
  }

  public double exposure(ShoreMorph morph, boolean physicallyWet, double moisture) {
    return morph.shrimp()
        ? (physicallyWet ? 0 : Math.max(.35, deficit(moisture)))
        : deficit(moisture);
  }

  public double deficit(double moisture) {
    return Math.max(0, (comfort - moisture) / comfort);
  }
}
