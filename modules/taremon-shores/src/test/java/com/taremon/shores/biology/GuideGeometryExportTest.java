package com.taremon.shores.biology;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.*;
import com.taremon.shores.ecology.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class GuideGeometryExportTest {
  @Test
  void exportsProductionQuads() throws Exception {
    var document = new JsonObject();
    for (var key :
        List.of(
            "boring_sponge",
            "boring_sponge/young",
            "reef_symbiont",
            "ulva",
            "ulva/young",
            "fucus",
            "fucus/young",
            "palmaria",
            "palmaria/young",
            "codium",
            "codium/young",
            "dictyota",
            "dictyota/young",
            "corallina",
            "corallina/young",
            "cladophora",
            "cladophora/young",

            "branching_coral_prototype",
            "branching_coral_prototype/young",
            "phytoplankton",
            "zooplankton")) {
      int count=key.equals("boring_sponge")||key.equals("boring_sponge/young")||key.equals("reef_symbiont")?1:key.startsWith("branching_coral")?5:26;
      for(int phenotype=0;phenotype<count;phenotype++) {
      var faces = new JsonArray();
      BiologyVisuals.Quad out =
          (group, color, texture, motion, xyz, uv) -> {
            var row = new JsonObject();
            row.addProperty("color", color);
            row.addProperty("texture", texture);
            var a = new JsonArray();
            for (float v : xyz) a.add(v);
            row.add("xyz", a);
            a = new JsonArray();
            for (float v : uv) a.add(v);
            row.add("uv", a);
            faces.add(row);
          };
      if (key.startsWith("boring_sponge"))
        BiologyVisuals.box(
            0,
            0xffd9bd67,
            "minecraft:block/sponge",
            new BiologyVisuals.Motion(0, 0, 0, 0, 0, 0),
            0,
            0,
            0,
            .25f,
            63,
            -1,
            out);
      else if (key.equals("zooplankton")) BiologyVisuals.zooplankter(phenotype, 0, 0, 0, 0, 1, 0, 0, out);
      else if (key.equals("phytoplankton")) {
        var variants = new ArrayList<Float>(Collections.nCopies(26, 0f));
        variants.set(phenotype, 1f);
        var cell =
            new BiologyNetwork.Cell(
                0,
                0,
                (1 << 27) - 1,
                42,
                .5f,
                .8f,
                2,
                0,
                0,
                0,
                1,
                1,
                0,
                1,
                List.of(),
                BiologyNetwork.State.DEFAULT,
                BiologyNetwork.State.DEFAULT,
                variants);
        BiologyVisuals.cell(
            cell,
            VisualFixture.GRASS,
            List.of(),
            new BiomassVisibility.Appearance(5, 0, 0, 15),
            out);
      } else {
        boolean
            algae = key.startsWith("ulva") || key.startsWith("fucus") || key.startsWith("palmaria") || key.startsWith("codium") || key.startsWith("dictyota") || key.startsWith("corallina") || key.startsWith("cladophora"),
            young = key.endsWith("/young");
        int kind = key.equals("reef_symbiont") ? 4 : algae ? (young ? 2 : 0) : (young ? 3 : 1),
            morph = algae ? AlgalMorph.valueOf(key.replace("/young", "").toUpperCase(Locale.ROOT)).ordinal() : 0;
        var organism =
            new BiologyNetwork.Individual(
                new UUID(17, 41),
                (byte) kind,
                42,
                0,
                0,
                0,
                (byte) 1,
                1,
                1,
                (byte) phenotype,
                1,
                (byte) morph, algae && !young ? 65535 : -1);
        if(algae && !young) {
          for(int site=0;site<16;site++) {
            var plotFaces=new JsonArray();
            // Reuse the same production emitter and exported records, never an independent model.
            final var tileFaces=plotFaces;
            BiologyVisuals.Quad tileOut=(g,c,t,m,x,u)-> {
              var row=new JsonObject();row.addProperty("color",c);row.addProperty("texture",t);
              var a=new JsonArray();for(float value:x)a.add(value);row.add("xyz",a);
              a=new JsonArray();for(float value:u)a.add(value);row.add("uv",a);tileFaces.add(row);
            };
            BiologyVisuals.organism(new BiologyNetwork.Individual(organism.id(),organism.kind(),organism.seed(),
                organism.x(),organism.y(),organism.z(),organism.face(),organism.biomass(),organism.condition(),
                organism.phenotype(),organism.symbiontHealth(),organism.algalMorph(),1<<site),VisualFixture.GRASS,tileOut);
            document.add(key+"#"+phenotype+"@"+site,plotFaces);
          }
        }
        BiologyVisuals.organism(organism, VisualFixture.GRASS, out);
      }
      assertFalse(faces.isEmpty(), key);
      document.add(key+"#"+phenotype,faces);
      if(phenotype==0)document.add(key, faces);
      }
    }
    var frames = new JsonObject();
    for (var m : ShoreMorph.values()) {
      var f = MorphFit.of(m);
      var row = new JsonObject();
      var xyz = new JsonArray();
      xyz.add(-.5f * MorphFit.nativeFrame(m));
      xyz.add(f.bodyY() * MorphFit.nativeFrame(m));
      xyz.add(f.bodyZ() * MorphFit.nativeFrame(m));
      row.add("body", xyz);
      row.addProperty("shellY", f.shellAttachY());
      frames.add(m.name().toLowerCase(Locale.ROOT), row);
    }
    document.add("@frames", frames);
    var path = Path.of("build/reports/guide/procedural.json");
    Files.createDirectories(path.getParent());
    Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(document));
  }
}
