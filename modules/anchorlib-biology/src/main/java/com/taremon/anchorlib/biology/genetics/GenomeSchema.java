package com.taremon.anchorlib.biology.genetics;

import java.util.*;

public record GenomeSchema(int version, List<LocusDefinition> loci) {
  public GenomeSchema {
    loci = List.copyOf(loci);
    var ids = new HashSet<String>();
    for (int i = 0; i < loci.size(); i++)
      if (loci.get(i).index() != i || !ids.add(loci.get(i).id()))
        throw new IllegalArgumentException("Unstable locus schema");
  }

  public void validate(int[] values) {
    if (values.length != loci.size()) throw new IllegalArgumentException("Locus count");
    for (var locus : loci)
      if (!locus.valid(values[locus.index()]))
        throw new IllegalArgumentException("Invalid allele " + locus.id());
  }
}
