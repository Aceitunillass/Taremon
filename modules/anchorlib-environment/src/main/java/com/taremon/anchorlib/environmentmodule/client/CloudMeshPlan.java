package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.vertex.*;
import com.taremon.anchorlib.environment.AnchorGeometry;
import com.taremon.anchorlib.environment.AnchorShape;
import com.taremon.anchorlib.environmentmodule.sky.*;
import it.unimi.dsi.fastutil.ints.IntArrays;
import java.nio.*;
import java.util.*;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

/** Immutable faces, exact per-frame coordinates/alpha and globally stable transparent indices. No temporal quantization. */
final class CloudMeshPlan implements AutoCloseable {
  interface Visibility {
    boolean visible(double x, double y, double z, double X, double Y, double Z);
  }

  private static final int[] QUAD_INDICES = {0, 1, 2, 2, 3, 0};
  static final Visibility ALL = (x, y, z, X, Y, Z) -> true;

  record Cloud(double x, double z, int width, int depth, double drift, double offset, int mode) {}

  final List<Cloud> clouds;
  final AnchorGeometry geometry;
  final float[] parameters;
  final ByteBuffer vertices;
  final VertexFormat.IndexType indexType;
  final int totalQuads;
  private final int[] cloudOf, columnOf, order, masks;
  private final float[] distance;
  private final int[] coordinateA, coordinateB, sortScratch;
  private final float[] canopyX, canopyZ, centerX, centerY, centerZ;
  private final int[] centerXi, centerYi, centerZi;
  private final boolean[] active;
  private final ByteBuffer indices;
  int count, lastCount = -1;
  long parameterRevision, indexRevision;
  int culled, columnsTested;
  boolean parametersChanged;

  CloudMeshPlan(long seed, AnchorGeometry geometry) {
    this(new Random(seed), geometry);
  }

