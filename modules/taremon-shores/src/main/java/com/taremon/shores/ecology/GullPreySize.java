package com.taremon.shores.ecology;

/** Beak-sized live prey. Scavenging is separate and can consume larger dead animals. */
public final class GullPreySize {
  public static boolean allowed(
      double predatorLength, double preyLength, double predatorMass, double preyMass) {
    return Double.isFinite(predatorLength + preyLength + predatorMass + preyMass)
        && predatorLength > 0
        && preyLength > 0
        && predatorMass > 0
        && preyMass > 0
        && preyLength <= predatorLength * .95
        && preyMass <= predatorMass * .65;
  }

  private GullPreySize() {}
}
