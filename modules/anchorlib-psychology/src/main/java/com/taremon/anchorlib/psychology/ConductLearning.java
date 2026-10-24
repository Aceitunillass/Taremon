package com.taremon.anchorlib.psychology;

import com.taremon.anchorlib.biology.extension.BiologyExtensions.LearningFrame;
import java.util.*;
import net.minecraft.nbt.*;

/** Short outcome buffer -> bounded, location-independent conduct valuations. No second action selector. */
public final class ConductLearning {
  public static final double SIGNIFICANT = .05;
  public static final int RECENT_LIMIT = 12, CONDUCT_LIMIT = 32;

  public record Episode(String action, LearningFrame before, LearningFrame after) {}

  /** Learned conduct has no original location, cause or date; only steps, goal and valuation remain. Updated is decay bookkeeping, not episodic history. */
  public record Conduct(
      List<String> steps,
      String goal,
      double rating,
      int evidence,
      boolean reported,
      double confidence,
      int failures,
      long updated) {
    public Conduct(List<String> s, String g, double v, int n, boolean r) {
      this(s, g, v, n, r, (n + 1.) / (n + 2.), 0, 0);
    }

    public Conduct {
      steps = List.copyOf(steps);
      rating = unit(rating);
      confidence = unit(confidence);
      evidence = Math.max(1, Math.min(64, evidence));
      failures = Math.max(0, Math.min(64, failures));
      updated = Math.max(0, updated);
    }

    public double expected() {
      return unit(rating * confidence);
    }
  }

  private final ArrayDeque<Episode> recent = new ArrayDeque<>();
  private final LinkedHashMap<String, Conduct> conducts = new LinkedHashMap<>();
  private LearningFrame start, last;
  private String active = "";
  private long revision;
  private long reproductiveAt = -1000, failureAt = -1000;

  private record Accum(double gain, long first, LearningFrame baseline) {}

  private final LinkedHashMap<String, Accum> smallGains = new LinkedHashMap<>();

  public record Change(Conduct conduct, String outcome) {}

  private final ArrayDeque<Change> changes = new ArrayDeque<>();
  public static final int STEP_LIMIT = 6;
  private static final Set<String> CUES =
      Set.of("ANEMONES", "CORAL", "MACROALGAE", "SPONGES", "TINY_PREY", "SHELLS");
  private String context = "";
  private long contextTime = -1;

  public void context(String seen, long now) {
    context =
        String.join(
            "+",
            Arrays.stream(seen.split("\\+")).filter(CUES::contains).distinct().limit(2).toList());
    contextTime = now;
  }

  public List<Change> drainChanges() {
    var result = List.copyOf(changes);
    changes.clear();
    return result;
  }

  private void changed(Conduct c, String outcome) {
    changes.addLast(new Change(c, outcome));
    while (changes.size() > 32) changes.removeFirst();
  }

  private static List<String> steps(String action) {
    String[] parts = action.split("@", 2);
    String a = parts[0];
    if (parts.length == 1) return List.of(a);
    var s = new ArrayList<String>();
    if (!a.equals("FEED")) s.add(a);
    for (var cue : parts[1].split("\\+")) if (CUES.contains(cue)) s.add("LOCATE_" + cue);
    if (a.equals("FEED")) s.add(a);
    return s;
  }

  private static List<String> compact(Collection<String> input) {
    var out = new ArrayList<String>();
    for (var a : input) if (out.isEmpty() || !out.getLast().equals(a)) out.add(a);
    return out;
  }

  public long revision() {
    return revision;
  }

  public boolean sampled() {
    return last != null;
  }

  public List<Conduct> conducts() {
    return List.copyOf(conducts.values());
  }

  public int recentCount() {
    return recent.size();
  }

