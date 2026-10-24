package com.taremon.shores.biology;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.nio.file.*;
import com.google.gson.*;
import com.taremon.shores.client.BiologyClient;
import com.taremon.anchorlib.environment.CellKey3D;
import com.taremon.anchorlib.environment.MarineCellGrid;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.buffer.Unpooled;

class BiologyPopulationTest {
  private CellResources wet() {
    var c = new CellResources(17);
    c.aquatic = c.known = true;
    return c;
  }

  private BiologyNetwork.Cell mixed(long seed) {
    var c = BiologyTest.visual(1000, 1000);
    var coral =
        new BiologyNetwork.Individual(new UUID(1, 1), (byte) 1, 591, 0, 0, 0, (byte) 1, 12, 1);
    var algae =
        new BiologyNetwork.Individual(
            new UUID(1, 2), (byte) 0, 71, .875f, 0, .875f, (byte) 1, 2, 1, (byte) 0, 1, (byte) 0);
    return new BiologyNetwork.Cell(
        c.index(),
        1,
        c.waterMask(),
        seed,
        .5f,
        .65f,
        1000,
        1000,
        1000,
        1000,
        .8f,
        .6f,
        .5f,
        1,
        List.of(coral, algae));
  }

  private BiologyNetwork.Cell neighbor(BiologyNetwork.Cell c) {
    int index =
        MarineCellGrid.index(CellKey3D.neighbor(MarineCellGrid.keyAtIndex(c.index()), 0, 1));
    return new BiologyNetwork.Cell(
        index,
        c.revision(),
        c.waterMask(),
        c.seed() + 1,
        c.salinity(),
        c.oxygen(),
        c.phyto(),
        c.zoo(),
        c.detritus(),
        c.abiotic(),
        c.condition(),
        c.potential(),
        c.composition(),
        c.phytoCondition(),
        List.of());
  }

  private Map<Integer, List<VisualFixture.Face>> particles(List<VisualFixture.Face> faces) {
    var objects = new LinkedHashMap<Integer, List<VisualFixture.Face>>();
    for (var f : faces)
      if (f.group() > 0) objects.computeIfAbsent(f.motion().pivot(), k -> new ArrayList<>()).add(f);
    return objects;
  }

  private BiologyLayout.Bounds animated(List<VisualFixture.Face> faces, double time) {
    double[] b = {1e9, 1e9, 1e9, -1e9, -1e9, -1e9};
    for (var f : faces)
      for (int v = 0; v < 4; v++) {
        var p =
            BiologyMotion.position(
                f.xyz()[v * 3], f.xyz()[v * 3 + 1], f.xyz()[v * 3 + 2], f.motion(), time);
        for (int a = 0; a < 3; a++) {
          b[a] = Math.min(b[a], p[a]);
          b[a + 3] = Math.max(b[a + 3], p[a]);
        }
      }
    return new BiologyLayout.Bounds(b[0], b[1], b[2], b[3], b[4], b[5]);
  }

  @Test
  void happinessRespondsGraduallyToComfortAndPredationAndPersists() {
    var happy = wet();
    var afraid = wet();
    happy.zoo = afraid.zoo = 20;
    afraid.zooBehavior.pressure = 1;
    for (int i = 0; i < 20; i++) {
      happy.zooBehavior.advance(true, 20, true, 1, .1, 20);
      afraid.zooBehavior.advance(true, 20, true, 1, 0, 20);
    }
    assertTrue(happy.zooBehavior.happiness > afraid.zooBehavior.happiness);
    assertTrue(happy.zooBehavior.happiness <= 1 && afraid.zooBehavior.happiness >= 0);
    assertEquals(happy.save(), CellResources.load(happy.save()).save());
  }

