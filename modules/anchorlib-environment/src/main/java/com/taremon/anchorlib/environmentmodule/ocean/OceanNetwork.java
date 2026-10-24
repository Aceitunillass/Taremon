package com.taremon.anchorlib.environmentmodule.ocean;

import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environmentmodule.*;
import com.taremon.anchorlib.environmentmodule.sky.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.*;

/** Derived display data only. Current samples are nearby and revision/movement driven; tidal topology changes separately. */
public final class OceanNetwork {
  public record Sample(
      int index, int water, float x, float y, float z, float salinity, float temperature) {}

  public record Frame(
      String dimension,
      BlockPos anchor,
      long sun,
      AnchorGeometry geometry,
      long units,
      float speed,
      long topology,
      int[] tidal,
      List<Sample> samples)
      implements CustomPacketPayload {
    public Frame {
      tidal = tidal.clone();
      samples = List.copyOf(samples);
    }

    public static final Type<Frame> TYPE =
        new Type<>(
            ResourceLocation.fromNamespaceAndPath("anchorlib_environment", "ocean_field_v1"));

    public Type<? extends CustomPacketPayload> type() {
      return TYPE;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Frame> CODEC =
        StreamCodec.of(
            (b, f) -> {
              b.writeUtf(f.dimension, 128);
              b.writeBlockPos(f.anchor);
              b.writeLong(f.sun);
              com.taremon.anchorlib.ecology.AnchorGeometryCodec.write(f.geometry, b);
              b.writeLong(f.units);
              b.writeFloat(f.speed);
              b.writeLong(f.topology);
              b.writeVarInt(f.tidal.length);
              for (int m : f.tidal) b.writeInt(m);
              b.writeVarInt(f.samples.size());
              for (var s : f.samples) {
                b.writeVarInt(s.index);
                b.writeInt(s.water);
                b.writeFloat(s.x);
                b.writeFloat(s.y);
                b.writeFloat(s.z);
                b.writeFloat(s.salinity);
                b.writeFloat(s.temperature);
              }
            },
            b -> {
              String d = b.readUtf(128);
              var p = b.readBlockPos();
              long sun = b.readLong();
              var g = com.taremon.anchorlib.ecology.AnchorGeometryCodec.read(b);
              long units = b.readLong();
              float speed = b.readFloat();
              long rev = b.readLong();
              int n = b.readVarInt();
              if (n != 0 && n != g.cellCount())
                throw new IllegalArgumentException("Ocean topology size");
              int[] masks = new int[n];
              for (int i = 0; i < n; i++) masks[i] = b.readInt() & 0x7ffffff;
              n = b.readVarInt();
              if (n < 0 || n > 729) throw new IllegalArgumentException("Ocean sample count");
              var list = new ArrayList<Sample>(n);
              for (int i = 0; i < n; i++) {
                int index = b.readVarInt(), mask = b.readInt();
                float x = b.readFloat(),
                    y = b.readFloat(),
                    z = b.readFloat(),
                    s = b.readFloat(),
                    t = b.readFloat();
                if (index < 0
                    || index >= g.cellCount()
                    || !Float.isFinite(x)
                    || !Float.isFinite(y)
                    || !Float.isFinite(z)
                    || !Float.isFinite(s)
                    || !Float.isFinite(t)) throw new IllegalArgumentException("Ocean sample");
                list.add(new Sample(index, mask & 0x7ffffff, x, y, z, s, t));
              }
              return new Frame(d, p, sun, g, units, speed, rev, masks, List.copyOf(list));
            });
  }

  public static java.util.function.Consumer<Frame> client = p -> {};

  public static void register(RegisterPayloadHandlersEvent e) {
    e.registrar("ocean-field-v1")
        .playToClient(Frame.TYPE, Frame.CODEC, (p, c) -> c.enqueueWork(() -> client.accept(p)));
  }

  record Key(UUID player, String dimension, UUID anchor) {}

  record Sent(long field, long topology, long camera, float speed, long sun, long world) {}

  static final Map<Key, Sent> sent = new HashMap<>();

  public static void forgetPlayer(UUID player) {
    sent.keySet().removeIf(k -> k.player.equals(player));
  }

  public static void forgetDimension(String dimension) {
    sent.keySet().removeIf(k -> k.dimension.equals(dimension));
  }

  public static void forgetAnchor(String dimension, UUID anchor) {
    sent.keySet().removeIf(k -> k.dimension.equals(dimension) && k.anchor.equals(anchor));
  }

  public static void login(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) {
    forgetPlayer(e.getEntity().getUUID());
  }

  public static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) {
    forgetPlayer(e.getEntity().getUUID());
  }

