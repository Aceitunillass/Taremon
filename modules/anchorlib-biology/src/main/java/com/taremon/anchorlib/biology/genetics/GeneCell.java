package com.taremon.anchorlib.biology.genetics;

public record GeneCell(String id) {
  public GeneCell {
    if (id == null || id.isBlank()) throw new IllegalArgumentException("gene cell");
  }
}
