package com.taremon.anchorlib.biology.genetics;

import java.util.List;

public record CategoricalLocus(String id, GeneCell cell, int index, List<String> categories)
    implements LocusDefinition {
  public CategoricalLocus {
    categories = List.copyOf(categories);
    if (categories.isEmpty()) throw new IllegalArgumentException("categories");
  }

  public boolean valid(int value) {
    return value >= 0 && value < categories.size();
  }
}