  @Test
  void migratedHappinessIsWeightedByActuallyPaidMass() {
    var a = wet();
    var b = wet();
    a.zoo = 20;
    b.zoo = 10;
    a.zooBehavior.happiness = .2;
    b.zooBehavior.happiness = .8;
    assertEquals(10, PlanktonMigration.transfer(a, b, true, .5));
    assertEquals(.5, b.zooBehavior.happiness, 1e-9);
    var empty = wet();
    PlanktonMigration.transfer(a, empty, true, 1);
    assertEquals(.2, empty.zooBehavior.happiness, 1e-9);
  }

  @Test
  void oldHealthTagsCannotKillBiomassOrReplaceItsProgress() {
    var c = wet();
    c.zoo = 20;
    var tag = c.save();
    tag.getCompound("ZooBehavior").remove("Happiness");
    tag.getCompound("ZooBehavior").putDouble("Health", 0);
    var restored = CellResources.load(tag);
    assertEquals(.8, restored.zooBehavior.happiness);
    restored.advance(20, true, 1, .5);
    assertTrue(restored.zoo > 19);
    assertFalse(restored.save().getCompound("ZooBehavior").contains("Health"));
  }

  @Test
  void consumptionProgressAndDensityUseTheSamePoolWithoutASecondCounter() {
    var c = wet();
    c.zoo = 20;
    double full = CellResources.normalize(c.zoo);
    c.consume(CellResources.Resource.ZOOPLANKTON, 10);
    assertTrue(CellResources.normalize(c.zoo) < full);
    assertEquals(CellResources.normalize(c.zoo) * 6, BiologyVisuals.density(c.zoo, 6));
    c.consume(CellResources.Resource.ZOOPLANKTON, 100);
    assertEquals(0, CellResources.normalize(c.zoo));
    assertEquals(0, BiologyVisuals.density(c.zoo, 6));
    assertEquals(0, c.zoo);
  }

  @Test
  void visualGeometryCannotChangeBiomassStatsIdsOrSaveLoad() {
    var c = wet();
    c.zoo = c.phyto = 100;
    var saved = c.save();
    VisualFixture.cell(mixed(3));
    assertEquals(saved, c.save());
  }

  @Test
  void eightSmallSpeciesUseRealPixelsAndDistinctUnscaledGeometry() {
    var seen = new HashSet<String>();
    for (int variant = 4; variant < 12; variant++) {
      var faces = VisualFixture.zoo(variant);
      assertFalse(faces.isEmpty());
      assertTrue(faces.size() < 80);
      for (var f : faces)
        for (int v = 0; v < 4; v++) {
          double edge = 0;
          for (int axis = 0; axis < 3; axis++)
            edge += Math.pow(f.xyz()[v * 3 + axis] - f.xyz()[((v + 1) % 4) * 3 + axis], 2);
          assertEquals(1.0 / 256, edge, 1e-9);
        }
      seen.add(faces.stream().map(f -> Arrays.toString(f.xyz())).toList().toString());
    }
    assertEquals(8, seen.size());
  }

  @Test
  void actionPosesDifferAndRestIsQuieterThanSwimming() {
    var f = VisualFixture.zoo(3).get(0);
    var poses = new HashSet<String>();
    for (int action = 0; action < 6; action++) {
      var m = f.motion().action(action);
      poses.add(Arrays.toString(BiologyMotion.position(f.xyz()[0], f.xyz()[1], f.xyz()[2], m, 17)));
      assertTrue(m.phaseCode() >= 0 && m.phaseCode() <= 95);
    }
    assertEquals(6, poses.size());
    double rest = 0, swim = 0;
    for (int t = 1; t < 50; t++) {
      var r = BiologyMotion.position(0, 0, 0, f.motion().action(4), t);
      var s = BiologyMotion.position(0, 0, 0, f.motion().action(2), t);
      rest += Math.abs(r[1]);
      swim += Math.abs(s[1]);
    }
    assertTrue(rest < swim * .3);
  }