  public static void dimension(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e) {
    forgetPlayer(e.getEntity().getUUID());
  }

  public static void clear() { sent.clear(); }

  public static void tick(LevelTickEvent.Post event) {
    if (!(event.getLevel() instanceof ServerLevel l) || l.getGameTime() % 10 != 0) return;
    if (l.getGameTime() % 200 == 0)
      sent.keySet().removeIf(k -> l.getServer().getPlayerList().getPlayer(k.player) == null);
    for (var a : EnvironmentHosts.anchors(l)) {
      if (!a.oceanEnabled()) {
        for (var player : l.players()) {
          var key = new Key(player.getUUID(), l.dimension().location().toString(), a.id());
          var old = sent.remove(key);
          if (old != null)
            PacketDistributor.sendToPlayer(
                player,
                new Frame(
                    l.dimension().location().toString(),
                    a.pos(),
                    old.sun,
                    a.geometry(),
                    a.clock().units(),
                    0,
                    old.topology,
                    new int[0],
                    List.of()));
        }
        continue;
      }
      var env = a.environment(l);
      if (env.known() == 0) continue;
      var grid = a.grid(l.dimension().location().toString());
      var profile = LocalSunData.get(l).forAnchor(l, a);
      long sun = profile == null ? Long.MIN_VALUE : profile.sunPosition();
      for (var player : l.players()) {
        if (!a.geometry()
                .contains(
                    a.pos().getX(),
                    a.pos().getY(),
                    a.pos().getZ(),
                    player.getX(),
                    player.getY(),
                    player.getZ())
            && player.distanceToSqr(a.pos().getX(), a.pos().getY(), a.pos().getZ())
                > Math.pow(a.geometry().sideBlocks() + 32, 2)) continue;
        long camera = grid.layout().keyAt(player.getX(), player.getY(), player.getZ()),
            revision = env.hydrologyRevision();
        var key = new Key(player.getUUID(), l.dimension().location().toString(), a.id());
        var old = sent.get(key);
        float speed = (float) (a.clock().deltaUnits() == 0 ? 0 : a.clock().deltaUnits() / 2.);
        if (old != null
            && old.field == env.revision()
            && old.topology == revision
            && old.camera == camera
            && old.speed == speed
            && old.sun == sun
            && l.getGameTime() - old.world < 100) continue;
        var samples = new ArrayList<Sample>();
        int cx = CellKey3D.x(camera), cy = CellKey3D.y(camera), cz = CellKey3D.z(camera);
        for (int y = cy - 4; y <= cy + 4; y++)
          for (int x = cx - 4; x <= cx + 4; x++)
            for (int z = cz - 4; z <= cz + 4; z++) {
              long k = CellKey3D.pack(x, y, z);
              int index = a.geometry().index(k);
              if (index < 0) continue;
              int mask = env.waterMask(k);
              double s = env.salinity(k);
              var c = env.cached(k);
              if (mask == 0 || !Double.isFinite(s) || !c.temperature().available()) continue;
              samples.add(
                  new Sample(
                      index,
                      mask,
                      (float) c.flowComponent(0, true),
                      (float) c.flowComponent(1, true),
                      (float) c.flowComponent(2, true),
                      (float) s,
                      (float) c.temperature().value()));
            }
        int[] tidal =
            old == null || old.topology != revision || old.sun != sun
                ? env.tidalMasks()
                : new int[0];
        PacketDistributor.sendToPlayer(
            player,
            new Frame(
                l.dimension().location().toString(),
                a.pos(),
                sun,
                a.geometry(),
                a.clock().units(),
                speed,
                revision,
                tidal,
                samples));
        sent.put(key, new Sent(env.revision(), revision, camera, speed, sun, l.getGameTime()));
      }
    }
  }

  private OceanNetwork() {}
}
