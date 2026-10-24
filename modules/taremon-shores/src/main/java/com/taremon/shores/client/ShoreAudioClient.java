package com.taremon.shores.client;

import com.taremon.shores.audio.*;
import com.taremon.shores.GeologicalContent;
import com.taremon.shores.entity.ModularBody;
import com.taremon.shores.ecology.CnidarianMorph;
import com.taremon.anchorlib.environment.*;
import com.taremon.anchorlib.environmentmodule.client.LocalSkyController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import java.util.*;

/** Client-only presentation: samples existing environment; no weather writes or chunk loads. */
@EventBusSubscriber(modid = "taremon_shores", value = Dist.CLIENT)
public final class ShoreAudioClient {
  private static final Map<String, Loop> loops = new LinkedHashMap<>();
  private static final Random random = new Random();
  private static MusicPlaylist playlist = new MusicPlaylist();
  private static Object world;
  private static long clock, nextMusic = 240, nextWhale = 3600, musicStarted;
  private static SimpleSoundInstance music, fallbackWhale;
  private static Vec3 waterSource, ventSource;
  private static Map<String, Float> targets = Map.of();
  private static AudioScene.Context scene;

  public static final class Loop extends AbstractTickableSoundInstance {
    private float target;
    private int silentTicks;
    private final boolean spatial;
    private final Object world;
    private final long startedAt = clock;
    private Vec3 destination;

    Loop(String name, SoundSource source, boolean spatial, Object world) {
      super(ShoreSounds.event("ambience." + name), source, RandomSource.create());
      this.spatial = spatial;
      this.world = world;
      looping = true;
      delay = 0;
      relative = !spatial;
      attenuation = spatial ? SoundInstance.Attenuation.LINEAR : SoundInstance.Attenuation.NONE;
      volume = .001f;
    }

    void target(float gain, Vec3 position) {
      target = gain;
      if (position != null) {
        if (destination == null) {
          x = position.x;
          y = position.y;
          z = position.z;
        }
        destination = position;
      }
    }

    void finish() {
      stop();
    }

    @Override
    public boolean canStartSilent() {
      return true;
    }

    @Override
    public void tick() {
      var mc = Minecraft.getInstance();
      if (mc.level != world) {
        stop();
        return;
      }
      volume = AudioScene.fade(volume, target);
      if (spatial && destination != null) {
        x += (destination.x - x) * .2;
        y += (destination.y - y) * .2;
        z += (destination.z - z) * .2;
      }
      if (volume < .0001f && target < .0001f) {
        if (++silentTicks >= 80) stop();
      } else silentTicks = 0;
    }
  }

  @SubscribeEvent
  public static void intercept(PlaySoundEvent event) {
    var sound = event.getSound();
    if (sound == null) return;
    var mc = Minecraft.getInstance();
    var id = sound.getLocation();
    if (sound.getSource() == SoundSource.MUSIC
        && ShoreAudioConfig.musicEnabled()
        && !id.getNamespace().equals("taremon_shores")) {
      event.setSound(null);
      return;
    }
    if (mc.level != null
        && id.getNamespace().equals("minecraft")
        && (id.getPath().equals("weather.rain")
            || id.getPath().equals("weather.rain.above")
            || id.getPath().equals("ambient.underwater.loop")
            || id.getPath().startsWith("ambient.underwater.loop.additions"))) event.setSound(null);
  }

