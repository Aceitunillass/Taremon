package com.taremon.shores.guide;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/** World-local and player-local discoveries. Reading a guide never unlocks a phenotype. */
public final class GuideDiscoveries extends SavedData {
  private final Map<UUID, Set<String>> players = new HashMap<>();

  public static GuideDiscoveries get(ServerPlayer p) {
    return p.server
        .overworld()
        .getDataStorage()
        .computeIfAbsent(
            new Factory<>(GuideDiscoveries::new, GuideDiscoveries::load, null),
            "taremon_field_guide");
  }

  public Set<String> known(UUID id) {
    return Collections.unmodifiableSet(players.getOrDefault(id, Set.of()));
  }

  public boolean observe(UUID id, String key, int phenotype) {
    var e = GuideCatalog.entry(key);
    if (e == null || phenotype < 0 || phenotype >= e.variants()) return false;
    boolean added =
        players
            .computeIfAbsent(id, k -> new HashSet<>())
            .add(GuideCatalog.base(key) + "#" + phenotype);
    if (added) setDirty();
    return added;
  }

  public static GuideDiscoveries load(CompoundTag tag, HolderLookup.Provider lookup) {
    var d = new GuideDiscoveries();
    var list = tag.getList("Players", 10);
    for (int i = 0; i < list.size(); i++) {
      var row = list.getCompound(i);
      if (!row.hasUUID("Player")) continue;
      var known = row.getList("Known", 8);
      var set = new HashSet<String>();
      for (int j = 0; j < Math.min(2048, known.size()); j++) {
        String token = known.getString(j);
        if (token.length() <= 96) set.add(token);
      }
      d.players.put(row.getUUID("Player"), set);
    }
    return d;
  }

  public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
    var list = new ListTag();
    players.forEach(
        (id, known) -> {
          var row = new CompoundTag();
          row.putUUID("Player", id);
          var values = new ListTag();
          known.stream().sorted().forEach(v -> values.add(StringTag.valueOf(v)));
          row.put("Known", values);
          list.add(row);
        });
    tag.put("Players", list);
    return tag;
  }
}
