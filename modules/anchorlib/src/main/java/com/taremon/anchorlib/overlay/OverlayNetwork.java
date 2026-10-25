package com.taremon.anchorlib.overlay;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.*;
import java.util.function.*;

/** Generic selection and binary snapshots. Consumers provide authorization for their Inspector. */
public final class OverlayNetwork {
  private OverlayNetwork() {}

  private static final Map<String, BiConsumer<ServerPlayer, OverlaySelection>> SELECT =
      new HashMap<>();
  public static Consumer<Snapshot> clientSnapshot = p -> {};

  public static void selectionHandler(
      String registry, BiConsumer<ServerPlayer, OverlaySelection> handler) {
    OverlayRegistry.validateId(registry);
    SELECT.put(registry, handler);
  }

  public record Select(OverlaySelection selection) implements CustomPacketPayload {
    public static final Type<Select> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("anchorlib", "overlay_select"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Select> CODEC =
        new StreamCodec<>() {
          public Select decode(RegistryFriendlyByteBuf b) {
            return new Select(new OverlaySelection(b.readUtf(128), b.readUtf(128), b.readUtf(128)));
          }

          public void encode(RegistryFriendlyByteBuf b, Select p) {
            b.writeUtf(p.selection.registry(), 128);
            b.writeUtf(p.selection.metric(), 128);
            b.writeUtf(p.selection.filter(), 128);
          }
        };

    public Type<Select> type() {
      return TYPE;
    }
  }

