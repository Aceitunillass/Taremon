package com.taremon.shores.ecology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.identity.Guild;

public final class EcologyMath {
  private EcologyMath() {}

  public enum Band {
    LOW,
    HEALTHY,
    HIGH,
    OVERPOPULATION
  }

  public static boolean contains(double x, double y, double z) {
    return x * x + z * z <= 900 && Math.abs(y) <= 30;
  }

  public static boolean intersects(double x, double y, double z) {
    return x * x + z * z <= 3600 && Math.abs(y) <= 60;
  }

  public static Band band(Guild g, int n) {
    int[] t =
        g == ShoreGuilds.BIVALVE
            ? new int[] {7, 16, 20}
            : g == ShoreGuilds.GASTROPOD
                ? new int[] {4, 8, 10}
                : g == ShoreGuilds.HERMIT_CRAB
                    ? new int[] {5, 9, 11}
                    : g == ShoreGuilds.ECHINODERM
                        ? new int[] {3, 7, 9}
                        : g == ShoreGuilds.SYNGNATHID ? new int[] {2, 5, 7} : new int[] {2, 4, 5};
    return n < t[0]
        ? Band.LOW
        : n < t[1] ? Band.HEALTHY : n < t[2] ? Band.HIGH : Band.OVERPOPULATION;
  }

  public static int critical(Guild g) {
    return g == ShoreGuilds.BIVALVE
        ? 25
        : g == ShoreGuilds.GASTROPOD ? 13 : g == ShoreGuilds.HERMIT_CRAB ? 15 : Integer.MAX_VALUE;
  }

  public static int clamp(int n) {
    return Math.max(0, Math.min(1000, n));
  }

  public record Settlement(int food, double reserve, double ratio, int withdrawn) {}

  public static Settlement settle(int food, double reserve, double demand) {
    double used = Math.min(Math.max(0, demand), food + reserve);
    int debit = Math.min(food, (int) Math.ceil(Math.max(0, used - reserve) - 1e-9));
    return new Settlement(
        food - debit, Math.max(0, reserve + debit - used), demand > 0 ? used / demand : 0, debit);
  }
}