  @SubscribeEvent
  public static void tick(ClientTickEvent.Post event) {
    var mc = Minecraft.getInstance();
    if (mc.level == null || mc.player == null) {
      clear();
      return;
    }
    if (world != mc.level) {
      clear();
      world = mc.level;
      mc.getMusicManager().stopPlaying();
    }
    if (mc.isPaused()) return;
    clock++;
    if (clock % 20 == 1) sample(mc);
    if (ShoreAudioConfig.ambienceEnabled())
      for (var entry : targets.entrySet()) {
        String name = entry.getKey();
        var loop = loops.get(name);
        if (loop != null
            && (loop.isStopped()
                || clock - loop.startedAt > 20 && !mc.getSoundManager().isActive(loop))) {
          loops.remove(name);
          loop = null;
        }
        if (entry.getValue() > .001 && loop == null) {
          boolean positional =
              Set.of("beach_surf", "open_waves", "rough_sea", "hydrothermal_vent").contains(name);
          loop =
              new Loop(
                  name,
                  name.contains("rain") ? SoundSource.WEATHER : SoundSource.AMBIENT,
                  positional,
                  mc.level);
          loop.target(
              entry.getValue(), name.equals("hydrothermal_vent") ? ventSource : waterSource);
          loops.put(name, loop);
          mc.getSoundManager().play(loop);
        }
        if (loop != null)
          loop.target(
              entry.getValue(), name.equals("hydrothermal_vent") ? ventSource : waterSource);
      }
    else {
      loops.values().forEach(Loop::finish);
      loops.clear();
    }
    if (ShoreAudioConfig.whaleFallback()
        && ShoreAudioConfig.ambienceEnabled()
        && scene != null
        && scene.underwater()
        && scene.water() > .5
        && scene.depth() >= 6
        && scene.shore() < .3
        && clock >= nextWhale) {
      nextWhale = clock + 3600 + random.nextInt(3600);
      if (!WhaleAudioClient.realWhaleNearby()) {
        double angle = random.nextDouble() * Math.PI * 2;
        var pos =
            mc.player
                .position()
                .add(Math.cos(angle) * 28, -Math.min(4, scene.depth() / 2), Math.sin(angle) * 28);
        fallbackWhale =
            new SimpleSoundInstance(
                ShoreSounds.event("ambience.distant_whale_song"),
                SoundSource.AMBIENT,
                .36f,
                1,
                RandomSource.create(),
                pos.x,
                pos.y,
                pos.z);
        mc.getSoundManager().play(fallbackWhale);
      }
    }
    if (fallbackWhale != null && clock % 20 == 0) {
      if (!mc.getSoundManager().isActive(fallbackWhale)
          || !ShoreAudioConfig.whaleFallback()
          || WhaleAudioClient.realWhaleNearby()) {
        mc.getSoundManager().stop(fallbackWhale);
        fallbackWhale = null;
      }
    }
    music(mc);
  }

  private static void music(Minecraft mc) {
    if (!ShoreAudioConfig.musicEnabled()) {
      if (music != null) mc.getSoundManager().stop(music);
      music = null;
      return;
    }
    if (music != null) {
      if (clock - musicStarted > 20 && !mc.getSoundManager().isActive(music)) {
        music = null;
        nextMusic =
            clock
                + MusicPlaylist.silenceTicks(
                    random, ShoreAudioConfig.minimumSilence(), ShoreAudioConfig.maximumSilence());
      }
      return;
    }
    if (clock >= nextMusic && mc.options.getSoundSourceVolume(SoundSource.MUSIC) > 0) {
      int track = playlist.next(random);
      music =
          SimpleSoundInstance.forMusic(ShoreSounds.event("music." + ShoreSounds.MUSIC.get(track)));
      musicStarted = clock;
      mc.getSoundManager().play(music);
    }
  }

