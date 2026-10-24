package com.taremon.shores.overlay;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.overlay.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.environment.*;
import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.shores.network.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import java.util.*;

/** Shores owns every ecological name, tag, value provider and domain boundary. */
public final class ShoreOverlays {
  public record Context(ServerLevel level, EcosystemData.Anchor anchor) {}

  public static final BlockBox BOX = new BlockBox(-31, -31, -31, 63, 63, 63);
  public static final OverlayGeometry CELLS = new OverlayGeometry(BOX, 3, keys()),
      BLOCKS = new OverlayGeometry(BOX, 1, new long[0]);
  public static final OverlayRegistry<Context> REGISTRY = create();

  private ShoreOverlays() {}

  private static final java.util.Map<
          com.taremon.anchorlib.environment.AnchorGeometry, OverlayGeometry[]>
      GEOMETRIES = new java.util.HashMap<>();

  private static long[] keys() {
    return keys(com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
  }

  private static long[] keys(com.taremon.anchorlib.environment.AnchorGeometry g) {
    long[] out = new long[g.cellCount()];
    for (int i = 0; i < out.length; i++) out[i] = g.keyAtIndex(i);
    return out;
  }

  public static BlockBox box(Context c) {
    var g = c.anchor.geometry;
    return new BlockBox(
        g.minBlock(), g.minBlock(), g.minBlock(), g.sideBlocks(), g.sideBlocks(), g.sideBlocks());
  }

  public static OverlayGeometry geometry(Context c, String id) {
    var g = c.anchor.geometry;
    var pair =
        GEOMETRIES.computeIfAbsent(
            g,
            k -> {
              var b = box(c);
              return new OverlayGeometry[] {
                new OverlayGeometry(b, 3, keys(k)), new OverlayGeometry(b, 1, new long[0])
              };
            });
    return pair[REGISTRY.metric(id) instanceof CategoricalMetric<?> ? 1 : 0];
  }

  public static Gradient temperaturePalette() {
    return Gradient.divergingContrast(0xff10266a, 0xffd7e1d7, 0xffdb2527, .5);
  }

  public static OverlayText text(String id, String label) {
    return new OverlayText("overlay.taremon_shores." + id, label);
  }

  private static ScalarMetric.Value value(com.taremon.anchorlib.environment.ScalarValue v) {
    return v.available() ? ScalarMetric.Value.present(v.value()) : ScalarMetric.Value.missing();
  }

  private static ScalarMetric<Context> scalar(
      String id,
      String label,
      Gradient gradient,
      AlphaCurve alpha,
      String low,
      String high,
      ScalarMetric.Provider<Context> provider) {
    return new ScalarMetric<>(
        id,
        text(id, label),
        0,
        1,
        gradient,
        alpha,
        2,
        text(id + ".low", low),
        text(id + ".high", high),
        provider,
        (c, cursor) -> EnvironmentalHeatmap.warm(c.level, c.anchor, cursor, id),
        c -> c.anchor.environment(c.level).known(),
        id.equals("temperature") ? 16 : 8);
  }

  private static OverlayRegistry<Context> create() {
    var r = new OverlayRegistry<Context>("taremon_shores");
    r.register(
        scalar(
            "moisture",
            "Moisture",
            Gradient.sequential(0xffd9e7f1, 0xff031b68),
            AlphaCurve.sequential(4, 96),
            "Dry",
            "Saturated",
            (c, k) -> value(c.anchor.environment(c.level).cached(k).moisture())));
    r.register(
        scalar(
            "temperature",
            "Temperature",
            temperaturePalette(),
            new AlphaCurve(96, 4, 96, .5),
            "Cold",
            "Hot",
            (c, k) -> value(c.anchor.environment(c.level).cached(k).temperature())));
    r.register(
        new VectorMetric<Context>(
            "currents",
            text("currents", "Air / Ocean Currents"),
            temperaturePalette(),
            (c, k) -> {
              var cell = c.anchor.environment(c.level).cached(k);
              var temperature = cell.temperature();
              if (!temperature.available() || cell.medium() == ThermalModel.Medium.LAND)
                return VectorMetric.Value.missing();
              var flow =
                  cell.medium() == ThermalModel.Medium.WATER ? cell.fluidFlow() : cell.airFlow();
              return new VectorMetric.Value(
                  true, flow.x(), flow.y(), flow.z(), temperature.value());
            },
            (c, cursor) -> EnvironmentalHeatmap.warm(c.level, c.anchor, cursor, "currents"),
            c -> c.anchor.environment(c.level).known(),
            c ->
                new VectorMetric.Clock(
                    c.anchor.clock.units() / 2.,
                    c.anchor.paused() || !c.anchor.simulationLoaded()
                        ? 0
                        : c.anchor.clock.speed())));
    r.register(
        scalar(
            "depth",
            "Depth / Light",
            Gradient.sequential(0xffffdf50, 0xff351345),
            AlphaCurve.constant(12),
            "Shallow / bright",
            "Deep / dark",
            (c, k) -> {
              var e = c.anchor.environment(c.level);
              return e.cached(k).moisture().available()
                  ? value(e.depth(k, true))
                  : ScalarMetric.Value.missing();
            }));
    r.register(
        scalar(
            "light",
            "Effective Light",
            Gradient.sequential(0xff211436, 0xffffefb0),
            AlphaCurve.constant(24),
            "Dark",
            "Bright",
            (c, k) -> value(c.anchor.environment(c.level).light(k, true))));
    String[] resources = {
      "salinity", "oxygen", "phytoplankton", "zooplankton", "detritus", "abiotic"
    };
    String[] labels = {
      "Salinity",
      "Oxygen / μαροπυνμα",
      "Phytoplankton Biomass",
      "Zooplankton Population",
      "Detritus Mass",
      "Abiotic Mass"
    };
    int[] resourceColors = {0x087F87, 0x16BFE5, 0x3D9444, 0xB9DFF1, 0x785E3E, 0xB7B4A0};
    for (int i = 0; i < resources.length; i++) {
      String id = resources[i];
      r.register(
          new ScalarMetric<Context>(
              id,
              text(id, labels[i]),
              0,
              1,
              Gradient.sequential(0xffe9f2ee, 0xff000000 | resourceColors[i]),
              AlphaCurve.sequential(4, 96),
              2,
              text(id + ".low", "Low"),
              text(id + ".high", "High"),
              (c, k) -> value(c.anchor.spatial(c.level).scalar(k, id)),
              (c, cursor) -> {
                for (int n = 0; n < 8; n++)
                  c.anchor
                      .spatial(c.level)
                      .request(
                          c.anchor.geometry.keyAtIndex(
                              (cursor + n) % c.anchor.geometry.cellCount()));
                return (cursor + 8) % c.anchor.geometry.cellCount();
              },
              c ->
                  (int)
                      c.anchor.biology.cells().values().stream()
                          .filter(v -> v.known && (v.aquatic || id.equals("oxygen") && v.airKnown))
                          .count()));
    }
    r.register(
        new ScalarMetric<Context>(
            "territory",
            text("territory", "Chonky Territorial Pressure"),
            0,
            1,
            Gradient.sequential(0xffffeeee, 0xffd41522),
            AlphaCurve.sequential(4, 112),
            2,
            text("territory.low", "Low"),
            text("territory.high", "High"),
            (c, k) -> {
              var layout = c.anchor.grid(c.level.dimension().location().toString()).layout();
              return ScalarMetric.Value.present(
                  c.anchor.territories.pressure(
                      k, layout.minX(k) + 1.5, layout.centerY(k), layout.minZ(k) + 1.5, null));
            },
            (c, cursor) -> cursor,
            c -> c.anchor.territories.size()));
    String[] names = {
      "granular", "muddy", "consolidated", "rough", "porous", "calcareous", "biogenic"
    };
    int[] colors = {0xEDB077, 0x5C4405, 0x9C9384, 0x330707, 0xE8E6A5, 0xE4FFB3, 0x356334};
    var categories = new ArrayList<CategoricalMetric.Category>();
    for (int i = 0; i < names.length; i++) {
      String name = names[i];
      categories.add(
          new CategoricalMetric.Category(
              name,
              text("substrate." + name, Character.toUpperCase(name.charAt(0)) + name.substring(1)),
              (int) SubstrateTraits.values()[i].bit,
              colors[i]));
    }
    r.register(
        new CategoricalMetric<>(
            "substrate",
            text("substrate", "Substrate"),
            categories,
            96,
            (c, x, y, z) -> {
              var pos = c.anchor.pos.offset(x, y, z);
              var chunk =
                  c.level
                      .getChunkSource()
                      .getChunkNow(Math.floorDiv(pos.getX(), 16), Math.floorDiv(pos.getZ(), 16));
              if (chunk == null) return BlockOverlayCache.UNAVAILABLE;
              var state = c.anchor.structure().state(c.level, pos);
              return state.isAir() || state.is(Blocks.WATER) || state.is(Blocks.LAVA)
                  ? 0
                  : (int) SubstrateLookup.mask(state);
            }));
    return r;
  }

  public static void bootstrap() {
    OverlayNetwork.selectionHandler(REGISTRY.id(), InspectorNetwork::selectOverlay);
  }

  public static OverlayGeometry geometry(String id) {
    return REGISTRY.metric(id) instanceof CategoricalMetric<?> ? BLOCKS : CELLS;
  }

  public static boolean contains(Context c, int index) {
    return c.anchor.contains(
        c.anchor.pos.getX() + box(c).x(index) + .5,
        c.anchor.pos.getY() + box(c).y(index) + .5,
        c.anchor.pos.getZ() + box(c).z(index) + .5);
  }

  public static boolean ready(Context c) {
    return c.level
            .getChunkSource()
            .getChunkNow(
                Math.floorDiv(c.anchor.pos.getX(), 16), Math.floorDiv(c.anchor.pos.getZ(), 16))
        != null;
  }

  public static void changed(ServerLevel level, BlockPos pos) {
    for (var c : REGISTRY.cachedContexts())
      if (c.level == level)
        REGISTRY.invalidate(
            c,
            pos.getX() - c.anchor.pos.getX(),
            pos.getY() - c.anchor.pos.getY(),
            pos.getZ() - c.anchor.pos.getZ());
  }

  public static void chunk(ServerLevel level, int x, int z) {
    for (var c : REGISTRY.cachedContexts())
      if (c.level == level)
        REGISTRY.invalidateColumns(
            c,
            x * 16 - c.anchor.pos.getX(),
            z * 16 - c.anchor.pos.getZ(),
            x * 16 + 15 - c.anchor.pos.getX(),
            z * 16 + 15 - c.anchor.pos.getZ());
  }

  public static void removed(ServerLevel level, UUID id) {
    REGISTRY.removeContexts(c -> c.level == level && c.anchor.id.equals(id));
  }

  public static void unloaded(ServerLevel level) {
    REGISTRY.removeContexts(c -> c.level == level);
  }
}
