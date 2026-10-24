package com.taremon.anchorlib.inspection.protocol;

import com.google.gson.*;
import com.taremon.anchorlib.ai.TargetKey;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import io.netty.buffer.Unpooled;
import java.util.*;

/** Structured bounded binary protocol. JSON is a local UI adapter, never a wire String. */
public final class InspectorProtocol {
  public static final String VERSION = "2";
  public static final int BASE_TARGET = 16 * 1024,
      BASE_HARD = 32 * 1024,
      SECTION_TARGET = 24 * 1024,
      SECTION_WARN = 48 * 1024,
      SECTION_HARD = 64 * 1024,
      EMERGENCY = 96 * 1024;
  public static final UUID NONE = new UUID(0, 0);

  public sealed interface Value
      permits NullValue, Text, NumberValue, IntValue, Flag, Fields, Items, Target, Vector {}

  public record NullValue() implements Value {}

  public record Text(String value) implements Value {
    public Text {
      value = clean(value, 1024);
    }
  }

  public record NumberValue(double value) implements Value {
    public NumberValue {
      if (!Double.isFinite(value)) value = 0;
    }
  }

  public record IntValue(long value) implements Value {}

  public record Flag(boolean value) implements Value {}

  public record Fields(Map<String, Value> values) implements Value {
    public Fields {
      values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }
  }

  public record Items(List<Value> values) implements Value {
    public Items {
      values = List.copyOf(values);
    }
  }

  public record Target(TargetKey value) implements Value {}

  public record Vector(float x, float y, float z) implements Value {
    public Vector {
      if (!Float.isFinite(x + y + z)) throw new IllegalArgumentException("vector");
    }
  }

  public record Document(
      UUID target,
      String section,
      int page,
      long revision,
      boolean hasNext,
      boolean unchanged,
      String error,
      Fields data,
      Map<String, Long> revisions) {
    public Document {
      target = target == null ? NONE : target;
      section = clean(section, 128);
      page = Math.max(0, Math.min(100000, page));
      error = clean(error, 128);
      revisions = Map.copyOf(revisions);
    }

    public boolean base() {
      return section.equals("base");
    }

    public JsonObject ui() {
      var o = json(data).getAsJsonObject();
      o.addProperty("inspectorTarget", target.toString());
      o.addProperty("section", section);
      o.addProperty("page", page);
      o.addProperty("hasNext", hasNext);
      o.addProperty("revision", revision);
      o.addProperty("unchanged", unchanged);
      if (!error.isEmpty()) o.addProperty("inspectorError", error);
      var rs = new JsonObject();
      revisions.forEach(rs::addProperty);
      o.add("sections", rs);
      return o;
    }
  }

  public record SectionRequest(UUID target, String section, long knownRevision, int page) {
    public SectionRequest {
      Objects.requireNonNull(target);
      section = clean(section, 128);
      page = Math.max(0, Math.min(100000, page));
    }
  }

  public static final StreamCodec<FriendlyByteBuf, SectionRequest> REQUEST_CODEC =
      new StreamCodec<>() {
        public SectionRequest decode(FriendlyByteBuf b) {
          return new SectionRequest(b.readUUID(), b.readUtf(128), b.readLong(), b.readVarInt());
        }

        public void encode(FriendlyByteBuf b, SectionRequest r) {
          b.writeUUID(r.target);
          b.writeUtf(r.section, 128);
          b.writeLong(r.knownRevision);
          b.writeVarInt(r.page);
        }
      };
  public static final StreamCodec<FriendlyByteBuf, Document> CODEC =
      new StreamCodec<>() {
        public Document decode(FriendlyByteBuf b) {
          if (b.readableBytes() > EMERGENCY)
            throw new IllegalArgumentException("Inspector wire budget");
          UUID id = b.readUUID();
          String section = b.readUtf(128);
          int page = b.readVarInt();
          long revision = b.readLong();
          boolean next = b.readBoolean(), unchanged = b.readBoolean();
          String error = b.readUtf(128);
          int n = count(b, 16);
          var revisions = new LinkedHashMap<String, Long>();
          for (int i = 0; i < n; i++) revisions.put(b.readUtf(128), b.readLong());
          Value data = read(b, 0, new int[] {4096});
          if (!(data instanceof Fields f)) throw new IllegalArgumentException("Inspector root");
          return new Document(id, section, page, revision, next, unchanged, error, f, revisions);
        }

        public void encode(FriendlyByteBuf b, Document d) {
          raw(b, prepare(d));
        }
      };

  public static String clean(String s, int max) {
    if (s == null) return "";
    var out = new StringBuilder(Math.min(max, s.length()));
    for (int i = 0; i < s.length() && out.length() < max; i++) {
      char c = s.charAt(i);
      if (Character.isHighSurrogate(c)) {
        if (i + 1 < s.length()
            && Character.isLowSurrogate(s.charAt(i + 1))
            && out.length() + 2 <= max) {
          out.append(c).append(s.charAt(++i));
        } else out.append('?');
      } else out.append(Character.isLowSurrogate(c) ? '?' : c);
    }
    return out.toString();
  }

