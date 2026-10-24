package com.taremon.shores.audio.whale;

import com.taremon.shores.ecology.EcosystemData;
import com.taremon.shores.fauna.ForagingBody;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Per-level/per-Anchor bounded planner. Reuses participants; never scans the grid or loads chunks. */
public final class WhaleCoordinator {
  public static final int MAX_JOBS = 8, MAX_PATH_SAMPLES_PER_TICK = 4096;
  private static final Map<ServerLevel, Map<UUID, State>> LEVELS = new WeakHashMap<>();

  private static final class State {
    final Map<UUID, ForagingBody> whales = new LinkedHashMap<>();
    final List<Job> jobs = new ArrayList<>();
    final ArrayDeque<Signal> signals = new ArrayDeque<>();
    final ArrayDeque<Delivery> deliveries = new ArrayDeque<>();
    final Map<UUID, WhaleHearing> hearing = new HashMap<>();
    int cursor;
    long pathSamples, receivedSignals, replies;
    final Map<UUID, Map<UUID, Heard>> heard = new HashMap<>();
    final Map<UUID, Long> socialAfter = new HashMap<>(), songAfter = new HashMap<>();
    long clock, serial;
  }

  public record Heard(
      UUID event,
      UUID speaker,
      Vec3 origin,
      WhaleLanguage.Word word,
      long received,
      float gain,
      boolean familiar) {}

  private record Signal(
      UUID event,
      UUID phrase,
      int ordinal,
      int words,
      UUID speaker,
      Vec3 origin,
      WhaleLanguage.Word word,
      String context,
      int stage,
      UUID target,
      long due,
      float intensity,
      float pitch) {}

  private static final class Delivery {
    final Signal signal;
    final UUID listener;
    final Vec3 destination;
    final double distance;
    final int samples;
    int at;
    final net.minecraft.core.BlockPos.MutableBlockPos sample =
        new net.minecraft.core.BlockPos.MutableBlockPos();

    Delivery(Signal signal, ForagingBody listener) {
      this.signal = signal;
      this.listener = listener.getUUID();
      destination = listener.position();
      distance = destination.distanceTo(signal.origin());
      samples = Math.max(1, (int) Math.ceil(distance * 2));
    }
  }

  private static final class Job {
    String context;
    int stage;
    UUID target, phrase;
    final List<WhaleExchange.Step> steps;
    final Set<UUID> members;
    final int priority;
    int at;
    long due, end;
    UUID event, speaker;
    int entity;
    Vec3 position = Vec3.ZERO;

    Job(List<WhaleExchange.Step> steps, int priority, long due) {
      this.steps = steps;
      this.priority = priority;
      this.due = due;
      var ids = new HashSet<UUID>();
      steps.forEach(s -> ids.add(s.speaker()));
      members = Set.copyOf(ids);
    }
  }

  private static boolean listenerValid(ServerLevel l, EcosystemData.Anchor a, ForagingBody e) {
    return e != null
        && e.whale()
        && e.isAlive()
        && !e.isRemoved()
        && e.level() == l
        && l.getEntity(e.getUUID()) == e
        && l.hasChunkAt(e.blockPosition())
        && a.id.equals(e.anchorId())
        && a.contains(e.getX(), e.getY(), e.getZ());
  }

  public static boolean valid(ServerLevel l, EcosystemData.Anchor a, ForagingBody e) {
    return listenerValid(l, a, e) && !e.isSilent();
  }

  public static boolean request(ForagingBody e) {
    if (!(e.level() instanceof ServerLevel l)) return false;
    var a = EcosystemData.get(l).anchors.get(e.anchorId());
    if (a == null || a.paused() || !valid(l, a, e)) return false;
    var s = state(l, a);
    s.whales.put(e.getUUID(), e);
    return plan(l, a, s, e, false);
  }

  private static State state(ServerLevel l, EcosystemData.Anchor a) {
    return LEVELS.computeIfAbsent(l, k -> new HashMap<>()).computeIfAbsent(a.id, k -> new State());
  }

