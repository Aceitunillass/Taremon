package com.taremon.shores.audio.whale;

import java.util.*;

/** Identity derives only from already-persistent Genome17 phenotype and UUID. */
public record WhaleVoice(float pitch, float cadence, int desiredFilterHz) {
  public static WhaleVoice of(String allele, UUID id, double development) {
    if (allele == null || allele.length() != 1 || allele.charAt(0) < 'A' || allele.charAt(0) > 'Z')
      throw new IllegalArgumentException("Invalid Genome17 phenotype");
    return of(allele.charAt(0) - 'A', id, development);
  }

  public static WhaleVoice of(int phenotype, UUID id, double development) {
    var p = WhaleLanguage.get().profiles.get(Math.floorMod(phenotype, 26));
    long bits = mix(id.getMostSignificantBits() ^ id.getLeastSignificantBits());
    double shade = ((bits >>> 11) * 0x1.0p-53 - .5) * .28;
    double juvenile = 3 * (1 - Math.max(0, Math.min(1, development)));
    return new WhaleVoice(
        (float) Math.pow(2, (p.semitones() + shade + juvenile) / 12),
        (float) p.speed(),
        p.filterHz());
  }

  public static long mix(long x) {
    x = (x ^ (x >>> 30)) * 0xbf58476d1ce4e5b9L;
    x = (x ^ (x >>> 27)) * 0x94d049bb133111ebL;
    return x ^ (x >>> 31);
  }

  public record Unit(String id, double startSeconds, double durationSeconds) {}

  public List<Unit> timeline(WhaleLanguage.Word word) {
    var l = WhaleLanguage.get();
    var lex = l.words.get(word);
    var r = new ArrayList<Unit>();
    double now = 0;
    for (int i = 0; i < lex.units().size(); i++) {
      String id = lex.units().get(i);
      double duration = l.seconds.get(id) / pitch;
      r.add(new Unit(id, now, duration));
      now += duration;
      if (i < lex.pauses().size()) now += lex.pauses().get(i) / cadence;
    }
    return List.copyOf(r);
  }

  public int durationTicks(WhaleLanguage.Word word) {
    var units = timeline(word);
    var last = units.getLast();
    return (int) Math.ceil(20 * (last.startSeconds() + last.durationSeconds()));
  }
}
