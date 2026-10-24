package com.taremon.shores.audio;

import com.taremon.shores.audio.whale.WhaleLanguage;

/** Display-only English. Stable sound/lexicon identifiers and the animal's decisions remain unchanged. */
public final class AnimalCaptions {
  public record Caption(String verb, String text) {
    public String line(String label) {
      return verb.isEmpty() ? label + ": " + text : label + " " + verb + " \"" + text + "\"";
    }
  }

  private static Caption says(String text) {
    return new Caption("says", text);
  }

  private static Caption asks(String text) {
    return new Caption("asks", text);
  }

  public static Caption sound(String meaning) {
    return switch (meaning) {
      case "FOOD" -> asks("Food, please!");
      case "DANGER" -> new Caption("warns", "Danger!");
      case "CONTACT" -> says("Hello!");
      case "FAMILY" -> new Caption("calls", "Family, over here!");
      case "SOCIAL" -> says("Hello, friend!");
      case "MY TERRITORY" -> new Caption("warns", "Keep away!");
      case "CURIOUS" -> asks("What's that?");
      case "bubbles" -> new Caption("", "Bubbles rise");
      case "burrowing" -> new Caption("", "Sediment rustles");
      case "shell movement" -> new Caption("", "Shell rattles");
      case "clicks" -> new Caption("", "Clicks");
      default -> new Caption("", meaning);
    };
  }

  public static Caption whale(WhaleLanguage.Word word) {
    return switch (word) {
      case CONTACTO -> asks("Anyone there?");
      case AQUI -> says("I'm here!");
      case TE_OIGO -> says("I can hear you.");
      case CERCA -> says("You're close.");
      case LEJOS -> says("You're far away.");
      case VEN -> new Caption("calls", "Come here!");
      case SIGUEME -> says("Follow me.");
      case ESPERA -> says("Wait for me.");
      case CALMA -> says("Stay calm.");
      case ALERTA -> new Caption("warns", "Look out!");
      case PELIGRO -> new Caption("warns", "Danger!");
      case CRIA -> new Caption("calls", "Little one!");
      case FAMILIA -> new Caption("calls", "Family!");
      case BUSCAR -> asks("Where are you all?");
      case ALIMENTO -> says("There's food here.");
      case JUNTOS -> says("Let's stay together.");
      case DESCANSO -> says("Let's rest.");
      case VIAJE -> says("Let's travel.");
      case CANTO -> new Caption("sings", "A whale song");
      case DESPEDIDA -> says("Goodbye!");
    };
  }

  private AnimalCaptions() {}
}