  public static void tick(ServerLevel l) {
    var states = LEVELS.computeIfAbsent(l, k -> new HashMap<>());
    var data = EcosystemData.get(l);
    long now = l.getGameTime();
    for (var iterator = states.entrySet().iterator(); iterator.hasNext(); ) {
      var entry = iterator.next();
      var a = data.anchors.get(entry.getKey());
      if (a == null || a.paused() || !l.hasChunkAt(a.pos)) {
        cancel(l, entry.getKey(), entry.getValue());
        iterator.remove();
      }
    }
    // Refresh a participant index once per 20 world ticks, independent of simulation speed.
    if (now % 20 == 0)
      for (var a : data.anchors.values())
        if (!a.paused() && l.hasChunkAt(a.pos)) {
          State s = state(l, a);
          s.whales.clear();
          a.participants.values().stream()
              .filter(p -> p instanceof ForagingBody)
              .map(p -> (ForagingBody) p)
              .filter(e -> listenerValid(l, a, e))
              .sorted(Comparator.comparing(ForagingBody::getUUID))
              .forEach(e -> s.whales.put(e.getUUID(), e));
          s.socialAfter.keySet().retainAll(s.whales.keySet());
          s.songAfter.keySet().retainAll(s.whales.keySet());
        }
    for (var entry : states.entrySet()) {
      var a = data.anchors.get(entry.getKey());
      var s = entry.getValue();
      s.clock++;
      receive(l, a, s, now);
      if (now % 20 == 0) {
        s.heard.keySet().retainAll(s.whales.keySet());
        s.hearing.keySet().retainAll(s.whales.keySet());
        s.heard
            .values()
            .forEach(memory -> memory.values().removeIf(h -> now - h.received() > 1200));
        s.hearing.values().forEach(memory -> memory.prune(now));
      }
      for (var it = s.jobs.iterator(); it.hasNext(); ) {
        var j = it.next();
        if (j.members.stream().anyMatch(id -> !valid(l, a, s.whales.get(id)))) {
          cancelWord(l, a.id, j);
          it.remove();
        }
      }
      // Priority only affects words not yet begun; no audible word is cut by an ordinary new call.
      s.jobs.sort(Comparator.comparingInt((Job j) -> j.priority).reversed());
      int sounding = (int) s.jobs.stream().filter(j -> j.event != null && now < j.end).count();
      for (var it = s.jobs.iterator(); it.hasNext(); ) {
        var j = it.next();
        if (j.event != null && now >= j.end) j.event = null;
        if (now < j.due) continue;
        if (j.at >= j.steps.size()) {
          it.remove();
          continue;
        }
        if (sounding >= WhaleLanguage.get().maxSpeakers) continue;
        var step = j.steps.get(j.at++);
        var e = s.whales.get(step.speaker());
        if (!valid(l, a, e)) continue;
        var v =
            WhaleVoice.of(
                e.genetics.genome().phenotype(), e.getUUID(), e.lifeHistory.development());
        long start = now + 6;
        j.event =
            new UUID(
                WhaleVoice.mix(a.id.getMostSignificantBits() ^ now),
                ++s.serial ^ e.getUUID().getLeastSignificantBits());
        j.speaker = e.getUUID();
        j.entity = e.getId();
        j.position = e.position();
        j.end = start + v.durationTicks(step.word());
        j.due = j.end + step.silenceAfter();
        sounding++;
        // Emission creates a signal even when no receiver exists. No peer lookup occurs in
        // planning.
        if (j.phrase == null) j.phrase = j.event;
        s.signals.addLast(
            new Signal(
                j.event,
                j.phrase,
                j.at - 1,
                j.steps.size(),
                e.getUUID(),
                e.position(),
                step.word(),
                j.context,
                j.stage,
                j.target,
                j.end,
                1f,
                v.pitch()));
        send(
            l,
            e.position(),
            new WhaleNetwork.Vocal(
                j.event,
                a.id,
                e.getUUID(),
                e.getId(),
                step.word().ordinal(),
                l.dimension().location().toString(),
                now,
                start,
                v.pitch(),
                v.cadence(),
                e.readableLabel()));
      }
      if (now % 20 == 0) {
        var roster = List.copyOf(s.whales.values());
        for (int i = 0; i < roster.size() && s.jobs.size() < MAX_JOBS; i++) {
          s.cursor = Math.floorMod(s.cursor, roster.size());
          var e = roster.get(s.cursor++);
          if (valid(l, a, e)) plan(l, a, s, e, true);
        }
      }
    }
  }

