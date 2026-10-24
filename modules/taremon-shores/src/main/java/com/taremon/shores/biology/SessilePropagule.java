package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.genetics.GeneticState;
import com.taremon.anchorlib.biology.genetics.Genome17;
import java.util.UUID;
import com.taremon.shores.genetics.*;
import com.taremon.anchorlib.biology.genetics.*;
import net.minecraft.nbt.CompoundTag;

/** A finite paid propagule, represented by the Anchor's existing aggregate renderer. */
public final class SessilePropagule {
  public AlgalMorph algalMorph = AlgalMorph.ULVA;
  public final GeneticState genetics;
  public final UUID id, parent;
  public final SessileOrganism.Kind kind;
  public final long seed;
  public long cell, lastUnits, goalCell, support, target;
  public int face;
  public boolean goal;
  public double x, y, z, mass, age, searchAt, gx, gy, gz;

  public SessilePropagule(
      UUID id,
      UUID parent,
      SessileOrganism.Kind kind,
      long seed,
      long cell,
      double x,
      double y,
      double z,
      double mass) {
    this.id = id;
    this.parent = parent;
    this.kind = kind;
    this.seed = seed;
    this.cell = cell;
    this.x = x;
    this.y = y;
    this.z = z;
    this.mass = mass;
    genetics = new GeneticState(id.getMostSignificantBits() ^ seed);
  }

  public BiologyNetwork.Individual visual() {
    return new BiologyNetwork.Individual(
        id,
        (byte) (2 + kind.ordinal()),
        seed,
        (float) x,
        (float) y,
        (float) z,
        (byte) 1,
        (float) mass,
        1,
        (byte) genetics.genome().value(Genome17.Locus.PHENOTYPIC_VARIANT),
        1,
        (byte) algalMorph.ordinal());
  }

  public CompoundTag save() {
    var t = new CompoundTag();
    genetics.save(t);
    t.putUUID("Id", id);
    t.putUUID("Parent", parent);
    t.putString("Kind", kind.name());
    t.putString("AlgalMorph", algalMorph.name());
    t.putLong("Seed", seed);
    t.putLong("Cell", cell);
    t.putDouble("X", x);
    t.putDouble("Y", y);
    t.putDouble("Z", z);
    t.putDouble("Mass", mass);
    t.putDouble("Age", age);
    t.putDouble("SearchAt", searchAt);
    t.putBoolean("Goal", goal);
    t.putLong("GoalCell", goalCell);
    t.putLong("Support", support);
    t.putLong("Target", target);
    t.putInt("Face", face);
    t.putDouble("GX", gx);
    t.putDouble("GY", gy);
    t.putDouble("GZ", gz);
    return t;
  }

  public static SessilePropagule load(CompoundTag t, long units) {
    var p =
        new SessilePropagule(
            t.getUUID("Id"),
            t.getUUID("Parent"),
            SessileOrganism.Kind.valueOf(t.getString("Kind")),
            t.getLong("Seed"),
            t.getLong("Cell"),
            t.getDouble("X"),
            t.getDouble("Y"),
            t.getDouble("Z"),
            CellResources.safe(t.getDouble("Mass")));
    p.genetics.load(t, p.id.getMostSignificantBits() ^ p.seed);
    if (!Double.isFinite(p.x + p.y + p.z)
        || Math.abs(p.x) > 64
        || Math.abs(p.y) > 64
        || Math.abs(p.z) > 64) throw new IllegalArgumentException();
    p.algalMorph = AlgalMorph.saved(t.getString("AlgalMorph"));
    p.age = CellResources.safe(t.getDouble("Age"));
    p.searchAt = CellResources.safe(t.getDouble("SearchAt"));
    p.goal = t.getBoolean("Goal");
    p.goalCell = t.getLong("GoalCell");
    p.support = t.getLong("Support");
    p.target = t.getLong("Target");
    p.face = Math.max(0, Math.min(5, t.getInt("Face")));
    p.gx = t.getDouble("GX");
    p.gy = t.getDouble("GY");
    p.gz = t.getDouble("GZ");
    if (!Double.isFinite(p.gx + p.gy + p.gz)
        || Math.abs(p.gx) > 64
        || Math.abs(p.gy) > 64
        || Math.abs(p.gz) > 64) p.goal = false;
    p.lastUnits = units;
    return p;
  }
}
