package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.lwjgl.opengl.*;

/** Three bounded backing stores. Sparse writes only to a signalled store; busy stores are orphaned, never waited for. */
final class StreamedWaveMesh implements AutoCloseable {
  private static final class Store {
    int vao, vbo, ibo, bytes, configuredVbo;
    long revision = -1, indexRevision = -1, fence;
    ByteBuffer mapped;
  }

  private final Store[] stores = {new Store(), new Store(), new Store()};
  private final Store emergency = new Store();
  private Store current;
  private int cursor, count;
  private boolean closed;
  private VertexFormat.IndexType type;
  long vertexBytes, indexBytes;
  int partialCalls, fullUploads, busyFallbacks;

  private static boolean ready(Store s) {
    return GpuFence.ready(s.fence, "wave");
  }

  synchronized void update(
      SparseVertexArena arena,
      ByteBuffer indices,
      VertexFormat.IndexType indexType,
      int indexCount,
      long indexVersion) {
    RenderSystem.assertOnRenderThread();
    if (closed) throw new IllegalStateException("Wave mesh is closed");
    vertexBytes = indexBytes = 0;
    partialCalls = fullUploads = busyFallbacks = 0;
    Store chosen = null;
    for (int n = 0; n < stores.length; n++) {
      var s = stores[(cursor + n) % stores.length];
      if (ready(s)) {
        chosen = s;
        cursor = (cursor + n + 1) % stores.length;
        break;
      }
    }
    boolean orphan = chosen == null;
    if (orphan) {
      chosen = emergency;
      busyFallbacks++;
    }
    if (chosen.fence != 0) {
      GL32.glDeleteSync(chosen.fence);
      chosen.fence = 0;
    }
    if (chosen.vao == 0) {
      chosen.vao = GL30.glGenVertexArrays();
      chosen.vbo = GL15.glGenBuffers();
      chosen.ibo = GL15.glGenBuffers();
    }
    BufferUploader.invalidate();
    GlStateManager._glBindVertexArray(chosen.vao);
    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, chosen.vbo);
    boolean persistent =
        !orphan && (GL.getCapabilities().OpenGL44 || GL.getCapabilities().GL_ARB_buffer_storage);
    if (persistent) {
      if (chosen.mapped == null || chosen.bytes < arena.usedBytes()) {
        // Owned immutable storage must bypass Minecraft's Linux delete wrapper: it calls
        // glBufferData(0), which is illegal for immutable buffers.
        if (chosen.mapped != null) {
          GL15.glUnmapBuffer(GL15.GL_ARRAY_BUFFER);
          chosen.configuredVbo = 0;
          GL15.glDeleteBuffers(chosen.vbo);
          chosen.vbo = GL15.glGenBuffers();
          GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, chosen.vbo);
        }
        int bytes = 65536;
        while (bytes < arena.usedBytes()) bytes *= 2;
        int flags =
            ARBBufferStorage.GL_MAP_PERSISTENT_BIT
                | ARBBufferStorage.GL_MAP_COHERENT_BIT
                | GL30.GL_MAP_WRITE_BIT;
        ARBBufferStorage.glBufferStorage(GL15.GL_ARRAY_BUFFER, bytes, flags);
        chosen.mapped = GL30.glMapBufferRange(GL15.GL_ARRAY_BUFFER, 0, bytes, flags, null);
        if (chosen.mapped == null)
          throw new IllegalStateException("Persistent wave buffer mapping failed");
        chosen.bytes = bytes;
        chosen.revision = -1;
        fullUploads++;
      }
      long target = org.lwjgl.system.MemoryUtil.memAddress(chosen.mapped);
      var raw = arena.snapshot();
      long source = org.lwjgl.system.MemoryUtil.memAddress(raw);
      if (chosen.revision != arena.revision)
        for (var e : arena.entries())
          if (e.revision > chosen.revision && e.bytes > 0) {
            long offset = (long) e.quad * SparseVertexArena.QUAD_BYTES;
            org.lwjgl.system.MemoryUtil.memCopy(source + offset, target + offset, e.bytes);
            vertexBytes += e.bytes;
            partialCalls++;
          }
      // Coherent client writes are visible to subsequent draw commands; the signalled-store rule
      // prevents read/write overlap.
    } else {
      long changed = 0;
      int updates = 0;
      for (var e : arena.entries())
        if (e.revision > chosen.revision) {
          changed += e.bytes;
          updates++;
        }
      if (orphan
          || chosen.bytes != arena.usedBytes()
          || chosen.revision < 0
          || changed > arena.usedBytes() / 2
          || updates > 32) {
        var raw = arena.snapshot();
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, raw, GL15.GL_DYNAMIC_DRAW);
        chosen.bytes = raw.remaining();
        vertexBytes = chosen.bytes;
        fullUploads++;
      } else if (changed > 0) {
        for (var e : arena.entries())
          if (e.revision > chosen.revision && e.bytes > 0) {
            var raw = arena.snapshot();
            raw.position(e.quad * SparseVertexArena.QUAD_BYTES);
            raw.limit(raw.position() + e.bytes);
            GL15.glBufferSubData(
                GL15.GL_ARRAY_BUFFER, (long) e.quad * SparseVertexArena.QUAD_BYTES, raw);
            vertexBytes += e.bytes;
            partialCalls++;
          }
      }
    }
    chosen.revision = arena.revision;
    if (chosen.configuredVbo != chosen.vbo) {
      DefaultVertexFormat.PARTICLE.setupBufferState();
      chosen.configuredVbo = chosen.vbo;
    }
    GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, chosen.ibo);
    if (orphan || chosen.indexRevision != indexVersion) {
      GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, indices, GL15.GL_DYNAMIC_DRAW);
      indexBytes = indices.remaining();
      chosen.indexRevision = indexVersion;
    }
    current = chosen;
    type = indexType;
    count = indexCount;
    VertexBuffer.unbind();
  }

  synchronized void drawWithShader(
      Matrix4f view,
      Matrix4f projection,
      ShaderInstance shader,
      com.mojang.blaze3d.platform.Window window) {
    RenderSystem.assertOnRenderThread();
    if (current == null || count == 0) return;
    BufferUploader.invalidate();
    GlStateManager._glBindVertexArray(current.vao);
    shader.setDefaultUniforms(VertexFormat.Mode.QUADS, view, projection, window);
    shader.apply();
    RenderSystem.drawElements(VertexFormat.Mode.QUADS.asGLMode, count, type.asGLType);
    shader.clear();
    if (current.fence != 0) GL32.glDeleteSync(current.fence);
    current.fence = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
    VertexBuffer.unbind();
  }

  private record RetiredStore(int vao, int vbo, int ibo, long fence, boolean mapped) {
    void delete() {
      if (fence != 0) GL32.glDeleteSync(fence);
      if (mapped) {
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        GL15.glUnmapBuffer(GL15.GL_ARRAY_BUFFER);
      }
      if (vbo != 0) GL15.glDeleteBuffers(vbo);
      if (ibo != 0) RenderSystem.glDeleteBuffers(ibo);
      if (vao != 0) GL30.glDeleteVertexArrays(vao);
    }
  }

  @Override
  public synchronized void close() {
    if (closed) return;
    closed = true;
    var retired = new java.util.ArrayList<RetiredStore>();
    for (var s : new Store[] {stores[0], stores[1], stores[2], emergency}) {
      if (s.vao != 0 || s.vbo != 0 || s.ibo != 0 || s.fence != 0)
        retired.add(new RetiredStore(s.vao, s.vbo, s.ibo, s.fence, s.mapped != null));
      s.mapped = null;
      s.fence = 0;
      s.vao = s.vbo = s.ibo = s.bytes = 0;
    }
    current = null;
    count = 0;
    if (!retired.isEmpty()) RenderResources.release(() -> {
      RenderSystem.assertOnRenderThread();
      BufferUploader.invalidate();
      for (var s : retired) s.delete();
      GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
      VertexBuffer.unbind();
    });
  }
}
