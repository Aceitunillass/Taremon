package com.taremon.shores.audio.whale;

import java.util.*;

/** Receipt-only phrase recognition. Never looks up a living speaker or creates a response. */
public final class WhaleHearing {
  private record Progress(int next, long expires) {}

  private final Map<UUID, Progress> phrases = new HashMap<>();
  private final Map<UUID, Long> familiar = new HashMap<>();

  public boolean familiar(UUID voice, long now) {
    return familiar.getOrDefault(voice, Long.MIN_VALUE) > now;
  }

  public boolean word(UUID voice, UUID phrase, int ordinal, int count, long now) {
    familiar.put(voice, now + 1200);
    var previous = phrases.get(phrase);
    boolean completePrefix =
        ordinal == 0 || previous != null && previous.next() == ordinal && previous.expires() >= now;
    if (!completePrefix) {
      phrases.remove(phrase);
      return false;
    }
    if (ordinal + 1 == count) {
      phrases.remove(phrase);
      return true;
    }
    phrases.put(phrase, new Progress(ordinal + 1, now + 1200));
    return false;
  }

  public void prune(long now) {
    phrases.values().removeIf(p -> p.expires() < now);
    familiar.values().removeIf(t -> t < now);
  }

  public void forget(UUID voice) {
    familiar.remove(voice);
  }
}
