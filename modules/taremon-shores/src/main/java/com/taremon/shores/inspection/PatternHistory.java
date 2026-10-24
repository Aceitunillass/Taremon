package com.taremon.shores.inspection;

import com.taremon.anchorlib.biology.extension.BiologyExtensions.PatternNotice;
import com.taremon.anchorlib.biology.inspection.MindProvider;
import java.util.Locale;

/** Player-facing English descriptions of actual learning/teaching notices. */
public final class PatternHistory {
  private PatternHistory() {}

  public static String step(String s) {
    return switch (s) {
      case "EXPLORE" -> "Explore";
      case "LOCATE_ANEMONES" -> "Locate anemones";
      case "LOCATE_CORAL" -> "Locate coral";
      case "LOCATE_MACROALGAE" -> "Locate macroalgae";
      case "LOCATE_SPONGES" -> "Locate sponges";
      case "LOCATE_TINY_PREY" -> "Locate small juveniles";
      case "FEED" -> "Find food and eat";
      case "FORAGE" -> "Search for food";
      case "DRIFT" -> "Drift with the current";
      case "CARE" -> "Care for offspring";
      case "REPRODUCE" -> "Seek reproduction";
      case "SAFETY" -> "Seek safety";
      default -> MindProvider.human(s);
    };
  }

  public static String goal(String s) {
    return switch (s) {
      case "REPRODUCTION" -> "reproduce";
      case "HABITAT" -> "find a better habitat";
      default -> "survive";
    };
  }

  public static String detail(PatternNotice n, String sender, String receiver) {
    String pattern =
        "[" + String.join(" → ", n.steps().stream().map(PatternHistory::step).toList()) + "]";
    String value = String.format(Locale.ROOT, "Value %.2f", n.value());
    boolean eating = n.steps().contains("FEED") && n.goal().equals("SURVIVAL");
    String aim = eating ? "feed and avoid starvation" : goal(n.goal());
    if (n.type().equals("PATTERN_SHARED") || n.type().equals("PATTERN_TAUGHT"))
      return sender
          + (n.care() ? " taught " : " told ")
          + receiver
          + " the pattern "
          + pattern
          + " to "
          + aim
          + ". "
          + n.outcome()
          + ". "
          + value
          + ".";
    return sender
        + (n.type().equals("PATTERN_WEAKENED")
            ? " weakened "
            : n.type().equals("PATTERN_REINFORCED") ? " reinforced " : " learned ")
        + pattern
        + " to "
        + aim
        + ". "
        + n.outcome()
        + "; "
        + n.evidence()
        + " successful observation"
        + (n.evidence() == 1 ? "" : "s")
        + ". "
        + value
        + ".";
  }
}
