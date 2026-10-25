package com.taremon.shores.biology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.shores.ecology.*;
import com.taremon.anchorlib.environment.CellKey3D;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/** Two propagule updates/tick; at most seven cached cells and eight supports/cell per search. */
public final class SessileReproduction {
  public static final int WORK_BUDGET = 2;
  public int workThisTick;
  private int cursor;
  private record Surface(long block,int face,boolean carpet) {}
  private final java.util.Map<Surface,Integer> obstructionMasks=new java.util.HashMap<>();

  private int blocked(SpatialEcosystem.Support s,AlgalMorph morph) {
    return obstructionMasks.computeIfAbsent(new Surface(s.block(),s.face(),morph==AlgalMorph.CLADOPHORA),
        k->AlgalSurfaceLayout.blocked(level,a,s,k.carpet()));
  }
  private final EcosystemData.Anchor a;
  private final SpatialEcosystem spatial;
  private final BiologyStore store;
  private final MarineCellGrid grid;
  private final ServerLevel level;

  public SessileReproduction(
      EcosystemData.Anchor a, SpatialEcosystem s, MarineCellGrid g, ServerLevel l) {
    this.a = a;
    spatial = s;
    store = a.biology;
    grid = g;
    level = l;
  }

  private long key(double x, double y, double z) {
    return grid.cellAt(a.pos.getX() + x, a.pos.getY() + y, a.pos.getZ() + z);
  }

  private boolean free(double x, double y, double z, UUID ignore) {
    if (!SessileClearance.free(
        level,
        a,
        new net.minecraft.world.phys.AABB(
            a.pos.getX() + x - .25,
            a.pos.getY() + y - .25,
            a.pos.getZ() + z - .25,
            a.pos.getX() + x + .25,
            a.pos.getY() + y + .25,
            a.pos.getZ() + z + .25),
        ignore)) return false;
    for (var p : store.propagules())
      if (!p.id.equals(ignore)
          && Math.abs(p.x - x) < .25
          && Math.abs(p.y - y) < .25
          && Math.abs(p.z - z) < .25) return false;
    var checked = new HashSet<Long>();
    for (double dx : new double[] {-.25, .25})
      for (double dy : new double[] {-.25, .25})
        for (double dz : new double[] {-.25, .25}) {
          long k = key(x + dx, y + dy, z + dz);
          if (grid.cellIndex(k) < 0) return false;
          var in = spatial.cached(k);
          if (in == null || !in.loaded || in.dirty) return false;
          int X = (int) Math.floor(x + dx - CellKey3D.x(k) * 3 + 1),
              Y = (int) Math.floor(y + dy - CellKey3D.y(k) * 3 + 1),
              Z = (int) Math.floor(z + dz - CellKey3D.z(k) * 3 + 1);
          if ((in.travelMask & (1 << (Y * 9 + X * 3 + Z))) == 0) return false;
          if (checked.add(k)) {
            var body =
                new BiologyLayout.Bounds(x - .25, y - .25, z - .25, x + .25, y + .25, z + .25);
            for (var o : store.at(k)) {
              if (o.kind == SessileOrganism.Kind.MACROALGAE) {
                continue; // Propagules can pass through flexible fronds, just like native larvae.
              } else {
                var v =
                    new BiologyNetwork.Individual(
                        o.id,
                        (byte) 1,
                        o.visualSeed,
                        (float) o.x,
                        (float) o.y,
                        (float) o.z,
                        (byte) o.face,
                        (float) o.biomass,
                        (float) o.visualCondition);
                var cell =
                    new BiologyNetwork.Cell(
                        grid.cellIndex(k), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of(v));
                if (BiologyLayout.solid(cell, List::of).stream().anyMatch(body::intersects))
                  return false;
              }
            }
          }
        }
    return true;
  }

  private boolean segment(
      double sx, double sy, double sz, double x, double y, double z, UUID ignore) {
    try (var operation = SessileClearance.operation(a)) {
      return segmentInOperation(sx, sy, sz, x, y, z, ignore);
    }
  }

  private boolean segmentInOperation(
      double sx, double sy, double sz, double x, double y, double z, UUID ignore) {
    double distance = Math.sqrt((x - sx) * (x - sx) + (y - sy) * (y - sy) + (z - sz) * (z - sz));
    if (distance > 6) return false;
    int count = Math.max(1, (int) Math.ceil(distance / .25));
    for (int i = 1; i <= count; i++) {
      double f = (double) i / count;
      if (!free(sx + (x - sx) * f, sy + (y - sy) * f, sz + (z - sz) * f, ignore)) return false;
    }
    return true;
  }

