package com.taremon.shores.audio;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Captions are sent only from the actual fauna sound emission path, within that sound's audible radius. */
public final class AnimalSpeechNetwork {
  public record Speech(
      String dimension,
      UUID source,
      int entity,
      String label,
      String message,
      long issued,
      float radius,
      double x,
      double y,
      double z)
      implements CustomPacketPayload {
    public Speech {
      if (dimension.length() > 128
          || label.length() > 96
          || message.length() > 96
          || !Float.isFinite(radius)
          || radius <= 0
          || radius > 105
          || !Double.isFinite(x + y + z))
        throw new IllegalArgumentException("Invalid animal caption");
    }

    public static final Type<Speech> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("taremon_shores", "animal_speech_v1"));

    public Type<Speech> type() {
      return TYPE;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Speech> CODEC =
        StreamCodec.of(
            (b, p) -> {
              b.writeUtf(p.dimension, 128);
              b.writeUUID(p.source);
              b.writeVarInt(p.entity);
              b.writeUtf(p.label, 96);
              b.writeUtf(p.message, 96);
              b.writeLong(p.issued);
              b.writeFloat(p.radius);
              b.writeDouble(p.x);
              b.writeDouble(p.y);
              b.writeDouble(p.z);
            },
            b ->
                new Speech(
                    b.readUtf(128),
                    b.readUUID(),
                    b.readVarInt(),
                    b.readUtf(96),
                    b.readUtf(96),
                    b.readLong(),
                    b.readFloat(),
                    b.readDouble(),
                    b.readDouble(),
                    b.readDouble()));
  }

  public static java.util.function.Consumer<Speech> client = p -> {};

  public static void register(RegisterPayloadHandlersEvent e) {
    e.registrar("animal-speech-v1")
        .playToClient(Speech.TYPE, Speech.CODEC, (p, c) -> c.enqueueWork(() -> client.accept(p)));
  }

  public static void emitted(
      net.minecraft.world.entity.Entity entity, FaunaSoundPolicy.Cue soundCue) {
    String cue = soundCue.name();
    if (!(entity.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
    String message = AnimalSpeech.meaning(cue, FaunaAudio.context(entity, soundCue.priority()));
    if (message == null) return;
    String label =
        entity instanceof com.taremon.anchorlib.biology.organism.EcologicalOrganism o
            ? o.readableLabel()
            : entity.getName().getString();
    float radius = entity instanceof com.taremon.shores.entity.FlightBody ? 24 : 16;
    var packet =
        new Speech(
            level.dimension().location().toString(),
            entity.getUUID(),
            entity.getId(),
            label,
            message,
            level.getGameTime(),
            radius,
            entity.getX(),
            entity.getY(),
            entity.getZ());
    for (var player : level.players())
      if (player.distanceToSqr(entity) <= radius * radius)
        PacketDistributor.sendToPlayer(player, packet);
  }

  private AnimalSpeechNetwork() {}
}
