package com.taremon.shores.ecology;

import java.util.Set;

/** Canonical shell identities shared by pigment and render lookups; no regex in frame paths. */
public final class ShellKinds {
  private static final Set<String> VALVES = Set.of("clam_shell", "mussel_shell", "oyster_shell");
  private static final Set<String> PATTERNED =
      Set.of("clam_shell", "mussel_shell", "oyster_shell", "razor_limpet_shell", "sea_urchin");

  public static boolean hasVariant(String kind) {
    int n = kind.length();
    return n >= 3
        && kind.charAt(n - 3) == '_'
        && kind.charAt(n - 2) == 'p'
        && kind.charAt(n - 1) >= '1'
        && kind.charAt(n - 1) <= '3';
  }

  public static String canonical(String kind) {
    if (hasVariant(kind)) kind = kind.substring(0, kind.length() - 3);
    if (kind.startsWith("matured_")) kind = kind.substring(8);
    if (kind.startsWith("baby_")) kind = kind.substring(5);
    return kind;
  }

  public static boolean valves(String kind) {
    return VALVES.contains(canonical(kind));
  }

  public static boolean patterned(String kind) {
    return PATTERNED.contains(canonical(kind));
  }

  private ShellKinds() {}
}