  public void sample(LearningFrame f) {
    if (!valid(f) || last != null && f.now() <= last.now()) return;
    String a = family(f.action());
    if (contextTime <= f.now()
        && f.now() - contextTime <= 60
        && !context.isEmpty()
        && Set.of("EXPLORE", "FORAGE", "FEED", "CAMOUFLAGE").contains(a)) a += "@" + context;
    if (last == null) {
      start = last = f;
      active = a;
      return;
    }
    if (!a.equals(active) || f.now() - start.now() >= 200) {
      finish(new Episode(active, start, f));
      start = f;
      active = a;
    }
    last = f;
  }

  private static boolean valid(LearningFrame f) {
    return f.now() >= 0
        && Double.isFinite(
            f.hunger()
                + f.energy()
                + f.health()
                + f.happiness()
                + f.fear()
                + f.habitat()
                + f.thirst()
                + f.shelter()
                + f.respiratoryStress());
  }

  private void finish(Episode e) {
    if (e.action().isEmpty()) return;
    recent.addLast(e);
    while (recent.size() > RECENT_LIMIT) recent.removeFirst();
    revision++;
    var unique = new HashSet<String>();
    var trail = new ArrayList<>(recent);
    for (int n = 1; n <= Math.min(4, trail.size()); n++) {
      var span = trail.subList(trail.size() - n, trail.size());
      var steps = new ArrayList<String>();
      for (var x : span)
        for (var step : steps(x.action()))
          if (steps.isEmpty() || !steps.getLast().equals(step)) steps.add(step);
      if (unique.add(String.join(">", steps))
          && steps.size() <= STEP_LIMIT
          && e.after().now() - span.getFirst().before().now() <= 1120)
        learn(steps, span.getFirst().before(), e.after());
    }
  }

  private static double survivalGain(LearningFrame b, LearningFrame a) {
    return Math.max(
        Math.max(
            Math.max(b.hunger() - a.hunger(), a.energy() - b.energy()),
            Math.max(a.health() - b.health(), a.happiness() - b.happiness())),
        Math.max(
            Math.max(b.fear() - a.fear(), b.thirst() - a.thirst()),
            Math.max(a.shelter() - b.shelter(), b.respiratoryStress() - a.respiratoryStress())));
  }

  private static boolean meaningful(double gain) {
    return gain >= SIGNIFICANT - 1e-9;
  }

  private void learn(List<String> steps, LearningFrame before, LearningFrame after) {
    double habitat =
        before.habitat() >= 0 && after.habitat() >= 0 ? after.habitat() - before.habitat() : 0;
    double survival = survivalGain(before, after);
    boolean birth = !after.brood().isEmpty() && !after.brood().equals(before.brood()),
        fertilization = !before.fertilized() && after.fertilized();
    boolean reproductive = (birth || fertilization) && after.now() - reproductiveAt > 200;
    String goal = reproductive ? "REPRODUCTION" : habitat >= survival ? "HABITAT" : "SURVIVAL";
    double gain = reproductive ? 1 : Math.max(habitat, survival);
    double damage = before.health() - after.health();
    String key = key(steps, goal);
    var old = conducts.get(key);
    gain =
        Math.max(
            0,
            gain
                - Math.max(0, damage)
                - (reproductive
                    ? 0
                    : .20 * Math.max(0, before.energy() - after.energy())
                        + .15 * Math.max(0, after.fear() - before.fear())));
    if (!meaningful(gain) && goal.equals("SURVIVAL") && gain > .001) {
      var acc = smallGains.get(key);
      if (acc == null || after.now() - acc.first() > 1120)
        acc = new Accum(gain, after.now(), before);
      var b = acc.baseline();
      double net = survivalGain(b, after);
      net =
          Math.max(
              0,
              net
                  - Math.max(0, b.health() - after.health())
                  - .20 * Math.max(0, b.energy() - after.energy())
                  - .15 * Math.max(0, after.fear() - b.fear()));
      acc = new Accum(net, acc.first(), b);
      smallGains.remove(key);
      smallGains.put(key, acc);
      while (smallGains.size() > 32) smallGains.remove(smallGains.keySet().iterator().next());
      gain = acc.gain();
    }
    if (!meaningful(gain)) {
      if (meaningful(damage))
        weaken(steps, after.now(), "Measured health cost without a meaningful benefit");
      else if (survival <= 0 && habitat <= 0 && after.now() - before.now() >= 200 && old != null)
        weaken(steps, after.now(), "Repeated action without a measured benefit");
      return;
    }
    smallGains.remove(key);
    double rating = unit(gain / (gain + SIGNIFICANT));
    int n = old == null || old.reported() ? 1 : Math.min(64, old.evidence() + 1),
        fails = old == null || old.reported() ? 0 : old.failures();
    conducts.remove(key);
    var learned =
        new Conduct(
            steps,
            goal,
            old == null || old.reported() ? rating : old.rating() * .75 + rating * .25,
            n,
            false,
            (n + 1.) / (n + fails + 2.),
            fails,
            after.now());
    conducts.put(key, learned);
    changed(learned, outcome(before, after, goal));
    trim();
  }

