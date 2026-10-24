package com.taremon.shores.expansion;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.fauna.*;
import com.taremon.anchorlib.environmentmodule.ocean.WaterInventory;
import com.taremon.anchorlib.biology.genetics.Genome17;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import com.google.gson.*;

public class Expansion326Test {
  @Test
  void separateGuildsAndFourZooidMorphs() {
    ShoreGuilds.bootstrap();
    assertSame(ShoreGuilds.CNIDARIAN, CnidarianMorph.BARNACLE_COLONY.guild());
    assertEquals(4, Arrays.stream(FaunaMorph.values()).filter(FaunaMorph::zooid).count());
    var g =
        Set.of(
            ShoreGuilds.ZOOID,
            ShoreGuilds.FORAGER_FISH,
            ShoreGuilds.HAGFISH,
            ShoreGuilds.BLUE_WHALE,
            ShoreGuilds.STINGRAY);
    assertEquals(5, g.size());
    for (var guild : g) assertFalse(Arrays.asList(ShoreGuilds.values()).contains(guild));
  }

  @Test
  void barnacleFoodAndSaltArePaidExactlyOnce() {
    var c = new CellResources(3);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.oxygen = .8;
    c.phyto = 2;
    c.detritus = 3;
    c.abiotic = 7;
    c.zoo = 11;
    c.hydrology.survey(.5, 27, 0, 0);
    var b = new ModularFeeding();
    b.hunger = .9;
    double before = c.mass() + b.mass(), phyto = c.phyto;
    double paid = SettlementFilterFeeding.filter(b, c, 20, true);
    assertTrue(paid > 0);
    assertEquals(phyto - paid * .8, c.phyto, 1e-12);
    double rejected = paid - (paid * .8 * .8 + paid * .2 * .45) - paid * .0003;
    assertEquals(3 - paid * .2 + rejected * .9, c.detritus, 1e-12);
    assertEquals(7 + rejected * .1, c.abiotic, 1e-12);
    assertEquals(11, c.zoo);
    assertEquals(before, c.mass() + b.mass() + c.hydrology.pendingBiogenicSalt, 1e-10);
    assertEquals(paid * .0003, c.hydrology.pendingBiogenicSalt, 1e-12);
    b.retracted = true;
    assertEquals(0, SettlementFilterFeeding.filter(b, c, 20, true));
  }

  @Test
  void queuedSaltPersistsAndUsesExistingInventoryDilution() {
    var w = new WaterInventory();
    double s = w.survey(.4, 27, 0, 0);
    assertEquals(.01, w.queueBiogenicSalt(s, .01), 1e-12);
    var copy = new WaterInventory();
    copy.load(w.save());
    assertEquals(.01, copy.pendingBiogenicSalt, 1e-12);
    double grown = copy.exchange(s, 20, 0, 0, .5, false, 0);
    assertEquals(.4 + .01 / 27, grown, 1e-12);
    assertEquals(0, copy.pendingBiogenicSalt);
    assertEquals(grown * 27 / 30, copy.receiveFresh(grown, 3), 1e-12);
    assertEquals(0, new WaterInventory().queueBiogenicSalt(.5, 1));
  }

  @Test
  void relativeHostFrameDoesNotSlideDuringTurning() {
    var p = new Vec3(.3, 1, -.8);
    var origin = new Vec3(10, 20, 30);
    for (int yaw = 0; yaw < 360; yaw += 15) {
      var world = ColonialHost.toWorld(p, origin, yaw);
      assertEquals(p.length(), world.distanceTo(origin), 1e-12);
      var back = ColonialHost.toWorld(world.subtract(origin), Vec3.ZERO, 360 - yaw);
      assertEquals(p.x, back.x, 1e-12);
      assertEquals(p.z, back.z, 1e-12);
    }
  }

  @Test
  void fourMorphCohortKeepsIdentityAndFiniteMassAcrossReload() {
    var g = Genome17.baseline();
    var b =
        new BroodRecord(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            BroodRecord.Kind.ZOOID,
            g,
            g,
            4,
            .8,
            true);
    b.development = 1;
    var weights = new LinkedHashMap<FaunaMorph, Double>();
    for (var m : FaunaMorph.values()) if (m.zooid()) weights.put(m, 1.);
    double mass = 0;
    for (int i = 0; i < 4; i++) {
      var birth = b.next(weights).orElseThrow();
      assertEquals(birth, BroodRecord.load(b.save()).next(weights).orElseThrow());
      assertTrue(birth.morph().guild() == ShoreGuilds.ZOOID);
      mass += birth.mass();
      b.consume(birth);
    }
    assertEquals(.8, mass, 1e-12);
    assertEquals(0, b.mass, 1e-12);
  }

