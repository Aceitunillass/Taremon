package com.taremon.shores.genetics;

import java.util.*;

public final class PhenotypeCatalog {
  public static final List<String> MUREX =
      List.of(
          "murex_shell",
          "banded_dye_murex",
          "spiny_dye_murex",
          "dog_winkle_shell",
          "mollusk_shell");
  public static final List<String> CORAL =
      List.of(
          "bubble_coral_block",
          "tube_coral_block",
          "brain_coral_block",
          "fire_coral_block",
          "horn_coral_block");

  public static int index(String allele, int size) {
    if (allele.length() != 1 || allele.charAt(0) < 'A' || allele.charAt(0) > 'Z')
      throw new IllegalArgumentException("Invalid phenotype allele");
    return (allele.charAt(0) - 'A') % size;
  }

  public static String murex(String allele) {
    return MUREX.get(allele.equals("E") ? 4 : index(allele, 4));
  }

  public static String coral(String allele) {
    return CORAL.get(index(allele, CORAL.size()));
  }

  public static int oldMurex(String id) {
    return switch (id) {
      case "taremon_shores:banded_dye_murex" -> 1;
      case "taremon_shores:spiny_dye_murex" -> 2;
      case "taremon_shores:dog_winkle" -> 3;
      default -> 0;
    };
  }
}
