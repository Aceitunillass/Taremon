package com.taremon.shores.client;

import net.minecraft.client.particle.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.SimpleParticleType;

/** Brief pressure-driven water droplets followed by gravity; vanilla batching and local lighting. */
public final class WhaleSpoutParticle extends TextureSheetParticle {
  private WhaleSpoutParticle(
      ClientLevel l,
      double x,
      double y,
      double z,
      double dx,
      double dy,
      double dz,
      SpriteSet sprites) {
    super(l, x, y, z);
    pickSprite(sprites);
    xd = dx;
    yd = dy;
    zd = dz;
    quadSize = .045f;
    lifetime = 18 + random.nextInt(8);
    gravity = .08f;
    friction = .96f;
    setColor(.68f, .85f, 1);
    alpha = .85f;
  }

  public ParticleRenderType getRenderType() {
    return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
  }

  public static final class Provider implements ParticleProvider<SimpleParticleType> {
    private final SpriteSet sprites;

    public Provider(SpriteSet s) {
      sprites = s;
    }

    public Particle createParticle(
        SimpleParticleType t,
        ClientLevel l,
        double x,
        double y,
        double z,
        double dx,
        double dy,
        double dz) {
      return new WhaleSpoutParticle(l, x, y, z, dx, dy, dz, sprites);
    }
  }
}
