package com.taremon.shores.audio.whale;

import java.util.*;

/** Bounded semantic plans. No receiver is invented when a whale is alone. */
public final class WhaleExchange {
  public record Step(UUID speaker, WhaleLanguage.Word word, int silenceAfter) {}

  public static List<Step> conversation(String context, UUID caller, UUID receiver, Random random) {
    var l = WhaleLanguage.get();
    var t = l.templates.get(context);
    if (t == null) throw new IllegalArgumentException(context);
    var r = new ArrayList<Step>();
    append(r, caller, t.start(), l, random);
    if (receiver != null) {
      append(r, receiver, t.response(), l, random);
      append(r, caller, t.continuation(), l, random);
    }
    return List.copyOf(r);
  }

  private static void append(
      List<Step> result, UUID id, List<WhaleLanguage.Word> words, WhaleLanguage l, Random random) {
    for (var word : words)
      result.add(new Step(id, word, l.interval("silencio_interlocutores", random)));
  }

  public static List<Step> song(int pattern, UUID caller) {
    var s = WhaleLanguage.get().songs.get(Math.floorMod(pattern, 3));
    var r = new ArrayList<Step>();
    for (int i = 0; i < s.words().size(); i++)
      r.add(
          new Step(
              caller,
              s.words().get(i),
              i < s.pauses().size() ? (int) Math.round(s.pauses().get(i) * 20) : 0));
    return List.copyOf(r);
  }

  public static boolean sameScope(
      UUID a, UUID b, boolean callerInside, boolean otherInside, boolean active) {
    return active && a != null && a.equals(b) && callerInside && otherInside;
  }
}
