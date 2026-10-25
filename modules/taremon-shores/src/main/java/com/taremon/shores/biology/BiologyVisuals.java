package com.taremon.shores.biology;

import com.taremon.anchorlib.environment.CellKey3D;
import com.taremon.anchorlib.environment.MarineCellGrid;
import java.util.*;

/** Shared production geometry. Zoo/phyto pixels remain 1/16; coral units match Sponge at 1/4. */
public final class BiologyVisuals {
  public static final float PIXEL = 1f / 16, CORAL_UNIT = .25f;
  public static final int MAX_PHYTO = 32, MAX_ZOO = 6, MAX_ZOO_MICRO = 16;

  public record ModelQuad(float[] xyz, float[] uv) {}

  @FunctionalInterface
  public interface Seagrass {
    List<ModelQuad> quads();
  }

  public record Motion(
      int type, int phase, float interaction, float x, float y, float z, int action, int flow) {
    public Motion(int type, int phase, float interaction, float x, float y, float z) {
      this(type, phase, interaction, x, y, z, -1, -1);
    }

    public Motion action(int state) {
      return new Motion(type, phase, interaction, x, y, z, state, flow);
    }

    public Motion flow(int slot) {
      return new Motion(type, phase, interaction, x, y, z, action, slot);
    }

    public int phaseCode() {
      return action < 0 ? phase : action * 16 + Math.floorMod(phase, 16);
    }

    public float interactionCode() {
      return flow < 0 ? interaction : (flow + .25f) / 127f;
    }

    public int pivot() {
      return (Math.round((x + 32) * 16) & 1023)
          | ((Math.round((y + 32) * 16) & 1023) << 10)
          | ((Math.round((z + 32) * 16) & 1023) << 20)
          | (action >= 0 ? 1 << 30 : 0)
          | (flow >= 0 ? 1 << 31 : 0);
    }

    /** 1/16 precision, periodic 64-block packing; vertex proximity selects the unique Anchor-relative pivot. */
    public double[] decodedPivot(float vx, float vy, float vz) {
      int bits = pivot();
      double px = (bits & 1023) / 16.0 - 32,
          py = (bits >> 10 & 1023) / 16.0 - 32,
          pz = (bits >> 20 & 1023) / 16.0 - 32;
      return new double[] {
        px + 64 * Math.floor((vx - px + 32) / 64),
        py + 64 * Math.floor((vy - py + 32) / 64),
        pz + 64 * Math.floor((vz - pz + 32) / 64)
      };
    }
  }

  @FunctionalInterface
  public interface Quad {
    void emit(int group, int argb, String texture, Motion motion, float[] xyz, float[] uv);
  }

  private record Voxel(int x, int y, int z) {}

  private BiologyVisuals() {}

  public static int lerp(int a, int b, double t) {
    t = CellResources.clamp(t);
    int out = 0;
    for (int shift : new int[] {16, 8, 0})
      out |= (int) Math.round((a >> shift & 255) * (1 - t) + (b >> shift & 255) * t) << shift;
    return out;
  }

  public static int vegetation(double condition) {
    int[] colors = {0x6B4B32, 0xAD8542, 0xC6C75C, 0x8B9A50, 0x65BF79};
    double t = CellResources.clamp(condition) * 4;
    int i = Math.min(3, (int) t);
    return lerp(colors[i], colors[i + 1], t - i);
  }

  public static int salinityColor(double salinity) {
    double t = CellResources.clamp((salinity - .2) / .8);
    t = t * t * (3 - 2 * t);
    return lerp(0x132F57, 0x087F87, t * t);
  }

  public static double density(double mass, int maximum) {
    return CellResources.normalize(mass) * maximum;
  }

  public static long visualSignature(BiologyNetwork.Cell c) {
    return visualSignature(c, appearance(c, null));
  }