  private double score(SessileOrganism.Kind kind, AlgalMorph morph, long k) {
    var c = store.cached(k);
    var in = spatial.cached(k);
    if (c == null || in == null || !in.loaded || in.dirty) return 0;
    var env = a.environment(level);
    var t = env.cached(k).temperature();
    var d = env.cachedWaterDepthMetres(k);
    return t.available() && d.available()
        ? SettlementHabitat.physicalScore(
            kind,
            morph,
            in.aquatic,
            true,
            t.value(),
            d.value(),
            c.salinity,
            c.oxygen,
            c.abiotic,
            env.cachedDaylightPotential(k).available() ? env.cachedDaylightPotential(k).value() : 0)
        : 0;
  }

  private double attachmentScore(SessilePropagule p, long key) {
    if (p.kind != SessileOrganism.Kind.MACROALGAE) return score(p.kind, p.algalMorph, key);
    var cell = spatial.cached(key);
    if (cell == null || !cell.loaded || cell.dirty || !cell.aquatic) return 0;
    // Daylight/food/salinity rank preferences, not whether a paid spore can attach.
    return Math.max(.001, score(p.kind, p.algalMorph, key));
  }

  /** Keep the original site when valid; otherwise try four nearby sites along the same face. */
  static net.minecraft.world.phys.Vec3 releaseSite(
      double x, double y, double z, Direction face, double preferred,
      java.util.function.Predicate<net.minecraft.world.phys.Vec3> usable) {
    for (double distance : new double[] {preferred, .30, .55, .80, 1.05}) {
      if (distance > preferred) continue;
      var point = new net.minecraft.world.phys.Vec3(
          x + face.getStepX() * distance,
          y + face.getStepY() * distance,
          z + face.getStepZ() * distance);
      if (usable.test(point)) return point;
    }
    return null;
  }

  private boolean immersed(double x, double y, double z) {
    // A cell may contain both air and water. Check the entire reserved larval volume.
    for (double dx : new double[] {-.25, .25})
      for (double dy : new double[] {-.25, .25})
        for (double dz : new double[] {-.25, .25}) {
          long k = key(x + dx, y + dy, z + dz);
          if (grid.cellIndex(k) < 0) return false;
          var in = spatial.request(k);
          if (in == null || !in.loaded || in.dirty) return false;
          int bx = (int) Math.floor(x + dx - CellKey3D.x(k) * 3 + 1),
              by = (int) Math.floor(y + dy - CellKey3D.y(k) * 3 + 1),
              bz = (int) Math.floor(z + dz - CellKey3D.z(k) * 3 + 1);
          if ((in.waterMask & (1 << (by * 9 + bx * 3 + bz))) == 0) return false;
        }
    return true;
  }

  public void parent(long k, double ticks) {
    for (var o : store.at(k)) {
      if (!o.recruitmentPrepared()
          || o.kind == SessileOrganism.Kind.MACROALGAE && !o.waterContact) continue;
      o.reproductionProgress =
          Math.min(
              o.reproductionPeriod(),
              o.reproductionProgress + ticks * score(o.kind, o.algalMorph, k));
      if (o.reproductionProgress < o.reproductionPeriod()) continue;
      var d = Direction.from3DDataValue(o.face);
      double extent =
          o.kind == SessileOrganism.Kind.MACROALGAE
              ? 1.3
              : CoralShape.units(o.visualSeed)
                          .subList(0, Math.min(12, (int) Math.ceil(o.biomass)))
                          .stream()
                          .mapToInt(CoralShape.Unit::y)
                          .max()
                          .orElse(0)
                      * .25
                  + .65;
      var point = releaseSite(o.x, o.y, o.z, d, extent,
          p -> immersed(p.x, p.y, p.z) && free(p.x, p.y, p.z, null));
      if (point != null)
        store.release(o, key(point.x, point.y, point.z),
            point.x, point.y, point.z, a.clock.units());
    }
  }

