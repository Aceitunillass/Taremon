package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.taremon.anchorlib.environmentmodule.sky.*;
import com.taremon.anchorlib.environment.MarineCellGrid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import java.util.*;
import org.joml.Matrix4f;

/** Cached cloud geometry, cached precipitation columns, bounded visual lightning. */
public final class LocalWeatherRenderer {
  private static final int COLUMN_COUNT = 1024;

  private static final class Cache {
    final CloudMeshPlan plan;
    final List<CloudMeshPlan.Cloud> clouds;
    final CloudGpuMesh gpu = new CloudGpuMesh();
    final double[] x = new double[COLUMN_COUNT],
        z = new double[COLUMN_COUNT],
        surface = new double[COLUMN_COUNT];
    final boolean[] loaded = new boolean[COLUMN_COUNT];
    int cursor;
    VertexBuffer mesh;
    final com.taremon.anchorlib.environment.AnchorGeometry geometry;

    Cache(long seed, com.taremon.anchorlib.environment.AnchorGeometry geometry) {
      this.geometry = geometry;
      var r = new Random(seed);
      plan = new CloudMeshPlan(r, geometry);
      clouds = plan.clouds;
      for (int i = 0; i < COLUMN_COUNT; i++) {
        x[i] = (r.nextDouble() - .5) * (geometry.sideBlocks() - 3);
        z[i] = (r.nextDouble() - .5) * (geometry.sideBlocks() - 3);
      }
    }

    void close() {
      if (mesh != null) {
        var retired = mesh;
        mesh = null;
        RenderResources.release(retired::close);
      }
      gpu.close();
      plan.close();
    }
  }

  private static final Map<Long, Cache> caches = new HashMap<>();
  private static final RenderType LAYER =
      RenderType.create(
          "anchor_local_weather",
          DefaultVertexFormat.POSITION_COLOR,
          VertexFormat.Mode.QUADS,
          32768,
          false,
          true,
          RenderType.CompositeState.builder()
              .setShaderState(
                  new RenderStateShard.ShaderStateShard(GameRenderer::getPositionColorShader))
              .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
              .setCullState(RenderStateShard.NO_CULL)
              .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
              .setOutputState(RenderStateShard.WEATHER_TARGET)
              .setWriteMaskState(RenderStateShard.COLOR_WRITE)
              .createCompositeState(false));

