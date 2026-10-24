package com.taremon.shores.test;

import com.google.gson.*;
import com.taremon.anchorlib.biology.organism.BiologicalOrganism;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.fauna.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opt-in, observer-only long-run harness. World is a disposable copy. Never included in JARs. */
@EventBusSubscriber(modid = "taremon_shores")
public final class EcosystemYearAudit {
  private static final Gson GSON = new Gson();
  private static final Map<UUID, Long> start = new LinkedHashMap<>();
  private static final Map<UUID, Stats> animals = new LinkedHashMap<>();
  private static final Map<UUID, Long> daySeen = new HashMap<>();
  private static BufferedWriter events, daily;
  private static Path output;
  private static long worldTicks, startedWall, lastHeartbeat;
  private static int days, rate;
  private static jdk.jfr.Recording recording;
  private static long recordingAt;
  private static boolean profiled;

  private static boolean enabled() {
    return Boolean.getBoolean("taremon.yearAudit");
  }

  private static final class Stats {
    String type, stage, action = "";
    double lastHunger = Double.NaN;
    Vec3 position;
    long first,
        last,
        samples,
        starving,
        quiet,
        moving,
        actionChanges,
        outcomes,
        successes,
        routeFailures;
    double travel, hungerSum, energySum, minHealth = 1, hungerDrops;
    Object lastOutcome;
    Map<String, Long> actions = new TreeMap<>();
    boolean died;
  }

  private static JsonObject row(String kind) {
    var o = new JsonObject();
    o.addProperty("kind", kind);
    o.addProperty("worldTick", worldTicks);
    return o;
  }

