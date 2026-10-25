package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.vertex.*;
import it.unimi.dsi.fastutil.ints.*;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;
import java.nio.*;
import java.util.Arrays;

/** Native centroid arithmetic and original quicksort order, without per-rebuild Vector3f allocation. */
public final class WaveQuadOrder implements IntComparator {
  private Vector3f[] points = new Vector3f[0];
  private float[] distance = new float[0];
  private int[] order = new int[0], baseVertex = new int[0];
  private int count;
  long geometrySorts, reusedGeometryOrders;
  private float x = Float.NaN, y, z;
  private boolean initialized;
  private int[] lastPhysical = new int[0];
  private int lastPhysicalCount = -1;
  private long revision;

  public void geometry(ByteBuffer vertices, int vertexCount, float X, float Y, float Z) {
    boolean sameCount = initialized && count == vertexCount / 4;
    capacity(vertexCount / 4);
    for (int i = 0; i < count; i++) baseVertex[i] = i * 4;
    var floats = vertices.asFloatBuffer();
    for (int i = 0; i < count; i++) {
      int a = i * 28, b = a + 14;
      points[i].set(
          (floats.get(a) + floats.get(b)) / 2f,
          (floats.get(a + 1) + floats.get(b + 1)) / 2f,
          (floats.get(a + 2) + floats.get(b + 2)) / 2f);
    }
    x = X;
    y = Y;
    z = Z;
    for (int i = 0; i < count; i++) distance[i] = points[i].distanceSquared(x, y, z);
    sortGeometry(sameCount);
    initialized = true;
    markIndices();
  }

  private void capacity(int number) {
    count = number;
    if (points.length < count) {
      int size = Math.max(count, Math.max(16, points.length * 2));
      int old = points.length;
      points = Arrays.copyOf(points, size);
      for (int i = old; i < size; i++) points[i] = new Vector3f();
      distance = new float[size];
      order = new int[size];
      baseVertex = new int[size];
    }
  }

  public void geometry(
      WaveGeometryCache.Slot[] slots, int slotCount, int vertexCount, float X, float Y, float Z) {
    geometry(slots, slotCount, vertexCount, null, X, Y, Z);
  }

  void geometry(
      WaveGeometryCache.Slot[] slots,
      int slotCount,
      int vertexCount,
      int[] bases,
      float X,
      float Y,
      float Z) {
    boolean sameCount = initialized && count == vertexCount / 4;
    capacity(vertexCount / 4);
    int index = 0;
    for (int i = 0; i < slotCount; i++) {
      var slot = slots[i];
      var c = slot.centers();
      for (int j = 0; j < slot.quadCount(); j++) {
        points[index].set(c[j * 3], c[j * 3 + 1], c[j * 3 + 2]);
        baseVertex[index] = bases == null ? index * 4 : bases[i] + j * 4;
        index++;
      }
    }
    x = X;
    y = Y;
    z = Z;
    for (int i = 0; i < count; i++) distance[i] = points[i].distanceSquared(x, y, z);
    sortGeometry(sameCount);
    initialized = true;
    markIndices();
  }

  /** A strict ordering is unique. Ties always use the original identity-seeded quicksort. */
  private void sortGeometry(boolean sameCount) {
    boolean strict = sameCount;
    for (int i = 1; i < count && strict; i++)
      strict = Float.compare(distance[order[i - 1]], distance[order[i]]) > 0;
    if (strict) {
      reusedGeometryOrders++;
      return;
    }
    for (int i = 0; i < count; i++) order[i] = i;
    IntArrays.quickSort(order, 0, count, this);
    geometrySorts++;
  }

  public boolean camera(float X, float Y, float Z) {
    if (initialized && X == x && Y == y && Z == z) return false;
    x = X;
    y = Y;
    z = Z;
    if (!initialized) return false;
    for (int i = 0; i < count; i++) distance[i] = points[i].distanceSquared(x, y, z);
    boolean valid = true;
    for (int i = 1; i < count && valid; i++) valid = distance[order[i - 1]] >= distance[order[i]];
    if (valid) return false;
    IntArrays.quickSort(order, 0, count, this);
    markIndices();
    return true;
  }

  private void markIndices() {
    boolean changed = count != lastPhysicalCount;
    if (lastPhysical.length < count) lastPhysical = Arrays.copyOf(lastPhysical, points.length);
    for (int i = 0; i < count; i++) {
      int at = baseVertex[order[i]];
      if (lastPhysical[i] != at) changed = true;
      lastPhysical[i] = at;
    }
    if (changed) revision++;
    lastPhysicalCount = count;
  }

  long indexRevision() {
    return revision;
  }

  @Override
  public int compare(int a, int b) {
    return Float.compare(distance[b], distance[a]);
  }

  public ByteBufferBuilder.Result indices(ByteBufferBuilder output, VertexFormat.IndexType type) {
    if (count == 0) return null;
    long address = output.reserve(count * 6 * type.bytes);
    for (int i = 0; i < count; i++) {
      int q = baseVertex[order[i]];
      for (int j = 0; j < 6; j++) {
        int k = q + (j == 0 || j == 5 ? 0 : j == 1 ? 1 : j == 4 ? 3 : 2);
        if (type == VertexFormat.IndexType.SHORT) MemoryUtil.memPutShort(address, (short) k);
        else MemoryUtil.memPutInt(address, k);
        address += type.bytes;
      }
    }
    return output.build();
  }

  public int count() {
    return count;
  }

  public int[] snapshot() {
    return Arrays.copyOf(order, count);
  }

  public void clear() {
    points = new Vector3f[0];
    distance = new float[0];
    order = new int[0];
    baseVertex = new int[0];
    count = 0;
    initialized = false;
    x = Float.NaN;
    lastPhysicalCount = -1;
    revision++;
  }
}
