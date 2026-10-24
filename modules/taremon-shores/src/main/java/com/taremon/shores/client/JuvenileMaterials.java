package com.taremon.shores.client;

import com.taremon.shores.ecology.ShoreMorph;

/** Material boundaries for the two translucent juvenile anatomies. */
public final class JuvenileMaterials {
  private JuvenileMaterials() {}

  public static boolean translucent(ShoreMorph morph, boolean baby) {
    return baby && (morph == ShoreMorph.MANTIS_SHRIMP || morph == ShoreMorph.TURBAN_SNAIL);
  }

  public static boolean opaqueBone(String bone) {
    return bone.startsWith("organs_") || bone.startsWith("pupil_");
  }

  public static boolean translucentShell(String kind) {
    return kind.equals("baby_turban_snail_shell");
  }
}
