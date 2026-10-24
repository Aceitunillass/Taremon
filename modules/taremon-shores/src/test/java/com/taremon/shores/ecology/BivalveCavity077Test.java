package com.taremon.shores.ecology;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.*;
import com.taremon.shores.genetics.ShellPhenotypes;
import java.io.*;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class BivalveCavity077Test {
  private JsonObject resource(String path) {
    return JsonParser.parseReader(
            new InputStreamReader(getClass().getResourceAsStream("/assets/taremon_shores/" + path)))
        .getAsJsonObject();
  }

  @Test
  void everyAdultSoftBodyFitsAllFourClosedShellCavitiesWithoutRescaling() {
    for (var morph :
        new ShoreMorph[] {
          ShoreMorph.CLAM,
          ShoreMorph.MUSSEL,
          ShoreMorph.OYSTER,
          ShoreMorph.URCHIN,
          ShoreMorph.RAZOR_LIMPET
        }) {
      var fit = MorphFit.of(morph);
      float frame = MorphFit.nativeFrame(morph);
      assertEquals(1f, MorphFit.bodyScale(morph));
      var bones =
          resource("geo/" + morph.model + ".geo.json")
              .getAsJsonArray("minecraft:geometry")
              .get(0)
              .getAsJsonObject()
              .getAsJsonArray("bones");
      for (int variant = 0; variant < 4; variant++) {
        var voxels =
            resource(
                    "shell_growth/"
                        + ShellPhenotypes.geometryKind(
                            morph.shell, Character.toString((char) ('A' + variant)))
                        + ".json")
                .getAsJsonArray("voxels");
        for (var raw : bones) {
          var bone = raw.getAsJsonObject();
          if (!java.util.Set.of("body", "face").contains(bone.get("name").getAsString())) continue;
          for (var part : bone.getAsJsonArray("cubes")) {
            var c = part.getAsJsonObject();
            var o = c.getAsJsonArray("origin");
            var n = c.getAsJsonArray("size");
            double x = -(o.get(0).getAsDouble() + n.get(0).getAsDouble()) / 16 - .5 * frame,
                y = o.get(1).getAsDouble() / 16 + fit.bodyY() * frame,
                z = o.get(2).getAsDouble() / 16 + fit.bodyZ() * frame;
            var body =
                new AABB(
                    x,
                    y,
                    z,
                    x + n.get(0).getAsDouble() / 16,
                    y + n.get(1).getAsDouble() / 16,
                    z + n.get(2).getAsDouble() / 16);
            for (var fragment : voxels) {
              var v = fragment.getAsJsonObject();
              if (v.has("pearl") && v.get("pearl").getAsBoolean()) continue;
              var a = v.getAsJsonArray("from");
              var b = v.getAsJsonArray("to");
              var wall =
                  new AABB(
                      a.get(0).getAsDouble() / 16 - .5,
                      a.get(1).getAsDouble() / 16,
                      a.get(2).getAsDouble() / 16 - .5,
                      b.get(0).getAsDouble() / 16 - .5,
                      b.get(1).getAsDouble() / 16,
                      b.get(2).getAsDouble() / 16 - .5);
              if (wall.getXsize() == 0 || wall.getYsize() == 0 || wall.getZsize() == 0) continue;
              double overlap = Math.min(body.maxX, wall.maxX) - Math.max(body.minX, wall.minX);
              double dy = Math.min(body.maxY, wall.maxY) - Math.max(body.minY, wall.minY);
              double dz = Math.min(body.maxZ, wall.maxZ) - Math.max(body.minZ, wall.minZ);
              assertFalse(
                  overlap > 1e-6 && dy > 1e-6 && dz > 1e-6,
                  morph + " variant " + variant + " soft tissue crosses closed shell");
            }
          }
        }
      }
    }
  }
}