  @Test
  void allSweptEnvelopesContainAllActionsAndAppendages() {
    for (int variant = 0; variant < 12; variant++)
      for (int turn = 0; turn < 4; turn++) {
        int yaw = variant < 4 ? turn : 0;
        var envelope = BiologyVisuals.envelope(variant, yaw, variant < 8);
        var faces = new ArrayList<VisualFixture.Face>();
        BiologyVisuals.zooplankter(
            variant,
            yaw,
            0,
            0,
            0,
            1,
            79,
            variant < 8 ? .32f : 0,
            (g, c, t, m, xyz, uv) -> faces.add(new VisualFixture.Face(g, c, t, m, xyz, uv)));
        for (int action = 0; action < 6; action++)
          for (int time = 0; time < 400; time += 19)
            for (var f : faces)
              for (int v = 0; v < 4; v++) {
                var pos =
                    BiologyMotion.position(
                        f.xyz()[v * 3],
                        f.xyz()[v * 3 + 1],
                        f.xyz()[v * 3 + 2],
                        f.motion().action(action),
                        time);
                assertTrue(
                    pos[0] >= envelope.x0() - 1e-6
                        && pos[0] <= envelope.x1() + 1e-6
                        && pos[1] >= envelope.y0() - 1e-6
                        && pos[1] <= envelope.y1() + 1e-6
                        && pos[2] >= envelope.z0() - 1e-6
                        && pos[2] <= envelope.z1() + 1e-6,
                    "variant "
                        + variant
                        + " action "
                        + action
                        + " envelope "
                        + envelope
                        + " pos "
                        + Arrays.toString(pos));
              }
      }
  }

  @Test
  void aggregatePatchStaysInsideReservedEnvelopeInEveryAction() {
    int placed = 0;
    for (int seed = 0; seed < 16; seed++) {
      var c = BiologyTest.visual(2000, 0);
      var layout = new BiologyLayout(c, VisualFixture.GRASS, List.of());
      var site = layout.placeAggregate(1.3f, seed, 6243);
      if (site == null) continue;
      placed++;
      var faces = new ArrayList<VisualFixture.Face>();
      var motion = new BiologyVisuals.Motion(97, 37, 0, site.x(), site.y(), site.z());
      BiologyVisuals.patch(
          1,
          0xffffffff,
          motion,
          site.x(),
          site.y(),
          site.z(),
          1.3f,
          (g, col, t, m, xyz, uv) -> faces.add(new VisualFixture.Face(g, col, t, m, xyz, uv)));
      for (int action = 0; action < 6; action++)
        for (int time = 0; time < 1000; time += 7)
          for (var f : faces)
            for (int v = 0; v < 4; v++) {
              var q =
                  BiologyMotion.position(
                      f.xyz()[v * 3],
                      f.xyz()[v * 3 + 1],
                      f.xyz()[v * 3 + 2],
                      motion.action(action),
                      time);
              var b = site.bounds();
              assertTrue(
                  q[0] >= b.x0()
                      && q[0] <= b.x1()
                      && q[1] >= b.y0()
                      && q[1] <= b.y1()
                      && q[2] >= b.z0()
                      && q[2] <= b.z1());
            }
    }
    assertTrue(placed > 0, "Must exercise a real placed bloom patch");
  }

  @Test
  void neighboringCoralCannotBeEnteredAcrossTheCellBoundary() {
    var c = BiologyTest.visual(2000, 2000);
    var n = neighbor(c);
    var coral =
        new BiologyNetwork.Individual(
            new UUID(2, 3), (byte) 1, 591, 2, .3125f, .5f, (byte) 1, 12, 1);
    n =
        new BiologyNetwork.Cell(
            n.index(), 1, n.waterMask(), n.seed(), .5f, 0, 0, 0, 0, 0, 1, 0, 0, List.of(coral));
    var reserved = BiologyLayout.solid(n, VisualFixture.GRASS);
    var faces = new ArrayList<VisualFixture.Face>();
    BiologyVisuals.cell(
        c,
        VisualFixture.GRASS,
        reserved,
        (g, col, t, m, xyz, uv) -> faces.add(new VisualFixture.Face(g, col, t, m, xyz, uv)));
    var bodies = particles(faces);
    assertTrue(bodies.size() >= 3 && bodies.size() <= 7);
    for (var body : bodies.values())
      for (int t = 0; t < 100; t += 9)
        assertTrue(reserved.stream().noneMatch(animated(body, t)::intersects));
  }

