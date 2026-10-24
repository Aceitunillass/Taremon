package com.taremon.shores.reef;

import com.taremon.shores.biology.CoralShape;
import java.util.*;
import net.minecraft.nbt.*;

/** Reuses paid coral quarter-block units; stable frontier growth, stored individually. */
public final class ReefGrowth {
  public static final double UNIT_MASS = .035;
  public static final int MAX_UNITS = 96;
  public final List<CoralShape.Unit> units = new ArrayList<>(List.of(new CoralShape.Unit(0, 0, 0)));

  public List<CoralShape.Unit> candidates(long seed) {
    var out = new LinkedHashSet<CoralShape.Unit>();
    for (var u : CoralShape.units(seed)) if (!units.contains(u) && touches(u)) out.add(u);
    var random = new Random(seed ^ units.size() * 0x9e3779b97f4a7c15L);
    for (int n = 0; n < 64; n++) {
      var p = units.get(random.nextInt(units.size()));
      int d = random.nextInt(6);
      var u =
          new CoralShape.Unit(
              p.x() + (d == 0 ? -1 : d == 1 ? 1 : 0),
              p.y() + (d == 2 ? -1 : d == 3 ? 1 : 0),
              p.z() + (d == 4 ? -1 : d == 5 ? 1 : 0));
      if (u.y() < 0
          || u.y() > 12
          || Math.abs(u.x()) > 8
          || Math.abs(u.z()) > 8
          || units.contains(u)) continue;
      out.add(u);
    }
    return List.copyOf(out);
  }

  public boolean touches(CoralShape.Unit p) {
    return units.stream()
        .anyMatch(
            u -> Math.abs(u.x() - p.x()) + Math.abs(u.y() - p.y()) + Math.abs(u.z() - p.z()) == 1);
  }

  public void save(CompoundTag t) {
    var list = new ListTag();
    for (var u : units) {
      var n = new CompoundTag();
      n.putInt("X", u.x());
      n.putInt("Y", u.y());
      n.putInt("Z", u.z());
      list.add(n);
    }
    t.put("ReefBranches", list);
  }

  public void load(CompoundTag t) {
    units.clear();
    for (var v : t.getList("ReefBranches", 10)) {
      var n = (CompoundTag) v;
      var u = new CoralShape.Unit(n.getInt("X"), n.getInt("Y"), n.getInt("Z"));
      if (units.size() >= MAX_UNITS) break;
      if (u.y() >= 0
          && u.y() <= 12
          && Math.abs(u.x()) <= 8
          && Math.abs(u.z()) <= 8
          && !units.contains(u)
          && (units.isEmpty() || touches(u))) units.add(u);
    }
    if (units.isEmpty()) units.add(new CoralShape.Unit(0, 0, 0));
  }
}
