package com.taremon.anchorlib.environmentmodule.sky;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.*;
import java.util.function.Consumer;

public final class LocalSunNetwork {
  public static Consumer<Snapshot> client = p -> {};

  public record Snapshot(
      String dimension,
      List<LocalSkyProfile> profiles,
      List<LocalClimateView> climates,
      List<EnvironmentView> environment)
      implements CustomPacketPayload {
    public static final Type<Snapshot> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("taremon_shores", "local_sky"));

    public Snapshot(String dimension, List<LocalSkyProfile> profiles) {
      this(dimension, profiles, List.of(), List.of());
    }

    public Snapshot(
        String dimension, List<LocalSkyProfile> profiles, List<LocalClimateView> climates) {
      this(dimension, profiles, climates, List.of());
    }

    public Snapshot {
      profiles = List.copyOf(profiles);
      climates = List.copyOf(climates);
      environment = List.copyOf(environment);
    }

    public Type<? extends CustomPacketPayload> type() {
      return TYPE;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC =
        StreamCodec.of(
            (b, p) -> {
              b.writeUtf(p.dimension);
              b.writeVarInt(p.profiles.size());
              for (var s : p.profiles) {
                b.writeLong(s.sunPosition());
                b.writeDouble(s.centerX());
                b.writeDouble(s.centerZ());
                b.writeDouble(s.radius());
                b.writeDouble(s.transitionRadius());
                b.writeVarInt(s.localDayLengthTicks());
                b.writeLong(s.epoch());
                b.writeLong(s.offset());
                b.writeBoolean(s.anchorBound());
                com.taremon.anchorlib.ecology.AnchorGeometryCodec.write(s.geometry(), b);
              }
              b.writeVarInt(p.climates.size());
              for (var c : p.climates) {
                b.writeLong(c.sunPosition());
                b.writeInt(c.anchorY());
                b.writeDouble(c.simulationTicks());
                b.writeDouble(c.speed());
                b.writeVarInt(c.dayLength());
                b.writeDouble(c.dayFraction());
                b.writeDouble(c.lightPeak());
                b.writeDouble(c.cloudiness());
                b.writeLong(c.rainStart());
                b.writeLong(c.rainDuration());
                b.writeDouble(c.rainIntensity());
              }
              b.writeVarInt(p.environment.size());
              for (var v : p.environment) {
                b.writeLong(v.sun());
                b.writeBoolean(v.moonInstalled());
                b.writeDouble(v.moonFade());
                b.writeDouble(v.time());
                b.writeDouble(v.speed());
                b.writeDouble(v.windX());
                b.writeDouble(v.windZ());
                b.writeDouble(v.temperature());
                b.writeVarInt(v.weather());
                b.writeDouble(v.snow());
                b.writeDouble(v.marineSnow());
                b.writeDouble(v.moonFadeAhead());
                b.writeVarInt(v.tideMode());
                b.writeVarInt(v.waveMode());
                b.writeLong(v.forcedLightning());
              }
            },
            b -> {
              String dimension = b.readUtf();
              int count = b.readVarInt();
              if (count < 0 || count > 16384) throw new IllegalArgumentException("Local sky count");
              var list = new ArrayList<LocalSkyProfile>(count);
              for (int i = 0; i < count; i++)
                list.add(
                    new LocalSkyProfile(
                        b.readLong(),
                        b.readDouble(),
                        b.readDouble(),
                        b.readDouble(),
                        b.readDouble(),
                        b.readVarInt(),
                        b.readLong(),
                        b.readLong(),
                        b.readBoolean(),
                        com.taremon.anchorlib.ecology.AnchorGeometryCodec.read(b)));
              int n = b.readVarInt();
              if (n < 0 || n > 16384) throw new IllegalArgumentException("Climate count");
              var climates = new ArrayList<LocalClimateView>();
              for (int i = 0; i < n; i++)
                climates.add(
                    new LocalClimateView(
                        b.readLong(),
                        b.readInt(),
                        b.readDouble(),
                        b.readDouble(),
                        b.readVarInt(),
                        b.readDouble(),
                        b.readDouble(),
                        b.readDouble(),
                        b.readLong(),
                        b.readLong(),
                        b.readDouble()));
              int ne = b.readVarInt();
              if (ne < 0 || ne > 16384) throw new IllegalArgumentException("Environment count");
              var environment = new ArrayList<EnvironmentView>(ne);
              for (int i = 0; i < ne; i++)
                environment.add(
                    new EnvironmentView(
                        b.readLong(),
                        b.readBoolean(),
                        b.readDouble(),
                        b.readDouble(),
                        b.readDouble(),
                        b.readDouble(),
                        b.readDouble(),
                        b.readDouble(),
                        b.readVarInt(),
                        b.readDouble(),
                        b.readDouble(),
                        b.readDouble(),
                        b.readVarInt(),
                        b.readVarInt(),
                        b.readLong()));
              return new Snapshot(dimension, list, climates, environment);
            });
  }