  private static boolean plan(
      ServerLevel l, EcosystemData.Anchor a, State s, ForagingBody e, boolean spontaneous) {
    if (s.jobs.size() >= MAX_JOBS || busy(s, e.getUUID()) || !e.isInWater()) return false;
    UUID id = e.getUUID();
    long initial = 60 + Math.floorMod(WhaleVoice.mix(id.getLeastSignificantBits()), 500);
    if (s.clock < s.socialAfter.getOrDefault(id, initial)) return false;
    boolean familiarFamily =
        s.heard.getOrDefault(id, Map.of()).values().stream()
            .anyMatch(h -> h.speaker().equals(e.motherId) && l.getGameTime() - h.received() < 200);
    String action = e.biologicalAction(),
        context =
            e.threatScore() >= .7
                ? "riesgo"
                : familiarFamily
                    ? "reencuentro"
                    : e.baby() && e.motherId != null
                        ? "separacion_madre_cria"
                        : action.contains("REST") || action.contains("RECOVER")
                            ? "reposo"
                            : action.contains("FEED")
                                    || action.contains("FORAGE")
                                    || action.equals("FILTER")
                                ? "alimentacion"
                                : action.equals("EXPLORE") || action.contains("HABITAT")
                                    ? "migracion"
                                    : "encuentro";
    var random =
        new Random(
            WhaleVoice.mix(id.getMostSignificantBits() ^ id.getLeastSignificantBits() ^ s.clock));
    boolean song =
        spontaneous
            && !e.baby()
            && e.energyScore() > .5
            && e.hungerScore() < .8
            && e.threatScore() < .2
            && e.healthScore() > .5
            && s.clock >= s.songAfter.getOrDefault(id, initial + 600);
    List<WhaleExchange.Step> steps =
        song
            ? WhaleExchange.song(e.getY() < a.pos.getY() - 10 ? 2 : random.nextInt(2), id)
            : WhaleExchange.conversation(context, id, null, random);
    var job =
        new Job(
            steps,
            context.equals("riesgo")
                ? 10
                : song ? 0 : WhaleLanguage.get().templates.get(context).weight(),
            l.getGameTime() + (context.equals("riesgo") ? WhaleLanguage.get().alarmSilence() : 0));
    job.context = song ? null : context;
    s.jobs.add(job);
    long duration = 0;
    for (var step : steps) {
      var whale = s.whales.get(step.speaker());
      if (whale == null) whale = e;
      duration +=
          WhaleVoice.of(
                      whale.genetics.genome().phenotype(),
                      whale.getUUID(),
                      whale.lifeHistory.development())
                  .durationTicks(step.word())
              + step.silenceAfter()
              + 6;
    }
    for (UUID member : s.jobs.getLast().members)
      s.socialAfter.put(
          member,
          s.clock + duration + WhaleLanguage.get().interval("cooldown_social_individual", random));
    if (song)
      s.songAfter.put(
          id,
          s.clock + duration + WhaleLanguage.get().interval("cooldown_cancion_individual", random));
    return true;
  }

