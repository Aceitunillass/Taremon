package com.taremon.anchorlib.time;

import java.util.Locale;

/** Display semantics only. Source: canonical SimulationClock.now(), never wall time. */
public final class SimulationCalendar {
  public static final long TICKS_PER_DAY = 5600;

  public record Date(long day, int hour, int minute) {}

  public static Date date(long tick) {
    return date(tick, TICKS_PER_DAY);
  }

  public static Date date(long tick, long dayLength) {
    long minutes = (long) Math.floor(Math.max(0, tick) * 1440.0 / dayLength);
    return new Date(minutes / 1440 + 1, (int) (minutes / 60 % 24), (int) (minutes % 60));
  }

  public static long tick(Date d) {
    if (d.day < 1 || d.hour < 0 || d.hour > 23 || d.minute < 0 || d.minute > 59)
      throw new IllegalArgumentException("date");
    return ((d.day - 1) * 1440 + d.hour * 60 + d.minute) * TICKS_PER_DAY / 1440;
  }

  public static String format(long tick) {
    return format(tick, TICKS_PER_DAY);
  }

  public static String format(long tick, long dayLength) {
    var d = date(tick, dayLength);
    return String.format(
        Locale.ROOT,
        "Year %d · Month %d · Day %d — %02d:%02d",
        (d.day - 1) / 360 + 1,
        (d.day - 1) % 360 / 30 + 1,
        (d.day - 1) % 30 + 1,
        d.hour,
        d.minute);
  }

  public static String duration(double ticks) {
    return duration(ticks, TICKS_PER_DAY);
  }

  public static String duration(double ticks, long dayLength) {
    long m = (long) Math.floor(Math.max(0, ticks) * 1440 / dayLength);
    return m >= 1440
        ? m / 1440 + (m / 1440 == 1 ? " day " : " days ") + m / 60 % 24 + " h"
        : m >= 60 ? m / 60 + " h " + m % 60 + " min" : m + " min";
  }

  private SimulationCalendar() {}
}
