package com.taremon.anchorlib.identity;

import java.util.*;
import java.util.regex.*;
import net.minecraft.nbt.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public final class ReadableIds extends SavedData {
  private final ReadableIdStore store = new ReadableIdStore();
  private static final Pattern UUID_TEXT =
      Pattern.compile(
          "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

  public static ReadableIds get(ServerLevel level) {
    return level
        .getDataStorage()
        .computeIfAbsent(
            new SavedData.Factory<>(ReadableIds::new, ReadableIds::load, null),
            "anchorlib_readable_ids");
  }

  public long assign(UUID uuid, String domain, String label, long requested) {
    var old = store.get(uuid);
    var e = store.assign(uuid, domain, label, requested);
    if (old == null) setDirty();
    return e.number();
  }

  public String label(UUID uuid) {
    if (uuid == null) return "none";
    var e = store.get(uuid);
    return e == null ? "Unloaded reference" : e.readable();
  }

  public String humanize(String text) {
    Matcher m = UUID_TEXT.matcher(text);
    StringBuilder b = new StringBuilder();
    while (m.find())
      m.appendReplacement(b, Matcher.quoteReplacement(label(UUID.fromString(m.group()))));
    m.appendTail(b);
    return b.toString();
  }

  public static ReadableIds load(CompoundTag tag, HolderLookup.Provider provider) {
    var ids = new ReadableIds();
    for (Tag raw : tag.getList("Entries", 10)) {
      var e = (CompoundTag) raw;
      if (e.hasUUID("UUID"))
        ids.store.assign(
            e.getUUID("UUID"), e.getString("Domain"), e.getString("Label"), e.getLong("Number"));
    }
    var counters = tag.getCompound("Counters");
    for (String key : counters.getAllKeys()) ids.store.restoreCounter(key, counters.getLong(key));
    return ids;
  }

  @Override
  public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
    var list = new ListTag();
    for (var e : store.entries()) {
      var x = new CompoundTag();
      x.putUUID("UUID", e.uuid());
      x.putString("Domain", e.domain());
      x.putString("Label", e.label());
      x.putLong("Number", e.number());
      list.add(x);
    }
    tag.put("Entries", list);
    var counters = new CompoundTag();
    store.counters().forEach(counters::putLong);
    tag.put("Counters", counters);
    return tag;
  }
}