  private void weaken(List<String> steps, long now, String reason) {
    failureAt = now;
    // Only replace existing values; iteration order and map membership remain unchanged.
    for (var entry : conducts.entrySet())
      if (entry.getValue().steps().equals(steps)) {
        var v = entry.getValue();
        if (v.updated() == now && v.failures() > 0) continue;
        int fails = Math.min(64, v.failures() + 1);
        var next =
            new Conduct(
                v.steps(),
                v.goal(),
                v.rating() * .85,
                v.evidence(),
                v.reported(),
                Math.min(v.confidence(), (v.evidence() + 1.) / (v.evidence() + fails + 2.)),
                fails,
                now);
        entry.setValue(next);
        changed(next, reason);
      }
  }

  public void failure(String action, long now) {
    var a = family(action);
    for (var v : List.copyOf(conducts.values()))
      if (v.steps().contains(a))
        weaken(v.steps(), now, "Action failed or its opportunity was lost");
  }

  public double effective(Conduct c, long now) {
    return c.expected()
        * Math.pow(
            .5, Math.max(0, now - c.updated()) / (double) LearningPolicy.conductHalfLifeTicks);
  }

  private static String outcome(LearningFrame b, LearningFrame a, String goal) {
    if (goal.equals("REPRODUCTION")) return "Reproductive success observed";
    if (goal.equals("HABITAT"))
      return String.format(
          Locale.ROOT, "Habitat suitability improved by %.2f", a.habitat() - b.habitat());
    double[] gains = {
      b.hunger() - a.hunger(),
      a.energy() - b.energy(),
      a.health() - b.health(),
      a.happiness() - b.happiness(),
      b.fear() - a.fear(),
      b.thirst() - a.thirst(),
      a.shelter() - b.shelter(),
      b.respiratoryStress() - a.respiratoryStress()
    };
    String[] names = {
      "Hunger decreased",
      "Energy recovered",
      "Health recovered",
      "Happiness increased",
      "Fear decreased",
      "Thirst decreased",
      "Protection improved",
      "Respiratory stress decreased"
    };
    int best = 0;
    for (int i = 1; i < gains.length; i++) if (gains[i] > gains[best]) best = i;
    return String.format(Locale.ROOT, "%s by %.2f", names[best], gains[best]);
  }

  private static String key(List<String> steps, String goal) {
    return goal + "/" + String.join(">", steps);
  }

  private void trim() {
    while (conducts.size() > CONDUCT_LIMIT) {
      var weak =
          conducts.entrySet().stream()
              .min(Comparator.comparingDouble(e -> e.getValue().expected()))
              .orElseThrow();
      conducts.remove(weak.getKey());
    }
  }

  public void reproduction(String action) {
    reproduction(action, last == null ? 0 : last.now());
  }

