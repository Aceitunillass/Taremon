package com.taremon.anchorlib.environmentmodule.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleTypes;
import com.taremon.anchorlib.environmentmodule.sky.*;
import java.util.*;

/** Visual budgets are fixed per Anchor; marine snow has no stock or gameplay object. */
public final class ClimateParticles {
  private static final class Budget {
    final Particle[] wind = new Particle[16], snow = new Particle[24];
    long sounded = Long.MIN_VALUE;
  }

  private static final Map<Long, Budget> budgets = new HashMap<>();

  public static void clear() {
    for (var b : budgets.values()) remove(b);
    budgets.clear();
  }

  private static void remove(Budget b) {
    for (var p : b.wind) if (p != null) p.remove();
    for (var p : b.snow) if (p != null) p.remove();
  }

  public static void tick() {
    var mc = Minecraft.getInstance();
    if (mc.level == null || mc.player == null) {
      clear();
      return;
    }
    budgets.keySet().removeIf(k -> LocalSkyController.environment(k) == null);
    long tick = mc.level.getGameTime();
    for (var p : LocalSkyController.profiles()) {
      var e = LocalSkyController.environment(p.sunPosition());
      if (e == null
          || mc.player
                  .position()
                  .distanceToSqr(
                      new net.minecraft.world.phys.Vec3(p.centerX(), mc.player.getY(), p.centerZ()))
              > 48 * 48) continue;
      var budget = budgets.computeIfAbsent(p.sunPosition(), k -> new Budget());
      double time = e.time() + LocalSkyController.elapsed(0) * e.speed();
      {
        var strike = e.strike(LocalSkyController.elapsed(0));
        if (strike.visible() && strike.sequence() != budget.sounded) {
          budget.sounded = strike.sequence();
          mc.level.playLocalSound(
              p.centerX(),
              mc.player.getY() + 8,
              p.centerZ(),
              net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER,
              net.minecraft.sounds.SoundSource.WEATHER,
              .5f,
              1.2f,
              false);
        }
      }
      if (e.speed() == 0 || tick % 4 != 0) continue;
      long seed = LocalLightning.mix(p.sunPosition() ^ tick);
      double x = mc.player.getX() + ((seed & 255) / 255. - .5) * 12,
          z = mc.player.getZ() + ((seed >>> 8 & 255) / 255. - .5) * 12,
          y = mc.player.getY() + 2 + (seed >>> 16 & 255) / 255. * 4;
      var climate = LocalSkyController.climate(p.sunPosition());
      if (climate == null || !climate.contains(p, x, y, z)) continue;
      boolean water =
          mc.level
              .getFluidState(net.minecraft.core.BlockPos.containing(x, y, z))
              .is(net.minecraft.tags.FluidTags.WATER);
      if (!water
          && e.fade(LocalSkyController.elapsed(0)) > .01
          && Math.hypot(e.windX(), e.windZ()) > .2)
        for (int i = 0; i < 16; i++)
          if (budget.wind[i] == null || !budget.wind[i].isAlive()) {
            var particle =
                mc.particleEngine.createParticle(
                    ParticleTypes.CLOUD, x, y, z, e.windX() * .03, 0, e.windZ() * .03);
            if (particle != null) {
              particle.setLifetime(20);
              budget.wind[i] = particle;
            }
            break;
          }
      if (water && e.marineSnow() > .01)
        for (int i = 0; i < 24; i++)
          if (budget.snow[i] == null || !budget.snow[i].isAlive()) {
            var particle =
                mc.particleEngine.createParticle(
                    ParticleTypes.WHITE_ASH, x, y, z, e.windX() * .005, -.025, e.windZ() * .005);
            if (particle != null) {
              particle.setLifetime(40);
              particle.setColor(.85f, .9f, .95f);
              budget.snow[i] = particle;
            }
            break;
          }
    }
  }

  private ClimateParticles() {}
}
