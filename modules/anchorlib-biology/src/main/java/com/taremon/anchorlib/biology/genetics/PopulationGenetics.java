package com.taremon.anchorlib.biology.genetics;


import com.google.gson.*;
import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import java.util.*;
import net.minecraft.nbt.*;

/** Bounded aggregate cohorts. Fractions describe the existing mass pool, not extra biomass. */
public final class PopulationGenetics {
  public static final int MAX_COHORTS = 32;

  // Enum.values() clones its array; this comparison runs inside every transported cohort pair.
  private static final class Loci {
    // Initialize after genomes exist, avoiding the Genome17/Locus class-initialization cycle.
    static final Genome17.Locus[] VALUES = Genome17.Locus.values();
  }

  public record Cohort(Genome17 genome, double fraction, GeneticProfile profile) {
    public Cohort(Genome17 genome, double fraction) {
      this(genome, fraction, GeneticProfile.of(genome));
    }
  }

  private NormalizedUtility.Decision lastDecision = new NormalizedUtility.Decision(null, List.of());
  private final long seed;
  private final PopulationGenomeRegistry registry;
  private final ArrayList<Cohort> cohorts = new ArrayList<>();
  // Nearest-cohort matches depend on genome membership/order, never on changing fractions.
  // Lazily allocated, bounded, and invalidated on every structural change.
  private Map<Genome17, Integer> mergeMatches;

  private void membershipChanged() {
    if (mergeMatches != null) mergeMatches.clear();
  }

  private void remember(Genome17 genome, int index) {
    if (mergeMatches == null) mergeMatches = new HashMap<>();
    if (mergeMatches.size() >= MAX_COHORTS * 4) mergeMatches.clear();
    mergeMatches.put(genome, index);
  }

  private double divisionMass;
  private long births;

  public PopulationGenetics(long seed) { this(seed, null); }
  public PopulationGenetics(long seed, PopulationGenomeRegistry registry) {
    this.seed = seed; this.registry = registry;
  }
  private Cohort cohort(Genome17 genome,double fraction,GeneticProfile supplied) {
    return registry == null ? new Cohort(genome,fraction,supplied==null?GeneticProfile.of(genome):supplied)
        : registry.cohort(genome,fraction,supplied);
  }

  private void initialize() {
    if (!cohorts.isEmpty()) return;
    membershipChanged();
    for (int i = 0; i < 4; i++)
      cohorts.add(cohort(Genome17.legacy(seed + 0x9e3779b97f4a7c15L * i), .25, null));
  }

  public void reset(Genome17 genome) {
    cohorts.clear();
    membershipChanged();
    cohorts.add(cohort(java.util.Objects.requireNonNull(genome), 1, null));
    divisionMass = 0;
    births = 0;
  }

  public List<Cohort> cohorts() {
    initialize();
    return List.copyOf(cohorts);
  }

  public double[] variants() {
    initialize();
    double[] out = new double[26];
    for (var c : cohorts) out[c.genome.value(Genome17.Locus.PHENOTYPIC_VARIANT)] += c.fraction;
    return out;
  }

  public Genome17 sample(double draw) {
    initialize();
    double remaining = Math.max(0, Math.min(Math.nextDown(1.), draw));
    for (var c : cohorts) {
      remaining -= c.fraction;
      if (remaining < 0) return c.genome;
    }
    return cohorts.getLast().genome;
  }

  private void normalize() {
    if (cohorts.removeIf(c -> c.fraction <= 0)) membershipChanged();
    double sum = cohorts.stream().mapToDouble(Cohort::fraction).sum();
    for (int i = 0; i < cohorts.size(); i++) {
      var c = cohorts.get(i);
      cohorts.set(i, new Cohort(c.genome, c.fraction / sum, c.profile));
    }
  }

  private static int difference(Genome17 a, Genome17 b, int limit) {
    int n = 0;
    for (var l : Loci.VALUES) {
      n += l.numeric() ? Math.abs(a.value(l) - b.value(l)) : a.value(l) == b.value(l) ? 0 : 9;
      // Distances are nonnegative and ties keep the first cohort, so this pair cannot win.
      if (n >= limit) return n;
    }
    return n;
  }

  private void add(Genome17 genome, double weight) {
    add(genome, weight, null);
  }