  public static long visualSignature(BiologyNetwork.Cell c, BiomassVisibility.Appearance optical) {
    long h = c.waterMask();
    h = h * 31 + c.phytoState().activity();
    h = h * 31 + c.zooState().activity();
    h = h * 31 + optical.hashCode();
    for (var o : c.individuals()) {
      h = 31 * h + o.id().hashCode();
      h = 31 * h + o.phenotype();
      h = 31 * h + o.algalMorph();
      h =
          31 * h
              + (o.kind() == 2 || o.kind() == 3
                  ? Float.floatToIntBits(o.x())
                  : Math.round(o.x() * 256));
      h =
          31 * h
              + (o.kind() == 2 || o.kind() == 3
                  ? Float.floatToIntBits(o.y())
                  : Math.round(o.y() * 256));
      h =
          31 * h
              + (o.kind() == 2 || o.kind() == 3
                  ? Float.floatToIntBits(o.z())
                  : Math.round(o.z() * 256));
      h = 31 * h + (o.kind()==0 ? AlgalGeometry.mask(o) : Math.round(o.biomass() * 96));
      h = 31 * h + (o.kind()==0 ? AlgalGeometry.color(o) : Math.round(o.condition() * 255));
      h = 31 * h + (o.kind()==0 ? 0 : Math.round(o.symbiontHealth() * 255));
    }
    return h;
  }

  public static void cell(BiologyNetwork.Cell c, Seagrass grass, Quad out) {
    cell(c, grass, List.of(), out);
  }

  public static void cell(
      BiologyNetwork.Cell c,
      Seagrass grass,
      Collection<BiologyLayout.Bounds> reservations,
      Quad out) {
    cell(c, grass, reservations, appearance(c, null), out);
  }

  public static void cell(
      BiologyNetwork.Cell c,
      Seagrass grass,
      Collection<BiologyLayout.Bounds> reservations,
      BiomassVisibility.Appearance optical,
      Quad out) {
    for (var o : c.individuals()) organism(o, grass, out);
    if (!optical.suspended()) return;
    var layout = new BiologyLayout(c, grass, reservations);
    // Anchored colonies reserve space first. Zoo then reserves its whole animated silhouette; phyto
    // cannot enter it.
    particles(c, true, layout, optical, out);
    particles(c, false, layout, optical, out);
    debris(c, layout, optical, out);
  }

  public static int variant(List<Float> frequencies, double draw) {
    for (int i = 0; i < frequencies.size(); i++) {
      draw -= frequencies.get(i);
      if (draw < 0) return i;
    }
    return frequencies.size() - 1;
  }

  public static int opticalBand(BiologyNetwork.Cell c, BiomassVisibility.Kind kind) {
    return BiomassVisibility.band(
        kind,
        CellResources.normalize(
            switch (kind) {
              case PHYTO -> c.phyto();
              case ZOO -> c.zoo();
              case DETRITUS -> c.detritus();
              case DISSOLVED -> c.abiotic();
            }));
  }

  public static BiomassVisibility.Appearance appearance(
      BiologyNetwork.Cell c, BiomassVisibility.Appearance old) {
    int p =
        BiomassVisibility.stableBand(
            BiomassVisibility.Kind.PHYTO,
            CellResources.normalize(c.phyto()),
            old == null ? -1 : old.phyto());
    int z =
        BiomassVisibility.stableBand(
            BiomassVisibility.Kind.ZOO,
            CellResources.normalize(c.zoo()),
            old == null ? -1 : old.zoo());
    int d =
        BiomassVisibility.stableBand(
            BiomassVisibility.Kind.DETRITUS,
            CellResources.normalize(c.detritus()),
            old == null ? -1 : old.detritus());
    return new BiomassVisibility.Appearance(
        p, z, d, p == 0 ? 0 : Math.round(c.phytoCondition() * 15));
  }

  private static void particles(
      BiologyNetwork.Cell c,
      boolean zoo,
      BiologyLayout layout,
      BiomassVisibility.Appearance optical,
      Quad out) {
    var kind = zoo ? BiomassVisibility.Kind.ZOO : BiomassVisibility.Kind.PHYTO;
    int band = zoo ? optical.zoo() : optical.phyto(), count = BiomassVisibility.count(kind, band);
    for (int i = 0; i < count; i++) {
      float side = zoo ? PIXEL : .25f + band * .15f;
      var site = layout.placeAggregate(side, i, zoo ? 0x92874L : 0x6243L);
      if (site == null) continue;
      int phase = Math.floorMod((int) BiologyStore.mix(c.seed() + i), 255) - 127;
      var motion =
          new Motion(97, phase, 0, site.x(), site.y(), site.z())
              .action((zoo ? c.zooState() : c.phytoState()).activity());
      int alpha = zoo ? 24 + band * 8 : 8 + band * 6;
      int rgb = zoo ? 0xD5E4DA : lerp(0x83C78A, vegetation(optical.pigment() / 15.0), .25);
      patch(zoo ? 2 : 1, alpha << 24 | rgb, motion, site.x(), site.y(), site.z(), side, out);
    }
  }