  @Test
  void allBiomassesCoexistWithoutAnimatedBodyIntersections() {
    for (int seed = 0; seed < 8; seed++) {
      var c = mixed(seed);
      var faces = VisualFixture.cell(c);
      assertTrue(faces.stream().anyMatch(f -> f.texture().contains("coral")));
      assertTrue(faces.stream().anyMatch(f -> f.texture().contains("block/algae/")));
      var bodies = new ArrayList<>(particles(faces).values());
      assertTrue(
          bodies.size() >= 5 && bodies.size() <= 9,
          "Bloom patches must remain visible and bounded");
      var solids = BiologyLayout.solid(c, VisualFixture.GRASS);
      for (int time = 0; time < 300; time += 11) {
        int clock = time;
        var bounds = bodies.stream().map(b -> animated(b, clock)).toList();
        for (int a = 0; a < bounds.size(); a++) {
          assertTrue(
              solids.stream().noneMatch(bounds.get(a)::intersects),
              "Particle inside a colony, seed " + seed);
          for (int b = a + 1; b < bounds.size(); b++)
            assertFalse(
                bounds.get(a).intersects(bounds.get(b)),
                "seed " + seed + ", time " + time + ", bodies " + a + "," + b);
        }
      }
    }
  }

  @Test
  void narrowWaterKeepsSmallBloomPatchesInsideWetBlocks() {
    for (int seed = 0; seed < 16; seed++) {
      var base = BiologyTest.visual(0, 1000);
      var c =
          new BiologyNetwork.Cell(
              base.index(), 1, 1 << 13, seed, .5f, 0, 0, 1000, 0, 0, .7f, 0, 0, List.of());
      var faces = VisualFixture.cell(c);
      assertTrue(faces.stream().allMatch(f -> f.motion().type() == 97));
      var bodies = new ArrayList<>(particles(faces).values());
      assertEquals(3, bodies.size());
      for (int time = 0; time < 300; time += 13) {
        var bounds = new ArrayList<BiologyLayout.Bounds>();
        for (var body : bodies) {
          var r = animated(body, time);
          bounds.add(r);
          assertTrue(
              r.x0() >= 0 && r.y0() >= 0 && r.z0() >= 0 && r.x1() <= 1 && r.y1() <= 1
                  && r.z1() <= 1);
        }
        for (int a = 0; a < bounds.size(); a++)
          for (int b = a + 1; b < bounds.size(); b++)
            assertFalse(bounds.get(a).intersects(bounds.get(b)));
      }
    }
  }

  @Test
  void completeBehaviorAndTransferPayloadRoundTrip() {
    var source = mixed(18);
    var dst = neighbor(source);
    var state = new BiologyNetwork.State(.9f, .2f, .4f, (byte) 5);
    source =
        new BiologyNetwork.Cell(
            source.index(),
            1,
            source.waterMask(),
            source.seed(),
            .5f,
            .65f,
            100,
            10,
            2,
            3,
            .4f,
            .6f,
            .2f,
            1,
            source.individuals(),
            state,
            state);
    var e = new BiologyNetwork.Transfer(1, 50, source.index(), dst.index(), true, 2.4f);
    var packet =
        new BiologyNetwork.Snapshot(
            UUID.randomUUID(),
            "test:world",
            0,
            0,
            0,
            50,
            1,
            false,
            false,
            List.of(source, dst),
            List.of(e));
    var b = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
    try {
      BiologyNetwork.Snapshot.CODEC.encode(b, packet);
      assertEquals(packet, BiologyNetwork.Snapshot.CODEC.decode(b));
    } finally {
      b.release();
    }
    assertThrows(
        IllegalArgumentException.class,
        () -> new BiologyNetwork.State(.5f, .5f, Float.NaN, (byte) 0));
    assertThrows(
        IllegalArgumentException.class, () -> new BiologyNetwork.State(.5f, .5f, .5f, (byte) 6));
  }

