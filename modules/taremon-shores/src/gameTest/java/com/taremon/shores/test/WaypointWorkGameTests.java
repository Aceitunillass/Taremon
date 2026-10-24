package com.taremon.shores.test;

import com.taremon.shores.fauna.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.biology.PsychologyAwareness;
import com.taremon.shores.biology.HabitatSeeking;
import com.taremon.anchorlib.biology.ai.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("taremon_expansion326_qa")
@PrefixGameTestTemplate(false)
public class WaypointWorkGameTests {
  static class Counting extends MetabolicBody {
    int reads;

    Counting(net.minecraft.server.level.ServerLevel l) {
      super(ShoreContent.FAUNA.get(FaunaMorph.SEAHORSE).get(), l, FaunaMorph.SEAHORSE);
    }

    protected List<NormalizedUtility.Candidate> bodyCandidates(EcosystemData.Anchor a) {
      return List.of();
    }

    protected boolean executeBody(EcosystemData.Anchor a, double dt) {
      return false;
    }

    protected double habitatAt(EcosystemData.Anchor a, Vec3 p) {
      reads++;
      return .4 + p.y * .00001;
    }

    void setup() {
      heading = new Vec3(1, 0, 0);
      action = "EXPLORE";
      var points = new ArrayList<Vec3>();
      for (int i = 0; i < 24; i++)
        points.add(position().add(2 + Math.cos(i) * 3, (i % 5 - 2) * .4, Math.sin(i) * 3));
      swimPoints = List.copyOf(points);
      getRandom().setSeed(42);
    }

    Vec3 optimized(EcosystemData.Anchor a) {
      return selectSupport(a, false);
    }

    public Vec3 referenceSupport(EcosystemData.Anchor a, boolean escape) {
      var reportedRoutes = java.util.Map.<Vec3, Double>of();
      routes.visit(position(), age);
      if (heading == null) {
        double angle = getRandom().nextDouble() * Math.PI * 2;
        heading = new Vec3(Math.cos(angle), 0, Math.sin(angle));
      }
      var variety = new HashMap<Vec3, Double>();
      for (var p : travelPoints()) variety.put(p, getRandom().nextDouble() * .8);
      var chosen =
          travelPoints().stream()
              .filter(p -> !routes.blocked(p, age) && p.distanceToSqr(position()) > .6)
              .filter(
                  p ->
                      !action.equals("HABITAT")
                          || (reportedRoutes.containsKey(p)
                                  ? reportedRoutes.get(p)
                                  : perceives(p) ? habitatAt(a, p) : -1)
                              >= HabitatSeeking.navigation(habitat) + .01)
              .max(
                  Comparator.comparingDouble(
                      p -> {
                        Vec3 delta = p.subtract(position());
                        double distance = delta.length();
                        double score =
                            distance * .08
                                + delta.normalize().dot(heading) * .35
                                - routes.penalty(p, age)
                                + variety.get(p);
                        if (!escape) {
                          double quality = reportedRoutes.getOrDefault(p, habitatAt(a, p));
                          score += 2 * (quality >= 0 ? quality : .45);
                        }
                        if (!escape) score += 4 * PsychologyAwareness.routeBias(this, p);
                        if (escape) score += distance * .25 + delta.normalize().dot(heading) * 2;
                        return score;
                      }))
              .orElse(null);
      if (chosen != null) {
        heading = chosen.subtract(position()).normalize();
        routeTravel = 0;
        actionSince = age;
      }
      return chosen;
    }
  }

  @GameTest(template = "empty", templateNamespace = "taremon_expansion326_qa", timeoutTicks = 25)
  public static void realWaypointSelectorRetainsChoiceWithOneHabitatReadPerPoint(GameTestHelper h) {
    var l = h.getLevel();
    var pos = h.absolutePos(new BlockPos(32, 20, 32));
    var a = EcosystemData.get(l).add(pos, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    var old = new Counting(l);
    var now = new Counting(l);
    now.setUUID(old.getUUID());
    old.setPos(pos.getX(), pos.getY() + 1, pos.getZ());
    now.setPos(old.position());
    old.setup();
    now.setup();
    var expected = old.referenceSupport(a, false);
    var actual = now.optimized(a);
    h.assertTrue(
        Objects.equals(expected, actual),
        "Original and optimized selector choose exactly the same physical target");
    h.assertTrue(
        now.reads == 24 && old.reads > now.reads,
        "One cached environmental evaluation per actual candidate");
    System.out.println(
        "WAYPOINT_READS baseline="
            + old.reads
            + " optimized="
            + now.reads
            + " identical="
            + Objects.equals(expected, actual));
    EcosystemData.get(l).remove(l, a.pos);
    h.succeed();
  }
}
