package com.taremon.anchorlib.environmentmodule.structure;

import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.*;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Invalidation notice, never a copy of the world or persistent ecology. Sent after coherent Resume. */
public final class StructureNetwork {
  public record Notice(String dimension, BlockPos anchor) implements CustomPacketPayload {
    public static final Type<Notice> TYPE =
        new Type<>(
            ResourceLocation.fromNamespaceAndPath("anchorlib_environment", "terrain_rebuilt"));

    public Type<? extends CustomPacketPayload> type() {
      return TYPE;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Notice> CODEC =
        StreamCodec.of(
            (b, p) -> {
              b.writeUtf(p.dimension);
              b.writeBlockPos(p.anchor);
            },
            b -> new Notice(b.readUtf(), b.readBlockPos()));
  }

  public record Progress(
      String dimension,
      BlockPos anchor,
      long epoch,
      float fraction,
      boolean preparing,
      String stage)
      implements CustomPacketPayload {
    public static final Type<Progress> TYPE =
        new Type<>(
            ResourceLocation.fromNamespaceAndPath(
                "anchorlib_environment", "simulation_progress_v1"));

    public Type<Progress> type() {
      return TYPE;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Progress> CODEC =
        StreamCodec.of(
            (b, p) -> {
              b.writeUtf(p.dimension, 128);
              b.writeBlockPos(p.anchor);
              b.writeLong(p.epoch);
              b.writeFloat(p.fraction);
              b.writeBoolean(p.preparing);
              b.writeUtf(p.stage, 96);
            },
            b ->
                new Progress(
                    b.readUtf(128),
                    b.readBlockPos(),
                    b.readLong(),
                    b.readFloat(),
                    b.readBoolean(),
                    b.readUtf(96)));
  }

  public record Optics(
      String dimension,
      BlockPos anchor,
      long epoch,
      com.taremon.anchorlib.environment.AnchorGeometry geometry,
      float[] values)
      implements CustomPacketPayload {
    public Optics {
      if (values.length != geometry.cellCount() * 2)
        throw new IllegalArgumentException("Invalid optics length");
      values = values.clone();
    }

    public static final Type<Optics> TYPE =
        new Type<>(
            ResourceLocation.fromNamespaceAndPath("anchorlib_environment", "underwater_optics_v1"));

    public Type<Optics> type() {
      return TYPE;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Optics> CODEC =
        StreamCodec.of(
            (b, p) -> {
              b.writeUtf(p.dimension, 128);
              b.writeBlockPos(p.anchor);
              b.writeLong(p.epoch);
              com.taremon.anchorlib.ecology.AnchorGeometryCodec.write(p.geometry, b);
              for (float v : p.values) b.writeFloat(v);
            },
            b -> {
              String d = b.readUtf(128);
              var a = b.readBlockPos();
              long epoch = b.readLong();
              var g = com.taremon.anchorlib.ecology.AnchorGeometryCodec.read(b);
              float[] v = new float[g.cellCount() * 2];
              for (int i = 0; i < v.length; i++) v[i] = b.readFloat();
              return new Optics(d, a, epoch, g, v);
            });
  }

  public static java.util.function.Consumer<Notice> client = p -> {};
  public static java.util.function.Consumer<Progress> progressClient = p -> {};
  public static java.util.function.Consumer<Optics> opticsClient = p -> {};

  public static void register(RegisterPayloadHandlersEvent e) {
    e.registrar("static-terrain-v1")
        .playToClient(Notice.TYPE, Notice.CODEC, (p, c) -> c.enqueueWork(() -> client.accept(p)));
    e.registrar("simulation-visuals-v1")
        .playToClient(
            Progress.TYPE, Progress.CODEC, (p, c) -> c.enqueueWork(() -> progressClient.accept(p)))
        .playToClient(
            Optics.TYPE, Optics.CODEC, (p, c) -> c.enqueueWork(() -> opticsClient.accept(p)));
  }

  public static void rebuilt(ServerLevel l, BlockPos p) {
    for (var player : l.players())
      PacketDistributor.sendToPlayer(player, new Notice(l.dimension().location().toString(), p));
  }

  private StructureNetwork() {}
}