  @Test
  void transferAnimationIsConservativePausedAndDoesNotReplay() {
    var source = BiologyTest.visual(0, 90);
    var destination = neighbor(BiologyTest.visual(0, 10));
    var event = new BiologyNetwork.Transfer(1, 0, source.index(), destination.index(), true, 10);
    var view = new BiologyClient.View();
    view.cells.put(source.index(), source);
    view.cells.put(destination.index(), destination);
    view.receiveTransfers(List.of(event), VisualFixture.GRASS);
    assertEquals(1, view.transits.size());
    view.receiveTransfers(List.of(event), VisualFixture.GRASS);
    assertEquals(1, view.transits.size());
    for (double t : new double[] {0, 5, 10, 15, 20}) {
      view.visualClock = t;
      assertEquals(
          100,
          view.visible(source.index()).zoo()
              + view.visible(destination.index()).zoo()
              + view.pending(destination.index(), true),
          1e-6);
    }
    assertArrayEquals(view.flowData(view.visualClock), view.flowData(view.visualClock));
    assertEquals(source, view.cells.get(source.index()));
    assertEquals(destination, view.cells.get(destination.index()));
  }

  @Test
  void eatenDestinationCannotLeaveGhostLivingMass() {
    var source = BiologyTest.visual(0, 90);
    var destination = neighbor(BiologyTest.visual(0, 10));
    var event = new BiologyNetwork.Transfer(1, 0, source.index(), destination.index(), true, 10);
    var view = new BiologyClient.View();
    view.cells.put(source.index(), source);
    view.cells.put(destination.index(), destination);
    view.receiveTransfers(List.of(event), VisualFixture.GRASS);
    view.cells.put(destination.index(), neighbor(BiologyTest.visual(0, 0)));
    assertEquals(0, view.visible(destination.index()).zoo());
    assertEquals(0, view.flowData(5)[3]);
  }

  @Test
  void migrationCorridorAvoidsCoralAndReservesBothEndpointLayouts() {
    var source = mixed(17);
    var dst = neighbor(source);
    for (boolean zoo : new boolean[] {false, true}) {
      var e = new BiologyNetwork.Transfer(zoo ? 1 : 2, 0, source.index(), dst.index(), zoo, 1000);
      var transit = BiologyTransit.route(e, 0, 0, source, dst, VisualFixture.GRASS, List.of());
      assertNotNull(transit);
      for (var c : List.of(source, dst)) {
        var faces = new ArrayList<VisualFixture.Face>();
        BiologyVisuals.cell(
            c,
            VisualFixture.GRASS,
            List.of(transit.corridor),
            (g, col, t, m, xyz, uv) -> faces.add(new VisualFixture.Face(g, col, t, m, xyz, uv)));
        for (var body : particles(faces).values())
          for (int time = 0; time < 100; time += 7)
            assertFalse(animated(body, time).intersects(transit.corridor));
      }
      var ghosts = new ArrayList<VisualFixture.Face>();
      transit.geometry(
          (g, col, t, m, xyz, uv) -> ghosts.add(new VisualFixture.Face(g, col, t, m, xyz, uv)));
      assertFalse(ghosts.isEmpty());
      for (int time = 0; time <= 20; time++) {
        var bounds = animated(ghosts, time);
        var d = transit.offset(time);
        bounds = bounds.move(d[0], d[1], d[2]);
        assertTrue(
            bounds.x0() >= transit.corridor.x0()
                && bounds.y0() >= transit.corridor.y0()
                && bounds.z0() >= transit.corridor.z0()
                && bounds.x1() <= transit.corridor.x1()
                && bounds.y1() <= transit.corridor.y1()
                && bounds.z1() <= transit.corridor.z1());
      }
    }
  }

