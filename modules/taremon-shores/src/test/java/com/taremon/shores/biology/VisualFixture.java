package com.taremon.shores.biology;

import com.google.gson.*;
import java.util.*;
import java.io.*;

/** Offscreen fixture derives every plane from the actual Minecraft 1.21.1 template_seagrass JSON. */
final class VisualFixture {
  record Face(
      int group,
      int color,
      String texture,
      BiologyVisuals.Motion motion,
      float[] xyz,
      float[] uv) {}

  private static List<BiologyVisuals.ModelQuad> loadGrass() {
    try (var stream =
        Objects.requireNonNull(
            VisualFixture.class.getResourceAsStream("/biology/template_seagrass.json"))) {
      var model =
          net.minecraft.client.renderer.block.model.BlockModel.fromString(
              new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
      var out = new ArrayList<BiologyVisuals.ModelQuad>();
      for (var e : model.getElements())
        for (var entry : e.faces.entrySet()) {
          var info = net.minecraft.client.renderer.FaceInfo.fromFacing(entry.getKey());
          float[] shape = new float[6];
          shape[net.minecraft.client.renderer.FaceInfo.Constants.MIN_X] = e.from.x / 16;
          shape[net.minecraft.client.renderer.FaceInfo.Constants.MIN_Y] = e.from.y / 16;
          shape[net.minecraft.client.renderer.FaceInfo.Constants.MIN_Z] = e.from.z / 16;
          shape[net.minecraft.client.renderer.FaceInfo.Constants.MAX_X] = e.to.x / 16;
          shape[net.minecraft.client.renderer.FaceInfo.Constants.MAX_Y] = e.to.y / 16;
          shape[net.minecraft.client.renderer.FaceInfo.Constants.MAX_Z] = e.to.z / 16;
          float[] xyz = new float[12], uv = new float[8];
          for (int i = 0; i < 4; i++) {
            var v = info.getVertexInfo(i);
            xyz[i * 3] = shape[v.xFace];
            xyz[i * 3 + 1] = shape[v.yFace];
            xyz[i * 3 + 2] = shape[v.zFace];
            uv[i * 2] = entry.getValue().uv().getU(i) / 16;
            uv[i * 2 + 1] = entry.getValue().uv().getV(i) / 16;
          }
          out.add(new BiologyVisuals.ModelQuad(xyz, uv));
        }
      return List.copyOf(out);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static final List<BiologyVisuals.ModelQuad> GRASS_QUADS = loadGrass();
  static final BiologyVisuals.Seagrass GRASS = () -> GRASS_QUADS;

  static List<Face> zoo(int variant) {
    var out = new ArrayList<Face>();
    BiologyVisuals.zooplankter(
        variant,
        0,
        0,
        0,
        0,
        1,
        37,
        0,
        (g, c, t, m, xyz, uv) -> out.add(new Face(g, c, t, m, xyz, uv)));
    return out;
  }

  static List<Face> organism(boolean coral, float biomass, float condition, long seed) {
    var out = new ArrayList<Face>();
    BiologyVisuals.organism(
        new BiologyNetwork.Individual(
            new UUID(1, 2),
            (byte) (coral ? 1 : 0),
            seed,
            0,
            0,
            0,
            (byte) 1,
            biomass,
            condition,
            (byte) 0),
        GRASS,
        (g, c, t, m, xyz, uv) -> out.add(new Face(g, c, t, m, xyz, uv)));
    return out;
  }

  static List<Face> cell(BiologyNetwork.Cell c) {
    var out = new ArrayList<Face>();
    BiologyVisuals.cell(
        c, GRASS, (g, color, t, m, xyz, uv) -> out.add(new Face(g, color, t, m, xyz, uv)));
    return out;
  }

  static BiologyNetwork.Cell visual(float phyto, float zoo, float condition) {
    var c = BiologyTest.visual(phyto, zoo);
    return new BiologyNetwork.Cell(
        c.index(),
        c.revision(),
        c.waterMask(),
        c.seed(),
        c.salinity(),
        c.oxygen(),
        phyto,
        zoo,
        c.detritus(),
        c.abiotic(),
        c.condition(),
        c.potential(),
        c.composition(),
        condition,
        List.of());
  }
}