  private boolean empty(
      long k, SpatialEcosystem.Support s, UUID ignore, SessileOrganism.Kind kind, AlgalMorph morph) {
    if(kind==SessileOrganism.Kind.MACROALGAE && !AlgalSurfaceLayout.available(store.at(k),s.block(),s.face()))return false;
    if (kind == SessileOrganism.Kind.MACROALGAE) {
      if (!AlgalSurfaceLayout.available(store.at(k),s.block(),s.face(),
          blocked(s,morph))) return false;
    } else if (!SessileClearance.free(level,a,SessileClearance.placement(a,s,kind),ignore)) return false;
    return store.at(k).stream()
        .noneMatch(
            o ->
                o.support == s.block()
                    && o.face == s.face()
                    && kind != SessileOrganism.Kind.MACROALGAE
                    && o.kind != SessileOrganism.Kind.MACROALGAE);
  }

  private net.minecraft.world.phys.Vec3 arrival(SessilePropagule p, SpatialEcosystem.Support s) {
    var d=Direction.from3DDataValue(s.face());
    if(p.kind!=SessileOrganism.Kind.MACROALGAE)
      return new net.minecraft.world.phys.Vec3(s.x()+d.getStepX()*.27,s.y()+d.getStepY()*.27,s.z()+d.getStepZ()*.27);
    int unavailable=blocked(s,p.algalMorph);
    for(var o:store.organismsNear(s.x(),s.y(),s.z()))
      if(o.kind==SessileOrganism.Kind.MACROALGAE && o.support==s.block() && o.face==s.face())
        unavailable|=o.surfaceMask;
    for(int n=0;n<16;n++) {
      int site=Math.floorMod((int)p.seed+n*5,16);
      if((unavailable & (1<<site))!=0)continue;
      var q=BiologyVisuals.orient(new float[]{-.375f+(site%4)*.25f,.27f,-.375f+(site/4)*.25f},s.face(),(float)s.x(),(float)s.y(),(float)s.z());
      return new net.minecraft.world.phys.Vec3(q[0],q[1],q[2]);
    }
    return null;
  }

  private record Candidate(long key, SpatialEcosystem.Support s, double weight) {}

  private void search(SessilePropagule p) {
    try (var operation = SessileClearance.operation(a)) {
      searchInOperation(p);
    }
  }

  private void searchInOperation(SessilePropagule p) {
    long[] keys = new long[7];
    keys[0] = p.cell;
    for (int axis = 0; axis < 3; axis++)
      for (int sign = 0; sign < 2; sign++)
        keys[1 + axis * 2 + sign] = CellKey3D.neighbor(p.cell, axis, sign * 2 - 1);
    var list = new ArrayList<Candidate>();
    for (long k : keys) {
      if (grid.cellIndex(k) < 0) continue;
      var in = spatial.request(k);
      if (in == null || !in.loaded || in.dirty) continue;
      double weight = attachmentScore(p, k);
      if (weight <= 0) continue;
      int total = in.supports.size();
      int start = p.kind == SessileOrganism.Kind.MACROALGAE && total > 0
          ? Math.floorMod(p.seed + ((long) (p.age / 100)) * 8, total) : 0;
      for (int seen = 0; seen < Math.min(8, total); seen++) {
        var s = in.supports.get((start + seen) % total);
        if (!empty(k, s, p.id, p.kind,p.algalMorph)) continue;
        if(p.kind==SessileOrganism.Kind.MACROALGAE && !AlgalSurfaceLayout.available(store.at(k),s.block(),s.face()))continue;
        var landing=arrival(p,s);
        if(landing==null)continue;
        double x=landing.x,y=landing.y,z=landing.z;
        if (segment(p.x, p.y, p.z, x, p.y, z, p.id) && segment(x, p.y, z, x, y, z, p.id))
          list.add(
              new Candidate(
                  k,
                  s,
                  weight
                      / (1
                          + Math.sqrt(
                              (x - p.x) * (x - p.x)
                                  + (y - p.y) * (y - p.y)
                                  + (z - p.z) * (z - p.z)))));
      }
    }
    int choice =
        SettlementHabitat.weighted(
            list.stream().mapToDouble(Candidate::weight).toArray(),
            new Random(BiologyStore.mix(p.seed ^ (long) p.age)).nextDouble());
    if (choice < 0) return;
    var c = list.get(choice);
    p.goal = true;
    p.goalCell = c.key;
    p.support = c.s.block();
    p.target = c.s.target();
    p.face = c.s.face();
    p.gx = c.s.x();
    p.gy = c.s.y();
    p.gz = c.s.z();
  }

