package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.genetics.Genome17;
import com.taremon.shores.genetics.*;
import com.taremon.anchorlib.biology.genetics.*;
import net.minecraft.nbt.CompoundTag;
import java.util.*;

/** Exactly one or two persistent eggs, one stable chick per consumed egg. */
public final class GullBrood {
  public final UUID id, mother, father;
  public final Genome17 maternal, paternal;
  public final int eggs;
  public double mass, incubation;
  public int hatched;
  public final List<UUID> children = new ArrayList<>();
  public final Set<UUID> independentChildren = new HashSet<>();

  public GullBrood(
      UUID id,
      UUID mother,
      UUID father,
      Genome17 maternal,
      Genome17 paternal,
      int eggs,
      double paid) {
    if (eggs < 1 || eggs > 2 || !Double.isFinite(paid) || paid <= 0)
      throw new IllegalArgumentException();
    this.id = id;
    this.mother = mother;
    this.father = father;
    this.maternal = maternal;
    this.paternal = paternal;
    this.eggs = eggs;
    mass = paid;
  }

  public void incubate(double dt, boolean caregiver) {
    if (caregiver && Double.isFinite(dt) && dt > 0)
      incubation = Math.min(1, incubation + dt / 2400.);
  }

  public UUID nextId() {
    return com.taremon.anchorlib.biology.reproduction.BirthIdentity.child(id, "chick", hatched);
  }

  public Genome17 nextGenome() {
    return Genome17.sexual(
        maternal,
        paternal,
        new Random(id.getLeastSignificantBits() ^ hatched * 0x9e3779b97f4a7c15L));
  }

  public double consume() {
    if (incubation < 1 || hatched >= eggs) throw new IllegalStateException();
    double paid =
        com.taremon.anchorlib.biology.reproduction.BirthIdentity.share(mass, eggs, hatched);
    children.add(nextId());
    mass -= paid;
    hatched++;
    return paid;
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    t.putInt("BiologyVersion", 1);
    t.putUUID("Id", id);
    t.putUUID("Mother", mother);
    t.putUUID("Father", father);
    t.put("Maternal", maternal.save());
    t.put("Paternal", paternal.save());
    t.putInt("Eggs", eggs);
    t.putInt("Hatched", hatched);
    t.putDouble("Mass", mass);
    t.putDouble("Incubation", incubation);
    var ids = new net.minecraft.nbt.ListTag();
    children.forEach(id -> ids.add(net.minecraft.nbt.StringTag.valueOf(id.toString())));
    t.put("Children", ids);
    var independent = new net.minecraft.nbt.ListTag();
    independentChildren.forEach(
        id -> independent.add(net.minecraft.nbt.StringTag.valueOf(id.toString())));
    t.put("IndependentChildren", independent);
    return t;
  }

  public static GullBrood load(CompoundTag t) {
    var b =
        new GullBrood(
            t.getUUID("Id"),
            t.getUUID("Mother"),
            t.getUUID("Father"),
            Genome17.load(t.getCompound("Maternal")),
            Genome17.load(t.getCompound("Paternal")),
            t.getInt("Eggs"),
            Math.max(Double.MIN_NORMAL, CellResources.safe(t.getDouble("Mass"))));
    b.mass = CellResources.safe(t.getDouble("Mass"));
    b.incubation = CellResources.clamp(t.getDouble("Incubation"));
    b.hatched = Math.max(0, Math.min(b.eggs, t.getInt("Hatched")));
    for (var id : t.getList("Children", 8))
      if (b.children.size() < 2) b.children.add(UUID.fromString(id.getAsString()));
    for (var id : t.getList("IndependentChildren", 8)) {
      var child = UUID.fromString(id.getAsString());
      if (b.children.contains(child)) b.independentChildren.add(child);
    }
    return b;
  }
}
