package com.taremon.shores.biology;

/** CPU counterpart of biology.vsh for tick-time light probes; no per-frame world access. */
public final class BiologyMotion {
  private BiologyMotion() {}

  private static double[] quarter(double[] p, int turn) {
    return switch (turn & 3) {
      case 1 -> new double[] {-p[2], p[1], p[0]};
      case 2 -> new double[] {-p[0], p[1], -p[2]};
      case 3 -> new double[] {p[2], p[1], -p[0]};
      default -> p;
    };
  }

  private static double[] yaw(double x, double y, double z, double angle) {
    double c = Math.cos(angle), s = Math.sin(angle);
    return new double[] {c * x - s * z, y, s * x + c * z};
  }

  public static double[] position(float x, float y, float z, BiologyVisuals.Motion m, double time) {
    double[] pivot = m.decodedPivot(x, y, z);
    double px = pivot[0], py = pivot[1], pz = pivot[2];
    double[] p = {x - px, y - py, z - pz};
    double
        phase =
            m.action() < 0
                ? m.phase() / 127.0 * Math.PI
                : (m.phaseCode() % 16) / 15.0 * Math.PI * 2 - Math.PI,
        angle = (int) (m.interaction() * 127) / 127.0 * Math.PI;
    int type = m.type(), action = m.action();
    double pace = action == 4 ? .12 : action == 5 ? 1.7 : action == 3 ? 1.2 : action == 0 ? .65 : 1;
    double move = action == 4 ? .12 : action == 3 ? .3 : 1;
    if (type >= 1 && type <= 6) {
      int face = type - 1;
      double X = p[0], Y = p[1], Z = p[2];
      switch (face) {
        case 0 -> Y = -p[1];
        case 2 -> {
          Y = -p[2];
          Z = p[1];
        }
        case 3 -> {
          Y = p[2];
          Z = p[1];
        }
        case 4 -> {
          X = p[1];
          Y = -p[0];
        }
        case 5 -> {
          X = p[1];
          Y = p[0];
        }
      }
      int region=Math.round(m.interaction()*127);
      double limitX=region==0?.5:((region-1 & 3)+1)/8.,
          limitZ=region==0?.5:(((region-1)>>2 & 3)+1)/8.;
      double h = Math.max(0, Math.min(1, Y));
      X +=
          Math.sin(time * .055 + phase)
              * .09
              * h
              * h
              * Math.max(0, Math.min(1, (limitX - Math.abs(X)) / .09));
      Z +=
          Math.cos(time * .047 + phase)
              * .065
              * h
              * h
              * Math.max(0, Math.min(1, (limitZ - Math.abs(Z)) / .065));
      p = new double[] {X, Y, Z};
      switch (face) {
        case 0 -> p[1] = -Y;
        case 2 -> {
          p[1] = Z;
          p[2] = -Y;
        }
        case 3 -> {
          p[1] = Z;
          p[2] = Y;
        }
        case 4 -> {
          p[0] = -Y;
          p[1] = X;
        }
        case 5 -> {
          p[0] = Y;
          p[1] = X;
        }
      }
    } else if (type == 7) {
      double a = time * .09 * pace + phase, c = Math.cos(a), s = Math.sin(a);
      double X = p[0] - .03125, Y = p[1] - .03125;
      p[0] = c * X - s * Y + .03125;
      p[1] = s * X + c * Y + .03125;
      p[0] += Math.sin(time * .073 * pace + phase) * .075 * move;
      p[1] +=
          Math.sin(time * .051 * pace + phase * 1.7) * .06 * move
              + (action == 1 ? Math.sin(time * .11 + phase) * .02 : 0);
      p[2] += Math.cos(time * .067 * pace + phase) * .075 * move;
    } else if (type >= 109 && type <= 120) {
      // Coral petals have their own codes: 97 is the aggregate-particle drift.
      int face = (type - 109) / 2;
      boolean healthy = (type - 109) % 2 == 0;
      double X = p[0], Y = p[1], Z = p[2];
      switch (face) {
        case 0 -> Y = -p[1];
        case 2 -> { Y = -p[2]; Z = p[1]; }
        case 3 -> { Y = p[2]; Z = p[1]; }
        case 4 -> { X = p[1]; Y = -p[0]; }
        case 5 -> { X = p[1]; Y = p[0]; }
      }
      double petalAngle = (healthy ? .25 + .65 * Math.pow(Math.sin(time * .14 + phase), 2)
          : 1.25 + .20 * Math.sin(time * .045 + phase)) * Math.signum(X);
      double c = Math.cos(petalAngle), s = Math.sin(petalAngle), rx = X * c - Y * s;
      Y = X * s + Y * c; X = rx;
      p = new double[] {X, Y, Z};
      switch (face) {
        case 0 -> p[1] = -Y;
        case 2 -> { p[1] = Z; p[2] = -Y; }
        case 3 -> { p[1] = Z; p[2] = Y; }
        case 4 -> { p[0] = -Y; p[1] = X; }
        case 5 -> { p[0] = Y; p[1] = X; }
      }
    } else if (type == 97) {
      p[0] += Math.sin(time * .073 * pace + phase) * .075 * move;
      p[1] +=
          Math.sin(time * .051 * pace + phase * 1.7) * .06 * move
              + (action == 1 ? Math.sin(time * .11 + phase) * .02 : 0);
      p[2] += Math.cos(time * .067 * pace + phase) * .075 * move;
    } else if (type == 96) {
      double a = time * .045 + phase, c = Math.cos(a), s = Math.sin(a), X = p[0], Y = p[1];
      p[0] = c * X - s * Y + Math.sin(time * .043 + phase) * .04;
      p[1] = s * X + c * Y + Math.sin(time * .051 + phase) * .04;
      p[2] += Math.cos(time * .047 + phase) * .04;
    } else if (type >= 8 && type < 88) {
      int code = type - 8, yaw = code / 20, variant = code % 4, part = code % 20 / 4;
      p = quarter(p, 4 - yaw);
      double own = phase + px * 1.73 + pz * 2.19, fast = time * (.45 + variant * .06) * pace + own;
      if (part == 1)
        p[0] += Math.sin(fast * 1.7) * .025 * (action == 4 ? .1 : 1) * Math.signum(p[0]);
      if (part == 2) {
        double a = Math.sin(fast) * .7 * (action == 4 ? .15 : 1);
        p[1] += Math.sin(a) * Math.abs(p[0]);
        p[0] *= Math.cos(a);
      }
      if (part == 3) {
        p[1] += Math.sin(fast) * .025 * (action == 4 ? .15 : 1) * Math.max(0, p[2]) * 3;
        p[2] += Math.cos(fast) * .025 * (action == 4 ? .15 : 1);
      }
      if (part == 4) p[2] += Math.sin(fast * 1.5) * .024 * (action == 3 ? 1 : move);
      p = yaw(p[0], p[1], p[2], Math.sin(time * .13 * pace + own) * .25 * move);
      p[1] +=
          Math.sin(time * .25 * pace + own) * .035 * move
              + (action == 1 ? Math.sin(time * .11 + own) * .02 : 0);
      p[2] -=
          Math.pow(.5 + .5 * Math.sin(fast), 4)
              * (action == 5 ? .08 : action == 3 ? 0 : .06)
              * move;
      p[0] += Math.sin(time * .09 * pace + own) * .025 * move;
      if (action == 3) p[1] += Math.sin(fast) * .012;
      p = quarter(p, yaw);
      if (m.interaction() != 0 && m.flow() < 0) {
        double pulse = Math.sin(time * .12 * pace + phase) * .06 * move;
        p[0] += Math.cos(angle) * pulse;
        p[2] += Math.sin(angle) * pulse;
      }
    } else if (type >= 88 && type <= 95) {
      double own = phase + px * 1.73 + pz * 2.19,
          fast = time * (.45 + (type - 88) * .02) * pace + own;
      p = yaw(p[0], p[1], p[2], Math.sin(fast * .3) * .15 * move);
      p[0] += Math.sin(fast * .2) * .015 * move;
      p[1] += Math.sin(fast * .55) * .035 * move + (action == 1 ? Math.sin(fast * .25) * .02 : 0);
      p[2] -= Math.pow(.5 + .5 * Math.sin(fast), 4) * (action == 3 ? 0 : .04) * move;
      if (action == 3) p[1] += Math.sin(fast) * .012;
      if (m.interaction() != 0 && m.flow() < 0) {
        double pulse = Math.sin(time * .12 * pace + phase) * .06 * move;
        p[0] += Math.cos(angle) * pulse;
        p[2] += Math.sin(angle) * pulse;
      }
    }
    return new double[] {px + p[0], py + p[1], pz + p[2]};
  }
}
