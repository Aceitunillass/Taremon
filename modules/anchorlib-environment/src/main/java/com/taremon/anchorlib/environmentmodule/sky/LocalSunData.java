package com.taremon.anchorlib.environmentmodule.sky;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** Small dimension-local registry keeps the sky stable even when the sun's chunk unloads. Never loads chunks. */
public final class LocalSunData extends SavedData {
  private final Map<Long, OrbitalState> orbitals = new HashMap<>();
  private static final OrbitalState NO_MOON = new OrbitalState();

  public void basinOrigin(long pos, int origin) {
    orbitals.computeIfAbsent(pos, k -> new OrbitalState()).basinOrigin =
        Math.max(0, Math.min(2, origin));
    revision++;
    setDirty();
  }

  public OrbitalState orbital(long pos) {
    return orbitals.getOrDefault(pos, NO_MOON);
  }

  public void moon(long pos, boolean installed, long ticks) {
    orbitals.computeIfAbsent(pos, k -> new OrbitalState()).install(installed, ticks);
    revision++;
    setDirty();
  }

  private final Map<Long, LocalSkyProfile> suns = new TreeMap<>();
  long revision = 0, sentRevision = -1;
  private boolean bindingsChecked;
  private long ownerRevision = -1;
  private int ownerCount = -1;
  private final Map<UUID, LocalSkyProfile> owners = new HashMap<>();

  public LocalSkyProfile forAnchor(
      ServerLevel level, com.taremon.anchorlib.environmentmodule.EnvironmentAnchor anchor) {
    var anchors = com.taremon.anchorlib.environmentmodule.EnvironmentHosts.anchors(level);
    if (ownerRevision != revision || ownerCount != anchors.size()) {
      owners.clear();
      for (var p : suns.values()) {
        var pos = net.minecraft.core.BlockPos.of(p.sunPosition());
        if (!p.anchorBound()) continue;
        for (var a : anchors)
          if (a.pos().getX() + .5 == p.centerX()
              && a.pos().getZ() + .5 == p.centerZ()
              && a.contains(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5)) {
            owners.putIfAbsent(a.id(), p);
            break;
          }
      }
      ownerRevision = revision;
      ownerCount = anchors.size();
    }
    var owned = owners.get(anchor.id());
    if (owned == null)
      for (var p : suns.values()) {
        var sun = net.minecraft.core.BlockPos.of(p.sunPosition());
        if (p.anchorBound()
            && anchor.pos().getX() + .5 == p.centerX()
            && anchor.pos().getZ() + .5 == p.centerZ()
            && anchor.contains(sun.getX() + .5, sun.getY() + .5, sun.getZ() + .5)) {
          owners.put(anchor.id(), p);
          return p;
        }
      }
    return owned;
  }

  public static LocalSunData get(ServerLevel level) {
    var data =
        level
            .getDataStorage()
            .computeIfAbsent(
                new Factory<>(LocalSunData::new, LocalSunData::load), "taremon_local_suns");
    if (!data.bindingsChecked) {
      data.bindingsChecked = true;
      for (var p : data.profiles()) data.put(bind(level, p));
    }
    return data;
  }

  public static LocalSkyProfile bind(ServerLevel level, LocalSkyProfile p) {
    var pos = net.minecraft.core.BlockPos.of(p.sunPosition());
    var anchor =
        com.taremon.anchorlib.environmentmodule.EnvironmentHosts.anchors(level).stream()
            .filter(a -> a.contains(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5))
            .findFirst()
            .orElse(null);
    boolean bound = anchor != null;
    double x = bound ? anchor.pos().getX() + .5 : pos.getX() + .5,
        z = bound ? anchor.pos().getZ() + .5 : pos.getZ() + .5;
    var geometry =
        bound ? anchor.geometry() : com.taremon.anchorlib.environment.AnchorGeometry.LEGACY;
    double radius =
        bound
            ? (geometry.shape() == com.taremon.anchorlib.environment.AnchorShape.CUBE
                ? geometry.sideBlocks() / 2.
                : 30)
            : p.radius();
    return bound == p.anchorBound()
            && x == p.centerX()
            && z == p.centerZ()
            && geometry.equals(p.geometry())
            && radius == p.radius()
        ? p
        : new LocalSkyProfile(
            p.sunPosition(),
            x,
            z,
            radius,
            p.transitionRadius(),
            p.localDayLengthTicks(),
            p.epoch(),
            p.offset(),
            bound,
            geometry);
  }

  public List<LocalSkyProfile> profiles() {
    return List.copyOf(suns.values());
  }

  public void put(LocalSkyProfile p) {
    if (!p.equals(suns.put(p.sunPosition(), p))) {
      revision++;
      setDirty();
    }
  }

  public void remove(long pos) {
    if (suns.remove(pos) != null) {
      orbitals.remove(pos);
      revision++;
      setDirty();
    }
  }

  public static CompoundTag encode(LocalSkyProfile p) {
    var t = new CompoundTag();
    t.putInt("SolarModuleVersion", 2);
    t.putLong("Sun", p.sunPosition());
    t.putBoolean("AnchorBound", p.anchorBound());
    t.put("Geometry", com.taremon.anchorlib.ecology.AnchorGeometryCodec.save(p.geometry()));
    t.putDouble("CenterX", p.centerX());
    t.putDouble("CenterZ", p.centerZ());
    t.putDouble("Radius", p.radius());
    t.putDouble("TransitionRadius", p.transitionRadius());
    t.putInt("LocalDayLengthTicks", p.localDayLengthTicks());
    t.putLong("Epoch", p.epoch());
    t.putLong("Offset", p.offset());
    return t;
  }

  public static LocalSkyProfile decode(CompoundTag t) {
    return new LocalSkyProfile(
        t.getLong("Sun"),
        t.getDouble("CenterX"),
        t.getDouble("CenterZ"),
        t.getDouble("Radius"),
        t.getInt("SolarModuleVersion") < 2 && t.getDouble("TransitionRadius") == 48
            ? 12
            : t.getDouble("TransitionRadius"),
        t.getInt("LocalDayLengthTicks"),
        t.getLong("Epoch"),
        t.getLong("Offset"),
        t.getBoolean("AnchorBound"),
        com.taremon.anchorlib.ecology.AnchorGeometryCodec.load(t.getCompound("Geometry")));
  }

  private static LocalSunData load(CompoundTag tag, HolderLookup.Provider provider) {
    var d = new LocalSunData();
    for (Tag entry : tag.getList("Suns", Tag.TAG_COMPOUND))
      try {
        var p = decode((CompoundTag) entry);
        d.suns.put(p.sunPosition(), p);
        if (((CompoundTag) entry).contains("Orbital"))
          d.orbitals.put(
              p.sunPosition(), OrbitalState.load(((CompoundTag) entry).getCompound("Orbital")));
      } catch (IllegalArgumentException ignored) {
      }
    return d;
  }

  @Override
  public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
    var list = new ListTag();
    suns.values()
        .forEach(
            p -> {
              var row = encode(p);
              var orbital = orbitals.get(p.sunPosition());
              if (orbital != null) row.put("Orbital", orbital.save());
              list.add(row);
            });
    tag.put("Suns", list);
    return tag;
  }
}