  /** Uses Minecraft's incrementally maintained entity-section index. Anchor roster is administration only. */
  private static void receive(ServerLevel l, EcosystemData.Anchor a, State s, long now) {
    for (var it = s.signals.iterator(); it.hasNext(); ) {
      var signal = it.next();
      if (now < signal.due()) continue;
      it.remove();
      double range = WhaleLanguage.get().range;
      var box = new net.minecraft.world.phys.AABB(signal.origin(), signal.origin()).inflate(range);
      for (var receiver :
          l.getEntitiesOfClass(
              ForagingBody.class,
              box,
              e ->
                  e.whale()
                      && !e.getUUID().equals(signal.speaker())
                      && listenerValid(l, a, e)
                      && e.isInWater())) {
        if (receiver.position().distanceToSqr(signal.origin()) < range * range)
          s.deliveries.addLast(new Delivery(signal, receiver));
      }
    }
    // All candidates eventually receive a propagation check. Work budget never drops recipients.
    int budget = MAX_PATH_SAMPLES_PER_TICK;
    int pending = s.deliveries.size();
    while (budget > 0 && pending-- > 0 && !s.deliveries.isEmpty()) {
      var d = s.deliveries.removeFirst();
      var entity = l.getEntity(d.listener);
      if (!(entity instanceof ForagingBody receiver)
          || !listenerValid(l, a, receiver)
          || !receiver.isInWater()) continue;
      boolean wet = true;
      int quantum = Math.min(32, budget);
      while (quantum-- > 0 && d.at <= d.samples) {
        double t = d.at++ / (double) d.samples;
        var origin = d.signal.origin();
        d.sample.set(
            net.minecraft.util.Mth.floor(origin.x + (d.destination.x - origin.x) * t),
            net.minecraft.util.Mth.floor(origin.y + (d.destination.y - origin.y) * t),
            net.minecraft.util.Mth.floor(origin.z + (d.destination.z - origin.z) * t));
        budget--;
        s.pathSamples++;
        if (!a.contains(d.sample.getX() + .5, d.sample.getY() + .5, d.sample.getZ() + .5)
            || !l.hasChunkAt(d.sample)
            || !l.getFluidState(d.sample).is(net.minecraft.tags.FluidTags.WATER)) {
          wet = false;
          break;
        }
      }
      if (!wet) continue;
      // 1 block = 1 m convention: 1500 m/s is 75 blocks/tick; processing can add queue latency.
      long arrival = d.signal.due() + Math.max(1, (long) Math.ceil(d.distance / 75));
      if (d.at <= d.samples || now < arrival) {
        s.deliveries.addLast(d);
        continue;
      }
      heard(l, a, s, receiver, d.signal, d.distance, now);
    }
  }

  private static void heard(
      ServerLevel l,
      EcosystemData.Anchor a,
      State s,
      ForagingBody receiver,
      Signal signal,
      double distance,
      long now) {
    float gain = WhaleReception.gain(distance, true, true) * signal.intensity();
    if (gain <= 0) return;
    s.whales.put(receiver.getUUID(), receiver);
    var memory = s.hearing.computeIfAbsent(receiver.getUUID(), key -> new WhaleHearing());
    boolean familiar = memory.familiar(signal.speaker(), now);
    boolean complete =
        memory.word(signal.speaker(), signal.phrase(), signal.ordinal(), signal.words(), now);
    s.heard
        .computeIfAbsent(receiver.getUUID(), key -> new HashMap<>())
        .put(
            signal.speaker(),
            new Heard(
                signal.event(),
                signal.speaker(),
                signal.origin(),
                signal.word(),
                now,
                gain,
                familiar));
    s.receivedSignals++;
    if (!complete
        || signal.context() == null
        || signal.stage() >= 2
        || signal.target() != null && !signal.target().equals(receiver.getUUID())
        || receiver.isSilent()
        || busy(s, receiver.getUUID())
        || s.jobs.size() >= MAX_JOBS
        || receiver.threatScore() >= .7
        || receiver.energyScore() <= .18) return;
    var template = WhaleLanguage.get().templates.get(signal.context());
    if (template == null) return;
    var words = signal.stage() == 0 ? template.response() : template.continuation();
    if (words.isEmpty()) return;
    var random =
        new Random(
            WhaleVoice.mix(
                signal.event().getLeastSignificantBits()
                    ^ receiver.getUUID().getLeastSignificantBits()));
    var steps = new ArrayList<WhaleExchange.Step>();
    long duration = 0;
    var voice =
        WhaleVoice.of(
            receiver.genetics.genome().phenotype(),
            receiver.getUUID(),
            receiver.lifeHistory.development());
    for (var word : words) {
      int silence = WhaleLanguage.get().interval("silencio_interlocutores", random);
      steps.add(new WhaleExchange.Step(receiver.getUUID(), word, silence));
      duration += voice.durationTicks(word) + silence + 6;
    }
    var response =
        new Job(
            List.copyOf(steps),
            template.weight(),
            now + WhaleLanguage.get().interval("silencio_interlocutores", random));
    response.context = signal.context();
    response.stage = signal.stage() + 1;
    response.target = signal.speaker();
    s.jobs.add(response);
    s.replies++;
    s.socialAfter.put(
        receiver.getUUID(),
        s.clock + duration + WhaleLanguage.get().interval("cooldown_social_individual", random));
  }

