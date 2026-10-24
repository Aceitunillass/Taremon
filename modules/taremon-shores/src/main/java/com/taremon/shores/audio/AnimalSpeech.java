package com.taremon.shores.audio;

/** These labels describe the game's cue/context, not a claim to translate real animal languages. */
public final class AnimalSpeech {
  public static String meaning(String cue, FaunaSoundPolicy.Context context) {
    return switch (cue) {
      case "gull_alarm", "shore_crab_flee_threat", "hermit_fear", "chonky_startle" -> "DANGER";
      case "gull_chick_call" ->
          context.alarm()
              ? "DANGER"
              : context.action().equalsIgnoreCase("CHICK_BEG")
                      || context.action().equalsIgnoreCase("CHICK_RECEIVE")
                  ? "FOOD"
                  : "CONTACT";
      case "gull_family_call" ->
          context.action().equalsIgnoreCase("FEED_CHICK") ? "FOOD" : "FAMILY";
      case "gull_contact", "gull_flight_call" -> "CONTACT";
      case "gull_social", "hermit_social_long" -> "SOCIAL";
      case "chonky_territorial" -> "MY TERRITORY";
      case "chonky_curious", "hermit_calm" -> "CURIOUS";
      case "bivalve_bubbles", "boring_sponge_bubbles" -> "bubbles";
      case "bivalve_burrow" -> "burrowing";
      case "bivalve_shell_move" -> "shell movement";
      case "seahorse_generic_click" -> "clicks";
      default -> null;
    };
  }

  private AnimalSpeech() {}
}
