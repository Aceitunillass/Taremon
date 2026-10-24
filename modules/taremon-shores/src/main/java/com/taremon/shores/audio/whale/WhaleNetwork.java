package com.taremon.shores.audio.whale;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-authoritative word envelopes. Never sends audio bytes or accepts client commands. */
public final class WhaleNetwork {
  public record Vocal(
      UUID event,
      UUID anchor,
      UUID speaker,
      int entity,
      int word,
      String dimension,
      long issued,
      long start,
      float pitch,
      float cadence,
      String label)
      implements CustomPacketPayload {
    public Vocal(
        UUID event,
        UUID anchor,
        UUID speaker,
        int entity,
        int word,
        String dimension,
        long issued,
        long start,
        float pitch,
        float cadence) {
      this(event, anchor, speaker, entity, word, dimension, issued, start, pitch, cadence, "Whale");
    }

    public static final Type<Vocal> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("taremon_shores", "whale_word_v2"));

    public Vocal {
      Objects.requireNonNull(event);
      Objects.requireNonNull(anchor);
      Objects.requireNonNull(speaker);
      if (label == null
          || label.length() > 96
          || entity < 0
          || word < -1
          || word >= 20
          || dimension.length() > 128
          || issued < 0
          || start < issued
          || start - issued > 40) throw new IllegalArgumentException("Invalid whale envelope");
      WhaleLanguage.bound(pitch, .5, 2);
      WhaleLanguage.bound(cadence, .5, 2);
    }

    public Type<Vocal> type() {
      return TYPE;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Vocal> CODEC =
        new StreamCodec<>() {
          public Vocal decode(RegistryFriendlyByteBuf b) {
            return new Vocal(
                b.readUUID(),
                b.readUUID(),
                b.readUUID(),
                b.readVarInt(),
                b.readByte(),
                b.readUtf(128),
                b.readLong(),
                b.readLong(),
                b.readFloat(),
                b.readFloat(),
                b.readUtf(96));
          }

          public void encode(RegistryFriendlyByteBuf b, Vocal v) {
            b.writeUUID(v.event);
            b.writeUUID(v.anchor);
            b.writeUUID(v.speaker);
            b.writeVarInt(v.entity);
            b.writeByte(v.word);
            b.writeUtf(v.dimension, 128);
            b.writeLong(v.issued);
            b.writeLong(v.start);
            b.writeFloat(v.pitch);
            b.writeFloat(v.cadence);
            b.writeUtf(v.label, 96);
          }
        };
  }

  public static Consumer<Vocal> client = p -> {};

  public static void register(RegisterPayloadHandlersEvent e) {
    e.registrar("whale-language-v2")
        .playToClient(Vocal.TYPE, Vocal.CODEC, (p, c) -> c.enqueueWork(() -> client.accept(p)));
  }
}
