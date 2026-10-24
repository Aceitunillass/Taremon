package com.taremon.anchorlib.biology.genetics;

import com.google.gson.*;
import net.minecraft.nbt.CompoundTag;
import java.util.*;
import java.util.random.RandomGenerator;

/** One discrete value per stable locus; no diploid pairs or stored floating point alleles. */
public final class Genome17 implements Genome {
  public static final int SCHEMA_VERSION = 1, LOCUS_COUNT = 17;
  public static final double MUTATION = .0117;

  public enum GeneCell {
    CORE_DRIVES,
    DECISION_STRATEGY,
    PHYSIOLOGY,
    ENVIRONMENTAL_PLASTICITY,
    LIFE_HISTORY,
    DIVERSITY
  }

  public enum Primary {
    RESOURCE,
    ENERGY,
    CONDITION,
    SAFETY,
    ENVIRONMENT,
    REPRODUCTION
  }

  public enum Tolerance {
    RESOURCE_DEPRIVATION,
    LOW_ENERGY,
    LOW_CONDITION,
    THREAT_STRESS,
    POOR_ENVIRONMENT
  }

  public enum Crisis {
    ACQUIRE_RESOURCE,
    REST_RECOVER,
    SEEK_SAFETY,
    IMPROVE_ENVIRONMENT,
    REPRODUCE,
    CONTINUE_COMMITTED_ACTION
  }

  public enum Locus {
    PRIMARY_VALUE(GeneCell.CORE_DRIVES, names(Primary.values())),
    DEPRIVATION_TOLERANCE(GeneCell.CORE_DRIVES, names(Tolerance.values())),
    CRISIS_PRIORITY(GeneCell.CORE_DRIVES, names(Crisis.values())),
    DRIVE_INTENSITY(GeneCell.CORE_DRIVES),
    ACTION_COST_SENSITIVITY(GeneCell.DECISION_STRATEGY),
    ACTION_THRESHOLD(GeneCell.DECISION_STRATEGY),
    PERSISTENCE(GeneCell.DECISION_STRATEGY),
    RISK_TOLERANCE(GeneCell.DECISION_STRATEGY),
    METABOLIC_EFFICIENCY(GeneCell.PHYSIOLOGY),
    DEPRIVATION_RESILIENCE(GeneCell.PHYSIOLOGY),
    RECOVERY_EFFICIENCY(GeneCell.PHYSIOLOGY),
    OXYGEN_TOLERANCE(GeneCell.ENVIRONMENTAL_PLASTICITY),
    HABITAT_PLASTICITY(GeneCell.ENVIRONMENTAL_PLASTICITY),
    FERTILITY(GeneCell.LIFE_HISTORY),
    MATURATION_RATE(GeneCell.LIFE_HISTORY),
    LONGEVITY(GeneCell.LIFE_HISTORY),
    PHENOTYPIC_VARIANT(GeneCell.DIVERSITY, "ABCDEFGHIJKLMNOPQRSTUVWXYZ".split(""));
    public final GeneCell cell;
    private final String[] categories;

    Locus(GeneCell cell, String... categories) {
      this.cell = cell;
      this.categories = categories.clone();
    }

    // Keep enum construction independent of the outer class's SCHEMA initializer.
    private static String[] names(Enum<?>[] values) {
      return Arrays.stream(values).map(Enum::name).toArray(String[]::new);
    }

    public boolean numeric() {
      return categories.length == 0;
    }

    public int categories() {
      return categories.length;
    }

    public String category(int v) {
      if (numeric()) throw new IllegalStateException(name());
      return categories[v];
    }

    private int decode(String name) {
      for (int i = 0; i < categories.length; i++) if (categories[i].equals(name)) return i;
      throw new IllegalArgumentException("Invalid " + this + " allele " + name);
    }

    public boolean valid(int v) {
      return numeric() ? v >= 1 && v <= 9 : v >= 0 && v < categories.length;
    }
  }

  public static final GenomeSchema SCHEMA =
      new GenomeSchema(
          SCHEMA_VERSION,
          Arrays.stream(Locus.values())
              .map(
                  l -> {
                    var cell = new com.taremon.anchorlib.biology.genetics.GeneCell(l.cell.name());
                    return l.numeric()
                        ? (LocusDefinition) new NumericLocus(l.name(), cell, l.ordinal(), 1, 9)
                        : new CategoricalLocus(
                            l.name(),
                            cell,
                            l.ordinal(),
                            java.util.stream.IntStream.range(0, l.categories())
                                .mapToObj(l::category)
                                .toList());
                  })
              .toList());

  public GenomeSchema schema() {
    return SCHEMA;
  }

  private final int[] values;
  private final int hash;

  public Genome17(int[] values) {
    if (values.length != LOCUS_COUNT)
      throw new IllegalArgumentException("Genome must contain exactly 17 loci");
    SCHEMA.validate(values);
    this.values = values.clone();
    this.hash = Arrays.hashCode(this.values);
  }

  public int value(Locus locus) {
    return values[locus.ordinal()];
  }

  public int[] values() {
    return values.clone();
  }

  public String allele(Locus locus) {
    return locus.numeric() ? Integer.toString(value(locus)) : locus.category(value(locus));
  }

  public String phenotype() {
    return allele(Locus.PHENOTYPIC_VARIANT);
  }

