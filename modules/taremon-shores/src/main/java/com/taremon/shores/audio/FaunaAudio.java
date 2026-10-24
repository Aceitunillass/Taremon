package com.taremon.shores.audio;

import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.MetabolicBody;
import com.taremon.shores.ecology.EcosystemData;
import com.taremon.anchorlib.biology.organism.EcologicalOrganism;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.particles.ParticleTypes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import java.util.*;

public final class FaunaAudio {
  private static final class State {
    long after, alarmAfter;
    String previous = "", lastCue = "";
  }

  private static final Random random = new Random();
  private static final Map<Entity, State> states = new WeakHashMap<>();
  private static final Map<ServerLevel, long[]> budgets = new WeakHashMap<>();

  public static void install() {
    NeoForge.EVENT_BUS.addListener(FaunaAudio::tick);
    NeoForge.EVENT_BUS.addListener(FaunaAudio::damage);
    NeoForge.EVENT_BUS.addListener(
        (ServerStoppedEvent event) -> {
          states.clear();
          budgets.clear();
        });
  }

  private static boolean supported(Entity e) {
    return e instanceof FlightBody
        || e instanceof ArticulatedBody
        || e instanceof MetabolicBody
        || e instanceof PorousBody;
  }

  private static EcosystemData.Anchor anchor(Entity e) {
    return e instanceof EcologicalOrganism o && e.level() instanceof ServerLevel l
        ? EcosystemData.get(l).anchors.get(o.anchorId())
        : null;
  }

  private static boolean enabled(Entity e) {
    var a = anchor(e);
    return e.isAlive()
        && !e.isSilent()
        && (a == null || !a.paused())
        && !(e instanceof ArticulatedBody c && c.paused())
        && !(e instanceof PorousBody s && s.paused());
  }

  public static FaunaSoundPolicy.Context context(Entity e, boolean damage) {
    var a = anchor(e);
    boolean dawn =
        a != null
            && a.solar() != null
            && a.solar().state().phase()
                == com.taremon.anchorlib.environmentmodule.sky.SolarClimate.Phase.DAWN;
    if (e instanceof FlightBody g)
      return new FaunaSoundPolicy.Context(
          "GULL",
          g.action(),
          g.baby(),
          g.isInWater(),
          false,
          g.flying(),
          damage || g.threat >= .7,
          dawn);
    if (e instanceof ArticulatedBody c)
      return new FaunaSoundPolicy.Context(
          c.morph().name(),
          c.state(),
          c.babyVisual(),
          c.isInWater(),
          c.actualFiltering(),
          false,
          damage,
          false);
    if (e instanceof MetabolicBody n)
      return new FaunaSoundPolicy.Context(
          n.morph().name(),
          n.biologicalAction(),
          n.baby(),
          n.isInWater(),
          n.clip().equals("suction_feed"),
          false,
          damage,
          false);
    var s = (PorousBody) e;
    var cell =
        a == null
            ? null
            : a.biology.cached(
                a.grid(e.level().dimension().location().toString())
                    .cellAt(e.getX(), e.getY(), e.getZ()));
    boolean filtering =
        !s.mobile()
            && s.cycle.mode != com.taremon.shores.ecology.PorousFilterFeeding.Mode.COLLAPSE
            && s.cycleHunger() > 200
            && cell != null
            && cell.known
            && cell.aquatic
            && cell.oxygenKnown
            && cell.oxygen > .025;
    return new FaunaSoundPolicy.Context(
        "BORING_SPONGE", "FILTERING", s.mobile(), s.isInWater(), filtering, false, false, false);
  }

  private static void tick(EntityTickEvent.Post event) {
    Entity e = event.getEntity();
    if (!(e.level() instanceof ServerLevel l)
        || !supported(e)
        || Math.floorMod(l.getGameTime() + e.getId(), 10) != 0
        || !enabled(e)) return;
    var context = context(e, false);
    var state =
        states.computeIfAbsent(
            e,
            k -> {
              var s = new State();
              s.after = l.getGameTime() + Math.floorMod(e.getUUID().getLeastSignificantBits(), 180);
              return s;
            });
    var cue = FaunaSoundPolicy.choose(context);
    boolean changed = !state.previous.equals(context.action());
    state.previous = context.action();
    if (cue == null) return;
    boolean transition =
        changed
            && Set.of("bivalve_burrow", "bivalve_shell_move", "gull_family_call")
                .contains(cue.name());
    long now = l.getGameTime();
    if (cue.priority() ? now < state.alarmAfter : now < state.after && !transition) return;
    if (transition && now < state.alarmAfter) return;
    if (emit(e, cue)) {
      state.lastCue = cue.name();
      state.after = now + cue.interval() + random.nextInt(Math.max(1, cue.interval() / 2));
      state.alarmAfter =
          now + (cue.priority() ? cue.interval() : Math.max(60, cue.duration() + 15));
    }
  }

  private static void damage(LivingDamageEvent.Post event) {
    var e = event.getEntity();
    if (!(e.level() instanceof ServerLevel l) || !supported(e) || !enabled(e)) return;
    var s = states.computeIfAbsent(e, k -> new State());
    if (l.getGameTime() < s.alarmAfter) return;
    var cue = FaunaSoundPolicy.choose(context(e, true));
    if (cue != null && emit(e, cue)) {
      s.alarmAfter = l.getGameTime() + 120;
      s.after = l.getGameTime() + cue.interval();
    }
  }

  public static boolean emit(Entity e, FaunaSoundPolicy.Cue cue) {
    if (!(e.level() instanceof ServerLevel l) || !enabled(e)) return false;
    long[] budget = budgets.computeIfAbsent(l, k -> new long[3]);
    long window = l.getGameTime() / 20;
    if (budget[0] != window) {
      budget[0] = window;
      budget[1] = budget[2] = 0;
    }
    if (cue.priority()) {
      if (budget[2]++ >= 4) return false;
    } else if (budget[1]++ >= 6) return false;
    float volume = e instanceof FlightBody ? .7f : .42f, pitch = .94f + random.nextFloat() * .12f;
    if (e instanceof FlightBody g && g.baby()) pitch *= 1.10f;
    l.playSound(
        null, e, ShoreSounds.event("fauna." + cue.name()), SoundSource.NEUTRAL, volume, pitch);
    AnimalSpeechNetwork.emitted(e, cue);
    if (e instanceof FlightBody g) {
      byte vocal =
          (byte)
              (80
                  + switch (cue.name()) {
                    case "gull_social" -> 1;
                    case "gull_alarm" -> 2;
                    case "gull_chick_call" -> 3;
                    case "gull_family_call" -> 4;
                    case "gull_flight_call" -> 5;
                    default -> 0;
                  });
      l.broadcastEntityEvent(g, vocal);
    }
    if (cue.bubbles() && e.isInWater())
      l.sendParticles(
          ParticleTypes.BUBBLE,
          e.getX(),
          e.getY() + Math.min(.5, e.getBbHeight() * .65),
          e.getZ(),
          2 + random.nextInt(2),
          .10,
          .04,
          .10,
          .012);
    return true;
  }
}