  private void expire(SessilePropagule p) {
    var corpse = com.taremon.shores.ShoreContent.CARCASS.get().create(level);
    if (corpse != null && p.mass > 0) {
      corpse.initializeFauna(
          a.id,
          p.id,
          p.kind == SessileOrganism.Kind.MACROALGAE ? "macroalgae_propagule" : "coral_planula",
          p.mass);
      corpse.setSmall(true);
      corpse.setPos(a.pos.getX() + p.x, a.pos.getY() + p.y, a.pos.getZ() + p.z);
      if (level.addFreshEntity(corpse)) {
        a.participants.register(corpse);
        p.mass = 0;
      }
    }
    store.expire(p);
  }

  private void drift(SessilePropagule p, double dt) {
    var f = a.environment(level).cached(p.cell).fluidFlow();
    double elapsed = Math.min(40, dt);
    double x = p.x + f.x() * .55 * elapsed,
        y = p.y + f.y() * .55 * elapsed,
        z = p.z + f.z() * .55 * elapsed;
    long next = key(x, y, z);
    if (grid.cellIndex(next) < 0 || !segment(p.x, p.y, p.z, x, y, z, p.id)) return;
    store.cell(p.cell).revision++;
    p.x = x;
    p.y = y;
    p.z = z;
    p.cell = next;
    store.cell(next).revision++;
  }

  public void tick() {
    workThisTick = 0;
    obstructionMasks.clear(); // One lexical tick; do not retain stale world/native-body geometry.
    if (a.paused() || a.clock.deltaUnits() == 0) return;
    var list = store.propaguleSnapshot();
    if (list.isEmpty()) return;
    for (int n = 0; n < Math.min(WORK_BUDGET, list.size()); n++) {
      var p = list.get(Math.floorMod(cursor++, list.size()));
      workThisTick++;
      double dt = Math.max(0, (a.clock.units() - p.lastUnits) / 2.);
      p.lastUnits = a.clock.units();
      var in = spatial.request(p.cell);
      if (in == null || !in.loaded || in.dirty) continue;
      p.age += dt;
      if (p.kind != SessileOrganism.Kind.MACROALGAE
          && p.age >= BiologyRates.get("propagule_lifespan")) {
        expire(p);
        continue;
      }
      if (p.age < BiologyRates.get("propagule_delay")) continue;
      if (SkinColonies.settleAlgae(level, a, p, dt)) continue;
      if (!p.goal && p.age >= p.searchAt) {
        search(p);
        p.searchAt = p.age + 100;
      }
      if (!p.goal) {
        drift(p, dt);
        continue;
      }
      var dest = spatial.request(p.goalCell);
      var support = new SpatialEcosystem.Support(p.support, p.target, p.face, p.gx, p.gy, p.gz);
      if (dest == null || !dest.loaded || dest.dirty) continue;
      if (!dest.supports.contains(support)
          || !empty(p.goalCell, support, p.id, p.kind,p.algalMorph)
          || attachmentScore(p, p.goalCell) <= 0) {
        p.goal = false;
        continue;
      }
      var landing=arrival(p,support);
      if(landing==null){p.goal=false;continue;}
      double x=landing.x,y=landing.y,z=landing.z;
      if (Math.hypot(x - p.x, z - p.z) > .03) y = p.y;
      double dx = x - p.x,
          dy = y - p.y,
          dz = z - p.z;
      var flow = a.environment(level).cached(p.cell).fluidFlow();
      var motion=com.taremon.anchorlib.biology.environment.FlowLocomotion.approach(
          new net.minecraft.world.phys.Vec3(dx,dy,dz),
          new net.minecraft.world.phys.Vec3(flow.x(),flow.y(),flow.z()).scale(.55*Math.min(40,dt)),
          BiologyRates.get("propagule_speed")*Math.min(40,dt));
      x=p.x+motion.x;y=p.y+motion.y;z=p.z+motion.z;
      long next = key(x, y, z);
      if (grid.cellIndex(next) < 0) { p.goal = false; continue; }
      if (!segment(p.x, p.y, p.z, x, y, z, p.id)) {
        p.goal = false;
        continue;
      }
      store.cell(p.cell).revision++;
      p.x = x;
      p.y = y;
      p.z = z;
      p.cell = next;
      store.cell(next).revision++;
      if (Math.abs(p.x-landing.x)<.03 && Math.abs(p.y-landing.y)<.03 && Math.abs(p.z-landing.z)<.03) {
        store.settle(p,support);
        AlgalSurfaceLayout.refresh(level,a,store.at(p.goalCell));
      }
    }
  }
}
