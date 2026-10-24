package com.taremon.shores.biology;

import com.google.gson.*;
import net.minecraft.nbt.*;
import java.util.*;

/** One colony/UUID; neutral integer solid mask, no tentacle-plane collision or scaled pixels. */
public final class CnidarianColonyShape {
  public static net.minecraft.world.phys.Vec3 rotatePoint(int face, double x, double y, double z) {
    return switch (net.minecraft.core.Direction.values()[Math.floorMod(face, 6)]) {
      case UP -> new net.minecraft.world.phys.Vec3(x, y, z);
      case DOWN -> new net.minecraft.world.phys.Vec3(x, -y, -z);
      case EAST -> new net.minecraft.world.phys.Vec3(y, -x, z);
      case WEST -> new net.minecraft.world.phys.Vec3(-y, x, z);
      case NORTH -> new net.minecraft.world.phys.Vec3(x, z, -y);
      case SOUTH -> new net.minecraft.world.phys.Vec3(x, -z, y);
    };
  }

  public record Voxel(int x, int y, int z) {}

  public record PolypNode(int dx16, int dy16, int dz16, int yawQuarter, double maturity) {}

  public final List<PolypNode> nodes = new ArrayList<>();
  public final List<ShellCnidarianSurface.Socket> shellPolyps = new ArrayList<>(),
      shellTentacles = new ArrayList<>();
  public final List<Voxel> stolons = new ArrayList<>();

  private static void saveSockets(
      CompoundTag t, String key, List<ShellCnidarianSurface.Socket> sockets) {
    var list = new ListTag();
    for (var s : sockets) {
      var n = new CompoundTag();
      n.putInt("Voxel", s.voxel());
      n.putInt("Face", s.face());
      list.add(n);
    }
    t.put(key, list);
  }

  private static void loadSockets(
      CompoundTag t, String key, List<ShellCnidarianSurface.Socket> sockets, int limit) {
    sockets.clear();
    var list = t.getList(key, 10);
    for (int i = 0; i < Math.min(limit, list.size()); i++) {
      var n = list.getCompound(i);
      var s = new ShellCnidarianSurface.Socket(n.getInt("Voxel"), n.getInt("Face"));
      if (s.voxel() >= 0 && s.face() >= 0 && s.face() < 6 && !sockets.contains(s)) sockets.add(s);
    }
  }

  private static final List<Voxel> SOLID = loadMask();

  private static List<Voxel> loadMask() {
    try (var r =
        new java.io.InputStreamReader(
            Objects.requireNonNull(
                CnidarianColonyShape.class.getResourceAsStream(
                    "/assets/taremon_shores/biology/cnidarian_solid_mask.json")))) {
      var out = new ArrayList<Voxel>();
      for (var e : JsonParser.parseReader(r).getAsJsonArray()) {
        var a = e.getAsJsonArray();
        out.add(new Voxel(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()));
      }
      return List.copyOf(out);
    } catch (Exception e) {
      throw new IllegalStateException("Missing approved anemone occupancy", e);
    }
  }

  public CnidarianColonyShape() {
    nodes.add(new PolypNode(0, 0, 0, 0, 1));
  }

  public static Set<Voxel> occupancy(PolypNode n) {
    var out = new HashSet<Voxel>();
    for (var v : SOLID) {
      int x = v.x, z = v.z;
      for (int q = 0; q < Math.floorMod(n.yawQuarter, 4); q++) {
        int t = x;
        x = -z - 1;
        z = t;
      }
      out.add(new Voxel(x + n.dx16, v.y + n.dy16, z + n.dz16));
    }
    return out;
  }

  public boolean free(PolypNode n) {
    if (nodes.size() >= 12 || n.dx16 * n.dx16 + n.dz16 * n.dz16 > 28 * 28) return false;
    var mask = occupancy(n);
    return nodes.stream().noneMatch(p -> occupancy(p).stream().anyMatch(mask::contains));
  }

  public boolean add(PolypNode n, java.util.function.Predicate<Voxel> worldFree) {
    if (!free(n) || occupancy(n).stream().anyMatch(v -> !worldFree.test(v))) return false;
    nodes.add(n);
    return true;
  }

  public void mature(double dt) {
    for (int i = 0; i < nodes.size(); i++) {
      var n = nodes.get(i);
      nodes.set(
          i,
          new PolypNode(n.dx16, n.dy16, n.dz16, n.yawQuarter, Math.min(1, n.maturity + dt / 5600)));
    }
  }

  public int occupied() {
    return nodes.stream().mapToInt(n -> occupancy(n).size()).sum();
  }

  public void save(CompoundTag owner) {
    saveSockets(owner, "ShellPolypSockets", shellPolyps);
    saveSockets(owner, "ShellTentacleSockets", shellTentacles);
    var list = new ListTag();
    for (var n : nodes) {
      var t = new CompoundTag();
      t.putInt("X", n.dx16);
      t.putInt("Y", n.dy16);
      t.putInt("Z", n.dz16);
      t.putInt("Yaw", n.yawQuarter);
      t.putDouble("Maturity", n.maturity);
      list.add(t);
    }
    owner.put("PolypNodes", list);
    var roots = new ListTag();
    for (var v : stolons) {
      var t = new CompoundTag();
      t.putInt("X", v.x);
      t.putInt("Y", v.y);
      t.putInt("Z", v.z);
      roots.add(t);
    }
    owner.put("StolonNodes", roots);
  }

  public void load(CompoundTag owner) {
    loadSockets(owner, "ShellPolypSockets", shellPolyps, 4);
    loadSockets(owner, "ShellTentacleSockets", shellTentacles, 64);
    nodes.clear();
    var list = owner.getList("PolypNodes", 10);
    for (int i = 0; i < Math.min(12, list.size()); i++) {
      var t = list.getCompound(i);
      var n =
          new PolypNode(
              t.getInt("X"),
              t.getInt("Y"),
              t.getInt("Z"),
              Math.floorMod(t.getInt("Yaw"), 4),
              CellResources.clamp(t.getDouble("Maturity")));
      if (free(n)) nodes.add(n);
    }
    if (nodes.isEmpty()) nodes.add(new PolypNode(0, 0, 0, 0, 1));
    stolons.clear();
    var roots = owner.getList("StolonNodes", 10);
    for (int i = 0; i < Math.min(512, roots.size()); i++) {
      var t = roots.getCompound(i);
      stolons.add(new Voxel(t.getInt("X"), t.getInt("Y"), t.getInt("Z")));
    }
  }
}