  private static RenderType precipitation(String name) {
    return RenderType.create(
        "anchor_" + name,
        DefaultVertexFormat.PARTICLE,
        VertexFormat.Mode.QUADS,
        32768,
        false,
        true,
        RenderType.CompositeState.builder()
            .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getParticleShader))
            .setTextureState(
                new RenderStateShard.TextureStateShard(
                    net.minecraft.resources.ResourceLocation.withDefaultNamespace(
                        "textures/environment/" + name + ".png"),
                    false,
                    false))
            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setCullState(RenderStateShard.NO_CULL)
            .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
            .setOutputState(RenderStateShard.WEATHER_TARGET)
            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .createCompositeState(false));
  }

  private static final RenderType RAIN = precipitation("rain"), SNOW = precipitation("snow");

  public static void clear() {
    // Serialize logical resets independently from GPU retirement during rendering.
    RenderResources.reset(LocalWeatherRenderer::clearNow);
  }

  private static void clearNow() {
    for (var c : caches.values()) c.close();
    caches.clear();
  }

  public static void tick() {
    var mc = Minecraft.getInstance();
    if (mc.level == null || mc.player == null) {
      clear();
      return;
    }
    caches
        .entrySet()
        .removeIf(
            entry -> {
              if (LocalSkyController.environment(entry.getKey()) != null) return false;
              entry.getValue().close();
              return true;
            });
    for (var p : LocalSkyController.profiles()) {
      var climate = LocalSkyController.climate(p.sunPosition());
      if (climate == null
          || Math.hypot(p.centerX() - mc.player.getX(), p.centerZ() - mc.player.getZ())
              > Math.max(96, p.geometry().sideBlocks() * 1.2)) continue;
      var c = caches.get(p.sunPosition());
      if (c == null || !c.geometry.equals(p.geometry())) {
        if (c != null) c.close();
        c = new Cache(p.sunPosition(), p.geometry());
        caches.put(p.sunPosition(), c);
      }
      for (int n = 0, probes = c.cursor == 0 ? COLUMN_COUNT : 32; n < probes; n++) {
        int i = c.cursor++ % COLUMN_COUNT;
        int x = (int) Math.floor(p.centerX() + c.x[i]), z = (int) Math.floor(p.centerZ() + c.z[i]);
        var chunk =
            mc.level.getChunkSource().getChunkNow(Math.floorDiv(x, 16), Math.floorDiv(z, 16));
        c.loaded[i] = chunk != null;
        if (chunk != null) {
          c.surface[i] = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1;
          if (n < 2
              && climate.speed() > 0
              && climate.rain(LocalSkyController.elapsed(0)) > .01
              && climate.contains(p, x + .5, c.surface[i], z + .5)
              && mc.player
                      .position()
                      .distanceToSqr(
                          new net.minecraft.world.phys.Vec3(x + .5, c.surface[i], z + .5))
                  < 24 * 24)
            mc.level.addParticle(
                net.minecraft.core.particles.ParticleTypes.RAIN,
                x + .5,
                c.surface[i] + .01,
                z + .5,
                0,
                0,
                0);
        }
      }
    }
  }

  private static void build(
      LocalSkyProfile p,
      LocalClimateView climate,
      Cache cache,
      double time,
      double cloudiness,
      net.minecraft.world.phys.Vec3 eye) {
    var pose = new PoseStack();
    var b =
        Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    int i = 0;
    for (var cloud : cache.clouds) {
      double density = SolarClimate.smooth((cloudiness * cache.clouds.size() - i++) / 4),
          gather = CloudMotion.canopy(cloudiness) * .25;
      var motion =
          CloudMotion.position(
              cloud.mode(),
              cloud.x(),
              cloud.z(),
              cloud.drift(),
              cloud.offset(),
              time,
              p.geometry().sideBlocks() / 2.);
      double x = motion.x() * (1 - gather),
          z = motion.z() * (1 - gather),
          y = climate.anchorY() + p.geometry().sideBlocks() / 2. - 6 + cloud.offset() * 3;
      float alpha =
          (float)
              ((.18 + .55 * cloudiness)
                  * density
                  * motion.fade()
                  * SolarClimate.smooth(
                      (p.geometry().sideBlocks() / 2.
                              - (p.geometry().shape()
                                      == com.taremon.anchorlib.environment.AnchorShape.CUBE
                                  ? Math.max(
                                      Math.abs(x + cloud.width() * .5),
                                      Math.abs(z + cloud.depth() * .5))
                                  : Math.hypot(x + cloud.width() * .5, z + cloud.depth() * .5)))
                          / 5));
      if (alpha <= .001) continue;
      for (int dx = 0; dx < cloud.width(); dx++)
        for (int dz = 0; dz < cloud.depth(); dz++) {
          if (dx == cloud.width() - 1 && dz == cloud.depth() - 1) continue;
          double X = x + dx,
              Z = z + dz,
              h = CloudGeometry.height(dx, dz, cloud.width(), cloud.depth(), i);
          if (climate.contains(p, p.centerX() + X, y, p.centerZ() + Z)
              && climate.contains(p, p.centerX() + X + 1, y + h, p.centerZ() + Z + 1))
            cloudColumn(
                pose,
                b,
                X,
                y - climate.anchorY(),
                Z,
                h,
                CloudGeometry.height(dx - 1, dz, cloud.width(), cloud.depth(), i),
                CloudGeometry.height(dx + 1, dz, cloud.width(), cloud.depth(), i),
                CloudGeometry.height(dx, dz - 1, cloud.width(), cloud.depth(), i),
                CloudGeometry.height(dx, dz + 1, cloud.width(), cloud.depth(), i),
                alpha);
        }
    }
    double cover = CloudMotion.canopy(cloudiness);
    if (cover > .001) {
      var g = p.geometry();
      double Y = g.sideBlocks() / 2. - 2.5;
      for (var row : CloudCanopy.strips(g))
        quad(
            pose,
            b,
            row.x(),
            Y,
            row.z(),
            row.maxX(),
            Y,
            row.z(),
            row.maxX(),
            Y,
            row.maxZ(),
            row.x(),
            Y,
            row.maxZ(),
            .70f,
            .73f,
            .78f,
            (float) (.97 * cover));
    }

    var data = b.build();
    if (data == null) {
      if (cache.mesh != null) {
        cache.mesh.close();
        cache.mesh = null;
      }
      return;
    }
    if (cache.mesh == null) cache.mesh = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
    try (var indices = new ByteBufferBuilder(65536)) {
      data.sortQuads(
          indices,
          VertexSorting.byDistance(
              (float) (eye.x - p.centerX()),
              (float) (eye.y - climate.anchorY()),
              (float) (eye.z - p.centerZ())));
      cache.mesh.bind();
      cache.mesh.upload(data);
      VertexBuffer.unbind();
    }
  }

  public static void render(RenderLevelStageEvent event) {
    var mc = Minecraft.getInstance();
    if (mc.level == null || mc.player == null || !AtmosphereVisibility.visible(event.getCamera()))
      return;
    var eye = event.getCamera().getPosition();
    var pose = new PoseStack();
    double elapsed =
        LocalSkyController.elapsed(event.getPartialTick().getGameTimeDeltaPartialTick(false));
    var buffers = mc.renderBuffers().bufferSource();
    var qr = new org.joml.Vector3f(1, 0, 0).rotate(event.getCamera().rotation());
    var qu = new org.joml.Vector3f(0, 1, 0).rotate(event.getCamera().rotation());
    var right = new net.minecraft.world.phys.Vec3(qr.x, qr.y, qr.z);
    var up = new net.minecraft.world.phys.Vec3(qu.x, qu.y, qu.z);
    pose.pushPose();
    pose.translate(-eye.x, -eye.y, -eye.z);
    for (var p : LocalSkyController.profiles()) {
      var c = LocalSkyController.climate(p.sunPosition());
      var cache = caches.get(p.sunPosition());
      if (c == null
          || cache == null
          || Math.hypot(p.centerX() - eye.x, p.centerZ() - eye.z) > 96
          || !event
              .getFrustum()
              .isVisible(
                  new net.minecraft.world.phys.AABB(
                      p.centerX() - p.geometry().sideBlocks() / 2.,
                      c.anchorY() + p.geometry().minBlock(),
                      p.centerZ() - p.geometry().sideBlocks() / 2.,
                      p.centerX() + p.geometry().sideBlocks() / 2.,
                      c.anchorY() + p.geometry().maxBlockExclusive(),
                      p.centerZ() + p.geometry().sideBlocks() / 2.))) continue;
      var e = LocalSkyController.environment(p.sunPosition());
      double time = c.time(elapsed),
          day = .3 + .7 * c.daylight(elapsed),
          storm = e != null && e.weather() == 3 ? .62 : 1;
      if (EnvironmentShaders.clouds != null) {
        cache.plan.frame(
            p,
            c,
            time,
            CloudMotion.coverage(c.cloudiness(), c.rain(elapsed)),
            eye.x,
            eye.y,
            eye.z,
            (x, y, z, X, Y, Z) ->
                event
                    .getFrustum()
                    .isVisible(
                        new net.minecraft.world.phys.AABB(
                            x - 1e-4, y - 1e-4, z - 1e-4, X + 1e-4, Y + 1e-4, Z + 1e-4)));
      } else build(p, c, cache, time, CloudMotion.coverage(c.cloudiness(), c.rain(elapsed)), eye);
      if (EnvironmentShaders.clouds != null ? cache.plan.count > 0 : cache.mesh != null) {
        LAYER.setupRenderState();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var tint =
            LocalSkyController.frame(event.getPartialTick().getGameTimeDeltaPartialTick(false))
                .clouds(new net.minecraft.world.phys.Vec3(1, 1, 1));
        RenderSystem.setShaderColor(
            (float) (day * storm * tint.x),
            (float) (day * storm * tint.y),
            (float) (day * storm * tint.z),
            1);
        if (EnvironmentShaders.clouds != null) {
          RenderSystem.setShader(() -> EnvironmentShaders.clouds);
          cache.gpu.draw(
              cache.plan,
              WorldRenderTransform.anchored(
                  event.getModelViewMatrix(),
                  p.centerX(),
                  c.anchorY(),
                  p.centerZ(),
                  eye.x,
                  eye.y,
                  eye.z),
              event.getProjectionMatrix(),
              EnvironmentShaders.clouds,
              mc.getWindow());
        } else {
          cache.mesh.bind();
          cache.mesh.drawWithShader(
              WorldRenderTransform.anchored(
                  event.getModelViewMatrix(),
                  p.centerX(),
                  c.anchorY(),
                  p.centerZ(),
                  eye.x,
                  eye.y,
                  eye.z),
              event.getProjectionMatrix(),
              GameRenderer.getPositionColorShader());
          VertexBuffer.unbind();
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        LAYER.clearRenderState();
      }
      double rain = c.rain(elapsed), snow = e == null ? 0 : e.snow();
      if (rain > .001)
        for (int n = 0; n < COLUMN_COUNT; n++) {
          if (!cache.loaded[n]) continue;
          double X = p.centerX() + cache.x[n],
              Z = p.centerZ() + cache.z[n],
              low = Math.max(c.anchorY() + p.geometry().minBlock(), cache.surface[n]),
              top = c.anchorY() + p.geometry().sideBlocks() / 2. - 6;
          if (low >= top || Math.hypot(X - eye.x, Z - eye.z) > 32) continue;
          boolean flake = n / (double) COLUMN_COUNT < snow;
          if (!c.contains(p, X, (low + top) * .5, Z)) continue;
          int light =
              LevelRenderer.getLightColor(
                  mc.level, net.minecraft.core.BlockPos.containing(X, Math.max(low, eye.y), Z));
          precipitationParticles(
              pose,
              buffers.getBuffer(flake ? SNOW : RAIN),
              X,
              Z,
              low,
              top,
              (float) rain,
              flake,
              time,
              n,
              light,
              right,
              up,
              e == null ? 0 : e.windX(),
              e == null ? 0 : e.windZ(),
              v -> c.contains(p, v.x, v.y, v.z));
        }

      if (e != null) {
        var strike = e.strike(elapsed);
        if (strike.visible()) lightning(pose, buffers, p, c, strike);
      }
    }
    pose.popPose();
    buffers.endBatch(LAYER);
    buffers.endBatch(RAIN);
    buffers.endBatch(SNOW);
    RenderStateShard.WEATHER_TARGET.setupRenderState();
  }

  /** Crops one vanilla streak/flake, never compresses or repeats the complete weather sheet. */
  static void precipitationParticles(
      PoseStack pose,
      VertexConsumer out,
      double x,
      double z,
      double low,
      double top,
      float intensity,
      boolean snow,
      double time,
      int sample,
      int light,
      net.minecraft.world.phys.Vec3 right,
      net.minecraft.world.phys.Vec3 cameraUp,
      double windX,
      double windZ,
      java.util.function.Predicate<net.minecraft.world.phys.Vec3> permitted) {
    float u0 = snow ? 22 / 64f : 2 / 64f,
        u1 = snow ? 27 / 64f : 5 / 64f,
        v0 = snow ? 18 / 256f : 0,
        v1 = snow ? 23 / 256f : 24 / 256f;
    var vertical =
        snow
            ? cameraUp
            : new net.minecraft.world.phys.Vec3(-windX * .12, 1, -windZ * .12).normalize();
    for (int slot = 0; slot < 4; slot++) {
      var drop =
          PrecipitationMotion.at(x, z, low, top, snow, time, sample * 4L + slot, windX, windZ);
      var center = new net.minecraft.world.phys.Vec3(drop.x(), drop.y(), drop.z());
      if (drop.opacity() <= .01 || !permitted.test(center)) continue;
      var side = right.scale(drop.width() * .5);
      var height = vertical.scale(drop.height() * .5);
      float alpha = intensity * (snow ? .85f : .75f) * drop.opacity();
      for (int i = 0; i < 4; i++) {
        boolean plus = i == 1 || i == 2, lower = i < 2;
        // Same Vec3.add/subtract operation order and double-to-float boundary, without temporary
        // corners.
        double X = center.x + (plus ? side.x : -side.x),
            Y = center.y + (plus ? side.y : -side.y),
            Z = center.z + (plus ? side.z : -side.z);
        X += lower ? -height.x : height.x;
        Y += lower ? -height.y : height.y;
        Z += lower ? -height.z : height.z;
        out.addVertex(pose.last(), (float) X, (float) Y, (float) Z)
            .setColor(1f, 1f, 1f, alpha)
            .setUv(plus ? u1 : u0, lower ? v1 : v0)
            .setLight(light);
      }
    }
  }

  static void lightning(
      PoseStack p,
      MultiBufferSource buffers,
      LocalSkyProfile profile,
      LocalClimateView climate,
      LocalLightning.Strike strike) {
    /* Precipitation switches the shared render buffer and closes old consumers. Acquire at emission. */
    var v = buffers.getBuffer(LAYER);
    long s = strike.seed();
    double x = profile.centerX() + ((s & 255) / 255. - .5) * 36,
        z = profile.centerZ() + ((s >>> 8 & 255) / 255. - .5) * 36,
        y = climate.anchorY() + 24,
        width = .08;
    float alpha = (float) strike.flash();
    for (int part = 0; part < 4; part++) {
      double nx = x + Math.sin(s + part) * .7,
          ny = y - strike.length() / 4,
          nz = z + Math.cos(s - part) * .7;
      bolt(p, v, x, y, z, nx, ny, nz, width, alpha);
      if (part < strike.branches()) {
        double bx = nx + 1.3, by = ny - 1.7;
        bolt(p, v, nx, ny, nz, bx, by, nz, width * .7, alpha * .85f);
      }
      x = nx;
      y = ny;
      z = nz;
    }
  }

  private static void bolt(
      PoseStack p,
      VertexConsumer v,
      double x,
      double y,
      double z,
      double X,
      double Y,
      double Z,
      double width,
      float alpha) {
    quad(
        p, v, x - width, y, z, x + width, y, z, X + width, Y, Z, X - width, Y, Z, .92f, .96f, 1,
        alpha);
    quad(
        p, v, x, y, z - width, x, y, z + width, X, Y, Z + width, X, Y, Z - width, .92f, .96f, 1,
        alpha);
  }

  private static void vertex(
      PoseStack p,
      VertexConsumer v,
      double x,
      double y,
      double z,
      float r,
      float g,
      float b,
      float a) {
    v.addVertex(p.last(), (float) x, (float) y, (float) z).setColor(r, g, b, a);
  }

  static void quad(
      PoseStack p,
      VertexConsumer v,
      double x,
      double y,
      double z,
      double X,
      double Y,
      double Z,
      double u,
      double w,
      double t,
      double U,
      double W,
      double T,
      float r,
      float g,
      float b,
      float a) {
    vertex(p, v, x, y, z, r, g, b, a);
    vertex(p, v, X, Y, Z, r, g, b, a);
    vertex(p, v, u, w, t, r, g, b, a);
    vertex(p, v, U, W, T, r, g, b, a);
  }

  static void cloudColumn(
      PoseStack p,
      VertexConsumer v,
      double x,
      double y,
      double z,
      double h,
      double west,
      double east,
      double north,
      double south,
      float a) {
    quad(
        p, v, x, y + h, z, x + 1, y + h, z, x + 1, y + h, z + 1, x, y + h, z + 1, .92f, .94f, .98f,
        a);
    quad(p, v, x, y, z + 1, x + 1, y, z + 1, x + 1, y, z, x, y, z, .70f, .72f, .77f, a);
    if (h > north)
      quad(
          p, v, x, y + north, z, x + 1, y + north, z, x + 1, y + h, z, x, y + h, z, .83f, .85f,
          .90f, a);
    if (h > south)
      quad(
          p, v, x + 1, y + south, z + 1, x, y + south, z + 1, x, y + h, z + 1, x + 1, y + h, z + 1,
          .83f, .85f, .90f, a);
    if (h > west)
      quad(
          p, v, x, y + west, z + 1, x, y + west, z, x, y + h, z, x, y + h, z + 1, .77f, .80f, .85f,
          a);
    if (h > east)
      quad(
          p, v, x + 1, y + east, z, x + 1, y + east, z + 1, x + 1, y + h, z + 1, x + 1, y + h, z,
          .77f, .80f, .85f, a);
  }

  private static void box(
      PoseStack p,
      VertexConsumer v,
      double x,
      double y,
      double z,
      double X,
      double Y,
      double Z,
      boolean west,
      boolean east,
      boolean north,
      boolean south,
      float r,
      float g,
      float b,
      float a) {
    quad(p, v, x, Y, z, X, Y, z, X, Y, Z, x, Y, Z, r, g, b, a);
    quad(p, v, x, y, Z, X, y, Z, X, y, z, x, y, z, r, g, b, a);
    if (north) quad(p, v, x, y, z, X, y, z, X, Y, z, x, Y, z, r, g, b, a);
    if (south) quad(p, v, X, y, Z, x, y, Z, x, Y, Z, X, Y, Z, r, g, b, a);
    if (west) quad(p, v, x, y, Z, x, y, z, x, Y, z, x, Y, Z, r, g, b, a);
    if (east) quad(p, v, X, y, z, X, y, Z, X, Y, Z, X, Y, z, r, g, b, a);
  }
}
