package com.taremon.shores.client;

import com.taremon.shores.audio.ShoreSounds;
import com.taremon.shores.audio.whale.*;
import com.taremon.shores.fauna.ForagingBody;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.util.*;

/** Audio-only presentation. Common/server code never links to this class. */
@EventBusSubscriber(modid = "taremon_shores", value = Dist.CLIENT)
public final class WhaleAudioClient {
  private static Object world;
  private static final WhaleReception guard = new WhaleReception();
  private static final Map<UUID, Phrase> phrases = new LinkedHashMap<>();
  private static final List<Voice> playing = new ArrayList<>();

  private static final class Phrase {
    final WhaleNetwork.Vocal event;
    final List<WhaleVoice.Unit> units;
    int next;
    boolean captioned;

    Phrase(WhaleNetwork.Vocal e) {
      event = e;
      units =
          new WhaleVoice(e.pitch(), e.cadence(), 0).timeline(WhaleLanguage.Word.values()[e.word()]);
    }
  }

  public static void receive(WhaleNetwork.Vocal e) {
    var mc = Minecraft.getInstance();
    if (mc.level == null
        || mc.player == null
        || !e.dimension().equals(mc.level.dimension().location().toString())) return;
    resetWorld(mc);
    if (e.word() < 0) {
      guard.cancel(e.event(), mc.level.getGameTime());
      cancel(e.event());
      return;
    }
    if (phrases.size() >= 64
        || !guard.accept(e.event(), e.issued(), e.start(), mc.level.getGameTime())) return;
    phrases.put(e.event(), new Phrase(e));
  }

  private static void cancel(UUID id) {
    phrases.remove(id);
    for (var v : playing) if (v.event.event().equals(id)) v.fade = true;
  }

  public static boolean realWhaleNearby() {
    var mc = Minecraft.getInstance();
    if (mc.level == null || mc.player == null) return false;
    for (var entity : mc.level.entitiesForRendering())
      if (entity instanceof ForagingBody e
          && e.whale()
          && e.isAlive()
          && e.speed() > 0
          && mc.player.distanceToSqr(e) <= 105 * 105) return true;
    return false;
  }

  @SubscribeEvent
  public static void tick(ClientTickEvent.Post ignored) {
    var mc = Minecraft.getInstance();
    resetWorld(mc);
    if (mc.level == null || mc.player == null || mc.isPaused()) return;
    long now = mc.level.getGameTime();
    for (var it = phrases.values().iterator(); it.hasNext(); ) {
      var p = it.next();
      var e = whale(mc, p.event);
      if (e == null || e.speed() <= 0 || e.distanceToSqr(mc.player) > 105 * 105) {
        for (var v : playing) if (v.event.event().equals(p.event.event())) v.fade = true;
        it.remove();
        continue;
      }
      while (p.next < p.units.size()
          && now >= p.event.start() + p.units.get(p.next).startSeconds() * 20) {
        var unit = p.units.get(p.next++);
        if (now < p.event.start() + (unit.startSeconds() + unit.durationSeconds()) * 20) {
          if (!p.captioned) {
            AnimalDialogueClient.add(
                p.event.label(),
                com.taremon.shores.audio.AnimalCaptions.whale(
                    WhaleLanguage.Word.values()[p.event.word()]));
            p.captioned = true;
          }
          var voice = new Voice(p.event, unit, e);
          playing.add(voice);
          mc.getSoundManager().play(voice);
        }
      }
      if (p.next == p.units.size()) it.remove();
    }
    playing.removeIf(Voice::isStopped);
  }

  private static ForagingBody whale(Minecraft mc, WhaleNetwork.Vocal event) {
    if (mc.level == null) return null;
    var e = mc.level.getEntity(event.entity());
    return e instanceof ForagingBody w
            && w.whale()
            && w.isAlive()
            && !w.isRemoved()
            && event.speaker().equals(w.getUUID())
        ? w
        : null;
  }

  private static void resetWorld(Minecraft mc) {
    if (world != mc.level) {
      for (var v : playing) {
        v.finish();
        mc.getSoundManager().stop(v);
      }
      playing.clear();
      phrases.clear();
      guard.clear();
      world = mc.level;
    }
  }

  private static final class Voice extends AbstractTickableSoundInstance {
    final WhaleNetwork.Vocal event;
    final Object originWorld;
    final long expires;
    boolean fade;
    int quiet;

    Voice(WhaleNetwork.Vocal event, WhaleVoice.Unit unit, ForagingBody e) {
      super(
          ShoreSounds.event("whale.syllable." + unit.id().toLowerCase(Locale.ROOT)),
          SoundSource.NEUTRAL,
          RandomSource.create());
      this.event = event;
      originWorld = e.level();
      expires = e.level().getGameTime() + (long) Math.ceil(unit.durationSeconds() * 20) + 4;
      pitch = event.pitch();
      relative = false;
      attenuation = SoundInstance.Attenuation.NONE;
      looping = false;
      x = e.getX();
      y = e.getY() + e.getBbHeight() * .5;
      z = e.getZ();
      var mc = Minecraft.getInstance();
      volume =
          WhaleReception.gain(mc.player.distanceTo(e), mc.player.isUnderWater(), e.isInWater())
              * .25f;
    }

    @Override
    public boolean canStartSilent() {
      return true;
    }

    void finish() {
      stop();
    }

    @Override
    public void tick() {
      var mc = Minecraft.getInstance();
      var e = whale(mc, event);
      if (mc.level != null && mc.level.getGameTime() >= expires) {
        stop();
        return;
      }
      if (mc.level != originWorld || mc.player == null || e == null || e.speed() <= 0) fade = true;
      float target = 0;
      if (!fade) {
        x = e.getX();
        y = e.getY() + e.getBbHeight() * .5;
        z = e.getZ();
        target =
            WhaleReception.gain(mc.player.distanceTo(e), mc.player.isUnderWater(), e.isInWater());
        if (target <= 0) fade = true;
      }
      volume += (target - volume) * .28f;
      if (fade && ++quiet >= 12 || volume < .0001f && fade) stop();
    }
  }
}