  private void add(Genome17 genome, double weight, GeneticProfile incoming) {
    if (!(weight > 0)) return;
    Integer cached = mergeMatches == null ? null : mergeMatches.get(genome);
    if (cached != null) {
      var c = cohorts.get(cached);
      cohorts.set(cached, new Cohort(c.genome, c.fraction + weight, c.profile));
      return;
    }
    int index = -1;
    for (int i = 0; i < cohorts.size(); i++)
      if (cohorts.get(i).genome.equals(genome)) {
        index = i;
        break;
      }
    if (index < 0 && cohorts.size() < MAX_COHORTS) {
      membershipChanged();
      cohorts.add(
          cohort(genome, weight, incoming));
      return;
    }
    // Approximate genomes only within a phenotype; preserve its exact population fraction.
    if (index < 0) {
      int best = Integer.MAX_VALUE;
      for (int i = 0; i < cohorts.size(); i++) {
        var g = cohorts.get(i).genome;
        if (g.value(Genome17.Locus.PHENOTYPIC_VARIANT)
            != genome.value(Genome17.Locus.PHENOTYPIC_VARIANT)) continue;
        int d = difference(genome, g, best);
        if (d < best) {
          best = d;
          index = i;
        }
      }
    }
    if (index < 0) {
      outer:
      for (int i = 0; i < cohorts.size(); i++)
        for (int j = i + 1; j < cohorts.size(); j++) {
          var a = cohorts.get(i);
          var b = cohorts.get(j);
          if (a.genome.phenotype().equals(b.genome.phenotype())) {
            membershipChanged();
            cohorts.set(
                i,
                new Cohort(
                    a.fraction >= b.fraction ? a.genome : b.genome,
                    a.fraction + b.fraction,
                    a.fraction >= b.fraction ? a.profile : b.profile));
            cohorts.remove(j);
            cohorts.add(
                cohort(genome, weight, incoming));
            break outer;
          }
        }
      return;
    }
    remember(genome, index);
    var c = cohorts.get(index);
    cohorts.set(index, new Cohort(c.genome, c.fraction + weight, c.profile));
  }

  public void mix(PopulationGenetics source, double incomingFraction) {
    if (source == this || !Double.isFinite(incomingFraction)) return;
    initialize();
    double w = Math.max(0, Math.min(1, incomingFraction));
    if (w == 0) return;
    source.initialize();
    var incoming = source.cohorts;
    for (int i = 0; i < cohorts.size(); i++) {
      var c = cohorts.get(i);
      cohorts.set(i, new Cohort(c.genome, c.fraction * (1 - w), c.profile));
    }
    for (var c : incoming) add(c.genome, c.fraction * w, c.profile);
    normalize();
  }

  /** Discrete paid divisions, at most one genomic event per resource update. */
  public void grow(double paidGrowth, double pool) {
    if (!(paidGrowth > 0) || !(pool > 0)) return;
    divisionMass += paidGrowth;
    if (divisionMass < 1) return;
    divisionMass %= 1;
    initialize();
    var random = new Random(seed ^ ++births * 0x632be59bd9b4e019L);
    var child = Genome17.asexual(sample(random.nextDouble()), random);
    double weight = Math.min(.1, paidGrowth / pool);
    for (int i = 0; i < cohorts.size(); i++) {
      var c = cohorts.get(i);
      cohorts.set(i, new Cohort(c.genome, c.fraction * (1 - weight), c.profile));
    }
    add(child, weight);
    normalize();
  }

  /** Decisions are weighted over actual cohorts; no fictitious genome for the entire cell. */
  public NormalizedUtility.Decision choose(
      List<NormalizedUtility.Candidate> candidates, String action, String target) {
    initialize();
    var evaluations = new ArrayList<NormalizedUtility.Evaluation>();
    NormalizedUtility.Evaluation best = null, incumbent = null;
    double start = cohorts.stream().mapToDouble(c -> c.fraction * c.profile.startThreshold()).sum();
    for (var candidate : candidates) {
      boolean same = candidate.action().equals(action) && candidate.target().equals(target);
      double score = 0, threshold = 0, benefit = 0, cost = 0, risk = 0, abort = 0;
      for (var c : cohorts) {
        var e = NormalizedUtility.evaluate(candidate, c.profile, same);
        score += c.fraction * e.score();
        threshold += c.fraction * e.threshold();
        benefit += c.fraction * e.expectedBenefit();
        cost += c.fraction * e.perceivedCost();
        risk += c.fraction * e.perceivedRisk();
        abort += c.fraction * c.profile.abortThreshold();
      }
      score = NormalizedUtility.unit(score);
      boolean eligible = candidate.allowed() && score >= threshold;
      var e =
          new NormalizedUtility.Evaluation(
              candidate,
              score,
              threshold,
              eligible,
              !candidate.allowed() ? candidate.gate() : eligible ? "" : "below weighted threshold",
              benefit,
              cost,
              risk,
              start,
              abort);
      evaluations.add(e);
      if (eligible) {
        if (same) incumbent = e;
        if (best == null || e.score() > best.score()) best = e;
      }
    }
    double margin = cohorts.stream().mapToDouble(c -> c.fraction * c.profile.switchMargin()).sum();
    if (incumbent != null
        && best != null
        && best != incumbent
        && best.score() < incumbent.score() + margin) best = incumbent;
    return lastDecision = new NormalizedUtility.Decision(best, List.copyOf(evaluations));
  }