  private static void debris(
      BiologyNetwork.Cell c, BiologyLayout layout, BiomassVisibility.Appearance optical, Quad out) {
    int band = optical.detritus(),
        count = BiomassVisibility.count(BiomassVisibility.Kind.DETRITUS, band);
    for (int i = 0; i < count; i++) {
      var site = layout.placeAggregate(PIXEL, i, 0xDE71);
      if (site == null) continue;
      int color = (24 + band * 8) << 24 | 0xB8A98A;
      var motion =
          new Motion(
              97,
              Math.floorMod((int) BiologyStore.mix(c.seed() + i * 197L + 29), 255) - 127,
              0,
              site.x(),
              site.y(),
              site.z());
      patch(1, color, motion, site.x(), site.y(), site.z(), PIXEL, out);
    }
  }

  static void patch(
      int group, int color, Motion motion, float x, float y, float z, float side, Quad out) {
    // Crossed double-sided soft patches stay visible from every viewing direction.
    float mid = side / 2;
    float[][] planes = {
      {x, y, z + mid, x + side, y, z + mid, x + side, y + side, z + mid, x, y + side, z + mid},
      {x + mid, y, z, x + mid, y, z + side, x + mid, y + side, z + side, x + mid, y + side, z}
    };
    for (var plane : planes) {
      out.emit(group, color, "taremon_shores:block/biomass_haze", motion, plane, FULL_UV);
      float[] reverse = new float[12];
      for (int v = 0; v < 4; v++) System.arraycopy(plane, (3 - v) * 3, reverse, v * 3, 3);
      out.emit(group, color, "taremon_shores:block/biomass_haze", motion, reverse, FULL_UV);
    }
  }

  /** Conservative all-phase envelope, including every action and appendage; model size is never scaled. */
  private static final Map<Integer, BiologyLayout.Bounds> ENVELOPES = new HashMap<>();

  public static BiologyLayout.Bounds envelope(int variant, int yaw) {
    return envelope(variant, yaw, true);
  }

