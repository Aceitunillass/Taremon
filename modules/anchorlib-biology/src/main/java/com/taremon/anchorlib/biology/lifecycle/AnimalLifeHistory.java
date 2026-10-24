package com.taremon.anchorlib.biology.lifecycle;

import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.anchorlib.biology.genetics.GeneticProfile;
import net.minecraft.nbt.CompoundTag;

/** Sex is separate from Genome17. Hatching/settlement are contexts, never age stages. */
public final class AnimalLifeHistory {
  public enum AgeStage {
    BABY,
    ADULT
  }

  public enum Sex {
    MALE,
    FEMALE,
    HERMAPHRODITE
  }

  private AgeStage stage = AgeStage.ADULT;
  private Sex sex;
  private double development, nutritionReserve;
  private long adultSince;

  public AnimalLifeHistory(boolean hermaphrodite, long seed) {
    sex = hermaphrodite ? Sex.HERMAPHRODITE : (seed & 1) == 0 ? Sex.FEMALE : Sex.MALE;
  }

  public void sex(Sex value) {
    sex = java.util.Objects.requireNonNull(value);
  }

  public AgeStage stage() {
    return stage;
  }

  public Sex sex() {
    return sex;
  }

  public double development() {
    return stage == AgeStage.ADULT ? 1 : development;
  }

  public long adultSince() {
    return adultSince;
  }

  public void newborn() {
    stage = AgeStage.BABY;
    development = nutritionReserve = 0;
    adultSince = 0;
  }

  public void ingest(double paidFood) {
    if (Double.isFinite(paidFood) && paidFood > 0)
      nutritionReserve = Math.min(8, nutritionReserve + paidFood);
  }

  public boolean advance(
      double ticks,
      long age,
      double hunger,
      double energy,
      double condition,
      double threat,
      GeneticProfile genes) {
    return advance(ticks, age, hunger, energy, condition, threat, genes, 24000);
  }

  public boolean advance(
      double ticks,
      long age,
      double hunger,
      double energy,
      double condition,
      double threat,
      GeneticProfile genes,
      long maturationTicks) {
    return advance(
        ticks, age, hunger, energy, condition, threat, genes, maturationTicks, () -> true);
  }

  public boolean advance(
      double ticks,
      long age,
      double hunger,
      double energy,
      double condition,
      double threat,
      GeneticProfile genes,
      long maturationTicks,
      java.util.function.BooleanSupplier beforeMaturation) {
    if (stage != AgeStage.BABY || !(ticks > 0) || !Double.isFinite(ticks) || maturationTicks <= 0)
      return false;
    double reserve = Math.min(1, nutritionReserve);
    double comfort =
        Math.min(Math.min(unit(1 - hunger), unit(energy)), unit(condition))
            * (1 - .8 * unit(threat));
    double progress =
        Math.min(
            nutritionReserve / 4, ticks / maturationTicks * genes.maturation() * reserve * comfort);
    development = Math.min(1, development + progress);
    nutritionReserve = Math.max(0, nutritionReserve - progress * 4);
    if (development < 1 || !beforeMaturation.getAsBoolean()) return false;
    stage = AgeStage.ADULT;
    adultSince = age;
    return true;
  }

  public boolean reproductive(
      double hunger, double energy, double condition, double threat, boolean cooldownReady) {
    return stage == AgeStage.ADULT && cooldownReady;
  }

  private static double unit(double x) {
    return Double.isFinite(x) ? Math.max(0, Math.min(1, x)) : 0;
  }

  public void save(CompoundTag t) {
    t.putInt("LifecycleVersion", 1);
    t.putString("AgeStage", stage.name());
    t.putString("Sex", sex.name());
    t.putDouble("Development", development);
    t.putDouble("DevelopmentNutrition", nutritionReserve);
    t.putLong("AdultSince", adultSince);
  }

  public void load(CompoundTag t) {
    stage = t.contains("AgeStage") ? AgeStage.valueOf(t.getString("AgeStage")) : AgeStage.ADULT;
    sex = t.contains("Sex") ? Sex.valueOf(t.getString("Sex")) : sex;
    development = unit(t.getDouble("Development"));
    nutritionReserve =
        Double.isFinite(t.getDouble("DevelopmentNutrition"))
            ? Math.max(0, Math.min(8, t.getDouble("DevelopmentNutrition")))
            : 0;
    adultSince = Math.max(0, t.getLong("AdultSince"));
  }
}