  public static void register(RegisterPayloadHandlersEvent event) {
    event
        .registrar("local-sky-v5-geometry")
        .playToClient(
            Snapshot.TYPE, Snapshot.CODEC, (p, c) -> c.enqueueWork(() -> client.accept(p)));
  }

  private static Snapshot snapshot(ServerLevel level) {
    return snapshot(level, null);
  }

  private static Snapshot snapshot(ServerLevel level, ServerPlayer viewer) {
    var data = LocalSunData.get(level);
    var climate = new ArrayList<LocalClimateView>();
    var views = new ArrayList<EnvironmentView>();
    for (var a : com.taremon.anchorlib.environmentmodule.EnvironmentHosts.anchors(level)) {
      a.synchronizeSolar(level);
      if (a.solar() == null) continue;
      var p = data.forAnchor(level, a);
      var state = a.solar().state();
      var day = a.solar().daily((long) Math.floor(state.simulationTicks() / state.dayLength()));
      climate.add(
          new LocalClimateView(
              p.sunPosition(),
              a.pos().getY(),
              state.simulationTicks(),
              state.speed(),
              state.dayLength(),
              day.dayFraction(),
              day.lightPeak(),
              state.cloudiness(),
              Set.of(
                          DebugEnvironment.WeatherOverride.RAIN,
                          DebugEnvironment.WeatherOverride.SNOW,
                          DebugEnvironment.WeatherOverride.STORM)
                      .contains(a.debugEnvironment().weather)
                  ? -2
                  : a.debugEnvironment().weather == DebugEnvironment.WeatherOverride.AUTO
                      ? day.rainStart()
                      : -1,
              day.rainDuration(),
              Set.of(
                          DebugEnvironment.WeatherOverride.RAIN,
                          DebugEnvironment.WeatherOverride.SNOW,
                          DebugEnvironment.WeatherOverride.STORM)
                      .contains(a.debugEnvironment().weather)
                  ? a.debugEnvironment().rain(0)
                  : a.debugEnvironment().weather == DebugEnvironment.WeatherOverride.AUTO
                      ? day.rainIntensity()
                      : 0));
      var orbital = data.orbital(p.sunPosition());
      var flow =
          new com.taremon.anchorlib.environmentmodule.field.WorldCellSampler(level, a)
              .flowClimate();
      double temp = .5 + state.temperatureBias();
      long key =
          viewer != null && a.contains(viewer.getX(), viewer.getY(), viewer.getZ())
              ? a.grid(level.dimension().location().toString())
                  .cellAt(viewer.getX(), viewer.getY(), viewer.getZ())
              : a.grid(level.dimension().location().toString())
                  .cellAt(a.pos().getX() + .5, a.pos().getY() + .5, a.pos().getZ() + .5);
      var actual = a.environment(level).cached(key).temperature();
      if (actual.available()) temp = actual.value();
      views.add(
          new EnvironmentView(
              p.sunPosition(),
              orbital.installed,
              orbital.fade(state.simulationTicks()),
              state.simulationTicks(),
              state.speed(),
              flow.windX(),
              flow.windZ(),
              temp,
              state.rain() > .8 && state.cloudiness() > .85
                  ? 3
                  : state.rain() > .01 ? 2 : state.cloudiness() > .5 ? 1 : 0,
              a.debugEnvironment().snow(temp),
              a.marineSnow(key),
              orbital.fade(state.simulationTicks() + 10 * state.speed()),
              a.debugEnvironment().tide.ordinal(),
              a.debugEnvironment().waves.ordinal(),
              a.debugEnvironment().forcedLightning));
    }
    return new Snapshot(level.dimension().location().toString(), data.profiles(), climate, views);
  }

  public static void synchronize(ServerLevel level) {
    for (var p : level.players()) PacketDistributor.sendToPlayer(p, snapshot(level, p));
  }

  public static void login(PlayerEvent.PlayerLoggedInEvent event) {
    if (event.getEntity() instanceof ServerPlayer p)
      PacketDistributor.sendToPlayer(p, snapshot(p.serverLevel(), p));
  }

  public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
    if (event.getEntity() instanceof ServerPlayer p)
      PacketDistributor.sendToPlayer(p, snapshot(p.serverLevel(), p));
  }

  public static void tick(LevelTickEvent.Post event) {
    if (event.getLevel() instanceof ServerLevel level) {
      var d = LocalSunData.get(level);
      if (d.revision != d.sentRevision || level.getGameTime() % 10 == 0) {
        for (var p : level.players()) PacketDistributor.sendToPlayer(p, snapshot(level, p));
        d.sentRevision = d.revision;
      }
    }
  }
}
