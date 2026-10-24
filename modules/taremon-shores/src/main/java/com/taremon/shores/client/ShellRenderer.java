package com.taremon.shores.client;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.taremon.shores.ecology.MorphFit;
import com.taremon.shores.entity.*;
import java.io.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** Cached canonical fragments; construction never scales the model. */
public final class ShellRenderer extends EntityRenderer<ShellEntity> {
  private record Quad(
      float[] xyz,
      float[] uv,
      float nx,
      float ny,
      float nz,
      int hiddenBy,
      int closedBy,
      List<Duplicate> duplicates) {
    Quad(float[] xyz, float[] uv, float nx, float ny, float nz, int hiddenBy, int closedBy) {
      this(xyz, uv, nx, ny, nz, hiddenBy, closedBy, List.of());
    }
  }

  private record Duplicate(int owner, Quad face) {}

  private record Fragment(int index, boolean upper, boolean pearl, List<Quad> faces) {}

  private static final Map<String, float[]> HINGES = new HashMap<>();
  private static final Map<String, List<Fragment>> CACHE = new HashMap<>(),
      ADULT_CACHE = new HashMap<>();

  public ShellRenderer(EntityRendererProvider.Context c) {
    super(c);
    shadowRadius = 0;
  }

  @Override
  public ResourceLocation getTextureLocation(ShellEntity s) {
    return ResourceLocation.fromNamespaceAndPath(
        "taremon_shores",
        "textures/entity/"
            + com.taremon.shores.genetics.ShellPhenotypes.textureKind(renderKind(s), s.phenotype())
            + ".png");
  }

  private static String renderKind(ShellEntity s) {
    var owner = s.level().getEntity(s.ownerId());
    return ShellVisual.kind(
        s.kind(),
        owner instanceof ArticulatedBody,
        owner instanceof ArticulatedBody c && c.babyVisual(),
        s.step());
  }

  private static boolean valveKind(String kind) {
    return com.taremon.shores.ecology.ShellKinds.valves(kind);
  }

  public static void clearCache() {
    CACHE.clear();
    ADULT_CACHE.clear();
    HINGES.clear();
  }

