package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import com.taremon.shores.ecology.*;
import com.taremon.shores.genetics.*;
import com.taremon.anchorlib.biology.genetics.*;
import net.minecraft.nbt.CompoundTag;
import java.util.*;

/** Finite paid clutch. Offspring genome is calculated at hatch, once per stable egg index. */
public final class BroodRecord {
  public enum Kind {
    BIVALVE,
    GASTROPOD,
    HERMIT,
    CHONKY,
    GULL,
    ECHINODERM,
    SYNGNATHID,
    FISH,
    HAGFISH,
    ZOOID,
    WHALE,
    RAY
  }

  public enum State {
    FRESH,
    DEVELOPING,
    READY
  }

  public record Birth(
      int index,
      UUID id,
      com.taremon.anchorlib.identity.Morph morph,
      Genome17 genome,
      boolean viable,
      double mass) {}

  public final UUID id, mother, father;
  public final Kind kind;
  private String retainedMorph = "";

  public String retainedMorph() {
    return retainedMorph;
  }

  public void retainMorph(com.taremon.anchorlib.identity.Morph morph) {
    if (!(kind == Kind.CHONKY && morph instanceof ShoreMorph s && s.shrimp())
        && !(morph instanceof com.taremon.shores.fauna.FaunaMorph n && n.deep()))
      throw new IllegalArgumentException("not a shrimp brood");
    retainedMorph = morph.id();
  }

  public BroodRecord withKind(Kind replacement) {
    if(kind==replacement)return this;
    var copy=new BroodRecord(id,mother,father,replacement,maternal,paternal,eggs,Math.max(Double.MIN_NORMAL,mass),sexual);
    copy.retainedMorph=retainedMorph;copy.mass=mass;copy.age=age;copy.development=development;copy.consumed=consumed;copy.lastUnits=lastUnits;
    return copy;
  }

  public boolean permits(com.taremon.anchorlib.identity.Morph morph) {
    return retainedMorph.isEmpty() || retainedMorph.equals(morph.id());
  }

  public final Genome17 maternal, paternal;
  public final GeneticProfile maternalProfile;
  public final int eggs;
  public final boolean sexual;
  public double mass, age, development;
  public int consumed;
  public long lastUnits;

  public BroodRecord(
      UUID id,
      UUID mother,
      UUID father,
      Kind kind,
      Genome17 maternal,
      Genome17 paternal,
      int eggs,
      double paidMass,
      boolean sexual) {
    if (eggs < 1 || eggs > 12 || !Double.isFinite(paidMass) || paidMass <= 0)
      throw new IllegalArgumentException();
    this.id = id;
    this.mother = mother;
    this.father = father;
    this.kind = kind;
    if (kind == Kind.CHONKY) retainedMorph = ShoreMorph.CHONKY_SHRIMP.id();
    this.maternal = Objects.requireNonNull(maternal);
    this.paternal = Objects.requireNonNull(paternal);
    maternalProfile = GeneticProfile.of(maternal);
    this.eggs = eggs;
    mass = paidMass;
    this.sexual = sexual;
  }

  public State state() {
    return development >= 1 ? State.READY : age == 0 ? State.FRESH : State.DEVELOPING;
  }

  public void advance(double ticks, double suitability) {
    if (!(ticks > 0) || !Double.isFinite(ticks) || consumed >= eggs) return;
    age += ticks;
    development =
        Math.min(
            1,
            development
                + ticks
                    / (kind == Kind.HAGFISH
                        ? 16800
                        : kind == Kind.FISH
                            ? 2400
                            : kind == Kind.ZOOID ? 800 : BiologyRates.get("egg_development_ticks"))
                    * CellResources.clamp(suitability));
  }

  public <M extends com.taremon.anchorlib.identity.Morph> Optional<Birth> next(
      Map<M, Double> suitability) {
    if (state() != State.READY || consumed >= eggs) return Optional.empty();
    var random = new Random(id.getLeastSignificantBits() ^ consumed * 0x9e3779b97f4a7c15L);
    boolean viable = sexual || kind != Kind.CHONKY || random.nextDouble() < .55;
    var morph =
        com.taremon.anchorlib.biology.reproduction.WeightedOutcome.draw(
            suitability.keySet().stream().filter(this::permits).toList(), suitability, random);
    if (morph.isEmpty()) return Optional.empty();
    var genome =
        sexual ? Genome17.sexual(maternal, paternal, random) : Genome17.asexual(maternal, random);
    UUID offspring =
        com.taremon.anchorlib.biology.reproduction.BirthIdentity.child(id, "offspring", consumed);
    return Optional.of(
        new Birth(
            consumed,
            offspring,
            morph.get(),
            genome,
            viable,
            com.taremon.anchorlib.biology.reproduction.BirthIdentity.share(mass, eggs, consumed)));
  }

  /** Mark before spawning; repeating a saved hatch cannot emit a second copy. */
  public void consume(Birth birth) {
    com.taremon.anchorlib.biology.reproduction.BirthIdentity.requireNext(consumed, birth.index());
    mass = Math.max(0, mass - birth.mass());
    consumed++;
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    t.putInt("BiologyVersion", 2);
    t.putString("RetainedMorph", retainedMorph);
    t.putUUID("Id", id);
    if (mother != null) t.putUUID("Mother", mother);
    if (father != null) t.putUUID("Father", father);
    t.putString("Kind", kind.name());
    t.put("MaternalGenome17", maternal.save());
    t.put("PaternalGenome17", paternal.save());
    t.putInt("Eggs", eggs);
    t.putInt("Consumed", consumed);
    t.putBoolean("Sexual", sexual);
    t.putDouble("Mass", mass);
    t.putDouble("Age", age);
    t.putDouble("Development", development);
    return t;
  }

  public static BroodRecord load(CompoundTag t) {
    int eggs = t.getInt("Eggs"), consumed = t.getInt("Consumed");
    if (consumed < 0 || consumed > eggs)
      throw new IllegalArgumentException("Invalid consumed egg count");
    var out =
        new BroodRecord(
            t.getUUID("Id"),
            t.hasUUID("Mother") ? t.getUUID("Mother") : null,
            t.hasUUID("Father") ? t.getUUID("Father") : null,
            Kind.valueOf(t.getString("Kind")),
            Genome17.load(t.getCompound("MaternalGenome17")),
            Genome17.load(t.getCompound("PaternalGenome17")),
            eggs,
            Math.max(Double.MIN_NORMAL, CellResources.safe(t.getDouble("Mass"))),
            t.getBoolean("Sexual"));
    out.retainedMorph = t.getString("RetainedMorph");
    if (out.kind == Kind.CHONKY && out.retainedMorph.isEmpty())
      out.retainMorph(ShoreMorph.CHONKY_SHRIMP);
    out.mass = CellResources.safe(t.getDouble("Mass"));
    out.consumed = consumed;
    out.age = CellResources.safe(t.getDouble("Age"));
    out.development = CellResources.clamp(t.getDouble("Development"));
    return out;
  }
}
