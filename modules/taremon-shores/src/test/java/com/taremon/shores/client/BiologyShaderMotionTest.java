package com.taremon.shores.client;

import com.taremon.shores.biology.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import org.lwjgl.opengl.*;

@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="taremon.nativeGraphics", matches="true")
class BiologyShaderMotionTest {
  final OffscreenBiologySupport graphics = new OffscreenBiologySupport();
  @BeforeEach void start() throws Exception { graphics.start(); }
  @AfterEach void stop() throws Exception { graphics.stop(); }

  @Test void gpuMotionMatchesActualCpuLightingPositionsForBiomassAndEveryCoralFace() throws Exception {
    String source = Files.readString(Path.of("src/main/resources/assets/taremon_shores/shaders/core/biology.vsh"));
    String fog = new String(graphics.assets.getInputStream(graphics.assets.getEntry(
        "assets/minecraft/shaders/include/fog.glsl")).readAllBytes(), StandardCharsets.UTF_8);
    source = source.replace("#moj_import <fog.glsl>", fog.replaceAll("(?m)^#version.*$", ""))
        .replace("in vec3 Position;", "out vec3 capturedPosition;\nin vec3 Position;")
        .replace("vec4 cameraPosition=", "capturedPosition=pivot+p;vec4 cameraPosition=");
    int shader = GL20.glCreateShader(GL20.GL_VERTEX_SHADER), program = GL20.glCreateProgram();
    int vao = GL30.glGenVertexArrays(), buffer = GL15.glGenBuffers();
    try {
      GL20.glShaderSource(shader, source); GL20.glCompileShader(shader);
      assertEquals(GL11.GL_TRUE, GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS), GL20.glGetShaderInfoLog(shader));
      GL20.glAttachShader(program, shader);
      GL30.glTransformFeedbackVaryings(program, new CharSequence[] {"capturedPosition"}, GL30.GL_INTERLEAVED_ATTRIBS);
      GL20.glLinkProgram(program);
      assertEquals(GL11.GL_TRUE, GL20.glGetProgrami(program, GL20.GL_LINK_STATUS), GL20.glGetProgramInfoLog(program));
      GL20.glUseProgram(program); GL30.glBindVertexArray(vao);
      GL15.glBindBuffer(GL30.GL_TRANSFORM_FEEDBACK_BUFFER, buffer);
      GL15.glBufferData(GL30.GL_TRANSFORM_FEEDBACK_BUFFER, 12, GL15.GL_STREAM_READ);
      GL30.glBindBufferBase(GL30.GL_TRANSFORM_FEEDBACK_BUFFER, 0, buffer);
      GL11.glEnable(GL30.GL_RASTERIZER_DISCARD);
      int[] types = {1,2,3,4,5,6,97, 109, 110, 111, 112, 113, 114, 115, 116, 117, 118, 119, 120};
      for (int type : types) for (int time : new int[] {0, 17, 149}) {
        var m = new BiologyVisuals.Motion(type, 42, type<=6 ? 1.25f/127 : 0, 1, 2, 3);
        float x = 1.0625f, y = 2.03125f, z = 3.03125f;
        GL20.glVertexAttrib3f(GL20.glGetAttribLocation(program,"Position"), x, y, z);
        GL20.glVertexAttrib3f(GL20.glGetAttribLocation(program,"Normal"), type/127f, m.phaseCode()/127f, m.interaction());
        GL30.glVertexAttribI2i(GL20.glGetAttribLocation(program,"UV1"), m.pivot() & 65535, m.pivot() >>> 16);
        GL20.glUniform1f(GL20.glGetUniformLocation(program,"BioTime"), time);
        GL30.glBeginTransformFeedback(GL11.GL_POINTS); GL11.glDrawArrays(GL11.GL_POINTS,0,1); GL30.glEndTransformFeedback();
        float[] actual = new float[3]; GL15.glGetBufferSubData(GL30.GL_TRANSFORM_FEEDBACK_BUFFER,0,actual);
        double[] expected = BiologyMotion.position(x,y,z,m,time);
        for (int axis=0;axis<3;axis++) assertEquals(expected[axis],actual[axis],2e-5,
            "Production GPU/lighting mismatch type="+type+" time="+time+" axis="+axis);
      }
      assertEquals(GL11.GL_NO_ERROR, GL11.glGetError());
    } finally {
      GL11.glDisable(GL30.GL_RASTERIZER_DISCARD); GL20.glUseProgram(0);
      GL15.glDeleteBuffers(buffer); GL30.glDeleteVertexArrays(vao);
      GL20.glDeleteProgram(program); GL20.glDeleteShader(shader);
    }
  }
}
