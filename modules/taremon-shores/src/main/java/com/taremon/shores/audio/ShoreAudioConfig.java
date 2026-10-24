package com.taremon.shores.audio;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ShoreAudioConfig {
  public static boolean animalDialogue() {
    return !SPEC.isLoaded() || ANIMAL_DIALOGUE.get();
  }

  public static boolean whaleFallback() {
    return SPEC.isLoaded() && WHALE_FALLBACK.get();
  }

  public static boolean musicEnabled() {
    return !SPEC.isLoaded() || MUSIC.get();
  }

  public static boolean ambienceEnabled() {
    return !SPEC.isLoaded() || AMBIENCE.get();
  }

  public static int minimumSilence() {
    return SPEC.isLoaded() ? MIN_SILENCE.get() : 45;
  }

  public static int maximumSilence() {
    return SPEC.isLoaded() ? MAX_SILENCE.get() : 110;
  }

  public static final ModConfigSpec SPEC;
  public static final ModConfigSpec.IntValue MIN_SILENCE, MAX_SILENCE;
  public static final ModConfigSpec.BooleanValue MUSIC, AMBIENCE, WHALE_FALLBACK, ANIMAL_DIALOGUE;

  static {
    var b = new ModConfigSpec.Builder();
    b.push("audio");
    ANIMAL_DIALOGUE =
        b.comment("Show nearby animal calls and whale word conversations in a corner of the HUD.")
            .define("animalDialogueSubtitles", true);
    MUSIC =
        b.comment("Use the six Shores tracks instead of vanilla background music.")
            .define("musicEnabled", true);
    WHALE_FALLBACK =
        b.comment("Optional old distant whale ambience, only when no real loaded whale is nearby.")
            .define("distantWhaleFallback", false);
    AMBIENCE = b.define("ambientLoopsEnabled", true);
    MIN_SILENCE =
        b.comment("Silent interval AFTER a track finishes. Environment and fauna continue.")
            .defineInRange("musicMinimumSilenceSeconds", 45, 5, 1800);
    MAX_SILENCE = b.defineInRange("musicMaximumSilenceSeconds", 110, 5, 1800);
    b.pop();
    SPEC = b.build();
  }
}