  private static void write(BufferedWriter out, JsonObject o) {
    try {
      out.write(GSON.toJson(o));
      out.newLine();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static void flush() {
    try {
      events.flush();
      daily.flush();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  @SubscribeEvent
  public static void start(ServerStartedEvent e) throws IOException {
    if (!enabled()) return;
    output = Path.of(System.getProperty("taremon.auditOutput"));
    Files.createDirectories(output);
    events = Files.newBufferedWriter(output.resolve("events.jsonl"));
    daily = Files.newBufferedWriter(output.resolve("daily.jsonl"));
    days = Integer.getInteger("taremon.auditDays", 360);
    rate = Integer.getInteger("taremon.auditRate", 6);
    startedWall = lastHeartbeat = System.nanoTime();
    e.getServer().tickRateManager().setTickRate(20);
    e.getServer().tickRateManager().requestGameToSprint(Integer.MAX_VALUE);
    for (var level : e.getServer().getAllLevels())
      for (var a : EcosystemData.get(level).anchors.values()) {
        start.put(a.id, Long.getLong("taremon.auditOriginTick", a.clock.now()));
        daySeen.put(a.id, -1L);
        int radius = (a.geometry().sideBlocks() + 31) / 32 + 1;
        for (int x = -radius; x <= radius; x++)
          for (int z = -radius; z <= radius; z++)
            level.setChunkForced((a.pos.getX() >> 4) + x, (a.pos.getZ() >> 4) + z, true);
        a.simulationRate(rate);
        var o = row("START");
        o.addProperty("anchor", a.id.toString());
        o.addProperty("startTick", a.clock.now());
        o.addProperty("yearOriginTick", start.get(a.id));
        o.addProperty("daysRequested", days);
        o.addProperty("rateUnits", rate);
        o.addProperty("cellCount", a.geometry().cellCount());
        o.addProperty("sideBlocks", a.geometry().sideBlocks());
        write(events, o);
      }
    flush();
    System.out.println(
        "YEAR_AUDIT_START days=" + days + " rateUnits=" + rate + " anchors=" + start.size());
  }

  private static void sample(ServerLevel level, EcosystemData.Anchor a) {
    for (var participant : a.participants.values())
      if (participant instanceof Entity e && e instanceof BiologicalOrganism b && !e.isRemoved()) {
        var s =
            animals.computeIfAbsent(
                e.getUUID(),
                id -> {
                  var n = new Stats();
                  n.type = e.getType().toShortString();
                  n.stage = b.lifeHistoryState().stage().name();
                  n.first = a.clock.now();
                  n.position = e.position();
                  var o = row("FIRST_SEEN");
                  o.addProperty("id", id.toString());
                  o.addProperty("type", n.type);
                  o.addProperty("age", b.ecologicalAge());
                  o.addProperty("anchorTick", a.clock.now());
                  write(events, o);
                  return n;
                });
        s.last = a.clock.now();
        s.samples++;
        s.travel += s.position.distanceTo(e.position());
        if (s.position.distanceToSqr(e.position()) > .0001) s.moving++;
        s.position = e.position();
        double hunger = b.hungerScore(), energy = b.energyScore(), health = b.healthScore();
        if (Double.isFinite(s.lastHunger) && hunger < s.lastHunger)
          s.hungerDrops += s.lastHunger - hunger;
        s.lastHunger = hunger;
        s.hungerSum += hunger;
        s.energySum += energy;
        s.minHealth = Math.min(s.minHealth, health);
        if (hunger >= .9) s.starving++;
        String action = b.biologicalAction();
        s.actions.merge(action, 1L, Long::sum);
        if (RestingMotion.quiet(action)) s.quiet++;
        if (!action.equals(s.action)) {
          s.actionChanges++;
          s.action = action;
        }
        var outcome = b.decisionState().lastOutcome;
        if (outcome != null && outcome != s.lastOutcome) {
          s.lastOutcome = outcome;
          s.outcomes++;
          switch (outcome.kind()) {
            case SUCCESS, PARTIAL_SUCCESS -> s.successes++;
            case FAIL_ROUTE -> s.routeFailures++;
            default -> {}
          }
          if (hunger >= .8 || e instanceof ForagingBody f && (f.whale() || f.hag())) {
            var o = row("OUTCOME");
            o.addProperty("id", e.getUUID().toString());
            o.addProperty("type", s.type);
            o.addProperty("anchorTick", a.clock.now());
            o.addProperty("action", outcome.action());
            o.addProperty("result", outcome.kind().name());
            o.addProperty("reason", outcome.reason());
            o.addProperty("benefit", outcome.benefitReceived());
            o.addProperty("hunger", hunger);
            write(events, o);
          }
        }
      }
  }

  private static JsonObject individual(UUID id, Stats s) {
    var o = row("INDIVIDUAL");
    o.addProperty("id", id.toString());
    o.addProperty("type", s.type);
    o.addProperty("stageAtEntry", s.stage);
    o.addProperty("firstTick", s.first);
    o.addProperty("lastTick", s.last);
    o.addProperty("samples", s.samples);
    o.addProperty("travel", s.travel);
    o.addProperty("starvingSamples", s.starving);
    o.addProperty("quietSamples", s.quiet);
    o.addProperty("movingSamples", s.moving);
    o.addProperty("meanHunger", s.hungerSum / Math.max(1, s.samples));
    o.addProperty("meanEnergy", s.energySum / Math.max(1, s.samples));
    o.addProperty("minimumHealth", s.minHealth);
    o.addProperty("actionChanges", s.actionChanges);
    o.addProperty("outcomes", s.outcomes);
    o.addProperty("successes", s.successes);
    o.addProperty("routeFailures", s.routeFailures);
    o.addProperty("died", s.died);
    o.addProperty("observedHungerReduction", s.hungerDrops);
    o.add("actions", GSON.toJsonTree(s.actions));
    return o;
  }

  private static void daily(ServerLevel level, EcosystemData.Anchor a, long day) {
    var o = row("DAY");
    o.addProperty("anchor", a.id.toString());
    o.addProperty("elapsedDays", day);
    o.addProperty("anchorTick", a.clock.now());
    o.addProperty("dayLength", a.solar() == null ? 5600 : a.solar().dayLength());
    o.addProperty("birthsTotal", a.observations.total("BORN"));
    o.addProperty("deathsTotal", a.observations.total("DIED"));
    var types = new TreeMap<String, Integer>();
    var hungry = new TreeMap<String, Integer>();
    var actionCounts = new TreeMap<String, Integer>();
    for (var p : a.participants.values())
      if (p instanceof Entity e && e instanceof BiologicalOrganism b && e.isAlive()) {
        types.merge(e.getType().toShortString(), 1, Integer::sum);
        if (b.hungerScore() >= .9) hungry.merge(e.getType().toShortString(), 1, Integer::sum);
        actionCounts.merge(b.biologicalAction(), 1, Integer::sum);
        if (e instanceof ForagingBody f && (f.whale() || f.hag()) || b.hungerScore() >= .9) {
          var v = row("FOCAL");
          v.addProperty("day", day);
          v.addProperty("id", e.getUUID().toString());
          v.addProperty("type", e.getType().toShortString());
          v.addProperty("hunger", b.hungerScore());
          v.addProperty("energy", b.energyScore());
          v.addProperty("health", b.healthScore());
          v.addProperty("action", b.biologicalAction());
          v.add("suitability", b.biologicalSuitability());
          v.add("movement", b.movementDiagnostics());
          if (e instanceof MetabolicBody f) v.add("body", f.inspectFields());
          v.add("decision", b.biologicalDecision().debug());
          write(events, v);
        }
      }
    double phyto = 0, zoo = 0, detritus = 0, abiotic = 0, oxygen = 0;
    int oxygenCount = 0;
    for (var c : a.biology.cells().values()) {
      phyto += c.phyto;
      zoo += c.zoo;
      detritus += c.detritus;
      abiotic += c.abiotic;
      if (c.oxygenKnown) {
        oxygen += c.oxygen;
        oxygenCount++;
      }
    }
    var biomass = new TreeMap<String, Double>();
    for (var s : a.biology.organisms())
      biomass.merge(s.kind.name() + ":" + s.algalMorph, s.biomass, Double::sum);
    o.add("living", GSON.toJsonTree(types));
    o.add("hungry", GSON.toJsonTree(hungry));
    o.add("actions", GSON.toJsonTree(actionCounts));
    o.add("colonies", GSON.toJsonTree(biomass));
    o.addProperty("phytoplankton", phyto);
    o.addProperty("zooplankton", zoo);
    o.addProperty("detritus", detritus);
    o.addProperty("abiotic", abiotic);
    o.addProperty("meanKnownOxygen", oxygen / Math.max(1, oxygenCount));
    o.addProperty("elapsedWallSeconds", (System.nanoTime() - startedWall) / 1e9);
    var server = level.getServer();
    o.addProperty("recentMeanTickMs", server.getAverageTickTimeNanos() / 1e6);
    long[] tickTimes = server.getTickTimesNanos().clone();
    Arrays.sort(tickTimes);
    o.addProperty(
        "recentP95TickMs", tickTimes[(int) Math.floor((tickTimes.length - 1) * .95)] / 1e6);
    var runtime = Runtime.getRuntime();
    o.addProperty("heapUsedMiB", (runtime.totalMemory() - runtime.freeMemory()) / 1048576.);
    write(daily, o);
    flush();
    System.out.println(
        "YEAR_AUDIT_DAY "
            + day
            + "/"
            + days
            + " tick="
            + a.clock.now()
            + " living="
            + types.values().stream().mapToInt(Integer::intValue).sum()
            + " hungry="
            + hungry
            + " phyto="
            + phyto
            + " zoo="
            + zoo);
  }

  @SubscribeEvent
  public static void death(LivingDeathEvent e) {
    if (!enabled() || events == null) return;
    var body = e.getEntity();
    if (!(body instanceof BiologicalOrganism b)) return;
    var o = row("DEATH");
    o.addProperty("id", body.getUUID().toString());
    o.addProperty("type", body.getType().toShortString());
    o.addProperty("age", b.ecologicalAge());
    o.addProperty("cause", e.getSource().getMsgId());
    o.addProperty("hunger", b.hungerScore());
    o.addProperty("energy", b.energyScore());
    o.addProperty("x", body.getX());
    o.addProperty("y", body.getY());
    o.addProperty("z", body.getZ());
    write(events, o);
    var s = animals.get(body.getUUID());
    if (s != null) s.died = true;
  }

  @SubscribeEvent
  public static void tick(ServerTickEvent.Post e) {
    if (!enabled() || events == null) return;
    worldTicks++;
    boolean done = !start.isEmpty();
    for (var level : e.getServer().getAllLevels())
      for (var a : EcosystemData.get(level).anchors.values())
        if (start.containsKey(a.id)) {
          if (!profiled && recording == null && a.clock.deltaUnits() > 0)
            try {
              recording = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"));
              recording.setToDisk(true);
              recording.setMaxSize(100_000_000L);
              recording.start();
              recordingAt = System.nanoTime();
              System.out.println("YEAR_AUDIT_PROFILE started");
            } catch (Exception ex) {
              profiled = true;
              System.out.println("YEAR_AUDIT_PROFILE unavailable=" + ex);
            }
          long length = a.solar() == null ? 5600 : a.solar().dayLength();
          long elapsed = a.clock.now() - start.get(a.id), day = elapsed / length;
          if (a.clock.deltaUnits() > 0 && worldTicks % 20 == 0) sample(level, a);
          if (a.clock.deltaUnits() > 0 && day > daySeen.get(a.id)) {
            daily(level, a, day);
            daySeen.put(a.id, day);
          }
          if (elapsed < days * length) done = false;
        }
    long now = System.nanoTime();
    if (recording != null && now - recordingAt > 45_000_000_000L)
      try {
        recording.stop();
        recording.dump(output.resolve("cpu.jfr"));
        recording.close();
        recording = null;
        profiled = true;
        System.out.println("YEAR_AUDIT_PROFILE complete");
      } catch (IOException ex) {
        throw new UncheckedIOException(ex);
      }
    if (Files.exists(output.resolve("snapshot"))) {
      try {
        Files.delete(output.resolve("snapshot"));
      } catch (IOException ex) {
        throw new UncheckedIOException(ex);
      }
      for (var level : e.getServer().getAllLevels())
        for (var a : EcosystemData.get(level).anchors.values())
          daily(
              level,
              a,
              (a.clock.now() - start.get(a.id))
                  / (a.solar() == null ? 5600 : a.solar().dayLength()));
    }
    if (now - lastHeartbeat >= 30_000_000_000L) {
      lastHeartbeat = now;
      System.out.println(
          "YEAR_AUDIT_HEARTBEAT worldTicks="
              + worldTicks
              + " elapsedSeconds="
              + (now - startedWall) / 1e9);
      flush();
    }
    if (done || Files.exists(output.resolve("stop"))) {
      try {
        var all = new JsonArray();
        animals.forEach((id, s) -> all.add(individual(id, s)));
        Files.writeString(output.resolve("individuals.json"), GSON.toJson(all));
        flush();
        events.close();
        daily.close();
      } catch (IOException ex) {
        throw new UncheckedIOException(ex);
      }
      System.out.println(
          (done ? "YEAR_AUDIT_COMPLETE" : "YEAR_AUDIT_STOPPED_EARLY")
              + " requestedDays="
              + days
              + " worldTicks="
              + worldTicks
              + " seconds="
              + (now - startedWall) / 1e9);
      e.getServer().halt(false);
    }
  }
}
