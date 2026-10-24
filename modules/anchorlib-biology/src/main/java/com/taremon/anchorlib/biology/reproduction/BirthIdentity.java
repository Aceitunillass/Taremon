package com.taremon.anchorlib.biology.reproduction;

import java.util.UUID;
import java.nio.charset.StandardCharsets;

/** The domain is persisted consumer data; extraction preserves existing save identities. */
public final class BirthIdentity {
  public static UUID child(UUID brood, String domain, int index) {
    if (index < 0) throw new IllegalArgumentException("index");
    return UUID.nameUUIDFromBytes(
        (brood + ":" + domain + ":" + index).getBytes(StandardCharsets.UTF_8));
  }

  public static double share(double remaining, int count, int consumed) {
    if (!Double.isFinite(remaining) || remaining < 0 || count <= consumed || consumed < 0)
      throw new IllegalArgumentException("Invalid paid brood");
    return remaining / (count - consumed);
  }

  public static void requireNext(int expected, int actual) {
    if (expected != actual) throw new IllegalStateException("Already consumed egg");
  }

  private BirthIdentity() {}
}
