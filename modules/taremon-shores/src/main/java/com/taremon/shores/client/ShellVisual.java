package com.taremon.shores.client;

/** Grown juvenile shells share the exact native geometry choice with their collision support. */
public final class ShellVisual {
  public static String kind(String kind, boolean owned, boolean baby, int step) {
    return com.taremon.shores.ecology.ShellBodyBounds.visualKind(kind, owned, baby, step);
  }

  private ShellVisual() {}
}
