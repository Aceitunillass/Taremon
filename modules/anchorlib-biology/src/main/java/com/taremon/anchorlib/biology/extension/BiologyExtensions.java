package com.taremon.anchorlib.biology.extension;

import java.util.*;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;

/** Optional addon boundary. Biology and consumers never link an optional module's classes. */
public final class BiologyExtensions {
  public record Event(String type, String subject, double value, long time) {
    public Event {
      Objects.requireNonNull(type);
      subject = subject == null ? "" : subject;
      value = Double.isFinite(value) ? Math.max(-1, Math.min(1, value)) : 0;
    }
  }

  public record PlaceKnowledge(
      String profile,
      long cell,
      double x,
      double y,
      double z,
      double score,
      double food,
      long when,
      double confidence) {
    public PlaceKnowledge {
      Objects.requireNonNull(profile);
      if (!Double.isFinite(x + y + z + score + food + confidence)
          || score < 0
          || score > 1
          || food < 0
          || confidence < 0
          || confidence > 1
          || when < 0) throw new IllegalArgumentException("place");
    }
  }

  public record LearningFrame(
      String action,
      double hunger,
      double energy,
      double health,
      double happiness,
      double fear,
      double habitat,
      boolean fertilized,
      String brood,
      long now,
      boolean flowAvailable,
      double thirst,
      double shelter,
      double respiratoryStress) {
    public LearningFrame(
        String action,
        double hunger,
        double energy,
        double health,
        double happiness,
        double fear,
        double habitat,
        boolean fertilized,
        String brood,
        long now,
        boolean flowAvailable) {
      this(
          action,
          hunger,
          energy,
          health,
          happiness,
          fear,
          habitat,
          fertilized,
          brood,
          now,
          flowAvailable,
          0,
          0,
          0);
    }

    public LearningFrame {
      action = action == null ? "" : action;
      brood = brood == null ? "" : brood;
    }
  }

  /** Pending observer notices; knowledge remains in the individual, not the history log. */
  public record PatternNotice(
      String type,
      UUID sender,
      UUID receiver,
      List<String> steps,
      String goal,
      double value,
      int evidence,
      String outcome,
      boolean care) {
    public PatternNotice {
      steps = List.copyOf(steps);
      value = Math.max(0, Math.min(1, value));
      evidence = Math.max(1, Math.min(64, evidence));
    }
  }

  public record CuePlace(
      String cue, String target, double x, double y, double z, long when, double confidence) {
    public CuePlace {
      if (!Double.isFinite(x + y + z + confidence) || when < 0)
        throw new IllegalArgumentException("cue");
      confidence = Math.max(0, Math.min(1, confidence));
    }
  }

  public interface Extension {
    default void cuePlace(UUID id, CuePlace place) {}

    default double routeBias(UUID id, double x, double y, double z, long now) {
      return 0;
    }

    default double informationValue(UUID id, UUID peer, LearningFrame frame) {
      return 0;
    }

    default void learningContext(UUID id, String context, long now) {}

    default List<PatternNotice> drainPatternNotices(UUID id) {
      return List.of();
    }

    default double fearModifier(UUID id, String subject, long now) {
      return 0;
    }

    default double riskModifier(UUID id, String action, String target, long now) {
      return 0;
    }

    default void sample(UUID id, LearningFrame frame) {}

    default void social(UUID first, long firstNow, UUID second, long secondNow, boolean care) {}

    default void place(UUID id, PlaceKnowledge place) {}

    default List<PlaceKnowledge> places(UUID id, String profile, long now) {
      return List.of();
    }

    String id();

    default void event(UUID organism, Event event) {}

    default double utility(UUID organism, String action, String target, long now) {
      return 0;
    }

    default JsonObject inspect(UUID organism, long now) {
      return new JsonObject();
    }

    default boolean inspectorAvailable(UUID organism) {
      return false;
    }

    default long inspectorRevision(UUID organism, long now) {
      return 0;
    }

    default com.taremon.anchorlib.inspection.protocol.InspectorProtocol.Document inspectorPage(
        UUID organism, long now, int page) {
      return com.taremon.anchorlib.inspection.protocol.InspectorProtocol.error(
          com.taremon.anchorlib.inspection.protocol.InspectorProtocol.document(
              organism, id().toLowerCase(java.util.Locale.ROOT), page, 0, false, new JsonObject()),
          "UNKNOWN_SECTION");
    }

    default CompoundTag save(UUID organism) {
      return new CompoundTag();
    }

    default void load(UUID organism, CompoundTag tag) {}

    default void remove(UUID organism) {}
  }

  private static final List<Extension> EXTENSIONS = new ArrayList<>();

