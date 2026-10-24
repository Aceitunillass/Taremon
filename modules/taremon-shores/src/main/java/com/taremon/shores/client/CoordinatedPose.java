package com.taremon.shores.client;

import com.taremon.shores.biology.*;
import com.taremon.shores.entity.*;
import java.util.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.model.GeoModel;

/** Render-clock extrapolation between ordinary entity packets, including attached props. */
public final class CoordinatedPose {
  private static final class Clock {
    float remote;
    double at, offset;
    String kind = "";
  }

  private static final Map<Entity, Clock> clocks = new WeakHashMap<>();

  public static double clock(Entity entity, SceneActor actor, float partial, double speed) {
    var data = actor.sceneVisual();
    if (data.isEmpty()) {
      clocks.remove(entity);
      return 0;
    }
    if (data.getFloat("Clock") < 0) {
      clocks.remove(entity);
      return -1;
    }
    double now = entity.tickCount + partial;
    var c = clocks.computeIfAbsent(entity, e -> new Clock());
    String kind = data.getString("Kind");
    float remote = data.getFloat("Clock");
    if (!kind.equals(c.kind)) {
      c.kind = kind;
      c.remote = remote;
      c.at = now;
      c.offset = 0;
    } else if (remote != c.remote) {
      double prediction = c.remote + (now - c.at) * speed + c.offset;
      c.remote = remote;
      c.at = now;
      c.offset = Math.max(-3, Math.min(3, prediction - remote));
    }
    return c.remote + (now - c.at) * speed + c.offset * Math.exp(-Math.max(0, now - c.at) * .35);
  }

  public static double progress(Entity entity, SceneActor actor, float partial, double speed) {
    try {
      var kind = CoordinatedScene.Kind.valueOf(actor.sceneVisual().getString("Kind"));
      return Math.max(0, Math.min(1, (clock(entity, actor, partial, speed) - 24) / kind.duration));
    } catch (IllegalArgumentException ex) {
      return 0;
    }
  }

  private static void rx(GeoModel<?> model, String name, float angle) {
    model.getBone(name).ifPresent(b -> b.setRotX(angle));
  }

  private static void rz(GeoModel<?> model, String name, float angle) {
    model.getBone(name).ifPresent(b -> b.setRotZ(angle));
  }

  public static void apply(
      GeoModel<?> model, Entity entity, SceneActor actor, float partial, double speed) {
    var data = actor.sceneVisual();
    String kind = data.getString("Kind");
    boolean leader = data.getBoolean("Leader");
    double p = progress(entity, actor, partial, speed),
        clock = clock(entity, actor, partial, speed);
    float entry = (float) SceneMotion.smooth(Math.max(0, clock) / 16),
        wave = (float) Math.sin(p * Math.PI * 6);
    if (entity instanceof ArticulatedBody c && c.babyVisual() && !kind.equals("SHELL_PLAY"))
      model
          .getBone("root")
          .ifPresent(
              b -> {
                b.setHidden(false);
                b.setChildrenHidden(false);
              });
    model
        .getBone("soft_abdomen")
        .ifPresent(
            b -> {
              b.setHidden(!kind.equals("HERMIT_EXCHANGE"));
              b.setChildrenHidden(!kind.equals("HERMIT_EXCHANGE"));
              if (kind.equals("HERMIT_EXCHANGE")) {
                b.setRotY((float) (SceneMotion.abdomen(p) * .6));
                b.setPosZ((float) (SceneMotion.abdomen(p) * 4));
              }
            });
    switch (kind) {
      case "GULL_FEED" -> {
        if (entity instanceof FlightBody gull) {
          model
              .getBone("head")
              .ifPresent(
                  b -> {
                    b.setRotX(0);
                    b.setRotY(0);
                    b.setRotZ(0);
                    b.setPosY(gull.baby() ? 3f : -6f);
                  });
          rx(model, "bill_lower", (float) (-.12 - .22 * Math.max(0, Math.sin(p * 8 * Math.PI))));
        }
      }
      case "WHALE_TOUCH" -> {
        rz(model, "pectoral_-1", entry * (leader ? -.35f : .35f));
        rz(model, "pectoral_1", entry * (leader ? .35f : -.35f));
      }
      case "WHALE_PLAY" -> {
        rz(model, "pectoral_-1", wave * .28f);
        rz(model, "pectoral_1", -wave * .28f);
        rx(model, "tail", wave * .12f);
      }
      case "WHALE_NURSE" -> {
        rx(model, "head", 0);
        rx(model, "jaw", leader ? .1f : 0);
        rz(model, "pectoral_-1", leader ? -.15f : .18f);
      }
      case "SHELL_PLAY" -> {
        rx(model, "left_claw", (float) (-.4 - .55 * Math.sin(p * Math.PI * 4)));
        rx(model, "right_claw", (float) (-.4 + .55 * Math.sin(p * Math.PI * 4)));
        if (!leader)
          model
              .getBone("root")
              .ifPresent(
                  b -> {
                    b.setPosZ(-entry * 4);
                    b.setHidden(p > .08);
                    b.setChildrenHidden(p > .08);
                  });
      }
      case "HAGFISH_FEED" -> {
        rx(model, "head", wave * .08f);
        rx(model, "mouth", wave * .06f);
        for (int i = 0; i < 4; i++) {
          final int n = i;
          model
              .getBone("segment_" + i)
              .ifPresent(b -> b.setRotY((float) Math.sin(p * Math.PI * 4 + n * .8) * .14f));
        }
      }
      case "HERMIT_CONTEST" -> {
        rx(model, "left_claw", -.55f + wave * .2f);
        rx(model, "right_claw", -.55f - wave * .2f);
      }
      case "HERMIT_EXCHANGE" -> {
        rx(model, "left_claw", -.45f * entry);
        rx(model, "right_claw", -.45f * entry);
      }
      case "MUREX_DRILL" -> {
        if (leader) rx(model, "head", (float) (.15 + .05 * Math.sin(p * Math.PI * 20)));
      }
      case "MANTIS_DEFEND" -> {
        float strike =
            (float)
                (p < .45
                    ? SceneMotion.smooth(p / .45) * 1.4
                    : (1 - SceneMotion.smooth((p - .45) / .15)) * -1.2);
        rx(model, "left_claw", strike);
        rx(model, "right_claw", strike);
      }
      default -> {}
    }
  }

  public static Vec3 shellPosition(ShellEntity shell, float partial) {
    if (!(shell.level().getEntity(shell.sceneManipulator()) instanceof ArticulatedBody c))
      return null;
    var data = c.sceneVisual();
    if (!data.getString("Kind").equals("SHELL_PLAY")) return null;
    double p = progress(c, c, partial, c.simulationSpeed());
    var start =
        new Vec3(data.getDouble("ShellX"), data.getDouble("ShellY"), data.getDouble("ShellZ"));
    var base =
        new Vec3(
            net.minecraft.util.Mth.lerp(partial, c.xOld, c.getX()),
            net.minecraft.util.Mth.lerp(partial, c.yOld, c.getY()),
            net.minecraft.util.Mth.lerp(partial, c.zOld, c.getZ()));
    return base.add(SceneMotion.shellOffset(p, start, data.getFloat("Yaw")));
  }

  private CoordinatedPose() {}
}
