package com.taremon.shores.audio.whale;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Approved gameplay lexicon, not a scientific translation. No client dependencies. */
public final class WhaleLanguage {
  public enum Word {
    CONTACTO,
    AQUI,
    TE_OIGO,
    CERCA,
    LEJOS,
    VEN,
    SIGUEME,
    ESPERA,
    CALMA,
    ALERTA,
    PELIGRO,
    CRIA,
    FAMILIA,
    BUSCAR,
    ALIMENTO,
    JUNTOS,
    DESCANSO,
    VIAJE,
    CANTO,
    DESPEDIDA
  }

  public static final List<String> UNITS =
      List.of("A1", "A2", "A3", "B1", "B2", "B3", "D1", "D2", "D3", "S1", "S2", "S3");

  public record Lexeme(List<String> units, List<Double> pauses) {
    public Lexeme {
      units = List.copyOf(units);
      pauses = List.copyOf(pauses);
    }
  }

  public record Profile(double semitones, double speed, int filterHz) {}

  public record Template(
      String context, List<Word> start, List<Word> response, List<Word> continuation, int weight) {}

  public record Song(String name, List<Word> words, List<Double> pauses) {}

  private static final class Holder {
    static final WhaleLanguage VALUE = new WhaleLanguage();
  }

  public static WhaleLanguage get() {
    return Holder.VALUE;
  }

  public final Map<Word, Lexeme> words;
  public final List<Profile> profiles;
  public final Map<String, Template> templates;
  public final List<Song> songs;
  public final Map<String, Double> seconds;
  public final int maxSpeakers;
  public final double range;
  private final JsonObject times;

  private WhaleLanguage() {
    var lex = read("lexico_20_palabras.json");
    var raw = lex.getAsJsonObject("palabras");
    if (raw.size() != 20 || lex.get("limite").getAsInt() != 20)
      throw new IllegalStateException("Expected exactly 20 whale words");
    var w = new EnumMap<Word, Lexeme>(Word.class);
    for (var word : Word.values()) {
      var v = raw.getAsJsonObject(word.name());
      var units = strings(v.getAsJsonArray("unidades"));
      var pauses = numbers(v.getAsJsonArray("pausas_internas_s"));
      if (units.size() < 2
          || units.size() > 3
          || pauses.size() != units.size() - 1
          || !UNITS.containsAll(units))
        throw new IllegalStateException("Invalid whale word " + word);
      pauses.forEach(p -> bound(p, 0, 2));
      w.put(word, new Lexeme(units, pauses));
    }
    words = Collections.unmodifiableMap(w);
    var ps = read("fenotipos_vocales_A_Z.json").getAsJsonObject("alelos");
    if (ps.size() != 26) throw new IllegalStateException("Expected 26 profiles");
    var list = new ArrayList<Profile>();
    for (char c = 'A'; c <= 'Z'; c++) {
      var p = ps.getAsJsonObject("" + c);
      double pitch = p.get("transposicion_semitonos").getAsDouble(),
          speed = p.get("velocidad").getAsDouble();
      bound(pitch, -12, 12);
      bound(speed, .5, 2);
      list.add(new Profile(pitch, speed, p.get("filtro_hz").getAsInt()));
    }
    profiles = List.copyOf(list);
    var rules = read("reglas_comunicacion.json");
    var anchor = rules.getAsJsonObject("anchor");
    maxSpeakers = anchor.get("max_emisores_simultaneos").getAsInt();
    range = anchor.get("escucha_maxima_sugerida_bloques").getAsDouble();
    if (maxSpeakers != 2 || range != 105)
      throw new IllegalStateException("Invalid acoustic limits");
    times = rules.getAsJsonObject("tiempos_s");
    var ts = new LinkedHashMap<String, Template>();
    for (var e : rules.getAsJsonArray("plantillas_conversacion")) {
      var t = e.getAsJsonObject();
      String c = t.get("evento").getAsString();
      ts.put(
          c,
          new Template(
              c,
              wordList(t.getAsJsonArray("inicio")),
              wordList(t.getAsJsonArray("respuesta")),
              t.has("continuacion") ? wordList(t.getAsJsonArray("continuacion")) : List.of(),
              t.get("peso").getAsInt()));
    }
    templates = Collections.unmodifiableMap(ts);
    var ss = new ArrayList<Song>();
    for (var e : rules.getAsJsonArray("patrones_cancion")) {
      var s = e.getAsJsonObject();
      var song =
          new Song(
              s.get("nombre").getAsString(),
              wordList(s.getAsJsonArray("palabras")),
              numbers(s.getAsJsonArray("pausa_palabra_s")));
      if (song.pauses.size() != song.words.size() - 1)
        throw new IllegalStateException("Invalid song");
      ss.add(song);
    }
    if (ss.size() != 3) throw new IllegalStateException("Expected 3 songs");
    songs = List.copyOf(ss);
    var durations = read("syllables.json");
    if (durations.size() != 12) throw new IllegalStateException("Expected 12 units");
    var ds = new LinkedHashMap<String, Double>();
    for (String unit : UNITS) {
      var s = durations.getAsJsonObject(unit);
      double duration = s.get("seconds").getAsDouble();
      bound(duration, .01, 10);
      if (s.get("channels").getAsInt() != 1)
        throw new IllegalStateException("Whale syllables must be mono");
      ds.put(unit, duration);
    }
    seconds = Map.copyOf(ds);
  }

  public int interval(String name, Random random) {
    var a = times.getAsJsonArray(name);
    return (int)
        Math.round(
            20
                * (a.get(0).getAsDouble()
                    + random.nextDouble() * (a.get(1).getAsDouble() - a.get(0).getAsDouble())));
  }

  public int alarmSilence() {
    return (int) Math.round(20 * times.get("silencio_ante_alarma").getAsDouble());
  }

  public static double bound(double n, double min, double max) {
    if (!Double.isFinite(n) || n < min || n > max)
      throw new IllegalArgumentException("Invalid whale parameter");
    return n;
  }

  private static JsonObject read(String name) {
    try (var in =
        WhaleLanguage.class.getResourceAsStream("/assets/taremon_shores/whale_language/" + name)) {
      if (in == null) throw new IOException(name);
      return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
          .getAsJsonObject();
    } catch (IOException ex) {
      throw new IllegalStateException("Missing whale language " + name, ex);
    }
  }

  private static List<String> strings(JsonArray a) {
    var r = new ArrayList<String>();
    for (var v : a) r.add(v.getAsString());
    return List.copyOf(r);
  }

  private static List<Word> wordList(JsonArray a) {
    return strings(a).stream().map(Word::valueOf).toList();
  }

  private static List<Double> numbers(JsonArray a) {
    var r = new ArrayList<Double>();
    for (var v : a) r.add(v.getAsDouble());
    return List.copyOf(r);
  }
}