  CloudMeshPlan(Random random, AnchorGeometry geometry) {
    this.geometry = geometry;
    var list = new ArrayList<Cloud>();
    for (int i = 0; i < Math.ceil(72 * geometry.horizontalCount() / 357.); i++)
      list.add(
          new Cloud(
              (random.nextDouble() - .5) * geometry.sideBlocks() * .64,
              (random.nextDouble() - .5) * geometry.sideBlocks() * .64,
              2 + random.nextInt(3),
              2 + random.nextInt(3),
              .012 + random.nextDouble() * .012,
              random.nextDouble(),
              i % 3));
    clouds = List.copyOf(list);
    parameters = new float[(clouds.size() + 1) * 16];
    masks = new int[clouds.size() + 1];
    try (var arena = new ByteBufferBuilder(65536)) {
      var b = new BufferBuilder(arena, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
      var out = new Template(b);
      var pose = new PoseStack();
      int id = 0;
      for (var cloud : clouds) {
        out.id = id;
        for (int dx = 0; dx < cloud.width; dx++)
          for (int dz = 0; dz < cloud.depth; dz++) {
            if (dx == cloud.width - 1 && dz == cloud.depth - 1) continue;
            out.column = dx * 4 + dz;
            double h = CloudGeometry.height(dx, dz, cloud.width, cloud.depth, id + 1);
            LocalWeatherRenderer.cloudColumn(
                pose,
                out,
                dx,
                0,
                dz,
                h,
                CloudGeometry.height(dx - 1, dz, cloud.width, cloud.depth, id + 1),
                CloudGeometry.height(dx + 1, dz, cloud.width, cloud.depth, id + 1),
                CloudGeometry.height(dx, dz - 1, cloud.width, cloud.depth, id + 1),
                CloudGeometry.height(dx, dz + 1, cloud.width, cloud.depth, id + 1),
                1);
          }
        id++;
      }
      out.id = clouds.size();
      out.column = 0;
      for (var row : CloudCanopy.strips(geometry)) {
        // Canopy coordinates are immutable; this row uses its real x/z directly, with only y/alpha
        // dynamic.
        out.canopy = true;
        LocalWeatherRenderer.quad(
            pose,
            out,
            row.x(),
            0,
            row.z(),
            row.maxX(),
            0,
            row.z(),
            row.maxX(),
            0,
            row.maxZ(),
            row.x(),
            0,
            row.maxZ(),
            .70f,
            .73f,
            .78f,
            1);
      }
      try (var data = b.buildOrThrow()) {
        vertices = MemoryUtil.memAlloc(data.vertexBuffer().remaining());
        vertices.put(data.vertexBuffer()).flip();
      }
      cloudOf = out.ids.toIntArray();
      columnOf = out.columns.toIntArray();
    }
    totalQuads = vertices.remaining() / 64;
    order = new int[totalQuads];
    distance = new float[totalQuads];
    active = new boolean[totalQuads];
    coordinateA = new int[totalQuads * 3];
    coordinateB = new int[totalQuads * 3];
    sortScratch = new int[totalQuads];
    canopyX = new float[totalQuads];
    canopyZ = new float[totalQuads];
    centerX = new float[(clouds.size() + 1) * 9];
    centerY = new float[(clouds.size() + 1) * 9];
    centerZ = new float[(clouds.size() + 1) * 9];
    centerXi = new int[totalQuads];
    centerYi = new int[totalQuads];
    centerZi = new int[totalQuads];
    vertices.order(ByteOrder.nativeOrder());
    for (int q = 0; q < totalQuads; q++) {
      for (int axis = 0; axis < 3; axis++) {
        int base = cloudOf[q] * 16 + (axis == 0 ? 0 : axis == 1 ? 10 : 5);
        coordinateA[q * 3 + axis] = base + (int) local(q * 64, axis);
        coordinateB[q * 3 + axis] = base + (int) local(q * 64 + 32, axis);
      }
      centerXi[q] = cloudOf[q] * 9 + (int) (local(q * 64, 0) + local(q * 64 + 32, 0));
      centerYi[q] = cloudOf[q] * 9 + (int) local(q * 64, 1) * 3 + (int) local(q * 64 + 32, 1);
      centerZi[q] = cloudOf[q] * 9 + (int) (local(q * 64, 2) + local(q * 64 + 32, 2));
      if (cloudOf[q] == clouds.size()) {
        canopyX[q] = (vertices.getFloat(q * 64) + vertices.getFloat(q * 64 + 32)) / 2f;
        canopyZ[q] = (vertices.getFloat(q * 64 + 8) + vertices.getFloat(q * 64 + 40)) / 2f;
      }
    }
    indexType = VertexFormat.IndexType.least(totalQuads * 4);
    indices = MemoryUtil.memAlloc(totalQuads * 6 * indexType.bytes).order(ByteOrder.nativeOrder());
  }

  private void value(int at, float value) {
    if (Float.floatToIntBits(parameters[at]) != Float.floatToIntBits(value)) {
      parameters[at] = value;
      parametersChanged = true;
    }
  }

  void frame(
      LocalSkyProfile p,
      LocalClimateView climate,
      double time,
      double cloudiness,
      double eyeX,
      double eyeY,
      double eyeZ,
      Visibility visibility) {
    parametersChanged = false;
    Arrays.fill(masks, 0);
    culled = columnsTested = 0;
    int i = 0;
    double gather = CloudMotion.canopy(cloudiness) * .25;
    for (var cloud : clouds) {
      int id = i++;
      double density = SolarClimate.smooth((cloudiness * clouds.size() - id) / 4);
      var motion =
          CloudMotion.position(
              cloud.mode,
              cloud.x,
              cloud.z,
              cloud.drift,
              cloud.offset,
              time,
              geometry.sideBlocks() / 2.);
      double x = motion.x() * (1 - gather),
          z = motion.z() * (1 - gather),
          y = climate.anchorY() + geometry.sideBlocks() / 2. - 6 + cloud.offset * 3;
      float alpha =
          (float)
              ((.18 + .55 * cloudiness)
                  * density
                  * motion.fade()
                  * SolarClimate.smooth(
                      (geometry.sideBlocks() / 2.
                              - (geometry.shape() == AnchorShape.CUBE
                                  ? Math.max(
                                      Math.abs(x + cloud.width * .5),
                                      Math.abs(z + cloud.depth * .5))
                                  : Math.hypot(x + cloud.width * .5, z + cloud.depth * .5)))
                          / 5));
      if (alpha <= .001) continue;
      if (!visibility.visible(
          p.centerX() + x,
          y,
          p.centerZ() + z,
          p.centerX() + x + cloud.width,
          y + 1,
          p.centerZ() + z + cloud.depth)) {
        culled++;
        continue;
      }
      for (int dx = 0; dx < cloud.width; dx++)
        for (int dz = 0; dz < cloud.depth; dz++) {
          if (dx == cloud.width - 1 && dz == cloud.depth - 1) continue;
          columnsTested++;
          double h = CloudGeometry.height(dx, dz, cloud.width, cloud.depth, id + 1);
          if (climate.contains(p, p.centerX() + x + dx, y, p.centerZ() + z + dz)
              && climate.contains(p, p.centerX() + x + dx + 1, y + h, p.centerZ() + z + dz + 1))
            masks[id] |= 1 << (dx * 4 + dz);
        }
      int at = id * 16;
      for (int k = 0; k < 5; k++) value(at + k, (float) (x + k));
      for (int k = 0; k < 5; k++) value(at + 5 + k, (float) (z + k));
      for (int k = 0; k < 3; k++) value(at + 10 + k, (float) (y - climate.anchorY() + k * .5));
      value(at + 13, ((int) (alpha * 255)) / 255f);
      int center = id * 9;
      for (int k = 0; k < 5; k++) {
        centerX[center + k * 2] = parameters[at + k];
        centerZ[center + k * 2] = parameters[at + 5 + k];
        if (k < 4) {
          centerX[center + k * 2 + 1] = (parameters[at + k] + parameters[at + k + 1]) / 2f;
          centerZ[center + k * 2 + 1] = (parameters[at + 5 + k] + parameters[at + 6 + k]) / 2f;
        }
      }
      for (int a = 0; a < 3; a++)
        for (int b = 0; b < 3; b++)
          centerY[center + a * 3 + b] = (parameters[at + 10 + a] + parameters[at + 10 + b]) / 2f;
    }
    double cover = CloudMotion.canopy(cloudiness), Y = geometry.sideBlocks() / 2. - 2.5;
    int canopy = clouds.size();
    if (cover > .001
        && visibility.visible(
            p.centerX() + geometry.minBlock(),
            climate.anchorY() + Y - 1e-4,
            p.centerZ() + geometry.minBlock(),
            p.centerX() + geometry.maxBlockExclusive(),
            climate.anchorY() + Y + 1e-4,
            p.centerZ() + geometry.maxBlockExclusive())) {
      masks[canopy] = 1;
      value(canopy * 16 + 10, (float) Y);
      value(canopy * 16 + 13, ((int) ((float) (.97 * cover) * 255)) / 255f);
    }
    if (parametersChanged) parameterRevision++;
    count = 0;
    float X = (float) (eyeX - p.centerX()),
        EY = (float) (eyeY - climate.anchorY()),
        Z = (float) (eyeZ - p.centerZ());
    for (int q = 0; q < totalQuads; q++) {
      active[q] = (masks[cloudOf[q]] & (1 << columnOf[q])) != 0;
      if (!active[q]) continue;
      count++;
      boolean canopyQuad = cloudOf[q] == clouds.size();
      float cx = canopyQuad ? canopyX[q] : centerX[centerXi[q]],
          cy = canopyQuad ? parameters[canopy * 16 + 10] : centerY[centerYi[q]],
          cz = canopyQuad ? canopyZ[q] : centerZ[centerZi[q]];
      distance[q] = Vector3f.distanceSquared(X, EY, Z, cx, cy, cz);
    }
    boolean valid = count == lastCount;
    for (int n = 0; n < count && valid; n++)
      valid = active[order[n]] && (n == 0 || compare(order[n - 1], order[n]) <= 0);
    if (!valid) {
      int n = 0;
      for (int q = 0; q < totalQuads; q++) if (active[q]) order[n++] = q;
      System.arraycopy(order, 0, sortScratch, 0, count);
      IntArrays.mergeSort(order, 0, count, this::compare, sortScratch);
      indices.clear();
      for (n = 0; n < count; n++) {
        int base = order[n] * 4;
        for (int k : QUAD_INDICES)
          if (indexType == VertexFormat.IndexType.SHORT) indices.putShort((short) (base + k));
          else indices.putInt(base + k);
      }
      indices.flip();
      lastCount = count;
      indexRevision++;
    }
  }

  private int compare(int a, int b) {
    int cmp = Float.compare(distance[b], distance[a]);
    return cmp == 0 ? Integer.compare(a, b) : cmp;
  }

  int cloud(int vertexByte) {
    return cloudOf[vertexByte / 64];
  }

  private float local(int vertexByte, int component) {
    int id = cloud(vertexByte);
    float value = vertices.getFloat(vertexByte + component * 4);
    if (id == clouds.size()) return component == 1 ? 0 : value;
    return component == 2 ? value - id * 8 : value;
  }

  float coordinate(int vertexByte, int component) {
    int id = cloud(vertexByte);
    if (id == clouds.size() && component != 1) return vertices.getFloat(vertexByte + component * 4);
    return parameters[
        id * 16
            + (component == 0
                ? (int) local(vertexByte, 0)
                : component == 2
                    ? 5 + (int) local(vertexByte, 2)
                    : 10 + (int) local(vertexByte, 1))];
  }

  ByteBuffer indexBytes() {
    return indices.duplicate();
  }

  int[] sortedQuads() {
    return Arrays.copyOf(order, count);
  }

  private static final class Template implements VertexConsumer {
    final VertexConsumer out;
    int id, column, vertex;
    boolean canopy;
    final it.unimi.dsi.fastutil.ints.IntArrayList
        ids = new it.unimi.dsi.fastutil.ints.IntArrayList(),
        columns = new it.unimi.dsi.fastutil.ints.IntArrayList();

    Template(VertexConsumer out) {
      this.out = out;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
      if ((vertex++ & 3) == 0) {
        ids.add(id);
        columns.add(column);
      }
      out.addVertex(x, canopy ? -1 : y * 2, canopy ? z : id * 8 + z);
      return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
      out.setColor(r, g, b, a);
      return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
      return this;
    }

    @Override
    public VertexConsumer setUv1(int a, int b) {
      return this;
    }

    @Override
    public VertexConsumer setUv2(int a, int b) {
      return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
      return this;
    }
  }

  @Override
  public void close() {
    MemoryUtil.memFree(vertices);
    MemoryUtil.memFree(indices);
  }
}