  private JsonObject asset(String name) throws Exception {
    try (var s = getClass().getResourceAsStream("/assets/taremon_shores/" + name)) {
      assertNotNull(s, name);
      return JsonParser.parseString(
              new String(s.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))
          .getAsJsonObject();
    }
  }

  @Test
  void exactNativeWhaleLengthsAndAllRuntimeResources() throws Exception {
    for (boolean baby : new boolean[] {false, true}) {
      var g =
          asset("geo/blue_whale" + (baby ? "_baby" : "") + ".geo.json")
              .getAsJsonArray("minecraft:geometry")
              .get(0)
              .getAsJsonObject();
      double lo = 1e9, hi = -1e9;
      for (var b : g.getAsJsonArray("bones")) {
        var bone = b.getAsJsonObject();
        if (!bone.has("cubes")) continue;
        for (var q : bone.getAsJsonArray("cubes")) {
          var c = q.getAsJsonObject();
          double z = c.getAsJsonArray("origin").get(2).getAsDouble();
          lo = Math.min(lo, z);
          hi = Math.max(hi, z + c.getAsJsonArray("size").get(2).getAsDouble());
        }
      }
      assertEquals(baby ? 3.75 : 7, (hi - lo) / 16, 1e-12);
    }
    for (var m : FaunaMorph.values())
      if (m.pelagicForaging())
        for (var age : List.of("", "_baby")) {
          String key = m.key() + age;
          asset("geo/" + key + ".geo.json");
          asset("geo/carcass/" + key + ".geo.json");
          asset("geo/remains/" + key + ".geo.json");
          var clips = asset("animations/" + key + ".animation.json").getAsJsonObject("animations");
          for (var clip : List.of("idle", "court", "rest", "death")) assertTrue(clips.has(clip));
          for (int a = 0; a < 26; a++)
            try (var in =
                getClass()
                    .getResourceAsStream(
                        "/assets/taremon_shores/textures/entity/" + key + "_p" + a + ".png")) {
              assertNotNull(in, key + " allele=" + a);
            }
        }
  }

  @Test
  void realGeckoLibLoaderBakesEveryNewModelAndAnimation() throws Exception {
    var root = java.nio.file.Path.of("src/main/resources/assets/taremon_shores");
    net.minecraft.server.packs.resources.ResourceManager resources =
        (net.minecraft.server.packs.resources.ResourceManager)
            java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class[] {net.minecraft.server.packs.resources.ResourceManager.class},
                (proxy, method, args) -> {
                  if (method.getName().equals("getResource")
                      || method.getName().equals("getResourceOrThrow")) {
                    var id = (net.minecraft.resources.ResourceLocation) args[0];
                    var file = root.resolve(id.getPath());
                    if (!java.nio.file.Files.exists(file)) return java.util.Optional.empty();
                    var resource =
                        new net.minecraft.server.packs.resources.Resource(
                            (net.minecraft.server.packs.PackResources) null,
                            () -> java.nio.file.Files.newInputStream(file));
                    return method.getName().equals("getResource")
                        ? java.util.Optional.of(resource)
                        : resource;
                  }
                  throw new UnsupportedOperationException(method.getName());
                });
    for (var folder : List.of("geo", "animations"))
      try (var files = java.nio.file.Files.walk(root.resolve(folder))) {
        for (var file : files.filter(java.nio.file.Files::isRegularFile).toList()) {
          var name = file.getFileName().toString();
          if (!List.of(
                  "blue_whale",
                  "stingray",
                  "forager_fish",
                  "hagfish",
                  "zooid_",
                  "barnacle_",
                  "shore_crab",
                  "hermit_crab",
                  "cnidarian_")
              .stream()
              .anyMatch(name::startsWith)) continue;
          // Minecraft resource paths use '/' on every OS, including Windows.
          String resourcePath = root.relativize(file).toString().replace('\\', '/');
          var id =
              net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                  "taremon_shores", resourcePath);
          if (folder.equals("geo")) {
            var model = software.bernie.geckolib.loading.FileLoader.loadModelFile(id, resources);
            var tree = software.bernie.geckolib.loading.object.GeometryTree.fromModel(model);
            assertNotNull(
                new software.bernie.geckolib.loading.object.BakedModelFactory.Builtin()
                    .constructGeoModel(tree),
                file.toString());
          } else {
            var baked =
                software.bernie.geckolib.loading.FileLoader.loadAnimationsFile(id, resources);
            assertNotNull(baked, file.toString());
            assertFalse(baked.animations().isEmpty(), file.toString());
            for (var clip :
                asset(resourcePath).getAsJsonObject("animations").keySet())
              assertNotNull(baked.getAnimation(clip), file + " / " + clip);
          }
        }
      }
  }
}