  public record Snapshot(
      String registry,
      UUID anchor,
      String dimension,
      int x,
      int y,
      int z,
      String metric,
      OverlayMetric.Family family,
      long revision,
      int loaded,
      boolean full,
      OverlayGeometry geometry,
      byte[] bytes,
      double time,
      double speed)
      implements CustomPacketPayload {
    public static final int MAX_BYTES = BlockBox.MAX_BLOCKS * 4;

    public Snapshot(
        String registry,
        UUID anchor,
        String dimension,
        int x,
        int y,
        int z,
        String metric,
        OverlayMetric.Family family,
        long revision,
        int loaded,
        boolean full,
        OverlayGeometry geometry,
        byte[] bytes) {
      this(
          registry, anchor, dimension, x, y, z, metric, family, revision, loaded, full, geometry,
          bytes, 0, 0);
    }

    public Snapshot {
      if (!Double.isFinite(time + speed) || time < 0 || speed < 0 || speed > 100)
        throw new IllegalArgumentException();
      if (registry == null
          || anchor == null
          || dimension == null
          || metric == null
          || family == null
          || bytes == null
          || registry.length() > 128
          || dimension.length() > 128
          || metric.length() > 128
          || loaded < 0
          || loaded > BlockBox.MAX_BLOCKS
          || bytes.length > MAX_BYTES
          || full != (geometry != null)) throw new IllegalArgumentException("Invalid snapshot");
      bytes = bytes.clone();
    }

    @Override
    public byte[] bytes() {
      return bytes.clone();
    }

    public static final Type<Snapshot> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("anchorlib", "overlay_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC =
        new StreamCodec<>() {
          public Snapshot decode(RegistryFriendlyByteBuf b) {
            String r = b.readUtf(128);
            UUID a = b.readUUID();
            String d = b.readUtf(128);
            int x = b.readInt(), y = b.readInt(), z = b.readInt();
            String m = b.readUtf(128);
            int type = b.readUnsignedByte();
            if (type >= OverlayMetric.Family.values().length) throw new IllegalArgumentException();
            var f = OverlayMetric.Family.values()[type];
            long revision = b.readLong();
            int loaded = b.readVarInt();
            boolean full = b.readBoolean();
            OverlayGeometry geometry = null;
            if (full) {
              var box =
                  new BlockBox(
                      b.readInt(),
                      b.readInt(),
                      b.readInt(),
                      b.readVarInt(),
                      b.readVarInt(),
                      b.readVarInt());
              int size = b.readVarInt(), count = b.readVarInt();
              if (count < 0
                  || count > 65536
                  || f != OverlayMetric.Family.BLOCK_CATEGORICAL && count == 0
                  || f == OverlayMetric.Family.BLOCK_CATEGORICAL && count != 0)
                throw new IllegalArgumentException();
              long[] keys = new long[count];
              for (int i = 0; i < count; i++) keys[i] = b.readLong();
              geometry = new OverlayGeometry(box, size, keys);
            }
            byte[] data = b.readByteArray(MAX_BYTES);
            double time = f == OverlayMetric.Family.CELL_VECTOR ? b.readDouble() : 0,
                speed = f == OverlayMetric.Family.CELL_VECTOR ? b.readDouble() : 0;
            return new Snapshot(
                r, a, d, x, y, z, m, f, revision, loaded, full, geometry, data, time, speed);
          }

          public void encode(RegistryFriendlyByteBuf b, Snapshot p) {
            b.writeUtf(p.registry, 128);
            b.writeUUID(p.anchor);
            b.writeUtf(p.dimension, 128);
            b.writeInt(p.x);
            b.writeInt(p.y);
            b.writeInt(p.z);
            b.writeUtf(p.metric, 128);
            b.writeByte(p.family.ordinal());
            b.writeLong(p.revision);
            b.writeVarInt(p.loaded);
            b.writeBoolean(p.full);
            if (p.full) {
              var box = p.geometry.box();
              b.writeInt(box.minX());
              b.writeInt(box.minY());
              b.writeInt(box.minZ());
              b.writeVarInt(box.sizeX());
              b.writeVarInt(box.sizeY());
              b.writeVarInt(box.sizeZ());
              b.writeVarInt(p.geometry.cellSize());
              b.writeVarInt(p.geometry.count());
              for (long k : p.geometry.keys()) b.writeLong(k);
            }
            b.writeByteArray(p.bytes);
            if (p.family == OverlayMetric.Family.CELL_VECTOR) {
              b.writeDouble(p.time);
              b.writeDouble(p.speed);
            }
          }
        };

    public Type<Snapshot> type() {
      return TYPE;
    }
  }

  public record Fragment(OverlayFragments.Part part) implements CustomPacketPayload {
    public static final Type<Fragment> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("anchorlib", "overlay_fragment"));

    public Type<Fragment> type() {
      return TYPE;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Fragment> CODEC =
        StreamCodec.of(
            (b, f) -> {
              var p = f.part();
              b.writeUUID(p.id());
              b.writeVarInt(p.total());
              b.writeVarInt(p.index());
              b.writeVarInt(p.length());
              b.writeByteArray(p.bytes());
            },
            b ->
                new Fragment(
                    new OverlayFragments.Part(
                        b.readUUID(),
                        b.readVarInt(),
                        b.readVarInt(),
                        b.readVarInt(),
                        b.readByteArray(OverlayFragments.CHUNK))));
  }

  private static final Map<UUID, ArrayDeque<OverlayFragments.Part>> sending = new HashMap<>();
  private static final OverlayFragments.Receiver receiving = new OverlayFragments.Receiver();
  public static long bytesSent, packetsSent;

  /** Server-thread lifecycle; preserve mod-wide selection handlers across sessions. */
  public static void logout(UUID player) {
    sending.remove(player);
  }

  public static void clearServerTransfers() {
    sending.clear();
  }

  public static boolean ready(ServerPlayer player) {
    return !sending.containsKey(player.getUUID());
  }

  public static void send(ServerPlayer player, Snapshot snapshot) {
    if (!ready(player)) return;
    var b = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), player.registryAccess());
    try {
      Snapshot.CODEC.encode(b, snapshot);
      byte[] bytes = new byte[b.readableBytes()];
      b.readBytes(bytes);
      if (bytes.length <= OverlayFragments.CHUNK) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, snapshot);
        bytesSent += bytes.length;
        packetsSent++;
      } else
        sending.put(
            player.getUUID(), new ArrayDeque<>(OverlayFragments.split(bytes, UUID.randomUUID())));
    } finally {
      b.release();
    }
  }

  public static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
    var it = sending.entrySet().iterator();
    while (it.hasNext()) {
      var entry = it.next();
      var player = event.getServer().getPlayerList().getPlayer(entry.getKey());
      if (player == null) {
        it.remove();
        continue;
      }
      for (int n = 0; n < 4 && !entry.getValue().isEmpty(); n++) {
        var p = entry.getValue().removeFirst();
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new Fragment(p));
        bytesSent += p.bytes().length;
        packetsSent++;
      }
      if (entry.getValue().isEmpty()) it.remove();
    }
  }

  public static void register(RegisterPayloadHandlersEvent event) {
    var r = event.registrar("0.7-geometry");
    r.playToServer(
        Select.TYPE,
        Select.CODEC,
        (p, c) -> {
          if (c.player() instanceof ServerPlayer sp) {
            var handler = SELECT.get(p.selection.registry());
            if (handler != null) handler.accept(sp, p.selection);
          }
        });
    r.playToClient(Snapshot.TYPE, Snapshot.CODEC, (p, c) -> clientSnapshot.accept(p));
    r.playToClient(
        Fragment.TYPE,
        Fragment.CODEC,
        (p, c) -> {
          byte[] data = receiving.accept(p.part(), System.nanoTime() / 1000000);
          if (data != null) {
            var b =
                new RegistryFriendlyByteBuf(
                    io.netty.buffer.Unpooled.wrappedBuffer(data), c.player().registryAccess());
            try {
              clientSnapshot.accept(Snapshot.CODEC.decode(b));
            } finally {
              b.release();
            }
          }
        });
  }
}
