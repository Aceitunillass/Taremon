package com.taremon.anchorlib.inspection.workspace;

import com.google.gson.*;
import java.util.*;

/** Player-facing summaries; raw diagnostics remain available in Debug. */
public final class PlayerObservationText {
  private static final Set<String> BIOLOGY=Set.of("Born","Reached adulthood","Age","Life stage","Sex","Health","Hunger","Energy","Happiness","Water","Thirst","Development","Growth","Internal development","Eggs","Polyps","Host shell","State","Representation","Current behavior","Reproductive state","Mode","Life form","Anemone camouflage");
  public static boolean visibleBiology(String key,JsonElement value) {
    if(!value.isJsonPrimitive()||value.isJsonNull())return false;
    return BIOLOGY.contains(key)||key.startsWith("Habitat / ")&&value.getAsJsonPrimitive().isNumber();
  }
  public static String clean(String text) {
    if(text==null)return "";
    return text.replaceAll("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}","another organism").replace('_',' ').replaceAll("\\s+"," ").strip();
  }
  public static String eventTitle(String type) {
    return switch(clean(type).toUpperCase(Locale.ROOT)) {
      case "ESCAPED","FLEE STARTED" -> "Started fleeing";
      case "REPRODUCTION SUCCESS" -> "Brood fertilised";
      case "BROOD CREATED" -> "Brood formed";
      case "BORN" -> "Born";
      case "MATURED" -> "Reached adulthood";
      case "COURTSHIP STARTED" -> "Courtship began";
      case "HYPOXIA","HYPOXIA STARTED" -> "Oxygen shortage";
      case "STARVATION","STARVATION STARTED" -> "Food shortage";
      case "LEARNED PATTERN" -> "Experience remembered";
      case "SHELL ACQUIRED" -> "Acquired a shell";
      case "SHELL LOST" -> "Lost its shell";
      default -> {String t=clean(type).toLowerCase(Locale.ROOT);yield t.isEmpty()?"Observation":Character.toUpperCase(t.charAt(0))+t.substring(1);}
    };
  }
  public static String eventDetail(String type,String raw) {
    String key=clean(type).toUpperCase(Locale.ROOT);
    if(key.contains("RECOVER"))return "The previously recorded stressful condition eased.";
    if(key.startsWith("STARVATION"))return "Food reserves were insufficient; this records nutritional stress, not its cause.";
    if(key.startsWith("HYPOXIA"))return "The organism experienced insufficient usable oxygen.";
    if(key.startsWith("INJURY"))return "A change in health was recorded. This alone does not identify an attacker.";
    return switch(key) {
      case "ESCAPED","FLEE STARTED" -> "An escape response began. This is not proof that safety was reached.";
      case "COURTSHIP STARTED" -> "Courtship began; fertilisation is a separate event.";
      case "REPRODUCTION SUCCESS" -> "A fertilised brood was recorded. Development and birth occur later.";
      case "BROOD CREATED" -> "A brood became associated with this organism.";
      case "BORN" -> "A new young organism was recorded.";
      case "MATURED" -> "The organism entered its adult life stage.";
      case "SHELL ACQUIRED" -> "A protective shell became associated with this individual.";
      case "SHELL LOST" -> "The previous shell association ended.";
      case "SETTLED" -> "A settlement or adult life-form transition was recorded.";
      case "DIED" -> "Death was recorded"+(raw==null||raw.isBlank()?"; the exact cause is unavailable.":": "+safeDetail(raw));
      default -> safeDetail(raw);
    };
  }
  private static String safeDetail(String raw) {
    String s=clean(raw);
    if(s.contains("{")||s.contains("[")||s.contains("=")||s.contains("taremon_shores:")||s.length()>240)return "A change was recorded in the organism's observed state.";
    return s;
  }
  private PlayerObservationText(){}
}