  private static double[] vec(JsonObject o, String k) {
    JsonArray a = o.getAsJsonArray(k);
    if (a == null || a.size() != 3) throw new IllegalArgumentException("Expected three coordinates: " + k);
    double[] values = {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    for (double value : values)
      if (!Double.isFinite(value)) throw new IllegalArgumentException("Non-finite shell coordinate: " + k);
    return values;
  }

  private static boolean flag(JsonObject o, String k) {
    return o.has(k) && o.get(k).getAsBoolean();
  }

  private static String key(int source, double[] f) {
    return source
        + ":"
        + Math.round(f[0] * 10000)
        + ":"
        + Math.round(f[1] * 10000)
        + ":"
        + Math.round(f[2] * 10000);
  }

  private static List<Fragment> bake(String kind) {
    return bake(kind, Minecraft.getInstance().getResourceManager());
  }

  static List<Fragment> bake(String kind, net.minecraft.server.packs.resources.ResourceProvider resources) {
    var path = ResourceLocation.fromNamespaceAndPath("taremon_shores", "shell_growth/" + kind + ".json");
    try (var in = resources.open(path)) {
      JsonObject data = JsonParser.parseReader(
          new InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
      vec(data, "hinge");
      JsonArray h = data.getAsJsonArray("hinge");
      HINGES.put(
          kind,
          new float[] {
            h.get(0).getAsFloat() / 16, h.get(1).getAsFloat() / 16, h.get(2).getAsFloat() / 16
          });
      JsonArray vox = data.getAsJsonArray("voxels");
      List<Fragment> out = new ArrayList<>();
      Map<String, Integer> byPos = new HashMap<>();
      for (int i = 0; i < vox.size(); i++) {
        JsonObject v = vox.get(i).getAsJsonObject();
        double[] from = vec(v, "from"), to = vec(v, "to");
        if (to[0] > from[0] && to[1] > from[1] && to[2] > from[2])
          byPos.put(key(v.get("source").getAsInt(), from), i);
      }
      final boolean closingValves = valveKind(kind);
      String[] faces = {"north", "south", "west", "east", "down", "up"};
      int[][] normals = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}};
      for (int i = 0; i < vox.size(); i++) {
        JsonObject v = vox.get(i).getAsJsonObject();
        double[] a = vec(v, "from"),
            b = vec(v, "to"),
            r = vec(v, "rotation"),
            pivot = vec(v, "pivot");
        Matrix3f rot =
            new Matrix3f()
                .rotateZ((float) Math.toRadians(r[2]))
                .rotateY((float) Math.toRadians(r[1]))
                .rotateX((float) Math.toRadians(r[0]));
        List<Quad> qs = new ArrayList<>();
        double x = a[0], y = a[1], z = a[2], X = b[0], Y = b[1], Z = b[2];
        double[][][] corners = {
          {{X, Y, z}, {x, Y, z}, {x, y, z}, {X, y, z}},
          {{x, Y, Z}, {X, Y, Z}, {X, y, Z}, {x, y, Z}},
          {{x, Y, z}, {x, Y, Z}, {x, y, Z}, {x, y, z}},
          {{X, Y, Z}, {X, Y, z}, {X, y, z}, {X, y, Z}},
          {{x, y, z}, {X, y, z}, {X, y, Z}, {x, y, Z}},
          {{x, Y, Z}, {X, Y, Z}, {X, Y, z}, {x, Y, z}}
        };
        for (int fi = 0; fi < 6; fi++) {
          String f = faces[fi];
          if (!v.getAsJsonObject("uv").has(f)) continue;
          int axis = fi < 2 ? 2 : fi < 4 ? 0 : 1;
          if ((axis != 0 && X == x) || (axis != 1 && Y == y) || (axis != 2 && Z == z)) continue;
          int[] n = normals[fi];
          double[] neighbor = a.clone();
          neighbor[axis] += n[axis];
          int hidden =
              byPos.getOrDefault(key(v.get("source").getAsInt(), neighbor), Integer.MAX_VALUE);
          int closed =
              closingValves
                  ? byPos.getOrDefault(
                      key(1 - v.get("source").getAsInt(), neighbor), Integer.MAX_VALUE)
                  : Integer.MAX_VALUE;
          JsonArray uv = v.getAsJsonObject("uv").getAsJsonArray(f);
          float u = uv.get(0).getAsFloat() / 128,
              vv = uv.get(1).getAsFloat() / 128,
              U = uv.get(2).getAsFloat() / 128,
              V = uv.get(3).getAsFloat() / 128;
          float[] tex =
              fi >= 4
                  ? new float[] {u, V, U, V, U, vv, u, vv}
                  : new float[] {u, vv, U, vv, U, V, u, V};
          float[] xyz = new float[12];
          for (int j = 0; j < 4; j++) {
            Vector3f pt =
                new Vector3f(
                    (float) (corners[fi][j][0] - pivot[0]),
                    (float) (corners[fi][j][1] - pivot[1]),
                    (float) (corners[fi][j][2] - pivot[2]));
            rot.transform(pt);
            xyz[j * 3] = (pt.x + (float) pivot[0]) / 16;
            xyz[j * 3 + 1] = (pt.y + (float) pivot[1]) / 16;
            xyz[j * 3 + 2] = (pt.z + (float) pivot[2]) / 16;
          }
          Vector3f normal = rot.transform(new Vector3f(n[0], n[1], n[2]));
          qs.add(new Quad(xyz, tex, normal.x, normal.y, normal.z, hidden, closed));
        }
        if (v.has("details"))
          for (var raw : v.getAsJsonArray("details")) {
            var detail = raw.getAsJsonObject();
            double[] da = vec(detail, "from"), db = vec(detail, "to");
            String face = detail.get("face").getAsString();
            int fi = java.util.Arrays.asList(faces).indexOf(face);
            if (fi < 0) throw new IllegalArgumentException("Unknown shell detail face " + face);
            double xx = da[0], yy = da[1], zz = da[2], XX = db[0], YY = db[1], ZZ = db[2];
            double[][][] dq = {
              {{XX, YY, zz}, {xx, YY, zz}, {xx, yy, zz}, {XX, yy, zz}},
              {{xx, YY, ZZ}, {XX, YY, ZZ}, {XX, yy, ZZ}, {xx, yy, ZZ}},
              {{xx, YY, zz}, {xx, YY, ZZ}, {xx, yy, ZZ}, {xx, yy, zz}},
              {{XX, YY, ZZ}, {XX, YY, zz}, {XX, yy, zz}, {XX, yy, ZZ}},
              {{xx, yy, zz}, {XX, yy, zz}, {XX, yy, ZZ}, {xx, yy, ZZ}},
              {{xx, YY, ZZ}, {XX, YY, ZZ}, {XX, YY, zz}, {xx, YY, zz}}
            };
            float[] xyz = new float[12];
            for (int j = 0; j < 4; j++) {
              Vector3f pt =
                  new Vector3f(
                      (float) (dq[fi][j][0] - pivot[0]),
                      (float) (dq[fi][j][1] - pivot[1]),
                      (float) (dq[fi][j][2] - pivot[2]));
              rot.transform(pt);
              xyz[j * 3] = (pt.x + (float) pivot[0]) / 16;
              xyz[j * 3 + 1] = (pt.y + (float) pivot[1]) / 16;
              xyz[j * 3 + 2] = (pt.z + (float) pivot[2]) / 16;
            }
            var uv = detail.getAsJsonArray("uv");
            float u = uv.get(0).getAsFloat() / 128,
                vv = uv.get(1).getAsFloat() / 128,
                U = uv.get(2).getAsFloat() / 128,
                V = uv.get(3).getAsFloat() / 128;
            var n = normals[fi];
            Vector3f normal = rot.transform(new Vector3f(n[0], n[1], n[2]));
            qs.add(
                new Quad(
                    xyz,
                    new float[] {u, vv, U, vv, U, V, u, V},
                    normal.x,
                    normal.y,
                    normal.z,
                    Integer.MAX_VALUE,
                    Integer.MAX_VALUE));
          }
        out.add(new Fragment(i, flag(v, "upper"), flag(v, "pearl"), qs));
      }
      return validateOcclusion(out);
    } catch (IOException | RuntimeException e) {
      HINGES.remove(kind);
      com.mojang.logging.LogUtils.getLogger().error("Cannot bake shell geometry resource: " + path, e);
      // Cached by the normal render entry point; a resource reload clears it and retries.
      return List.of();
    }
  }