  public void reproduction(String action, long now) {
    if (now == reproductiveAt) return;
    reproductiveAt = now;
    String a = family(action);
    if (a.isEmpty()) a = "REPRODUCE";
    var steps = List.of(a);
    var k = key(steps, "REPRODUCTION");
    var old = conducts.get(k);
    int n = old == null || old.reported() ? 1 : Math.min(64, old.evidence() + 1);
    var v = new Conduct(steps, "REPRODUCTION", .95, n, false, (n + 1.) / (n + 2.), 0, now);
    conducts.put(k, v);
    revision++;
    changed(v, "Reproductive success observed");
    trim();
  }

  public boolean hear(Conduct source, double confidence) {
    return hear(source, confidence, last == null ? 0 : last.now());
  }

  public boolean hear(Conduct source, double confidence, long now) {
    String k = key(source.steps(), source.goal());
    double trust = source.confidence() * unit(confidence);
    var old = conducts.get(k);
    boolean reliablePrivate =
        old != null
            && !old.reported()
            && old.failures() < 2
            && now - old.updated() <= LearningPolicy.conductHalfLifeTicks;
    if (source.rating() * trust < .001
        || old != null && (reliablePrivate || effective(old, now) >= source.rating() * trust))
      return false;
    conducts.put(
        k,
        new Conduct(
            source.steps(),
            source.goal(),
            source.rating(),
            source.evidence(),
            true,
            trust,
            source.failures(),
            now));
    revision++;
    trim();
    return true;
  }

  private double need(Conduct c, String a) {
    if (last == null) return 0;
    return unit(
        switch (c.goal()) {
          case "REPRODUCTION" -> 1;
          case "HABITAT" -> last.habitat() < 0 ? 1 : 1 - last.habitat();
          default ->
              switch (a) {
                case "DRINK", "SEARCH_WATER" -> last.thirst();
                case "SHELL_INSPECT", "SHELL_SWAP", "SEEK_SHELL" -> 1 - last.shelter();
                case "REST" -> 1 - last.energy();
                case "FEED", "FORAGE" -> last.hunger();
                case "SAFETY", "CAMOUFLAGE" -> last.fear();
                case "SOCIAL", "CARE" -> 1 - last.happiness();
                default ->
                    Math.max(
                        Math.max(last.hunger(), 1 - last.energy()),
                        Math.max(
                            Math.max(1 - last.health(), last.fear()),
                            Math.max(last.thirst(), last.respiratoryStress())));
              };
        });
  }

  public double value(String action) {
    if (last == null) return 0;
    String a = family(action);
    if (last.flowAvailable() && Set.of("REST", "RETRACT", "DRIFT").contains(a)) a = "DRIFT";
    var all = new ArrayList<String>();
    for (var e : recent) all.addAll(steps(e.action()));
    if (!active.isEmpty()) all.addAll(steps(active));
    var trail = compact(all);
    double score = 0;
    for (var c : conducts.values()) {
      int progress = 0;
      for (int i = 1; i < c.steps().size(); i++)
        if (trail.size() >= i
            && trail.subList(trail.size() - i, trail.size()).equals(c.steps().subList(0, i)))
          progress = i;
      String wanted = c.steps().get(progress);
      boolean match =
          wanted.equals(a)
              || wanted.startsWith("LOCATE_") && Set.of("EXPLORE", "FORAGE").contains(a);
      if (match) score = Math.max(score, effective(c, last.now()) * need(c, a));
    }
    return unit(score);
  }

  public double cueValue(String cue) {
    if (last == null) return 0;
    return conducts.values().stream()
        .filter(c -> c.steps().contains("LOCATE_" + cue))
        .mapToDouble(c -> effective(c, last.now()) * need(c, "EXPLORE"))
        .max()
        .orElse(0);
  }

