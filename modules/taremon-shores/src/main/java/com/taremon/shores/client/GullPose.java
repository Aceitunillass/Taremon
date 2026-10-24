package com.taremon.shores.client;

import java.util.*;

/** Computed poses on the approved cold-chicken bones. Time is integrated simulation ticks. */
public final class GullPose {
  public static final class Part {
    private float x, y, z, offsetY;
    private boolean hidden;

    public float x() {
      return x;
    }

    public float y() {
      return y;
    }

    public float z() {
      return z;
    }

    public float offsetY() {
      return offsetY;
    }

    public boolean hidden() {
      return hidden;
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof Part p
          && x == p.x
          && y == p.y
          && z == p.z
          && offsetY == p.offsetY
          && hidden == p.hidden;
    }

    @Override
    public int hashCode() {
      return Objects.hash(x, y, z, offsetY, hidden);
    }

    void set(float x, float y, float z, float yOffset) {
      this.x = x;
      this.y = y;
      this.z = z;
      offsetY = yOffset;
      hidden = false;
    }
  }

  public static final class Buffer {
    public final Map<String, Part> parts = new LinkedHashMap<>();

    public Buffer() {
      for (String n :
          List.of("root", "head", "bill_lower", "left_wing", "right_wing", "left_leg", "right_leg"))
        parts.put(n, new Part());
    }
  }

  public static Map<String, Part> at(String action, double time, boolean moving, boolean baby) {
    return sample(new Buffer(), action, time, time, moving, baby, 0);
  }

  private static float ease(double v) {
    v = Math.max(0, Math.min(1, v));
    return (float) (v * v * (3 - 2 * v));
  }