  public record HearingDiagnostics(
      long pathSamples, long receivedSignals, long replies, int pendingDeliveries) {}

  public static HearingDiagnostics hearingDiagnostics(ServerLevel l, UUID anchor) {
    var states = LEVELS.get(l);
    var s = states == null ? null : states.get(anchor);
    return s == null
        ? new HearingDiagnostics(0, 0, 0, 0)
        : new HearingDiagnostics(s.pathSamples, s.receivedSignals, s.replies, s.deliveries.size());
  }

  public static Optional<Heard> lastHeard(ServerLevel l, UUID anchor, UUID listener, UUID speaker) {
    var states = LEVELS.get(l);
    var s = states == null ? null : states.get(anchor);
    return s == null
        ? Optional.empty()
        : Optional.ofNullable(s.heard.getOrDefault(listener, Map.of()).get(speaker));
  }

  private static boolean busy(State s, UUID id) {
    return s.jobs.stream().anyMatch(j -> j.members.contains(id));
  }

  private static void send(ServerLevel l, Vec3 pos, WhaleNetwork.Vocal p) {
    for (var player : l.players())
      if (player.distanceToSqr(pos) <= 105 * 105) PacketDistributor.sendToPlayer(player, p);
  }

  private static void cancelWord(ServerLevel l, UUID anchor, Job j) {
    if (j.event != null) {
      var states = LEVELS.get(l);
      var state = states == null ? null : states.get(anchor);
      if (state != null) {
        state.signals.removeIf(signal -> signal.event().equals(j.event));
        state.deliveries.removeIf(d -> d.signal.event().equals(j.event));
      }
      long now = l.getGameTime();
      var entity = l.getEntity(j.speaker);
      Vec3 at = entity == null ? j.position : entity.position();
      var packet =
          new WhaleNetwork.Vocal(
              j.event,
              anchor,
              j.speaker,
              j.entity,
              -1,
              l.dimension().location().toString(),
              now,
              now,
              1,
              1);
      for (var player : l.players())
        if (player.distanceToSqr(at) <= 105 * 105 || player.distanceToSqr(j.position) <= 105 * 105)
          PacketDistributor.sendToPlayer(player, packet);
    }
  }

  private static void cancel(ServerLevel l, UUID anchor, State s) {
    for (var j : s.jobs) cancelWord(l, anchor, j);
    s.jobs.clear();
    s.whales.clear();
    s.signals.clear();
    s.heard.clear();
    s.hearing.clear();
    s.deliveries.clear();
  }

  public record Diagnostics(
      int indexedWhales, int queuedPlans, int soundingWords, int remainingWords) {}

  public static Diagnostics diagnostics(ServerLevel l, UUID anchor) {
    var map = LEVELS.get(l);
    var s = map == null ? null : map.get(anchor);
    if (s == null) return new Diagnostics(0, 0, 0, 0);
    long now = l.getGameTime();
    return new Diagnostics(
        s.whales.size(),
        s.jobs.size(),
        (int) s.jobs.stream().filter(j -> j.event != null && j.end > now).count(),
        s.jobs.stream().mapToInt(j -> j.steps.size() - j.at).sum());
  }

  public static void left(ServerLevel l, UUID id) {
    var map = LEVELS.get(l);
    if (map == null) return;
    for (var entry : map.entrySet()) {
      var s = entry.getValue();
      s.whales.remove(id);
      s.heard.remove(id);
      s.hearing.remove(id);
      s.hearing.values().forEach(memory -> memory.forget(id));
      s.deliveries.removeIf(d -> d.listener.equals(id) || d.signal.speaker().equals(id));
      s.heard.values().forEach(memory -> memory.remove(id));
      s.signals.removeIf(signal -> signal.speaker().equals(id));
      s.socialAfter.remove(id);
      s.songAfter.remove(id);
      for (var it = s.jobs.iterator(); it.hasNext(); ) {
        var j = it.next();
        if (j.members.contains(id)) {
          cancelWord(l, entry.getKey(), j);
          it.remove();
        }
      }
    }
  }

  public static void unload(ServerLevel l) {
    var states = LEVELS.remove(l);
    if (states != null) states.forEach((id, s) -> cancel(l, id, s));
  }

  public static void clear() {
    LEVELS.clear();
  }
}