  /** Host supplies the real scoped sample; values and thresholds use every actual cohort. */
  public NormalizedUtility.Decision choose(
      com.taremon.anchorlib.biology.ai.DecisionContext.BiologicalInputs inputs,
      com.taremon.anchorlib.biology.ai.DecisionScope scope,
      com.taremon.anchorlib.biology.ai.BiologicalDecisionState state,
      List<NormalizedUtility.Candidate> candidates) {
    return lastDecision = com.taremon.anchorlib.biology.ai.PopulationDecision.decide(
        inputs, scope, state, cohorts(), candidates);
  }

  public double metabolicEfficiency() {
    initialize();
    return cohorts.stream().mapToDouble(c -> c.fraction * c.profile.metabolism()).sum();
  }

  public List<Cohort> inspectionCohorts() {
    return List.copyOf(cohorts);
  }

  public long inspectionRevision() {
    return cohorts.hashCode();
  }

  public NormalizedUtility.Decision inspectionDecision() {
    return lastDecision;
  }

  public JsonArray utilityDebug() {
    return lastDecision.debug();
  }

  private static final int PACKED_COHORT_BYTES = Genome17.LOCUS_COUNT + Double.BYTES;

  /**
   * A single byte array replaces the nested tag/string tree per cohort. Fractions retain all
   * IEEE-754 bits; no genomes, phenotype frequencies or biomass are simplified for storage.
   */
  public CompoundTag save() {
    var tag = new CompoundTag();
    tag.putInt("PopulationGeneticsVersion", 2);
    tag.putLong("Births", births);
    tag.putDouble("DivisionMass", divisionMass);
    byte[] data = new byte[cohorts.size() * PACKED_COHORT_BYTES];
    var packed = java.nio.ByteBuffer.wrap(data);
    for (var c : cohorts) {
      c.genome.writePacked(data, packed.position());
      packed.position(packed.position() + Genome17.LOCUS_COUNT);
      packed.putDouble(c.fraction);
    }
    tag.putByteArray("CohortData", data);
    return tag;
  }

