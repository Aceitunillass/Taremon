package com.taremon.anchorlib.environmentmodule.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;
import java.nio.FloatBuffer;

/** One immutable cloud VBO. Triple-buffered exact coordinate packets and transparent index ordering. */
final class CloudGpuMesh implements AutoCloseable {
  private static final class Store {
    int vao, ibo, parametersBuffer;
    boolean configured;
    long fence, parameters = -1, indices = -1;
  }

  private final Store[] stores = {new Store(), new Store(), new Store()};
  private Store current;
  private ShaderInstance boundShader;
  private int vbo, cursor;
  private boolean closed;
  private FloatBuffer packet;
  long vertexUploads, parameterBytes, indexBytes, busyFallbacks;

  private static boolean ready(Store s) {
    return GpuFence.ready(s.fence, "cloud");
  }

  synchronized void draw(
      CloudMeshPlan plan,
      Matrix4f view,
      Matrix4f projection,
      ShaderInstance shader,
      com.mojang.blaze3d.platform.Window window) {
    RenderSystem.assertOnRenderThread();
    if (closed) throw new IllegalStateException("Cloud mesh is closed");
    if (plan.count == 0) return;
    int previousGeneric = GL11.glGetInteger(GL31.GL_UNIFORM_BUFFER_BINDING);
    if (vbo == 0) {
      vbo = GL15.glGenBuffers();
      GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
      GL15.glBufferData(GL15.GL_ARRAY_BUFFER, plan.vertices.duplicate(), GL15.GL_STATIC_DRAW);
      vertexUploads++;
      packet = MemoryUtil.memAllocFloat(plan.parameters.length);
    }
    boolean update =
        current == null
            || current.parameters != plan.parameterRevision
            || current.indices != plan.indexRevision;
    if (update) {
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
        chosen = stores[cursor];
        cursor = (cursor + 1) % stores.length;
        busyFallbacks++;
      }
      if (chosen.fence != 0) {
        GL32.glDeleteSync(chosen.fence);
        chosen.fence = 0;
      }
      if (chosen.vao == 0) {
        chosen.vao = GL30.glGenVertexArrays();
        chosen.ibo = GL15.glGenBuffers();
        chosen.parametersBuffer = GL15.glGenBuffers();
      }
      BufferUploader.invalidate();
      GlStateManager._glBindVertexArray(chosen.vao);
      GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
      if (!chosen.configured) {
        DefaultVertexFormat.POSITION_COLOR.setupBufferState();
        chosen.configured = true;
      }
      GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, chosen.ibo);
      if (chosen.indices != plan.indexRevision || orphan) {
        var raw = plan.indexBytes();
        GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, raw, GL15.GL_DYNAMIC_DRAW);
        indexBytes += raw.remaining();
        chosen.indices = plan.indexRevision;
      }
      if (chosen.parameters != plan.parameterRevision || orphan) {
        packet.clear();
        packet.put(plan.parameters).flip();
        GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, chosen.parametersBuffer);
        if (chosen.parameters < 0 || orphan)
          GL15.glBufferData(GL31.GL_UNIFORM_BUFFER, 195L * 64, GL15.GL_DYNAMIC_DRAW);
        GL15.glBufferSubData(GL31.GL_UNIFORM_BUFFER, 0, packet);
        parameterBytes += plan.parameters.length * 4L;
        chosen.parameters = plan.parameterRevision;
      }
      current = chosen;
    }
    BufferUploader.invalidate();
    GlStateManager._glBindVertexArray(current.vao);
    if (boundShader != shader) {
      int block = GL31.glGetUniformBlockIndex(shader.getId(), "CloudData");
      GL31.glUniformBlockBinding(shader.getId(), block, 0);
      boundShader = shader;
    }
    int previous = GL30.glGetIntegeri(GL31.GL_UNIFORM_BUFFER_BINDING, 0);
    long previousStart = previous == 0 ? 0 : GL32.glGetInteger64i(GL31.GL_UNIFORM_BUFFER_START, 0),
        previousSize = previous == 0 ? 0 : GL32.glGetInteger64i(GL31.GL_UNIFORM_BUFFER_SIZE, 0);
    GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER, 0, current.parametersBuffer);
    shader.getUniform("CloudCount").set(plan.clouds.size());
    shader.setDefaultUniforms(VertexFormat.Mode.QUADS, view, projection, window);
    shader.apply();
    RenderSystem.drawElements(
        VertexFormat.Mode.QUADS.asGLMode, plan.count * 6, plan.indexType.asGLType);
    shader.clear();
    if (previous == 0) GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER, 0, 0);
    else GL30.glBindBufferRange(GL31.GL_UNIFORM_BUFFER, 0, previous, previousStart, previousSize);
    GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, previousGeneric);
    if (current.fence != 0) GL32.glDeleteSync(current.fence);
    current.fence = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
    VertexBuffer.unbind();
  }

  private record RetiredStore(int vao, int ibo, int parametersBuffer, long fence) {
    void delete() {
      if (fence != 0) GL32.glDeleteSync(fence);
      if (ibo != 0) RenderSystem.glDeleteBuffers(ibo);
      if (vao != 0) GL30.glDeleteVertexArrays(vao);
      if (parametersBuffer != 0) RenderSystem.glDeleteBuffers(parametersBuffer);
    }
  }

  @Override
  public synchronized void close() {
    if (closed) return;
    closed = true;
    var retired = new java.util.ArrayList<RetiredStore>();
    for (var s : stores) {
      if (s.vao != 0 || s.ibo != 0 || s.parametersBuffer != 0 || s.fence != 0)
        retired.add(new RetiredStore(s.vao, s.ibo, s.parametersBuffer, s.fence));
      s.fence = 0;
      s.ibo = s.vao = s.parametersBuffer = 0;
    }
    int retiredVbo = vbo;
    vbo = 0;
    if (packet != null) {
      MemoryUtil.memFree(packet);
      packet = null;
    }
    current = null;
    boundShader = null;
    if (retiredVbo != 0 || !retired.isEmpty()) RenderResources.release(() -> {
      RenderSystem.assertOnRenderThread();
      BufferUploader.invalidate();
      for (var s : retired) s.delete();
      if (retiredVbo != 0) RenderSystem.glDeleteBuffers(retiredVbo);
      VertexBuffer.unbind();
    });
  }
}