  public static synchronized BiologyLayout.Bounds envelope(int variant, int yaw, boolean reaction) {
    int key = (variant * 4 + (yaw & 3)) * 2 + (reaction ? 1 : 0);
    var cached = ENVELOPES.get(key);
    if (cached != null) return cached;
    var bounds = new double[] {1e9, 1e9, 1e9, -1e9, -1e9, -1e9};
    if (variant < 0) {
      double drift = variant < 0 ? .10 : 0;
      cached =
          new BiologyLayout.Bounds(
              -drift, -drift, -drift, PIXEL + drift, PIXEL + drift, PIXEL + drift);
    } else {
      zooplankter(
          variant,
          yaw,
          0,
          0,
          0,
          1,
          0,
          0,
          (g, col, t, m, xyz, uv) -> {
            for (int i = 0;
                i < 4;
                i++) { // Appendages, yaw and swimming have analytically bounded amplitudes.
              float[] local =
                  yaw(
                      new float[] {
                        xyz[i * 3], xyz[i * 3 + 1], xyz[i * 3 + 2], 0, 0, 0, 0, 0, 0, 0, 0, 0
                      },
                      (4 - yaw) & 3,
                      0,
                      0,
                      0);
              double x = local[0], y = local[1], z = local[2];
              double dx =
                  variant < 4
                      ? .03 + .26 * Math.abs(z) + .035 * Math.abs(x)
                      : .018 + .16 * Math.abs(z) + .013 * Math.abs(x);
              double dy = variant < 4 ? .07 + .65 * Math.abs(x) + .075 * Math.max(0, z) : .055;
              double dz =
                  variant < 4
                      ? .09 + .26 * Math.abs(x) + .035 * Math.abs(z)
                      : .055 + .16 * Math.abs(x) + .013 * Math.abs(z);
              // Paired reaction translation is at most .06 per horizontal axis.
              if (reaction) {
                dx += .06;
                dz += .06;
              }
              float[] corners = {
                (float) (x - dx),
                (float) (y - dy),
                (float) (z - dz),
                (float) (x + dx),
                (float) (y + dy),
                (float) (z + dz),
                0,
                0,
                0,
                0,
                0,
                0
              };
              var a = yaw(corners, yaw, 0, 0, 0);
              for (int v = 0; v < 2; v++)
                for (int k = 0; k < 3; k++) {
                  bounds[k] = Math.min(bounds[k], a[v * 3 + k]);
                  bounds[k + 3] = Math.max(bounds[k + 3], a[v * 3 + k]);
                }
            }
          });
      cached =
          new BiologyLayout.Bounds(
              bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]);
    }
    ENVELOPES.put(key, cached);
    return cached;
  }

  private static void put(Map<Voxel, Integer> shape, int x, int y, int z, int color) {
    shape.put(new Voxel(x, y, z), color);
  }

  private static final List<Map<Voxel, Integer>> ZOO =
      List.of(zooShape(0), zooShape(1), zooShape(2), zooShape(3));

  private static Map<Voxel, Integer> zooShape(int type) {
    var s = new LinkedHashMap<Voxel, Integer>();
    int base =
        switch (type) {
          case 0 -> 0xB9DFE6;
          case 1 -> 0xE9DFC6;
          case 2 -> 0xE9C2A5;
          default -> 0xC4E5ED;
        };
    int light = lerp(base, 0xFFFFFF, .40),
        shade = lerp(base, 0x718F9B, .20),
        accent = type == 2 ? 0xDFA989 : 0x91C6D5;
    // Rounded stepped carapace: broad cheeks, tapered abdomen, lighter dorsal cap.
    for (int z = -2; z <= 2; z++)
      for (int y = 0; y < 4; y++) {
        int half = (y == 0 || y == 3 || z == 2) ? 1 : 2;
        if (type == 3) half = Math.min(half, 1);
        for (int x = -half; x <= half; x++) put(s, x, y, z, y == 3 ? light : y == 0 ? shade : base);
      }
    // Two small dark eyes; the pale pixels above are highlights, never giant eyeballs.
    int ex = type == 3 ? 1 : 2;
    for (int side : new int[] {-1, 1}) {
      put(s, side * ex, 2, -3, 0x294653);
      put(s, side * ex, 3, -3, 0xF1F5EA);
      put(s, side * ex, 1, -2, accent);
    }
    if (type == 0) { // Copepod: fine bent feelers, forehead, paired swimming feet.
      for (int side : new int[] {-1, 1}) {
        put(s, side, 4, -2, light);
        put(s, side * 2, 4, -2, light);
        put(s, side * 2, 4, -3, light);
        put(s, side * 3, 4, -3, accent);
        put(s, side * 3, 5, -3, accent);
        put(s, side * 2, 0, 0, accent);
        put(s, side * 2, 0, 2, light);
      }
      put(s, 0, 1, 3, accent);
      put(s, 0, 1, 4, light);
      put(s, -1, 1, 4, light);
      put(s, 1, 1, 4, light);
    } else if (type == 1) { // Rounded seed-shrimp, tiny paddles and short feelers.
      for (int side : new int[] {-1, 1}) {
        put(s, side, 4, -2, light);
        put(s, side * 2, 4, -2, accent);
        put(s, side * 3, 1, 0, light);
        put(s, side * 3, 1, 1, accent);
      }
      put(s, 0, 1, 3, light);
    } else if (type == 2) { // Krill-like abdomen curling up into a small fan.
      for (int z = 3; z <= 5; z++)
        for (int x = -1; x <= 1; x++) put(s, x, 1 + (z - 3) / 2, z, (z % 2 == 0) ? accent : base);
      put(s, 0, 1, 5, base);
      for (int x = -2; x <= 2; x++) put(s, x, 2, 6, light);
      for (int side : new int[] {-1, 1}) {
        put(s, side, 4, -2, light);
        put(s, side, 4, -3, light);
        put(s, side, 4, -4, light);
        put(s, side * 2, 4, -4, accent);
        put(s, side * 2, 0, 0, base);
        put(s, side * 3, 0, 0, light);
        put(s, side * 2, 0, 2, light);
      }
    } else { // Sea butterfly: broad stepped lobes with a blue edge and a warm core.
      for (int side : new int[] {-1, 1})
        for (int x = 2; x <= 4; x++)
          for (int z = -1; z <= 1; z++) {
            if (x == 4 && z != 0) continue;
            put(s, side * x, 1, z, x == 4 ? accent : light);
            if (x == 3) put(s, side * x, 2, z, light);
          }
      put(s, 0, 2, 0, 0xF1D4B4);
      put(s, 0, 1, 3, accent);
      put(s, 0, 1, 4, light);
      for (int side : new int[] {-1, 1}) put(s, side, 4, -2, light);
    }
    return Collections.unmodifiableMap(s);
  }

  private static int part(int type, Voxel v) {
    if (v.y >= 4) return 1;
    if (type == 3 && Math.abs(v.x) >= 2) return 2;
    if (type == 1 && Math.abs(v.x) >= 3 || v.y == 0 && Math.abs(v.x) >= 2) return 4;
    if (type == 2 && v.z >= 3 || v.z >= 3 && type != 1) return 3;
    return 0;
  }

  private static boolean plane(int type, Voxel v, int part) {
    return part == 1 || part == 2 || part == 4 || part == 3 && (type != 2 || v.z == 6);
  }

  private static float[] yaw(float[] xyz, int yaw, float x, float y, float z) {
    float[] a = xyz.clone();
    for (int i = 0; i < 12; i += 3) {
      float X = a[i] - x, Z = a[i + 2] - z;
      switch (yaw) {
        case 1 -> {
          a[i] = x - Z;
          a[i + 2] = z + X;
        }
        case 2 -> {
          a[i] = x - X;
          a[i + 2] = z - Z;
        }
        case 3 -> {
          a[i] = x + Z;
          a[i + 2] = z - X;
        }
      }
    }
    return a;
  }

  public static void zooplankter(
      int variant,
      int yaw,
      float x,
      float y,
      float z,
      double visibility,
      int phase,
      float interaction,
      Quad out) {
    if (variant >= 4) {
      smallZooplankter(variant, x, y, z, visibility, phase, interaction, out);
      return;
    }
    variant = Math.floorMod(variant, 4);
    yaw = Math.floorMod(yaw, 4);
    int alpha = (int) Math.round(212 * CellResources.clamp(visibility));
    var shapes = new HashMap<Integer, List<BiologyMesh.Pixel>>();
    var thin = new LinkedHashMap<String, Voxel>();
    final int turn = yaw;
    for (var e : ZOO.get(variant).entrySet()) {
      var v = e.getKey();
      int part = part(variant, v);
      if (plane(variant, v, part)) {
        String k = part == 2 ? v.x + ":" + v.z : v.x + ":" + v.y + ":" + v.z;
        thin.putIfAbsent(k, v);
      } else
        shapes
            .computeIfAbsent(part, k -> new ArrayList<>())
            .add(
                new BiologyMesh.Pixel(
                    2,
                    x + v.x * PIXEL,
                    y + v.y * PIXEL,
                    z + v.z * PIXEL,
                    alpha << 24 | e.getValue(),
                    false));
    }
    for (var e : shapes.entrySet()) {
      var m = new Motion(8 + variant + 4 * e.getKey() + 20 * yaw, phase, interaction, x, y, z);
      BiologyMesh.build(
          e.getValue(),
          (g, c, xyz) -> out.emit(g, c, "white", m, yaw(xyz, turn, x, y, z), FULL_UV));
    }
    for (var v : thin.values()) {
      int part = part(variant, v);
      var m = new Motion(8 + variant + 4 * part + 20 * yaw, phase, interaction, x, y, z);
      float X = x + v.x * PIXEL, Y = y + v.y * PIXEL, Z = z + v.z * PIXEL;
      float[] xyz =
          part == 2 || part == 4
              ? new float[] {
                X, Y + PIXEL, Z, X + PIXEL, Y + PIXEL, Z, X + PIXEL, Y + PIXEL, Z + PIXEL, X,
                Y + PIXEL, Z + PIXEL
              }
              : new float[] {
                X,
                Y,
                Z + PIXEL / 2,
                X + PIXEL,
                Y,
                Z + PIXEL / 2,
                X + PIXEL,
                Y + PIXEL,
                Z + PIXEL / 2,
                X,
                Y + PIXEL,
                Z + PIXEL / 2
              };
      out.emit(
          2, alpha << 24 | ZOO.get(variant).get(v), "white", m, yaw(xyz, turn, x, y, z), FULL_UV);
    }
  }

  public static void smallZooplankter(
      int variant,
      float x,
      float y,
      float z,
      double visibility,
      int phase,
      float interaction,
      Quad out) {
    int v = Math.floorMod(variant - 4, 8);
    var pixels = new ArrayList<BiologyMesh.Pixel>();
    int alpha = (int) Math.round(205 * CellResources.clamp(visibility)),
        base = v % 2 == 0 ? 0xBCDDE6 : 0xEADBC2;
    var m = new Motion(88 + v, phase, interaction, x, y, z);
    // New literal 1/16 bodies: nauplius, mini shrimp, larva and micro single/pair/lobed forms.
    int[][] shape =
        switch (v) {
          case 0 ->
              new int[][] {
                {0, 0, 0},
                {1, 0, 0},
                {0, 1, 0},
                {1, 1, 0},
                {0, 0, 1},
                {1, 0, 1},
                {-1, 1, 0},
                {2, 1, 0}
              };
          case 1 ->
              new int[][] {
                {0, 0, 0}, {0, 1, 0}, {0, 0, 1}, {0, 0, 2}, {0, 1, 2}, {-1, 1, 0}, {1, 1, 0}
              };
          case 2 -> new int[][] {{0, 0, 0}, {0, 1, 0}, {0, 0, 1}, {-1, 0, 1}, {1, 0, 1}};
          case 3 -> new int[][] {{0, 0, 0}, {0, 1, 0}, {0, 0, 1}, {-1, 1, 1}, {1, 1, 1}};
          case 4 -> new int[][] {{0, 0, 0}};
          case 5 -> new int[][] {{0, 0, 0}, {0, 0, 1}};
          case 6 -> new int[][] {{0, 0, 0}, {0, 1, 0}};
          default -> new int[][] {{0, 0, 0}, {-1, 0, 1}, {1, 0, 1}};
        };
    for (var a : shape)
      pixels.add(
          new BiologyMesh.Pixel(
              2,
              x + a[0] * PIXEL,
              y + a[1] * PIXEL,
              z + a[2] * PIXEL,
              alpha << 24 | (a[1] == 1 ? lerp(base, 0xFFFFFF, .3) : base),
              false));
    BiologyMesh.build(pixels, (g, c, xyz) -> out.emit(g, c, "white", m, xyz, FULL_UV));
    if (v < 4) {
      float X = x, Y = y + PIXEL, Z = z;
      float[] eye = {X, Y, Z, X + PIXEL, Y, Z, X + PIXEL, Y + PIXEL, Z, X, Y + PIXEL, Z};
      out.emit(2, alpha << 24 | 0x355B68, "white", m, eye, FULL_UV);
    }
  }

  private static final float[] FULL_UV = {0, 1, 1, 1, 1, 0, 0, 0};
  private static final int[][] CORAL = {
    {0, 0, 0},
    {-1, 0, 0},
    {1, 0, 0},
    {0, 0, -1},
    {0, 0, 1},
    {-1, 0, -1},
    {1, 0, 1},
    {-1, 0, 1},
    {1, 0, -1},
    {0, 1, 0},
    {-1, 1, 0},
    {0, 1, -1}
  };

  /** Same rooted 12-piece expansion and unit scale as the actual, unmodified PorousBodyRenderer. */
  public static List<int[]> coralUnits() {
    return Arrays.stream(CORAL).map(int[]::clone).toList();
  }

  public static float[] orient(float[] a, int face, float px, float py, float pz) {
    float[] out = a.clone();
    for (int i = 0; i < a.length; i += 3) {
      float x = a[i], y = a[i + 1], z = a[i + 2], X = x, Y = y, Z = z;
      switch (face) {
        case 0 -> Y = -y;
        case 2 -> {
          Y = z;
          Z = -y;
        }
        case 3 -> {
          Y = z;
          Z = y;
        }
        case 4 -> {
          X = -y;
          Y = x;
        }
        case 5 -> {
          X = y;
          Y = x;
        }
      }
      out[i] = px + X;
      out[i + 1] = py + Y;
      out[i + 2] = pz + Z;
    }
    return out;
  }

  public static void organism(BiologyNetwork.Individual o, Seagrass grass, Quad out) {
    int phase = Math.floorMod((int) BiologyStore.mix(o.seed()), 255) - 127;
    if (o.kind() == 4) {
      int n = Math.min(12, (int) Math.ceil(CellResources.normalize(o.biomass()) * 32));
      var random = new Random(o.seed());
      for (int i = 0; i < n; i++) {
        float x = o.x() + ((i / 3) % 3 - 1) * .65f,
            y = o.y() + (i / 9) * .38f,
            z = o.z() + (i % 3 - 1) * .65f;
        x += (random.nextFloat() - .5f) * .08f;
        y += (random.nextFloat() - .5f) * .08f;
        z += (random.nextFloat() - .5f) * .08f;
        var motion =
            new Motion(96, Math.floorMod(phase + i * 19, 255) - 127, 0, x + .125f, y + .125f, z);
        int count = i % 4 == 0 ? 2 : 1;
        for (int piece = 0; piece < count; piece++) {
          float X = x + piece * .25f, Y = y, Z = z;
          float[] xyz = {X, Y, Z, X + .25f, Y, Z, X + .25f, Y + .25f, Z, X, Y + .25f, Z};
          out.emit(0, o.condition() > .65 ? 0xFFE5C96C : 0xFFF1DC96, "white", motion, xyz, FULL_UV);
        }
      }
      return;
    }

    if (o.kind() >= 2) {
      boolean algae = o.kind() == 2;
      var m = new Motion(7, phase, 0, o.x(), o.y(), o.z());
      String texture =
          algae
              ? "taremon_shores:block/macroalgae_propagule"
              : "taremon_shores:block/coral_planula";
      for (int z = -1; z <= 1; z++)
        for (int x = -1; x <= 1; x++)
          for (int y = 0; y < 2; y++) {
            if (Math.abs(x) == 1 && Math.abs(z) == 1 && y == 1) continue;
            int color =
                algae ? (0xFF000000 | lerp(AlgalMorph.network(o.algalMorph()).color(o.condition(),o.phenotype()),0xE7E5C9,y==1?.45:.1)) : (y == 1 ? 0xFFFFE5C9 : 0xFFF1AE9B);
            if (!algae && z == -1 && y == 1 && x != 0) color = 0xFF374B57;
            box(
                0,
                color,
                texture,
                m,
                o.x() + x * PIXEL,
                o.y() + y * PIXEL,
                o.z() + z * PIXEL,
                PIXEL,
                algae ? propaguleFaces(x, y, z) : 63,
                algae ? (z + 1) * 3 + x + 1 + y * 16 : 0,
                out);
          }
      return;
    }
    if (o.kind() == 0) {
      AlgalGeometry.emit(o, out);
      return;
    }
    double amount = Math.min(12, Math.max(0, o.biomass()));
    int n = (int) Math.ceil(amount);
    String[] textures = {
      "bubble_coral_block",
      "tube_coral_block",
      "brain_coral_block",
      "fire_coral_block",
      "horn_coral_block"
    };
    String texture = textures[o.phenotype() % 5];
    var occupied = new HashMap<String, Integer>();
    for (int i = 0; i < n; i++) {
      var unit = CoralShape.units(o.seed()).get(i);
      int[] v = {unit.x(), unit.y(), unit.z()};
      occupied.put(v[0] + ":" + v[1] + ":" + v[2], i);
    }
    int[][] dirs = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
    for (int i = 0; i < n; i++) {
      var unit = CoralShape.units(o.seed()).get(i);
      int[] v = {unit.x(), unit.y(), unit.z()};
      int alpha = (int) Math.round(255 * Math.min(1, amount - i)), mask = 63;
      for (int f = 0; f < 6; f++) {
        var d = dirs[f];
        Integer other = occupied.get((v[0] + d[0]) + ":" + (v[1] + d[1]) + ":" + (v[2] + d[2]));
        if (other != null && other + 1 <= amount) mask &= ~(1 << f);
      }
      int rgb =
          lerp(
              0x8C897A,
              0xFFFFFF,
              CellResources.clamp(o.condition() / (.4 + .6 * o.symbiontHealth())));
      var m = new Motion(0, phase, 1 - o.symbiontHealth(), o.x(), o.y(), o.z());
      final int piece = i;
      box(
          0,
          alpha << 24 | rgb,
          texture,
          m,
          v[0] * CORAL_UNIT - CORAL_UNIT / 2 + CoralShape.offsetX(o.seed()),
          v[1] * CORAL_UNIT,
          v[2] * CORAL_UNIT - CORAL_UNIT / 2 + CoralShape.offsetZ(o.seed()),
          CORAL_UNIT,
          mask,
          piece,
          (g, c, t, mo, xyz, uv) ->
              out.emit(g, c, t, mo, orient(xyz, o.face(), o.x(), o.y(), o.z()), uv));
    }
  }

  private static final int[][][] FACES = {
    {{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}},
    {{1, 0, 1}, {1, 0, 0}, {1, 1, 0}, {1, 1, 1}},
    {{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}},
    {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}},
    {{1, 0, 0}, {0, 0, 0}, {0, 1, 0}, {1, 1, 0}},
    {{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}}
  };

  private static final int[][] PROPAGULE_NEIGHBORS = {{-1,0,0},{1,0,0},{0,-1,0},{0,1,0},{0,0,-1},{0,0,1}};

  private static boolean propaguleVoxel(int x, int y, int z) {
    return Math.abs(x) <= 1 && Math.abs(z) <= 1 && y >= 0 && y <= 1
        && !(Math.abs(x) == 1 && Math.abs(z) == 1 && y == 1);
  }

  static int propaguleFaces(int x, int y, int z) {
    int mask = 0;
    for (int face = 0; face < 6; face++)
      if (!propaguleVoxel(x + PROPAGULE_NEIGHBORS[face][0], y + PROPAGULE_NEIGHBORS[face][1], z + PROPAGULE_NEIGHBORS[face][2]))
        mask |= 1 << face;
    return mask;
  }

  public static void box(
      int group,
      int color,
      String texture,
      Motion motion,
      float x,
      float y,
      float z,
      float side,
      int mask,
      int tile,
      Quad out) {
    float[] shades = {.82f, .90f, .67f, 1, .86f, .95f};
    for (int f = 0; f < 6; f++) {
      if ((mask & (1 << f)) == 0) continue;
      float[] xyz = new float[12], uv = FULL_UV.clone();
      for (int i = 0; i < 4; i++) {
        xyz[i * 3] = x + FACES[f][i][0] * side;
        xyz[i * 3 + 1] = y + FACES[f][i][1] * side;
        xyz[i * 3 + 2] = z + FACES[f][i][2] * side;
        if (side == PIXEL && texture.equals("taremon_shores:block/macroalgae_propagule")) {
          uv[i * 2] = (tile % 16 + uv[i * 2]) / 16f;
          uv[i * 2 + 1] = ((tile / 16 + f * 2) % 16 + uv[i * 2 + 1]) / 16f;
        } else if (side == CORAL_UNIT) {
          uv[i * 2] = (tile % 4 + uv[i * 2]) * .25f;
          uv[i * 2 + 1] = ((tile / 4 + f) % 4 + uv[i * 2 + 1]) * .25f;
        }
      }
      int shaded = color & 0xff000000;
      for (int shift : new int[] {16, 8, 0})
        shaded |= Math.round((color >> shift & 255) * shades[f]) << shift;
      out.emit(group, shaded, texture, motion, xyz, uv);
    }
  }
}
