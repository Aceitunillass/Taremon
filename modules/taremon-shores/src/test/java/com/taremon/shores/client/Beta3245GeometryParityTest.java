package com.taremon.shores.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.environment.*;
import java.util.*;

class Beta3245GeometryParityTest {
  @Test
  void fullFacesAndEveryAnimatedVertexMatchWithLocalAndDistantObstacles() {
    for (var g : List.of(AnchorGeometry.LEGACY, AnchorGeometry.CUBE_75, AnchorGeometry.CUBE_93)) {
      var cache = new BiologyGeometryCache();
      int index = g.index(CellKey3D.pack(0, 0, 0));
      for (int f = 0; f < 72; f++) {
        var c = Beta3245Fixtures.cell(g, index, f);
        var obstacles =
            List.of(
                new BiologyLayout.Bounds(.2 + f % 3 * .03, -.4, -.2, .4 + f % 3 * .03, .2, .2),
                new BiologyLayout.Bounds(30, 30, 30, 31, 31, 31));
        var expected =
            List.of(
                new ArrayList<BiologyGeometryCache.Face>(),
                new ArrayList<BiologyGeometryCache.Face>(),
                new ArrayList<BiologyGeometryCache.Face>());
        BiologyVisuals.cell(
            c,
            Beta3245Fixtures.grass(),
            obstacles,
            cache.appearance(c),
            (group, color, t, m, xyz, uv) -> {
              if ((color >>> 24) > 0)
                expected.get(group).add(new BiologyGeometryCache.Face(color, t, m, xyz, uv));
            });
        var actual = cache.cell(c, Beta3245Fixtures.grass(), obstacles);
        equal(expected, actual);
        assertSame(actual, cache.cell(c, Beta3245Fixtures.grass(), obstacles));
        for (int group = 0; group < 3; group++)
          for (int q = 0; q < actual.get(group).size(); q++) {
            var a = actual.get(group).get(q);
            var b = expected.get(group).get(q);
            for (int v = 0; v < 4; v++)
              assertArrayEquals(
                  BiologyMotion.position(
                      a.xyz()[3 * v], a.xyz()[3 * v + 1], a.xyz()[3 * v + 2], a.motion(), f / 3.),
                  BiologyMotion.position(
                      b.xyz()[3 * v], b.xyz()[3 * v + 1], b.xyz()[3 * v + 2], b.motion(), f / 3.));
          }
      }
      assertEquals(72, cache.generated);
      assertEquals(72, cache.reused);
    }
  }

  static void equal(
      List<? extends List<BiologyGeometryCache.Face>> expected,
      List<? extends List<BiologyGeometryCache.Face>> actual) {
    for (int g = 0; g < 3; g++) {
      assertEquals(expected.get(g).size(), actual.get(g).size());
      for (int n = 0; n < expected.get(g).size(); n++)
        assertTrue(expected.get(g).get(n).same(actual.get(g).get(n)), "group=" + g + ", face=" + n);
    }
  }

  @Test
  void obstacleAndResourceChangesInvalidateButUnrelatedObstaclesDoNot() {
    var cache = new BiologyGeometryCache();
    var g = AnchorGeometry.CUBE_75;
    var c = Beta3245Fixtures.cell(g, g.index(0), 1);
    var a = cache.cell(c, Beta3245Fixtures.grass(), List.of());
    assertSame(
        a,
        cache.cell(
            c,
            Beta3245Fixtures.grass(),
            List.of(new BiologyLayout.Bounds(25, 25, 25, 26, 26, 26))));
    assertNotSame(
        a,
        cache.cell(
            c, Beta3245Fixtures.grass(), List.of(new BiologyLayout.Bounds(0, 0, 0, 1, 1, 1))));
    cache.clear();
    assertNotSame(a, cache.cell(c, Beta3245Fixtures.grass(), List.of()));
  }