  public static String family(String action) {
    return switch (action) {
      case "SOCIAL", "FAMILY_RETURN" -> "SOCIAL";
      case "MATERNAL_CARE",
              "FAMILY",
              "FEED_CHICK",
              "GUARD_NEST",
              "INCUBATE",
              "FOLLOW_PARENT",
              "DEFEND_BROOD" ->
          "CARE";
      case "FEED",
              "FILTER",
              "FILTERING",
              "SEDIMENT_FILTER",
              "DEPOSIT_FEED",
              "SUCTION_FEED",
              "GRAZE",
              "HUNT",
              "SCAVENGE",
              "GRAZE_OPAL",
              "GRAZE_CORAL",
              "GRAZE_ANEMONE",
              "GRAZE_POLYP",
              "GRAZE_SPONGE" ->
          "FEED";
      case "EXPLORE",
              "HABITAT",
              "IMPROVE_HABITAT",
              "SEEK_HABITAT",
              "EXPLORE_HABITAT",
              "SETTLEMENT" ->
          "EXPLORE";
      case "SAFE", "FLEE", "ESCAPE", "RETRACT", "RETRACTING", "RETRACTED" -> "SAFETY";
      case "COURT",
              "COURTSHIP",
              "RECEPTIVE",
              "SEEK_MATE",
              "BROADCAST_SPAWN",
              "LAY_BROOD",
              "CLONAL_BROOD",
              "BUD",
              "GIVE_BIRTH",
              "RELEASE_LARVAE" ->
          "REPRODUCE";
      case "REST_FILTERING", "BURIED_REST", "SHELL_HIDDEN", "SHELL_HIDING", "RECOVER" -> "REST";
      default -> action;
    };
  }

  private static double unit(double v) {
    return Double.isFinite(v) ? Math.max(0, Math.min(1, v)) : 0;
  }

  private static CompoundTag frame(LearningFrame f) {
    var t = new CompoundTag();
    t.putString("Action", f.action());
    t.putDouble("Hunger", f.hunger());
    t.putDouble("Energy", f.energy());
    t.putDouble("Health", f.health());
    t.putDouble("Happiness", f.happiness());
    t.putDouble("Fear", f.fear());
    t.putDouble("Habitat", f.habitat());
    t.putBoolean("Fertilized", f.fertilized());
    t.putString("Brood", f.brood());
    t.putLong("Now", f.now());
    t.putBoolean("Flow", f.flowAvailable());
    t.putDouble("Thirst", f.thirst());
    t.putDouble("Shelter", f.shelter());
    t.putDouble("RespiratoryStress", f.respiratoryStress());
    return t;
  }

  private static LearningFrame frame(CompoundTag t) {
    return new LearningFrame(
        t.getString("Action"),
        t.getDouble("Hunger"),
        t.getDouble("Energy"),
        t.getDouble("Health"),
        t.getDouble("Happiness"),
        t.getDouble("Fear"),
        t.getDouble("Habitat"),
        t.getBoolean("Fertilized"),
        t.getString("Brood"),
        t.getLong("Now"),
        t.getBoolean("Flow"),
        t.getDouble("Thirst"),
        t.getDouble("Shelter"),
        t.getDouble("RespiratoryStress"));
  }

