package com.taremon.anchorlib.biology.inspection;

import com.google.gson.*;
import com.taremon.anchorlib.biology.genetics.Genome17;
import java.util.*;

/** Only schema + integer allele IDs + expressed bitset travel. Prose is reconstructed locally. */
public final class GenomeInspectorCodec {
  public static JsonObject compact(Genome17 genome, Set<Genome17.Locus> expressed) {
    var o = new JsonObject();
    o.addProperty("schema", Genome17.SCHEMA_VERSION);
    var alleles = new JsonArray();
    for (int v : genome.values()) alleles.add(v);
    o.add("alleles", alleles);
    int mask = 0;
    for (var l : expressed) mask |= 1 << l.ordinal();
    o.addProperty("expressedMask", mask);
    return o;
  }

  public static JsonObject expand(JsonObject compact) {
    if (compact.get("schema").getAsInt() != Genome17.SCHEMA_VERSION)
      throw new IllegalArgumentException("Genome inspector schema");
    var a = compact.getAsJsonArray("alleles");
    if (a.size() != 17) throw new IllegalArgumentException("Genome allele count");
    int[] values = new int[17];
    for (int i = 0; i < 17; i++) values[i] = a.get(i).getAsInt();
    var expressed = EnumSet.noneOf(Genome17.Locus.class);
    int mask = compact.get("expressedMask").getAsInt();
    for (var l : Genome17.Locus.values()) if ((mask & (1 << l.ordinal())) != 0) expressed.add(l);
    return new Genome17(values).inspect(expressed);
  }

  public static Genome17 validatedAlleles(JsonArray alleles) {
    if (alleles == null || alleles.size() != Genome17.LOCUS_COUNT)
      throw new IllegalArgumentException("Genome allele count");
    int[] values = new int[17];
    for (int i = 0; i < 17; i++) {
      var value = alleles.get(i);
      if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
        throw new IllegalArgumentException("Genome numeric allele");
      double n = value.getAsDouble();
      if (!Double.isFinite(n) || n != Math.rint(n) || n < 0 || n > 26)
        throw new IllegalArgumentException("Genome allele range");
      values[i] = (int) n;
    }
    return new Genome17(values);
  }

  public static JsonArray choices() {
    var rows = new JsonArray();
    for (var locus : Genome17.Locus.values()) {
      var row = new JsonObject();
      row.addProperty("index", locus.ordinal());
      row.addProperty("label", MindProvider.human(locus.name()));
      var choices = new JsonArray();
      for (int n = locus.numeric() ? 1 : 0; n < (locus.numeric() ? 10 : locus.categories()); n++) {
        var v = new JsonObject();
        v.addProperty("value", n);
        v.addProperty("label", locus.numeric() ? Integer.toString(n) : locus.category(n));
        choices.add(v);
      }
      row.add("choices", choices);
      rows.add(row);
    }
    return rows;
  }

  private GenomeInspectorCodec() {}
}