  @Test
  void ordinaryTransfersAreInvisibleButKeepConservativePresentation() {
    var source = BiologyTest.visual(0, 90);
    var dst = neighbor(BiologyTest.visual(0, 10));
    var event = new BiologyNetwork.Transfer(1, 0, source.index(), dst.index(), true, 10);
    var route = BiologyTransit.route(event, 0, 0, source, dst, VisualFixture.GRASS, List.of());
    assertNotNull(route);
    var faces = new ArrayList<VisualFixture.Face>();
    route.geometry(
        (g, col, t, m, xyz, uv) -> faces.add(new VisualFixture.Face(g, col, t, m, xyz, uv)));
    assertTrue(faces.isEmpty());
    assertEquals(10, route.remaining(0));
    assertEquals(5, route.remaining(10));
    assertEquals(0, route.remaining(20));
  }

  @Test
  void aNewColonyCancelsAnObstructedTransitWithoutDeletingMassOrReplay() {
    var source = BiologyTest.visual(0, 90);
    var dst = neighbor(BiologyTest.visual(0, 10));
    var event = new BiologyNetwork.Transfer(1, 0, source.index(), dst.index(), true, 10);
    var view = new BiologyClient.View();
    view.cells.put(source.index(), source);
    view.cells.put(dst.index(), dst);
    view.receiveTransfers(List.of(event), VisualFixture.GRASS);
    var route = view.transits.values().iterator().next();
    var coral =
        new BiologyNetwork.Individual(
            new UUID(2, 8),
            (byte) 1,
            591,
            route.from[0],
            route.from[1],
            route.from[2],
            (byte) 1,
            12,
            1);
    view.cells.put(
        source.index(),
        new BiologyNetwork.Cell(
            source.index(),
            2,
            source.waterMask(),
            source.seed(),
            .5f,
            0,
            0,
            90,
            0,
            0,
            1,
            0,
            0,
            List.of(coral)));
    view.receiveTransfers(List.of(), VisualFixture.GRASS);
    assertTrue(view.transits.isEmpty());
    assertEquals(100, view.visible(source.index()).zoo() + view.visible(dst.index()).zoo());
    assertEquals(0, view.pending(dst.index(), true));
    view.receiveTransfers(List.of(event), VisualFixture.GRASS);
    assertTrue(view.transits.isEmpty());
    assertEquals(1, view.lastTransferSequence);
  }

  @Test
  void closedBoundaryCannotRenderATransferThroughDrySpace() {
    var source = BiologyTest.visual(0, 10);
    source =
        new BiologyNetwork.Cell(
            source.index(), 1, 1 << 13, source.seed(), .5f, 0, 0, 10, 0, 0, 1, 0, 0, List.of());
    var dst = neighbor(source);
    var e = new BiologyNetwork.Transfer(1, 0, source.index(), dst.index(), true, 1);
    assertNull(BiologyTransit.route(e, 0, 0, source, dst, VisualFixture.GRASS, List.of()));
  }