  public CompoundTag save(PopulationGenomeTable.Writer dictionary) {
    if(dictionary==null)return save();
    var tag=new CompoundTag();tag.putInt("PopulationGeneticsVersion",3);
    tag.putLong("Births",births);tag.putDouble("DivisionMass",divisionMass);
    int[] ids=new int[cohorts.size()];long[] fractions=new long[cohorts.size()];
    for(int i=0;i<cohorts.size();i++) {var c=cohorts.get(i);ids[i]=dictionary.id(c.genome);fractions[i]=Double.doubleToRawLongBits(c.fraction);}
    tag.putIntArray("GenomeIds",ids);tag.putLongArray("Fractions",fractions);return tag;
  }
  public void load(CompoundTag tag) { load(tag,null); }
  public void load(CompoundTag tag, PopulationGenomeTable.Reader dictionary) {
    int version = tag.getInt("PopulationGeneticsVersion");
    if (version < 0 || version > 3)
      throw new IllegalArgumentException("Unsupported population genetics version " + version);
    var restored = new ArrayList<Cohort>();
    if(version==3) {
      if(dictionary==null||!tag.contains("GenomeIds",Tag.TAG_INT_ARRAY)||!tag.contains("Fractions",Tag.TAG_LONG_ARRAY))
        throw new IllegalArgumentException("Missing population genome dictionary or arrays");
      int[] ids=tag.getIntArray("GenomeIds");long[] fractions=tag.getLongArray("Fractions");
      if(ids.length!=fractions.length||ids.length>MAX_COHORTS)throw new IllegalArgumentException("Invalid dictionary cohort count");
      for(int i=0;i<ids.length;i++) {
        double weight=Double.longBitsToDouble(fractions[i]);
        if(!Double.isFinite(weight)||!(weight>0))throw new IllegalArgumentException("Invalid dictionary cohort fraction");
        restored.add(cohort(dictionary.genome(ids[i]),weight,null));
      }
      double sum=restored.stream().mapToDouble(Cohort::fraction).sum();
      if(!restored.isEmpty()&&Math.abs(sum-1)>1e-8)throw new IllegalArgumentException("Unnormalized dictionary fractions");
    } else if (version == 2) {
      if (!tag.contains("CohortData", Tag.TAG_BYTE_ARRAY))
        throw new IllegalArgumentException("Missing packed cohort data");
      byte[] data = tag.getByteArray("CohortData");
      if (data.length % PACKED_COHORT_BYTES != 0
          || data.length / PACKED_COHORT_BYTES > MAX_COHORTS)
        throw new IllegalArgumentException("Invalid packed cohort count");
      var packed = java.nio.ByteBuffer.wrap(data);
      while (packed.hasRemaining()) {
        var genome = Genome17.readPacked(data, packed.position());
        packed.position(packed.position() + Genome17.LOCUS_COUNT);
        double weight = packed.getDouble();
        if (!Double.isFinite(weight) || !(weight > 0))
          throw new IllegalArgumentException("Invalid packed cohort fraction");
        restored.add(cohort(genome, weight, null));
      }
      double sum = restored.stream().mapToDouble(Cohort::fraction).sum();
      if (!restored.isEmpty() && Math.abs(sum - 1) > 1e-8)
        throw new IllegalArgumentException("Unnormalized packed cohort fractions");
    } else {
      var list = tag.getList("Cohorts", Tag.TAG_COMPOUND);
      if (list.size() > MAX_COHORTS)
        throw new IllegalArgumentException("Genetic cohort budget exceeded");
      for (int i = 0; i < list.size(); i++) {
        var row = list.getCompound(i);
        double weight = row.getDouble("Fraction");
        if (Double.isFinite(weight) && weight > 0)
          restored.add(cohort(Genome17.load(row.getCompound("Genome17")), weight, null));
      }
    }
    // Commit only after decoding succeeds; malformed data cannot partially replace a population.
    cohorts.clear();
    membershipChanged();
    if (version >= 2) cohorts.addAll(restored);
    else {
      for (var c : restored) add(c.genome, c.fraction, c.profile);
      if (!cohorts.isEmpty()) normalize();
    }
    births = Math.max(0, tag.getLong("Births"));
    divisionMass = NormalizedUtility.unit(tag.getDouble("DivisionMass"));
  }

  public JsonObject inspect() {
    initialize();
    var out = new JsonObject();
    out.addProperty("representation", "aggregate cohorts; no individual entity per plankter");
    out.addProperty("cohortBudget", MAX_COHORTS);
    var composition = new JsonArray();
    double[] v = variants();
    for (int i = 0; i < v.length; i++)
      if (v[i] > 0) {
        var j = new JsonObject();
        j.addProperty("variant", Character.toString('A' + i));
        j.addProperty("fraction", v[i]);
        composition.add(j);
      }
    out.add("composition", composition);
    var rows = new JsonArray();
    for (var c : cohorts) {
      var j = new JsonObject();
      j.addProperty("fraction", c.fraction);
      j.add(
          "genome",
          c.genome.inspect(
              EnumSet.of(
                  Genome17.Locus.PRIMARY_VALUE,
                  Genome17.Locus.DEPRIVATION_TOLERANCE,
                  Genome17.Locus.CRISIS_PRIORITY,
                  Genome17.Locus.DRIVE_INTENSITY,
                  Genome17.Locus.ACTION_COST_SENSITIVITY,
                  Genome17.Locus.ACTION_THRESHOLD,
                  Genome17.Locus.PERSISTENCE,
                  Genome17.Locus.RISK_TOLERANCE,
                  Genome17.Locus.METABOLIC_EFFICIENCY)));
      rows.add(j);
    }
    out.add("cohorts", rows);
    out.add("utilityCandidates", utilityDebug());
    return out;
  }
}