  @Test
  void presentationMatchesOriginalIncludingCrossCellPriorPositionsAndSignedZero() {
    var g = AnchorGeometry.CUBE_75;
    var a = new BiologyClient.View();
    var b = new ReferencePresentation3244.View();
    for (int f = 0; f < 100; f++) {
      a.visualClock = b.visualClock = f / 3.;
      for (int i = 0; i < 8; i++) {
        int index = g.index(CellKey3D.pack(i % 3 - 1, 0, i / 3 - 1));
        var next = Beta3245Fixtures.cell(g, index, f);
        if (f % 9 == 0) {
          a.beginBlend(index, a.visible(index));
          b.beginBlend(index, b.visible(index));
          a.cells.put(index, next);
          b.cells.put(index, next);
        }
        assertEquals(
            correctPersistentTraits(b.visible(index, f / 3. + .2), next),
            a.visible(index, f / 3. + .2));
      }
    }
  }

  @Test
  void cacheRetentionIsBoundedAndIndependentBetweenAnchorsAndReloads() throws Exception {
    var a = new BiologyGeometryCache();
    var b = new BiologyGeometryCache();
    var g = AnchorGeometry.CUBE_75;
    for (int i = 0; i < 128; i++) {
      var c = Beta3245Fixtures.cell(g, i, 0);
      var left = a.cell(c, Beta3245Fixtures.grass(), List.of());
      var right = b.cell(c, Beta3245Fixtures.grass(), List.of());
      equal(left, right);
      assertNotSame(left, right);
    }
    a.retain(Set.of(3, 7));
    var entries = BiologyGeometryCache.class.getDeclaredField("entries");
    entries.setAccessible(true);
    assertEquals(2, ((Map<?, ?>) entries.get(a)).size());
    assertEquals(128, ((Map<?, ?>) entries.get(b)).size());
    a.clear();
    assertTrue(((Map<?, ?>) entries.get(a)).isEmpty());
    var old = b.cell(Beta3245Fixtures.cell(g, 3, 0), Beta3245Fixtures.grass(), List.of());
    var fresh =
        b.cell(
            Beta3245Fixtures.cell(AnchorGeometry.CUBE_93, 3, 0),
            Beta3245Fixtures.grass(),
            List.of());
    assertNotSame(old, fresh);
  }

  static BiologyNetwork.Cell correctPersistentTraits(
      BiologyNetwork.Cell old, BiologyNetwork.Cell current) {
    if (old == null) return null;
    var os =
        old.individuals().stream()
            .map(
                o -> {
                  var now =
                      current.individuals().stream()
                          .filter(n -> n.id().equals(o.id()))
                          .findFirst()
                          .orElse(o);
                  return new BiologyNetwork.Individual(
                      o.id(),
                      o.kind(),
                      o.seed(),
                      o.x(),
                      o.y(),
                      o.z(),
                      o.face(),
                      o.biomass(),
                      o.condition(),
                      o.phenotype(),
                      now.symbiontHealth(),
                      now.algalMorph());
                })
            .toList();
    return new BiologyNetwork.Cell(
            old.index(),
            old.revision(),
            old.waterMask(),
            old.seed(),
            old.salinity(),
            old.oxygen(),
            old.phyto(),
            old.zoo(),
            old.detritus(),
            old.abiotic(),
            old.condition(),
            old.potential(),
            old.composition(),
            old.phytoCondition(),
            os,
            old.phytoState(),
            old.zooState(),
            old.zooVariants())
        .inGeometry(old.geometry());
  }

  @Test
  void signedZeroAndPendingPresentationPreserveBaselineBits() {
    var g = AnchorGeometry.CUBE_75;
    var c =
        new BiologyNetwork.Cell(
                g.index(0), 0, 0, 1, .5f, .8f, -0.0f, -0.0f, 0, 0, 1, 1, 1, List.of())
            .inGeometry(g);
    var a = new BiologyClient.View();
    var b = new ReferencePresentation3244.View();
    a.cells.put(c.index(), c);
    b.cells.put(c.index(), c);
    a.beginBlend(c.index(), null);
    b.beginBlend(c.index(), null);
    assertEquals(b.visible(c.index(), 40), a.visible(c.index(), 40));
    assertEquals(
        Float.floatToIntBits(b.visible(c.index(), 40).phyto()),
        Float.floatToIntBits(a.visible(c.index(), 40).phyto()));
  }
}
