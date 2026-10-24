package com.taremon.anchorlib.biology.genetics;

public sealed interface LocusDefinition permits NumericLocus, CategoricalLocus {
  String id();

  GeneCell cell();

  int index();

  boolean valid(int value);
}