  public Genome17 with(Locus locus, int value) {
    int[] copy = values();
    copy[locus.ordinal()] = value;
    return new Genome17(copy);
  }

  public static Genome17 baseline() {
    int[] v = new int[LOCUS_COUNT];
    for (var l : Locus.values()) v[l.ordinal()] = l.numeric() ? 5 : 0;
    return new Genome17(v);
  }

  public static Genome17 generate(RandomGenerator random) {
    int[] v = new int[LOCUS_COUNT];
    for (var l : Locus.values())
      v[l.ordinal()] = l.numeric() ? 1 + random.nextInt(9) : random.nextInt(l.categories());
    return new Genome17(v);
  }

  public static Genome17 legacy(long seed) {
    return generate(new Random(seed));
  }

  public static double sigma(int a, int b) {
    return Math.max(1, Math.abs(a - b) / 2.0);
  }

  private static int mutated(double mean, double sigma, RandomGenerator r) {
    return Math.max(1, Math.min(9, (int) Math.floor(mean + sigma * r.nextGaussian())));
  }

  private static int categoricalMutation(int old, Locus l, RandomGenerator r) {
    int next = r.nextInt(l.categories() - 1);
    return next >= old ? next + 1 : next;
  }

  public static Genome17 sexual(Genome17 a, Genome17 b, RandomGenerator r) {
    int[] out = new int[LOCUS_COUNT];
    var donor = new EnumMap<GeneCell, Genome17>(GeneCell.class);
    for (var l : Locus.values())
      if (!l.numeric()) donor.computeIfAbsent(l.cell, k -> r.nextBoolean() ? a : b);
    for (var l : Locus.values()) {
      int x = a.value(l), y = b.value(l);
      boolean mutation = r.nextDouble() < MUTATION;
      out[l.ordinal()] =
          l.numeric()
              ? (mutation ? mutated((x + y) / 2.0, sigma(x, y), r) : (x + y) / 2)
              : donor.get(l.cell).value(l);
      if (!l.numeric() && mutation) out[l.ordinal()] = categoricalMutation(out[l.ordinal()], l, r);
    }
    return new Genome17(out);
  }

  public static Genome17 asexual(Genome17 parent, RandomGenerator r) {
    int[] out = parent.values();
    for (var l : Locus.values())
      if (r.nextDouble() < MUTATION)
        out[l.ordinal()] =
            l.numeric()
                ? mutated(parent.value(l), 1, r)
                : categoricalMutation(parent.value(l), l, r);
    return new Genome17(out);
  }

  /** Fixed locus order, lossless storage for large aggregate populations. */
  public void writePacked(byte[] destination, int offset) {
    Objects.checkFromIndexSize(offset, LOCUS_COUNT, destination.length);
    for (int i = 0; i < LOCUS_COUNT; i++) destination[offset + i] = (byte) values[i];
  }

  public static Genome17 readPacked(byte[] source, int offset) {
    Objects.checkFromIndexSize(offset, LOCUS_COUNT, source.length);
    int[] values = new int[LOCUS_COUNT];
    for (int i = 0; i < LOCUS_COUNT; i++) values[i] = Byte.toUnsignedInt(source[offset + i]);
    return new Genome17(values);
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    t.putInt("SchemaVersion", SCHEMA_VERSION);
    for (var l : Locus.values())
      if (l.numeric()) t.putInt(l.name(), value(l));
      else t.putString(l.name(), allele(l));
    return t;
  }

  public static Genome17 load(CompoundTag t) {
    if (t.getInt("SchemaVersion") != SCHEMA_VERSION)
      throw new IllegalArgumentException("Unsupported genome schema");
    int[] v = new int[LOCUS_COUNT];
    for (var l : Locus.values()) {
      if (!t.contains(l.name())) throw new IllegalArgumentException("Missing locus " + l);
      v[l.ordinal()] = l.numeric() ? t.getInt(l.name()) : l.decode(t.getString(l.name()));
    }
    return new Genome17(v);
  }

  public static Genome17 loadOrMigrate(CompoundTag owner, long seed) {
    return owner.contains("Genome17") ? load(owner.getCompound("Genome17")) : legacy(seed);
  }

  public JsonObject inspect(Set<Locus> expressed) {
    var root = new JsonObject();
    root.addProperty("schemaVersion", SCHEMA_VERSION);
    root.addProperty("PHENOTYPIC_VARIANT", phenotype());
    var loci = new JsonArray();
    for (var l : Locus.values()) {
      var row = new JsonObject();
      row.addProperty("id", l.ordinal() + 1);
      row.addProperty("locus", l.name());
      row.addProperty("geneCell", l.cell.name());
      if (l.numeric()) row.addProperty("raw", value(l));
      else row.addProperty("raw", allele(l));
      row.addProperty(
          "interpretation",
          l.numeric()
              ? List.of(
                      "extreme low",
                      "very low",
                      "low",
                      "slightly low",
                      "baseline / neutral",
                      "slightly high",
                      "high",
                      "very high",
                      "extreme high")
                  .get(value(l) - 1)
              : allele(l).toLowerCase(Locale.ROOT).replace('_', ' '));
      row.addProperty("expressed", expressed.contains(l));
      loci.add(row);
    }
    root.add("loci", loci);
    return root;
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof Genome17 g && Arrays.equals(values, g.values);
  }

  @Override
  public int hashCode() {
    return hash;
  }
}