  public static Fields fields(JsonObject o) {
    return (Fields) from(o, 0, new int[] {4096});
  }

  private static Value from(JsonElement e, int depth, int[] remaining) {
    if (depth > 10 || remaining[0]-- <= 0) return new Text("TRUNCATED");
    if (e == null || e.isJsonNull()) return new NullValue();
    if (e.isJsonObject()) {
      var out = new LinkedHashMap<String, Value>();
      int n = 0;
      for (var entry : e.getAsJsonObject().entrySet()) {
        if (n++ >= 128) break;
        Value value = from(entry.getValue(), depth + 1, remaining);
        String key = clean(entry.getKey(), 128);
        if (value instanceof Text text) {
          String lower = key.toLowerCase(Locale.ROOT);
          int limit =
              lower.contains("reason") || lower.contains("explanation")
                  ? 1024
                  : lower.equals("name") || lower.contains("label")
                      ? 256
                      : lower.endsWith("id")
                              || lower.contains("uuid")
                              || lower.equals("action")
                              || lower.equals("state")
                              || lower.equals("morph")
                              || lower.equals("intent")
                              || lower.equals("target")
                          ? 128
                          : 512;
          value = new Text(clean(text.value(), limit));
        }
        out.put(key, value);
      }
      return new Fields(out);
    }
    if (e.isJsonArray()) {
      var out = new ArrayList<Value>();
      for (var item : e.getAsJsonArray()) {
        if (out.size() >= 32) break;
        out.add(from(item, depth + 1, remaining));
      }
      return new Items(out);
    }
    var p = e.getAsJsonPrimitive();
    if (p.isBoolean()) return new Flag(p.getAsBoolean());
    if (p.isNumber()) {
      var n = p.getAsNumber();
      return n instanceof Integer || n instanceof Long || n instanceof Short || n instanceof Byte
          ? new IntValue(n.longValue())
          : new NumberValue(n.doubleValue());
    }
    return new Text(p.getAsString());
  }

  public static JsonElement json(Value v) {
    if (v instanceof NullValue) return JsonNull.INSTANCE;
    if (v instanceof Text t) return new JsonPrimitive(t.value);
    if (v instanceof NumberValue n) return new JsonPrimitive(n.value);
    if (v instanceof IntValue n) return new JsonPrimitive(n.value);
    if (v instanceof Flag f) return new JsonPrimitive(f.value);
    if (v instanceof Target t) return new JsonPrimitive(t.value.encoded());
    if (v instanceof Vector p) {
      var a = new JsonArray();
      a.add(p.x);
      a.add(p.y);
      a.add(p.z);
      return a;
    }
    if (v instanceof Items a) {
      var o = new JsonArray();
      a.values.forEach(x -> o.add(json(x)));
      return o;
    }
    var o = new JsonObject();
    ((Fields) v).values.forEach((k, x) -> o.add(k, json(x)));
    return o;
  }

  public static Document document(
      UUID target, String section, int page, long revision, boolean next, JsonObject data) {
    return new Document(target, section, page, revision, next, false, "", fields(data), Map.of());
  }

  public static Document error(Document d, String code) {
    return new Document(
        d.target,
        d.section,
        d.page,
        d.revision,
        false,
        false,
        code,
        new Fields(Map.of()),
        Map.of());
  }

  public static int bytes(Document d) {
    var b = new FriendlyByteBuf(Unpooled.buffer());
    try {
      raw(b, d);
      return b.readableBytes();
    } finally {
      b.release();
    }
  }

  public static Document prepare(Document d) {
    try {
      int size = bytes(d), hard = d.base() ? BASE_HARD : SECTION_HARD;
      if (size <= hard && size <= EMERGENCY) return d;
      if (d.base()) {
        var reduced = new LinkedHashMap<String, Value>();
        d.data.values.forEach((k, v) -> reduced.put(k, shorten(v)));
        var small =
            new Document(
                d.target,
                d.section,
                d.page,
                d.revision,
                d.hasNext,
                d.unchanged,
                "BASE_TRUNCATED",
                new Fields(reduced),
                d.revisions);
        if (bytes(small) <= BASE_HARD) return small;
      }
      return error(d, "SECTION_TOO_LARGE");
    } catch (RuntimeException ex) {
      return error(d, "SECTION_TOO_LARGE");
    }
  }

  private static Value shorten(Value v) {
    if (v instanceof Text t) return new Text(clean(t.value, 128));
    if (v instanceof Fields f) {
      var m = new LinkedHashMap<String, Value>();
      f.values.forEach((k, x) -> m.put(k, shorten(x)));
      return new Fields(m);
    }
    if (v instanceof Items a)
      return new Items(a.values.stream().limit(16).map(InspectorProtocol::shorten).toList());
    return v;
  }