  private static List<Fragment> validateOcclusion(List<Fragment> raw) {
    var result = new ArrayList<Fragment>(raw.size());
    for (var f : raw) {
      var faces = new ArrayList<Quad>(f.faces.size());
      for (var q : f.faces) {
        int hidden = occluder(raw, f, q, q.hiddenBy, false),
            closed = occluder(raw, f, q, q.closedBy, true);
        faces.add(new Quad(q.xyz, q.uv, q.nx, q.ny, q.nz, hidden, closed));
      }
      result.add(new Fragment(f.index, f.upper, f.pearl, List.copyOf(faces)));
    }
    return trackDuplicates(result);
  }

  private static int occluder(
      List<Fragment> all, Fragment own, Quad q, int candidate, boolean closed) {
    if (candidate < 0 || candidate >= all.size()) return Integer.MAX_VALUE;
    var other = all.get(candidate);
    if (own.pearl || other.pearl || (!closed && own.upper != other.upper)) return Integer.MAX_VALUE;
    for (var face : other.faces)
      if (q.nx * face.nx + q.ny * face.ny + q.nz * face.nz < -.999f
          && ShellFaceOcclusion.sameSurface(q.xyz, face.xyz)) return candidate;
    return Integer.MAX_VALUE;
  }

  private static List<Fragment> bakeAdult(String kind) {
    List<Fragment> full = uniqueFaces(CACHE.computeIfAbsent(kind, ShellRenderer::bake));
    List<Fragment> exterior = new ArrayList<>();
    for (Fragment f : full) {
      List<Quad> faces = f.faces.stream().filter(q -> q.hiddenBy == Integer.MAX_VALUE).toList();
      if (!faces.isEmpty()) exterior.add(new Fragment(f.index, f.upper, f.pearl, faces));
    }
    return List.copyOf(exterior);
  }