  private static void sample(Minecraft mc) {
    var eye = mc.player.getEyePosition();
    var origin = BlockPos.containing(eye);
    boolean underwater = mc.player.isUnderWater();
    int depth = 0;
    if (underwater)
      for (int i = 0; i < 64; i++) {
        var p = origin.above(i);
        if (!mc.level.hasChunkAt(p) || !mc.level.getFluidState(p).is(FluidTags.WATER)) break;
        depth++;
      }
    double wet = 0,
        dry = 0,
        nearest = Double.POSITIVE_INFINITY,
        ventDistance = Double.POSITIVE_INFINITY;
    waterSource = null;
    ventSource = null;
    int surfaceY = underwater ? origin.getY() + depth : mc.player.blockPosition().getY() - 1;
    for (int dx = -8; dx <= 8; dx += 2)
      for (int dz = -8; dz <= 8; dz += 2) {
        var p = new BlockPos(origin.getX() + dx, surfaceY, origin.getZ() + dz);
        if (!mc.level.hasChunkAt(p)) continue;
        boolean water =
            mc.level.getFluidState(p).is(FluidTags.WATER)
                || mc.level.getFluidState(p.below()).is(FluidTags.WATER);
        if (water) {
          wet++;
          double distance = eye.distanceToSqr(Vec3.atCenterOf(p));
          if (distance < nearest) {
            nearest = distance;
            waterSource = Vec3.atCenterOf(p);
          }
        } else dry++;
      }
    for (int dx = -4; dx <= 4; dx++)
      for (int dz = -4; dz <= 4; dz++)
        for (int dy = -4; dy <= 1; dy++) {
          var vent = origin.offset(dx, dy, dz);
          if (mc.level.hasChunkAt(vent)
              && mc.level.getBlockState(vent).is(GeologicalContent.HYDROTHERMAL_VENT.get())) {
            double distance = eye.distanceToSqr(Vec3.atCenterOf(vent));
            if (distance < ventDistance) {
              ventDistance = distance;
              ventSource = Vec3.atCenterOf(vent);
            }
          }
        }
    double reef = 0;
    for (var view : BiologyClient.VIEWS.values()) {
      var h = view.header;
      if (h == null || !h.dimension().equals(mc.level.dimension().location().toString())) continue;
      int x = (int) Math.floor((eye.x - h.x() + 1) / 3),
          y = (int) Math.floor((eye.y - h.y() + 1) / 3),
          z = (int) Math.floor((eye.z - h.z() + 1) / 3);
      for (int dx = -2; dx <= 2; dx++)
        for (int dz = -2; dz <= 2; dz++)
          for (int dy = -1; dy <= 1; dy++) {
            int index = h.geometry().index(CellKey3D.pack(x + dx, y + dy, z + dz));
            if (index < 0 || !view.loadedCells.contains(index)) continue;
            var cell = view.cells.get(index);
            if (cell != null)
              for (var organism : cell.individuals())
                if (organism.kind() == 1) reef += organism.biomass() * organism.condition() * .05;
          }
    }
    double anemones =
        mc
                .level
                .getEntitiesOfClass(
                    ModularBody.class,
                    new AABB(eye.add(-10, -6, -10), eye.add(10, 6, 10)),
                    e -> e.isAlive() && e.morph() == CnidarianMorph.ANEMONE)
                .stream()
                .limit(16)
                .count()
            / 4.;
    var frame = LocalSkyController.frame(0);
    double wind = .15,
        waves = .18,
        snow =
            (mc.level.getBiome(origin).value().coldEnoughToSnow(origin) ? 1 : 0)
                * (1 - frame.blend());
    for (var influence : frame.suns()) {
      var e = LocalSkyController.environment(influence.profile().sunPosition());
      if (e != null) {
        wind += influence.weight() * Math.min(1, Math.hypot(e.windX(), e.windZ()));
        waves += influence.weight() * e.waveAmplitude(influence.elapsed());
        snow += influence.weight() * e.snow();
      }
    }
    double rain = frame.rain(mc.level.getRainLevel(0)),
        storm = frame.thunder(mc.level.getThunderLevel(0)),
        roof = mc.level.canSeeSky(origin) ? 0 : 1,
        water = underwater ? 1 : wet > 0 ? Math.max(0, 1 - Math.sqrt(nearest) / 14) : 0,
        shore = wet > 0 && dry > 0 ? Math.min(1, dry / (wet + dry) * 3) : 0,
        vent = ventSource == null ? 0 : Math.max(0, 1 - Math.sqrt(ventDistance) / 10);
    scene =
        new AudioScene.Context(
            underwater,
            mc.level.dimension().equals(Level.OVERWORLD),
            depth,
            water,
            shore,
            wind,
            waves,
            rain,
            storm,
            snow,
            roof,
            reef,
            anemones,
            vent);
    targets = AudioScene.gains(scene);
  }

  private static void clear() {
    var mc = Minecraft.getInstance();
    if (fallbackWhale != null) mc.getSoundManager().stop(fallbackWhale);
    fallbackWhale = null;
    loops
        .values()
        .forEach(
            loop -> {
              loop.finish();
              mc.getSoundManager().stop(loop);
            });
    loops.clear();
    if (music != null) mc.getSoundManager().stop(music);
    music = null;
    targets = Map.of();
    scene = null;
    world = null;
    clock = 0;
    nextMusic = 240;
    nextWhale = 3600;
    playlist = new MusicPlaylist();
  }
}
