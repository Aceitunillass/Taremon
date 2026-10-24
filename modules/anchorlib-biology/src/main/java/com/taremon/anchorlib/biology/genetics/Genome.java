package com.taremon.anchorlib.biology.genetics;

public interface Genome {
  GenomeSchema schema();

  int[] values();

  String phenotype();
}