  /**
   * Keep ownership during growth/damage; suppress a coincident face only while its earlier owner is
   * visible.
   */
  private static List<Fragment> trackDuplicates(List<Fragment> input) {
    Map<String, List<Duplicate>> seen = new HashMap<>();
    var output = new ArrayList<Fragment>();
    for (var f : input) {
      var faces = new ArrayList<Quad>();
      for (var q : f.faces) {
        String key = surfaceKey(f, q);
        var previous = seen.computeIfAbsent(key, k -> new ArrayList<>());
        faces.add(
            new Quad(
                q.xyz,
                q.uv,
                q.nx,
                q.ny,
                q.nz,
                q.hiddenBy,
                q.closedBy,
                f.pearl ? List.of() : List.copyOf(previous)));
        if (!f.pearl) previous.add(new Duplicate(f.index, q));
      }
      output.add(new Fragment(f.index, f.upper, f.pearl, List.copyOf(faces)));
    }
    return List.copyOf(output);
  }

  private static boolean duplicateVisible(
      com.taremon.shores.ecology.ShellVoxelState voxels,
      int step,
      int owner,
      Quad q,
      boolean valves,
      float open) {
    for (var d : q.duplicates)
      if (voxels.present(d.owner, step)
          && voxels.living(d.owner, step) == voxels.living(owner, step)
          && !voxels.present(d.face.hiddenBy, step)
          && !(valves && open < .001f && voxels.present(d.face.closedBy, step))) return true;
    return false;
  }

  private static List<Fragment> uniqueFaces(List<Fragment> input) {
    Set<String> seen = new HashSet<>();
    List<Fragment> output = new ArrayList<>();
    for (Fragment f : input) {
      List<Quad> faces = new ArrayList<>();
      for (Quad q : f.faces) {
        String key = surfaceKey(f, q);
        if (seen.add(key)) faces.add(q);
      }
      output.add(new Fragment(f.index, f.upper, f.pearl, List.copyOf(faces)));
    }
    return List.copyOf(output);
  }

  private static String surfaceKey(Fragment f, Quad q) {
    String[] points = new String[4];
    for (int i = 0; i < 4; i++)
      points[i] =
          Math.round(q.xyz[i * 3] * 100000)
              + ":"
              + Math.round(q.xyz[i * 3 + 1] * 100000)
              + ":"
              + Math.round(q.xyz[i * 3 + 2] * 100000);
    Arrays.sort(points);
    return f.upper
        + ":"
        + f.pearl
        + ":"
        + q.nx
        + ":"
        + q.ny
        + ":"
        + q.nz
        + ":"
        + String.join("/", points);
  }

  public record PreviewFace(
      float[] xyz, float[] uv, ResourceLocation texture, float red, float green, float blue) {}

  public static List<PreviewFace> previewFaces(ShellEntity shell) {
    String kind =
        com.taremon.shores.genetics.ShellPhenotypes.geometryKind(
            renderKind(shell), shell.phenotype());
    var owner = shell.level().getEntity(shell.ownerId()) instanceof ArticulatedBody c ? c : null;
    boolean adult =
        shell.step() >= shell.total()
            && !shell.voxels.damaged()
            && shell.voxels.tissue(shell.step()) == 0;
    var fragments =
        adult
            ? ADULT_CACHE.computeIfAbsent(kind, ShellRenderer::bakeAdult)
            : CACHE.computeIfAbsent(kind, ShellRenderer::bake);
    boolean valves = valveKind(shell.kind());
    float[] hinge = HINGES.getOrDefault(kind, new float[] {.5f, .25f, .875f});
    var result = new ArrayList<PreviewFace>();
    for (var fragment : fragments) {
      if (fragment.pearl) {
        if (owner == null || owner.pearl() < 8400) continue;
      } else if (!shell.fragmentPresent(fragment.index)) continue;
      boolean living = shell.voxels.living(fragment.index, shell.step());
      var texture =
          ResourceLocation.fromNamespaceAndPath(
              living ? "minecraft" : "taremon_shores",
              living
                  ? "textures/block/sponge.png"
                  : "textures/entity/"
                      + com.taremon.shores.genetics.ShellPhenotypes.textureKind(
                          kind, shell.phenotype())
                      + ".png");
      float[] pigment =
          living
              ? new float[] {1, 1, 1}
              : com.taremon.shores.genetics.ShellPhenotypes.tint(shell.kind(), shell.phenotype());
      for (var face : fragment.faces) {
        if (!adult && shell.fragmentPresent(face.hiddenBy) && !fragment.pearl) continue;
        if (!adult
            && duplicateVisible(
                shell.voxels, shell.step(), fragment.index, face, valves, shell.open)) continue;
        if (valves && shell.open < .001f && shell.fragmentPresent(face.closedBy) && !fragment.pearl)
          continue;
        float[] xyz = face.xyz.clone();
        if (fragment.upper && valves) {
          var rotation = new Matrix3f().rotateX((float) Math.toRadians(42 * shell.open));
          for (int i = 0; i < 4; i++) {
            var v =
                rotation.transform(
                    new Vector3f(
                        xyz[i * 3] - hinge[0],
                        xyz[i * 3 + 1] - hinge[1],
                        xyz[i * 3 + 2] - hinge[2]));
            xyz[i * 3] = v.x + hinge[0];
            xyz[i * 3 + 1] = v.y + hinge[1];
            xyz[i * 3 + 2] = v.z + hinge[2];
          }
        }
        float shade = .78f + .22f * Math.max(0, face.ny);
        result.add(
            new PreviewFace(
                xyz,
                face.uv.clone(),
                texture,
                shade * pigment[0],
                shade * pigment[1],
                shade * pigment[2]));
      }
    }
    return List.copyOf(result);
  }