  public static synchronized void register(Extension extension) {
    if (EXTENSIONS.stream().anyMatch(e -> e.id().equals(extension.id())))
      throw new IllegalArgumentException("Duplicate biology extension");
    EXTENSIONS.add(extension);
  }

  public static void event(UUID id, Event event) {
    if (!EXTENSIONS.isEmpty()) com.taremon.anchorlib.biology.ai.IntentRegistry.TELEMETRY.event();
    for (var extension : EXTENSIONS) extension.event(id, event);
  }

  public static double utility(UUID id, String action, String target, long now) {
    double sum = 0;
    for (var extension : EXTENSIONS) {
      double value = extension.utility(id, action, target, now);
      if (Double.isFinite(value)) sum += value;
    }
    return Math.max(-.30, Math.min(.30, sum));
  }

  public static void cuePlace(UUID id, CuePlace p) {
    for (var e : EXTENSIONS) e.cuePlace(id, p);
  }

  public static double routeBias(UUID id, double x, double y, double z, long now) {
    double value = 0;
    for (var e : EXTENSIONS) {
      double v = e.routeBias(id, x, y, z, now);
      if (Double.isFinite(v)) value = Math.max(value, v);
    }
    return Math.max(0, Math.min(.30, value));
  }

  public static double informationValue(UUID id, UUID peer, LearningFrame frame) {
    double value = 0;
    for (var e : EXTENSIONS) {
      double v = e.informationValue(id, peer, frame);
      if (Double.isFinite(v)) value = Math.max(value, v);
    }
    return Math.max(0, Math.min(1, value));
  }

  public static void learningContext(UUID id, String context, long now) {
    for (var e : EXTENSIONS) e.learningContext(id, context, now);
  }

  public static List<PatternNotice> drainPatternNotices(UUID id) {
    return EXTENSIONS.stream().flatMap(e -> e.drainPatternNotices(id).stream()).limit(32).toList();
  }

  public static void sample(UUID id, LearningFrame frame) {
    for (var e : EXTENSIONS) e.sample(id, frame);
  }

  public static double fear(UUID id, String individual, double baseline, long now) {
    double value = baseline;
    for (var e : EXTENSIONS) {
      double v = e.fearModifier(id, individual, now);
      if (Double.isFinite(v)) value += v;
    }
    return Math.max(0, Math.min(1, value));
  }

  public static double risk(UUID id, String action, String target, long now) {
    double value = 0;
    for (var e : EXTENSIONS) {
      double v = e.riskModifier(id, action, target, now);
      if (Double.isFinite(v)) value += v;
    }
    return Math.max(-.4, Math.min(.4, value));
  }

  public static void social(UUID first, long firstNow, UUID second, long secondNow, boolean care) {
    if (!first.equals(second))
      for (var e : EXTENSIONS) e.social(first, firstNow, second, secondNow, care);
  }

  public static void place(UUID id, PlaceKnowledge place) {
    for (var e : EXTENSIONS) e.place(id, place);
  }

  public static List<PlaceKnowledge> places(UUID id, String profile, long now) {
    return EXTENSIONS.stream().flatMap(e -> e.places(id, profile, now).stream()).limit(64).toList();
  }

  public static void inspect(UUID id, long now, JsonObject out) {
    for (var extension : EXTENSIONS) {
      var data = extension.inspect(id, now);
      if (!data.isEmpty()) out.add(extension.id(), data);
    }
  }

  public static java.util.Map<String, Long> inspectorSections(UUID id, long now) {
    var out = new java.util.LinkedHashMap<String, Long>();
    for (var extension : EXTENSIONS)
      if (extension.inspectorAvailable(id))
        out.put(
            extension.id().toLowerCase(java.util.Locale.ROOT),
            extension.inspectorRevision(id, now));
    return out;
  }

  public static java.util.Optional<
          com.taremon.anchorlib.inspection.protocol.InspectorProtocol.Document>
      inspectorPage(UUID id, long now, String section, int page) {
    return EXTENSIONS.stream()
        .filter(e -> e.id().equalsIgnoreCase(section) && e.inspectorAvailable(id))
        .findFirst()
        .map(e -> e.inspectorPage(id, now, page));
  }

  public static void save(UUID id, CompoundTag owner) {
    for (var extension : EXTENSIONS) {
      var data = extension.save(id);
      if (!data.isEmpty()) owner.put(extension.id(), data);
    }
  }

  public static void load(UUID id, CompoundTag owner) {
    for (var extension : EXTENSIONS)
      if (owner.contains(extension.id())) extension.load(id, owner.getCompound(extension.id()));
  }

  public static void remove(UUID id) {
    for (var extension : EXTENSIONS) extension.remove(id);
  }

  private BiologyExtensions() {}
}