  @Test
  void exportActualActionsCoexistenceAndMigrationForOpenGl() throws Exception {
    var gson = new Gson();
    var scenes = new LinkedHashMap<String, List<VisualFixture.Face>>();
    for (int v = 4; v < 12; v++) scenes.put("zoo_" + v, VisualFixture.zoo(v));
    for (int action = 0; action < 6; action++) {
      var faces = new ArrayList<VisualFixture.Face>();
      final int state = action;
      BiologyVisuals.zooplankter(
          3,
          0,
          0,
          0,
          0,
          1,
          37,
          0,
          (g, col, t, m, xyz, uv) ->
              faces.add(new VisualFixture.Face(g, col, t, m.action(state), xyz, uv)));
      scenes.put("action_" + action, faces);
    }
    scenes.put("coexist", VisualFixture.cell(mixed(17)));
    var source = mixed(17);
    var dst = neighbor(source);
    var flows = new ArrayList<BiologyTransit>();
    flows.add(
        BiologyTransit.route(
            new BiologyNetwork.Transfer(1, 0, source.index(), dst.index(), true, 10),
            0,
            0,
            source,
            dst,
            VisualFixture.GRASS,
            List.of()));
    flows.add(
        BiologyTransit.route(
            new BiologyNetwork.Transfer(2, 0, source.index(), dst.index(), false, 10),
            1,
            0,
            source,
            dst,
            VisualFixture.GRASS,
            List.of(flows.get(0).corridor)));
    assertNotNull(flows.get(1));
    var migration = new ArrayList<VisualFixture.Face>();
    for (var c : List.of(source, dst))
      BiologyVisuals.cell(
          c,
          VisualFixture.GRASS,
          flows.stream().map(t -> t.corridor).toList(),
          (g, col, t, m, xyz, uv) -> migration.add(new VisualFixture.Face(g, col, t, m, xyz, uv)));
    for (var flow : flows)
      flow.geometry(
          (g, col, t, m, xyz, uv) -> migration.add(new VisualFixture.Face(g, col, t, m, xyz, uv)));
    scenes.put("migration", migration);
    var path = Path.of("build/validation/population-faces.json");
    Files.createDirectories(path.getParent());
    var output = new JsonObject();
    for (var e : scenes.entrySet()) {
      var faces = new JsonArray();
      for (var f : e.getValue()) {
        var q = new JsonObject();
        q.addProperty("group", f.group());
        q.addProperty("color", Integer.toUnsignedLong(f.color()));
        q.addProperty("texture", f.texture());
        q.add("motion", gson.toJsonTree(f.motion()));
        q.add("xyz", gson.toJsonTree(f.xyz()));
        q.add("uv", gson.toJsonTree(f.uv()));
        faces.add(q);
      }
      output.add(e.getKey(), faces);
    }
    Files.writeString(path, gson.toJson(output));
    var frames = new JsonArray();
    for (int time = 0; time <= 20; time++) {
      var data = new float[BiologyTransit.LIMIT * 4];
      for (var flow : flows) flow.uniforms(data, time);
      frames.add(gson.toJsonTree(data));
    }
    Files.writeString(path.resolveSibling("flow-frames.json"), gson.toJson(frames));
    var refs = new JsonArray();
    for (var entry : scenes.entrySet())
      for (int i = 0; i < entry.getValue().size(); i += 17) {
        var face = entry.getValue().get(i);
        for (int time : new int[] {0, 5, 17}) {
          var item = new JsonObject();
          item.add("face", output.getAsJsonArray(entry.getKey()).get(i));
          item.addProperty("time", time);
          var positions = new JsonArray();
          for (int v = 0; v < 4; v++) {
            var pos =
                BiologyMotion.position(
                    face.xyz()[v * 3],
                    face.xyz()[v * 3 + 1],
                    face.xyz()[v * 3 + 2],
                    face.motion(),
                    time);
            if (face.motion().flow() >= 0) {
              var d = flows.get(face.motion().flow()).offset(time);
              for (int axis = 0; axis < 3; axis++) pos[axis] += d[axis];
            }
            positions.add(gson.toJsonTree(pos));
          }
          item.add("expected", positions);
          item.add("flowData", frames.get(time));
          refs.add(item);
        }
      }
    Files.writeString(path.resolveSibling("population-motion-reference.json"), gson.toJson(refs));
  }
}
