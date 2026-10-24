package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.core.BlockPos;
import java.nio.*;
import java.util.*;
import org.lwjgl.system.MemoryUtil;

/** Exact per-block PARTICLE bytes; one globally sorted VBO, never region-wise transparency ordering. */
public final class WaveGeometryCache implements AutoCloseable {
  private final Map<BlockPos, Slot> slots = new HashMap<>();
  private final ByteBufferBuilder vertices = new ByteBufferBuilder(65536),
      indices = new ByteBufferBuilder(65536);
  private Slot[] ordered = new Slot[16];
  private int orderedCount;
  private int generation;
  public int regenerated, reused;
  public long vertexBytes, indexBytes;
  private final SparseVertexArena sparse = new SparseVertexArena();
  private int[] bases = new int[16];
  private VertexFormat.IndexType sparseType, lastSparseType;
  private ByteBufferBuilder.Result retainedIndices;
  private long lastOrderRevision = -1, sparseIndexVersion;

  public void begin() {
    Arrays.fill(ordered, 0, orderedCount, null);
    generation++;
    regenerated = 0;
    reused = 0;
    orderedCount = 0;
  }

  public Slot plan(
      BlockPos key,
      double floor,
      double top,
      double a,
      double b,
      double c,
      double d,
      int tint,
      int light,
      int walls,
      boolean foam,
      float shade,
      WaveSprite still,
      WaveSprite flow,
      double time,
      boolean shader) {
    return plan(
        key, floor, top, a, b, c, d, tint, light, walls, foam, shade, still, flow, time, shader,
        0L);
  }

  public Slot plan(
      BlockPos key,
      double floor,
      double top,
      double a,
      double b,
      double c,
      double d,
      int tint,
      int light,
      int walls,
      boolean foam,
      float shade,
      WaveSprite still,
      WaveSprite flow,
      double time,
      boolean shader,
      long joinSignature) {
    var slot = slots.computeIfAbsent(key, k -> new Slot());
    slot.seen = generation;
    if (orderedCount == ordered.length) ordered = Arrays.copyOf(ordered, ordered.length * 2);
    ordered[orderedCount++] = slot;
    double foamClock = foam && !shader ? time : 0;
    slot.changed =
        !slot.initialized
            || slot.joinSignature != joinSignature
            || slot.floor != floor
            || slot.top != top
            || slot.a != a
            || slot.b != b
            || slot.c != c
            || slot.d != d
            || slot.tint != tint
            || slot.light != light
            || slot.walls != walls
            || slot.foam != foam
            || slot.shade != shade
            || slot.still != still.identity()
            || slot.flow != flow.identity()
            || slot.foamClock != foamClock
            || foam && slot.shader != shader;
    if (slot.changed) {
      slot.joinSignature = joinSignature;
      slot.floor = floor;
      slot.top = top;
      slot.a = a;
      slot.b = b;
      slot.c = c;
      slot.d = d;
      slot.tint = tint;
      slot.light = light;
      slot.walls = walls;
      slot.foam = foam;
      slot.shade = shade;
      slot.still = still.identity();
      slot.flow = flow.identity();
      slot.foamClock = foamClock;
      slot.shader = shader;
      slot.initialized = true;
      slot.bytes = 0;
      slot.centersReady = false;
      regenerated++;
    } else reused++;
    return slot;
  }

  public MeshData assemble(
      Collection<BlockPos> order, WaveQuadOrder sorting, float eyeX, float eyeY, float eyeZ) {
    if (order.size() != orderedCount)
      throw new IllegalArgumentException("Unplanned wave geometry order");
    if (slots.size() != orderedCount) slots.values().removeIf(s -> s.seen != generation);
    int size = 0;
    for (int i = 0; i < orderedCount; i++) size += ordered[i].bytes;
    if (size == 0) {
      vertexBytes = indexBytes = 0;
      return null;
    }
    long address = vertices.reserve(size);
    ByteBuffer raw = MemoryUtil.memByteBuffer(address, size);
    for (int i = 0; i < orderedCount; i++) {
      var slot = ordered[i];
      raw.put(slot.data, 0, slot.bytes);
    }
    raw.flip();
    int count = size / 28;
    long sortStart = System.nanoTime();
    sorting.geometry(ordered, orderedCount, count, eyeX, eyeY, eyeZ);
    var type = VertexFormat.IndexType.least(count);
    var vb = vertices.build();
    ByteBufferBuilder.Result ib = null;
    try {
      ib = sorting.indices(indices, type);
      WaveDiagnostics.sortNs += System.nanoTime() - sortStart;
      var state =
          new MeshData.DrawState(
              DefaultVertexFormat.PARTICLE, count, count / 4 * 6, VertexFormat.Mode.QUADS, type);
      vertexBytes = size;
      indexBytes = (long) state.indexCount() * type.bytes;
      return new Data(vb, state, ib);
    } catch (Throwable error) {
      vb.close();
      if (ib != null) ib.close();
      throw error;
    }
  }

  public ByteBufferBuilder.Result cameraIndices(WaveQuadOrder sorting) {
    return sorting.indices(indices, VertexFormat.IndexType.least(sorting.count() * 4));
  }

