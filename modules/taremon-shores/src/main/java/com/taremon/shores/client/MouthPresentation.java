package com.taremon.shores.client;

public final class MouthPresentation {
  private MouthPresentation() {}

  public static boolean baleenVisible(double jawRadians, String clip) {
    return Math.abs(jawRadians) >= .115 && !clip.equals("death");
  }
}