  @Override
  public boolean shouldRender(
      ShellEntity s,
      net.minecraft.client.renderer.culling.Frustum frustum,
      double x,
      double y,
      double z) {
    return s.shouldRender(x, y, z) && frustum.isVisible(s.getBoundingBox().inflate(1.5));
  }

  @Override
  public void render(
      ShellEntity s, float yaw, float partial, PoseStack p, MultiBufferSource buffers, int light) {
    if (JuvenileMaterials.translucentShell(renderKind(s))
        && TranslucentCreaturePass.defer(
            s, p, buffers, copy -> render(s, yaw, partial, copy, buffers, light))) return;
    ArticulatedBody owner =
        s.level().getEntity(s.ownerId()) instanceof ArticulatedBody c ? c : null;
    final int shellLight = ShellLighting.sample(s, light, partial);
    p.pushPose();
    var held = CoordinatedPose.shellPosition(s, partial);
    if (held != null)
      p.translate(
          held.x - Mth.lerp(partial, s.xOld, s.getX()),
          held.y - Mth.lerp(partial, s.yOld, s.getY()),
          held.z - Mth.lerp(partial, s.zOld, s.getZ()));
    if (owner != null && s.sceneManipulator() < 0) {
      double y =
          owner.lifeHistory.stage()
                  == com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory.AgeStage.BABY
              ? 0
              : MorphFit.of(owner.morph()).shellAttachY();
      p.translate(
          Mth.lerp(partial, owner.xOld, owner.getX()) - Mth.lerp(partial, s.xOld, s.getX()),
          Mth.lerp(partial, owner.yOld, owner.getY()) + y - Mth.lerp(partial, s.yOld, s.getY()),
          Mth.lerp(partial, owner.zOld, owner.getZ()) - Mth.lerp(partial, s.zOld, s.getZ()));
    }
    p.mulPose(
        Axis.YP.rotationDegrees(
            180
                - (owner == null || s.sceneManipulator() >= 0
                    ? yaw
                    : Mth.rotLerp(partial, owner.yBodyRotO, owner.yBodyRot))));
    if (owner != null && s.sceneManipulator() < 0) {
      p.translate(0, -owner.burialDepth(), 0);
      if (owner.babyVisual()
          && owner.morph() == com.taremon.shores.ecology.ShoreMorph.RAZOR_LIMPET) {
        p.translate(0, 3f / 16, 0);
        p.mulPose(Axis.XP.rotationDegrees(90));
        p.translate(0, 0, -1f / 16);
      }
      if (!owner.babyVisual()) ShellPose.upright(owner, p, partial);
      BivalveAssemblyMotion.apply(owner, p, partial);
      ShellPose.carried(owner, s, p);
    }
    p.translate(-.5, 0, -.5);
    boolean adult = s.step() >= s.total() && !s.voxels.damaged() && s.voxels.tissue(s.step()) == 0;
    String visualKind =
        com.taremon.shores.genetics.ShellPhenotypes.geometryKind(renderKind(s), s.phenotype());
    List<Fragment> fragments =
        adult
            ? ADULT_CACHE.computeIfAbsent(visualKind, ShellRenderer::bakeAdult)
            : CACHE.computeIfAbsent(visualKind, ShellRenderer::bake);
    float open = Mth.lerp(partial, s.previousOpen, s.open);
    boolean venom = owner != null && owner.state().equals("VENOM_DEFENSE");
    boolean valves = valveKind(s.kind());
    float[] hinge = HINGES.getOrDefault(visualKind, new float[] {.5f, .25f, .875f});
    ShellMaterialPasses.draw(
        s.voxels.tissue(s.step()) > 0,
        living ->
            buffers.getBuffer(
                !living && JuvenileMaterials.translucentShell(visualKind)
                    ? CreatureTranslucency.skin(getTextureLocation(s))
                    : RenderType.entityCutoutNoCull(
                        living
                            ? ResourceLocation.fromNamespaceAndPath(
                                "minecraft", "textures/block/sponge.png")
                            : getTextureLocation(s))),
        (living, material) -> {
          float[] passPigment =
              living
                  ? new float[] {1, 1, 1}
                  : com.taremon.shores.genetics.ShellPhenotypes.tint(s.kind(), s.phenotype());
          for (int group = 0; group < 2; group++) {
            p.pushPose();
            if (group == 1 && valves) {
              p.translate(hinge[0], hinge[1], hinge[2]);
              p.mulPose(Axis.XP.rotationDegrees(42 * open));
              p.translate(-hinge[0], -hinge[1], -hinge[2]);
            }
            if (group == 1 && venom && s.kind().equals("sea_urchin"))
              p.translate(
                  0,
                  .15 / 16 * Math.sin(Math.PI * Math.min(1, (s.defenseTicks + partial) / 40.0)),
                  0);
            for (Fragment f : fragments) {
              if (s.voxels.living(f.index, s.step()) != living || f.upper != (group == 1)) continue;
              if (f.pearl) {
                if (owner == null || owner.pearl() < 8400) continue;
              } else if (!s.fragmentPresent(f.index)) continue;
              for (Quad q : f.faces) {
                if (!adult && s.fragmentPresent(q.hiddenBy) && !f.pearl) continue;
                if (!adult && duplicateVisible(s.voxels, s.step(), f.index, q, valves, open))
                  continue;
                if (valves && open < .001f && s.fragmentPresent(q.closedBy) && !f.pearl) continue;
                float shade = .78f + .22f * Math.max(0, q.ny);
                float[] pigment = passPigment;
                for (int k = 0; k < 4; k++)
                  material
                      .addVertex(p.last(), q.xyz[k * 3], q.xyz[k * 3 + 1], q.xyz[k * 3 + 2])
                      .setColor(shade * pigment[0], shade * pigment[1], shade * pigment[2], 1)
                      .setUv(q.uv[k * 2], q.uv[k * 2 + 1])
                      .setOverlay(OverlayTexture.NO_OVERLAY)
                      .setLight(shellLight)
                      .setNormal(p.last(), q.nx, q.ny, q.nz);
              }
            }
            p.popPose();
          }
        });
    var attached =
        AttachedColonyRenderIndex.get(
            (net.minecraft.client.multiplayer.ClientLevel) s.level(), s.getId());
    for (int group = 0; group < 2; group++) {
      p.pushPose();
      if (group == 1 && valves) {
        p.translate(hinge[0], hinge[1], hinge[2]);
        p.mulPose(Axis.XP.rotationDegrees(42 * open));
        p.translate(-hinge[0], -hinge[1], -hinge[2]);
      }
      for (var colony : attached)
        if (colony.hosted()
            && colony.hostEntityId() == s.getId()
            && Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(colony)
                instanceof CnidarianRenderer renderer)
          renderer.renderOnShell(colony, s, group == 1, partial, p, buffers, shellLight);
      p.popPose();
    }
    p.popPose();
    super.render(s, yaw, partial, p, buffers, light);
  }
}