  public static void guardedSend(Document d, java.util.function.Consumer<Document> sender) {
    Document safe = prepare(d);
    if (bytes(safe) > EMERGENCY)
      throw new IllegalStateException("Small Inspector error violated budget");
    sender.accept(safe);
  }

  private static void raw(FriendlyByteBuf b, Document d) {
    if (d.revisions.size() > 16) throw new IllegalArgumentException("section metadata");
    b.writeUUID(d.target);
    b.writeUtf(d.section, 128);
    b.writeVarInt(d.page);
    b.writeLong(d.revision);
    b.writeBoolean(d.hasNext);
    b.writeBoolean(d.unchanged);
    b.writeUtf(d.error, 128);
    b.writeVarInt(d.revisions.size());
    d.revisions.forEach(
        (k, v) -> {
          b.writeUtf(clean(k, 128), 128);
          b.writeLong(v);
        });
    write(b, d.data, 0, new int[] {4096});
  }

  private static void write(FriendlyByteBuf b, Value v, int depth, int[] left) {
    if (depth > 10 || left[0]-- <= 0) throw new IllegalArgumentException("tree budget");
    if (v instanceof NullValue) {
      b.writeByte(0);
    } else if (v instanceof Text t) {
      b.writeByte(1);
      b.writeUtf(t.value, 1024);
    } else if (v instanceof NumberValue n) {
      b.writeByte(2);
      b.writeDouble(n.value);
    } else if (v instanceof IntValue n) {
      b.writeByte(3);
      b.writeVarLong(n.value);
    } else if (v instanceof Flag f) {
      b.writeByte(4);
      b.writeBoolean(f.value);
    } else if (v instanceof Fields f) {
      if (f.values.size() > 128) throw new IllegalArgumentException("fields");
      b.writeByte(5);
      b.writeVarInt(f.values.size());
      f.values.forEach(
          (k, x) -> {
            b.writeUtf(clean(k, 128), 128);
            write(b, x, depth + 1, left);
          });
    } else if (v instanceof Items a) {
      if (a.values.size() > 32) throw new IllegalArgumentException("rows");
      b.writeByte(6);
      b.writeVarInt(a.values.size());
      a.values.forEach(x -> write(b, x, depth + 1, left));
    } else if (v instanceof Target t) {
      b.writeByte(7);
      writeTarget(b, t.value);
    } else if (v instanceof Vector p) {
      b.writeByte(8);
      b.writeFloat(p.x);
      b.writeFloat(p.y);
      b.writeFloat(p.z);
    }
  }

  private static Value read(FriendlyByteBuf b, int depth, int[] left) {
    if (depth > 10 || left[0]-- <= 0) throw new IllegalArgumentException("tree budget");
    return switch (b.readUnsignedByte()) {
      case 0 -> new NullValue();
      case 1 -> new Text(b.readUtf(1024));
      case 2 -> new NumberValue(b.readDouble());
      case 3 -> new IntValue(b.readVarLong());
      case 4 -> new Flag(b.readBoolean());
      case 5 -> {
        int n = count(b, 128);
        var m = new LinkedHashMap<String, Value>();
        for (int i = 0; i < n; i++) m.put(b.readUtf(128), read(b, depth + 1, left));
        yield new Fields(m);
      }
      case 6 -> {
        int n = count(b, 32);
        var l = new ArrayList<Value>();
        for (int i = 0; i < n; i++) l.add(read(b, depth + 1, left));
        yield new Items(l);
      }
      case 7 -> new Target(readTarget(b));
      case 8 -> new Vector(b.readFloat(), b.readFloat(), b.readFloat());
      default -> throw new IllegalArgumentException("Inspector value type");
    };
  }

  private static int count(FriendlyByteBuf b, int max) {
    int n = b.readVarInt();
    if (n < 0 || n > max) throw new IllegalArgumentException("Inspector collection length");
    return n;
  }

  public static void writeTarget(FriendlyByteBuf b, TargetKey k) {
    if (k instanceof TargetKey.EntityTarget e) {
      b.writeByte(1);
      b.writeUUID(e.id());
    } else if (k instanceof TargetKey.BlockTarget p) {
      b.writeByte(2);
      b.writeLong(p.position());
    } else if (k instanceof TargetKey.CellTarget p) {
      b.writeByte(3);
      b.writeLong(p.id());
    } else if (k instanceof TargetKey.SemanticTarget s) {
      b.writeByte(4);
      b.writeUtf(clean(s.id(), 128), 128);
    } else b.writeByte(0);
  }

  public static TargetKey readTarget(FriendlyByteBuf b) {
    return switch (b.readUnsignedByte()) {
      case 0 -> new TargetKey.NoTarget();
      case 1 -> new TargetKey.EntityTarget(b.readUUID());
      case 2 -> new TargetKey.BlockTarget(b.readLong());
      case 3 -> new TargetKey.CellTarget(b.readLong());
      case 4 -> new TargetKey.SemanticTarget(b.readUtf(128));
      default -> throw new IllegalArgumentException("target kind");
    };
  }

  private InspectorProtocol() {}
}