  public int size() {
    return slots.size();
  }

  ByteBuffer sparseIndices(WaveQuadOrder sorting, float eyeX, float eyeY, float eyeZ) {
    if (slots.size() != orderedCount) slots.values().removeIf(s -> s.seen != generation);
    if (bases.length < orderedCount) bases = new int[ordered.length];
    sparse.begin();
    int count = 0;
    for (int i = 0; i < orderedCount; i++) {
      var slot = ordered[i];
      var entry = sparse.put(slot.sparseEntry, slot.data, slot.bytes, slot.changed);
      slot.sparseEntry = entry;
      bases[i] = entry.quad * 4;
      count += slot.bytes / 28;
    }
    sparse.finish();
    if (count == 0) {
      sorting.clear();
      return null;
    }
    sorting.geometry(ordered, orderedCount, count, bases, eyeX, eyeY, eyeZ);
    sparseType = VertexFormat.IndexType.least(sparse.usedBytes() / 28);
    vertexBytes = sparse.copiedBytes;
    indexBytes = (long) sorting.count() * 6 * sparseType.bytes;
    return retainedIndices(sorting);
  }

  SparseVertexArena sparseArena() {
    return sparse;
  }

  VertexFormat.IndexType sparseType() {
    return sparseType;
  }

  ByteBuffer sparseCameraIndices(WaveQuadOrder sorting) {
    return retainedIndices(sorting);
  }

  long sparseIndexVersion() {
    return sparseIndexVersion;
  }

  private ByteBuffer retainedIndices(WaveQuadOrder sorting) {
    if (retainedIndices == null
        || lastOrderRevision != sorting.indexRevision()
        || lastSparseType != sparseType) {
      if (retainedIndices != null) retainedIndices.close();
      retainedIndices = sorting.indices(indices, sparseType);
      lastOrderRevision = sorting.indexRevision();
      lastSparseType = sparseType;
      sparseIndexVersion++;
    }
    return retainedIndices.byteBuffer();
  }

  @Override
  public void close() {
    slots.clear();
    Arrays.fill(ordered, null);
    orderedCount = 0;
    vertices.close();
    if (retainedIndices != null) {
      retainedIndices.close();
      retainedIndices = null;
    }
    indices.close();
    sparse.close();
  }

  /** VertexBuffer.upload consumes these owned native results using the normal Minecraft API. */
  private static final class Data extends MeshData {
    private final ByteBufferBuilder.Result sorted;

    Data(ByteBufferBuilder.Result v, DrawState s, ByteBufferBuilder.Result i) {
      super(v, s);
      sorted = i;
    }

    @Override
    public ByteBuffer indexBuffer() {
      return sorted == null ? null : sorted.byteBuffer();
    }

    @Override
    public void close() {
      try {
        super.close();
      } finally {
        if (sorted != null) sorted.close();
      }
    }
  }

  public static final class Slot implements VertexConsumer {
    private byte[] data = new byte[112];
    private ByteBuffer buffer = ByteBuffer.wrap(data).order(ByteOrder.nativeOrder());
    private float[] centers = new float[0];
    private boolean centersReady;
    private int bytes, at, seen;
    public boolean changed;
    private SparseVertexArena.Entry sparseEntry;
    private long joinSignature;
    private boolean initialized, foam, shader;
    private double floor, top, a, b, c, d, foamClock;
    private int tint, light, walls;
    private float shade;
    private Object still, flow;

    int quadCount() {
      return bytes / 112;
    }

    float[] centers() {
      if (!centersReady) {
        int n = quadCount() * 3;
        if (centers.length < n) centers = new float[Math.max(n, centers.length * 2)];
        for (int q = 0; q < quadCount(); q++) {
          int a = q * 112, b = a + 56;
          centers[q * 3] = (buffer.getFloat(a) + buffer.getFloat(b)) / 2f;
          centers[q * 3 + 1] = (buffer.getFloat(a + 4) + buffer.getFloat(b + 4)) / 2f;
          centers[q * 3 + 2] = (buffer.getFloat(a + 8) + buffer.getFloat(b + 8)) / 2f;
        }
        centersReady = true;
      }
      return centers;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
      if (bytes + 28 > data.length) {
        data = Arrays.copyOf(data, Math.max(bytes + 28, data.length * 2));
        buffer = ByteBuffer.wrap(data).order(ByteOrder.nativeOrder());
      }
      at = bytes;
      bytes += 28;
      buffer.putFloat(at, x).putFloat(at + 4, y).putFloat(at + 8, z);
      return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
      data[at + 20] = (byte) r;
      data[at + 21] = (byte) g;
      data[at + 22] = (byte) b;
      data[at + 23] = (byte) a;
      return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
      buffer.putFloat(at + 12, u).putFloat(at + 16, v);
      return this;
    }

    @Override
    public VertexConsumer setUv2(int low, int high) {
      buffer.putShort(at + 24, (short) low).putShort(at + 26, (short) high);
      return this;
    }

    @Override
    public VertexConsumer setUv1(int a, int b) {
      return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
      return this;
    }
  }
}
