package com.taremon.shores.inspection;

import com.taremon.anchorlib.environment.FlowVector;

/** Human-facing summary relative to the animal's facing; simulation telemetry stays out of player fields. */
public final class FlowPresentation {
  private FlowPresentation() {}

  public static String summary(FlowVector flow, float yaw) {
    if (flow == null || flow.strength() < 1e-6) return "None";
    double angle = Math.toRadians(yaw),
        right = -flow.x() * Math.cos(angle) - flow.z() * Math.sin(angle),
        forward = -flow.x() * Math.sin(angle) + flow.z() * Math.cos(angle);
    String direction =
        Math.abs(flow.y()) >= Math.max(Math.abs(right), Math.abs(forward))
            ? (flow.y() > 0 ? "Up" : "Down")
            : Math.abs(right) > Math.abs(forward)
                ? (right > 0 ? "Right" : "Left")
                : (forward > 0 ? "Forward" : "Backward");
    String strength = flow.strength() < .03 ? "Low" : flow.strength() < .12 ? "Medium" : "High";
    return direction + " · " + strength;
  }
}
