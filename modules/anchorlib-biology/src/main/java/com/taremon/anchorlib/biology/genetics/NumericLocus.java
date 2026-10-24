package com.taremon.anchorlib.biology.genetics;

public record NumericLocus(String id, GeneCell cell, int index, int minimum, int maximum)
    implements LocusDefinition {
  public NumericLocus {
    if (minimum > maximum) throw new IllegalArgumentException("range");
  }

  public boolean valid(int value) {
    return value >= minimum && value <= maximum;
  }
}