  public static Map<String, Part> sample(
      Buffer b,
      String action,
      double age,
      double global,
      boolean moving,
      boolean baby,
      float interestYaw) {
    float left = 0,
        right = 0,
        hx = 0,
        hy = 0,
        hz = 0,
        bill = 0,
        bodyY = 0,
        leftLeg = 0,
        rightLeg = 0;
    double s = Math.sin(age * .35);
    float entry = ease(age / 8);
    boolean air = false;
    switch (action) {
      case "TAKEOFF", "FLIGHT", "CARRY", "CLIMB_DROP", "RETURN_NEST", "ESCAPE_WATER" -> {
        air = true;
        left = right = (float) (90 + Math.sin(global * .42) * 35);
      }
      case "DESCEND", "LANDING" -> {
        air = true;
        left = right = (float) (58 + Math.sin(global * .35) * 10);
        hx = 10;
      }
      case "DROP" -> {
        air = true;
        left = right = 85;
        hx = 35;
        bill = 25;
      }
      case "DRINK" -> {
        double phase = age % 48;
        hx =
            phase < 26
                ? (float) (65 + 10 * Math.sin(phase * .25))
                : (float) (-22 * Math.sin((phase - 26) / 22 * Math.PI));
        bill = phase < 26 ? 14 : 6;
        bodyY = -.3f;
        left = right = 5;
      }
      case "EAT" -> {
        hx = (float) (28 + 20 * Math.sin(age * .45));
        bill = (float) (12 + 14 * Math.max(0, s));
      }
      // Delivery is already paid at age zero: visible contact first, swallowing, then recovery.
      case "FEED_CHICK" -> {
        float contact = 1 - ease((age - 12) / 30);
        hx = 48 * contact;
        bill = 24 * contact;
        left = right = 16 * contact;
      }
      case "CHICK_RECEIVE" -> {
        float contact = 1 - ease((age - 12) / 28);
        hx = -32 * contact;
        bill = (float) (30 * contact * (.7 + .3 * Math.cos(age * .65)));
        left = right = 24 * contact;
      }
      case "GRAB" -> {
        hx = 32;
        bill = 24;
      }
      case "PREEN" -> {
        // Chicks do not use the adult axillary reach. Their existing idle pose stays intact.
        if (!baby) {
          double phase = Math.max(0, Math.min(100, age));
          boolean first = phase < 50;
          double t = first ? phase : phase - 50;
          float side = first ? 1 : -1;
          float wing = ease(t / 10) * (1 - ease((t - 38) / 10));
          float reach = ease((t - 7) / 9) * (1 - ease((t - 33) / 11));
          double stroke =
              t >= 15 && t < 33
                  ? Math.sin((t - 15) * Math.PI / 5) * ease((t - 15) / 2) * (1 - ease((t - 30) / 3))
                  : 0;
          if (first) left = 150 * wing;
          else right = 150 * wing;
          // GeckoLib bakes model X with reversed sign: left_wing is at world-local X < 0.
          hx = (float) (14 * reach + 2 * stroke * reach);
          hy = (float) (side * (136 + 2.5 * stroke) * reach);
          bill = (float) ((5 + 7 * Math.max(0, stroke)) * reach);
        }
      }
      case "SOCIAL" -> {
        hy = (float) Math.sin(age * .18) * 30;
        hx = (float) Math.sin(age * .35) * 15;
        hz = (float) Math.sin(age * .18) * 10;
        left = (float) (10 + 18 * Math.max(0, s));
        right = (float) (10 + 18 * Math.max(0, -s));
        bill = (float) (8 + 12 * Math.max(0, s));
      }
      case "FORAGE_SCAN", "INSPECT", "SENSORY_ORIENT" -> {
        double phase = age % 50;
        float turn = phase < 15 ? ease(phase / 15) : phase < 30 ? 1 : 1 - ease((phase - 30) / 20);
        hy = turn * (interestYaw == 0 ? 34 : Math.max(-55, Math.min(55, interestYaw)));
        hz = 15 * turn;
        hx = 10 * turn;
      }
      case "COURT" -> {
        double phase = age % 60;
        float display = phase < 40 ? (float) (.65 + .35 * Math.sin(phase * Math.PI / 8)) : .25f;
        left = 52 * display;
        right = 44 * display;
        hx = (float) (22 * Math.sin(age * .32));
        hz = (float) (12 * Math.sin(age * .16));
        bill = 20 * display;
      }
      case "COURT_OBSERVE" -> {
        hy = 24 * entry;
        hz = 16 * entry;
        hx = (float) (8 * Math.sin(age * .22));
        left = right = 12;
      }
      case "COURT_ACCEPT" -> {
        float response = 1 - ease((age - 10) / 8);
        hx = age >= 18 ? 0 : (float) (-24 * Math.sin(age / 18 * Math.PI * 2));
        left = right = 34 * entry * response;
        bill = 14 * entry * response;
      }
      case "COURT_REJECT" -> {
        float response = 1 - ease((age - 8) / 10);
        hy = (float) (-44 * Math.cos(age * .55)) * response;
        hz = -12 * response;
        hx = -16 * response;
        left = right = 18 * response;
      }
      case "STARTLE" -> {
        float impulse = age < 1 ? ease(age) : age < 4 ? 1 : 1 - ease((age - 4) / 5);
        hx = -32 * impulse;
        hz = 10 * impulse;
        left = right = 55 * impulse;
      }
      case "CHICK_ALARM" -> {
        hx = -18;
        hy = (float) Math.sin(age * .5) * 28;
        left = right = 48;
      }
      case "CHICK_BEG" -> {
        double phase = age % 60;
        float pulse = phase < 40 ? (float) Math.max(0, Math.sin(phase * Math.PI / 7)) : 0;
        left = 18 + 38 * pulse;
        right = 18 + 32 * pulse;
        hx = -14 - 20 * pulse;
        hz = 10 * pulse;
        bill = 24 + 14 * pulse;
      }
      case "INCUBATE" -> {
        bodyY = -1.5f;
        hx = 8;
      }
      case "FLOAT_REST" -> {
        hx = (float) (35 + 12 * Math.sin(global * .035));
        hy = (float) (18 * Math.sin(global * .022));
        hz = 8;
        leftLeg = rightLeg = 1.7f;
        bodyY = -.5f;
      }
      case "REST", "CHICK_REST" -> {
        hx = 32 * entry;
        hy = 70 * entry;
        bodyY = entry * (-1.0f + (float) Math.sin(global * .08) * .06f);
      }
      case "DEATH" -> {
        hx = 18 * ease(age / 10);
        left = right = 12 * ease(age / 10);
      }
      case "GUARD_NEST" -> {
        hx = 5;
      }
      default -> {}
    }
    if (air) leftLeg = rightLeg = 1.1f;
    else if (moving) {
      leftLeg = (float) Math.sin(global * .6) * .35f;
      rightLeg = -leftLeg;
    }
    float r = (float) (Math.PI / 180);
    b.parts.get("root").set(0, 0, 0, bodyY);
    b.parts.get("head").set(-hx * r, hy * r, hz * r, 0);
    b.parts.get("bill_lower").set(-bill * r, 0, 0, 0);
    b.parts.get("left_wing").set(0, 0, -left * r, 0);
    b.parts.get("right_wing").set(0, 0, right * r, 0);
    b.parts.get("left_leg").set(leftLeg, 0, 0, 0);
    b.parts.get("right_leg").set(rightLeg, 0, 0, 0);
    return b.parts;
  }
}
