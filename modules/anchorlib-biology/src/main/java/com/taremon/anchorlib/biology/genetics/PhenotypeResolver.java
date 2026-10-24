package com.taremon.anchorlib.biology.genetics;

@FunctionalInterface
public interface PhenotypeResolver<T> {
  T resolve(Genome genome, boolean juvenile);
}