  public CompoundTag save() {
    var root = new CompoundTag();
    root.putInt("Version", 1);
    root.putLong("ReproductiveAt", reproductiveAt);
    root.putLong("FailureAt", failureAt);
    root.putString("SeenContext", context);
    root.putLong("ContextTime", contextTime);
    if (last != null) {
      root.put("Last", frame(last));
      root.put("Start", frame(start));
      root.putString("Active", active);
    }
    var list = new ListTag();
    for (var c : conducts.values()) {
      var t = new CompoundTag();
      var steps = new ListTag();
      c.steps().forEach(s -> steps.add(StringTag.valueOf(s)));
      t.put("Steps", steps);
      t.putString("Goal", c.goal());
      t.putDouble("Rating", c.rating());
      t.putInt("Evidence", c.evidence());
      t.putBoolean("Reported", c.reported());
      t.putDouble("Confidence", c.confidence());
      t.putInt("Failures", c.failures());
      t.putLong("Updated", c.updated());
      list.add(t);
    }
    root.put("Conducts", list);
    var episodes = new ListTag();
    for (var e : recent) {
      var t = new CompoundTag();
      t.putString("Action", e.action());
      t.put("Before", frame(e.before()));
      t.put("After", frame(e.after()));
      episodes.add(t);
    }
    root.put("Recent", episodes);
    var accum = new ListTag();
    smallGains.forEach(
        (k, v) -> {
          var t = new CompoundTag();
          t.putString("Key", k);
          t.putDouble("Gain", v.gain());
          t.putLong("First", v.first());
          t.put("Baseline", frame(v.baseline()));
          accum.add(t);
        });
    root.put("SmallGains", accum);
    return root;
  }

  public void load(CompoundTag root) {
    conducts.clear();
    recent.clear();
    changes.clear();
    last = start = null;
    active = "";
    context = "";
    contextTime = -1;
    smallGains.clear();
    reproductiveAt = -1000;
    failureAt = -1000;
    if (root.getInt("Version") != 1) return;
    reproductiveAt = root.contains("ReproductiveAt") ? root.getLong("ReproductiveAt") : -1000;
    failureAt = root.contains("FailureAt") ? root.getLong("FailureAt") : -1000;
    context = root.getString("SeenContext");
    contextTime = root.contains("ContextTime") ? root.getLong("ContextTime") : -1;
    if (root.contains("Last") && root.contains("Start")) {
      var l = frame(root.getCompound("Last"));
      var s = frame(root.getCompound("Start"));
      if (valid(l) && valid(s)) {
        last = l;
        start = s;
        active = root.getString("Active");
      }
    }
    var list = root.getList("Conducts", 10);
    for (int i = 0; i < Math.min(CONDUCT_LIMIT, list.size()); i++) {
      var t = list.getCompound(i);
      var steps = t.getList("Steps", 8);
      var seq = new ArrayList<String>();
      for (int j = 0; j < Math.min(STEP_LIMIT, steps.size()); j++) {
        String a = steps.getString(j);
        if (!a.isEmpty() && a.length() <= 64) seq.add(a);
      }
      String goal = t.getString("Goal");
      if (seq.isEmpty() || !Set.of("REPRODUCTION", "SURVIVAL", "HABITAT").contains(goal)) continue;
      var c =
          new Conduct(
              seq,
              goal,
              t.getDouble("Rating"),
              t.getInt("Evidence"),
              t.getBoolean("Reported"),
              t.contains("Confidence")
                  ? t.getDouble("Confidence")
                  : (t.getInt("Evidence") + 1.) / (t.getInt("Evidence") + 2.),
              t.getInt("Failures"),
              t.contains("Updated") ? t.getLong("Updated") : last == null ? 0 : last.now());
      conducts.put(key(seq, goal), c);
    }
    var es = root.getList("Recent", 10);
    for (int i = Math.max(0, es.size() - RECENT_LIMIT); i < es.size(); i++) {
      var t = es.getCompound(i);
      var b = frame(t.getCompound("Before"));
      var a = frame(t.getCompound("After"));
      if (valid(b) && valid(a)) recent.addLast(new Episode(t.getString("Action"), b, a));
    }
    var ac = root.getList("SmallGains", 10);
    for (int i = 0; i < Math.min(32, ac.size()); i++) {
      var t = ac.getCompound(i);
      double gain = t.getDouble("Gain");
      if (Double.isFinite(gain) && gain > 0 && gain < SIGNIFICANT)
        smallGains.put(
            t.getString("Key"),
            new Accum(gain, t.getLong("First"), frame(t.getCompound("Baseline"))));
    }
    revision++;
  }
}
