package com.taremon.shores.biology;

import com.taremon.anchorlib.environment.MarineCellGrid;
import com.taremon.anchorlib.environment.AnchorGeometry;
import com.taremon.shores.ecology.*;
import net.minecraft.server.level.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.*;
import java.util.function.Consumer;

/** Nearby aggregate state, independent of the Inspector/lens and never a packet per micro-organism. */
public final class BiologyNetwork {
  private static final List<Float> NO_ZOOPLANKTON = java.util.Collections.nCopies(26,0f);
  public record Individual(
      UUID id,
      byte kind,
      long seed,
      float x,
      float y,
      float z,
      byte face,
      float biomass,
      float condition,
      byte phenotype,
      float symbiontHealth,
      byte algalMorph, int surfaceMask) {
    public Individual {
      if(surfaceMask < -1 || surfaceMask > 65535)throw new IllegalArgumentException("Invalid algal surface mask");
      if (algalMorph < 0 || algalMorph >= AlgalMorph.count())
        throw new IllegalArgumentException("Invalid algal morph");
      if (!Float.isFinite(symbiontHealth) || symbiontHealth < 0 || symbiontHealth > 1)
        throw new IllegalArgumentException("Invalid symbionts");
      if (phenotype < 0 || phenotype > 25) throw new IllegalArgumentException("Invalid phenotype");
    }

    public Individual(UUID id, byte kind, long seed, float x, float y, float z, byte face,
        float biomass, float condition, byte phenotype, float symbiontHealth, byte algalMorph) {
      this(id,kind,seed,x,y,z,face,biomass,condition,phenotype,symbiontHealth,algalMorph,-1);
    }

    public Individual(
        UUID id,
        byte kind,
        long seed,
        float x,
        float y,
        float z,
        byte face,
        float biomass,
        float condition,
        byte phenotype,
        float symbiontHealth) {
      this(id, kind, seed, x, y, z, face, biomass, condition, phenotype, symbiontHealth, (byte) 0);
    }

    public Individual(
        UUID id,
        byte kind,
        long seed,
        float x,
        float y,
        float z,
        byte face,
        float biomass,
        float condition,
        byte phenotype) {
      this(id, kind, seed, x, y, z, face, biomass, condition, phenotype, 1);
    }

    public Individual(
        UUID id,
        byte kind,
        long seed,
        float x,
        float y,
        float z,
        byte face,
        float biomass,
        float condition) {
      this(id, kind, seed, x, y, z, face, biomass, condition, (byte) Math.floorMod(seed, 5));
    }
  }

  public record State(float hunger, float energy, float happiness, byte activity) {
    public static final State DEFAULT = new State(.3f, .9f, .8f, (byte) 0);

    public State {
      if (!Float.isFinite(hunger + energy + happiness)
          || hunger < 0
          || hunger > 1
          || energy < 0
          || energy > 1
          || happiness < 0
          || happiness > 1
          || activity < 0
          || activity >= PlanktonBehavior.Activity.values().length)
        throw new IllegalArgumentException();
    }

    public static State of(PlanktonBehavior b) {
      return new State(
          (float) b.hunger, (float) b.energy, (float) b.happiness, (byte) b.activity.ordinal());
    }
  }

  public record Transfer(
      long sequence,
      long units,
      int from,
      int to,
      boolean zoo,
      float mass,
      AnchorGeometry geometry) {
    public Transfer(long sequence, long units, int from, int to, boolean zoo, float mass) {
      this(sequence, units, from, to, zoo, mass, AnchorGeometry.LEGACY);
    }

    public Transfer inGeometry(AnchorGeometry g) {
      if (geometry.equals(g)) return this;
      return new Transfer(sequence, units, from, to, zoo, mass, g);
    }

    public Transfer {
      if (sequence <= 0
          || units < 0
          || from < 0
          || to < 0
          || from >= geometry.cellCount()
          || to >= geometry.cellCount()
          || from == to
          || !Float.isFinite(mass)
          || mass <= 0) throw new IllegalArgumentException();
      long a = geometry.keyAtIndex(from), b = geometry.keyAtIndex(to);
      if (Math.abs(
                  com.taremon.anchorlib.environment.CellKey3D.x(a)
                      - com.taremon.anchorlib.environment.CellKey3D.x(b))
              + Math.abs(
                  com.taremon.anchorlib.environment.CellKey3D.y(a)
                      - com.taremon.anchorlib.environment.CellKey3D.y(b))
              + Math.abs(
                  com.taremon.anchorlib.environment.CellKey3D.z(a)
                      - com.taremon.anchorlib.environment.CellKey3D.z(b))
          != 1) throw new IllegalArgumentException();
    }
  }

  public record Cell(
      int index,
      long revision,
      int waterMask,
      long seed,
      float salinity,
      float oxygen,
      float phyto,
      float zoo,
      float detritus,
      float abiotic,
      float condition,
      float potential,
      float composition,
      float phytoCondition,
      List<Individual> individuals,
      State phytoState,
      State zooState,
      List<Float> zooVariants,
      AnchorGeometry geometry) {
    public Cell(
        int index,
        long revision,
        int waterMask,
        long seed,
        float salinity,
        float oxygen,
        float phyto,
        float zoo,
        float detritus,
        float abiotic,
        float condition,
        float potential,
        float composition,
        float phytoCondition,
        List<Individual> individuals,
        State phytoState,
        State zooState,
        List<Float> zooVariants) {
      this(
          index,
          revision,
          waterMask,
          seed,
          salinity,
          oxygen,
          phyto,
          zoo,
          detritus,
          abiotic,
          condition,
          potential,
          composition,
          phytoCondition,
          individuals,
          phytoState,
          zooState,
          zooVariants,
          AnchorGeometry.LEGACY);
    }

    public Cell inGeometry(AnchorGeometry g) {
      if (geometry.equals(g)) return this;
      return new Cell(
          index,
          revision,
          waterMask,
          seed,
          salinity,
          oxygen,
          phyto,
          zoo,
          detritus,
          abiotic,
          condition,
          potential,
          composition,
          phytoCondition,
          individuals,
          phytoState,
          zooState,
          zooVariants,
          g);
    }

    public Cell {
      individuals = List.copyOf(individuals);
      Objects.requireNonNull(phytoState);
      Objects.requireNonNull(zooState);
      zooVariants = List.copyOf(zooVariants);
      if (zooVariants.size() != 26
          || zooVariants.stream().anyMatch(v -> !Float.isFinite(v) || v < 0 || v > 1)
          || (Math.abs(zooVariants.stream().mapToDouble(Float::doubleValue).sum() - 1) > 1e-4
              && !(zoo == 0 && zooVariants.stream().allMatch(v -> v == 0))))
        throw new IllegalArgumentException("Invalid population variants");
    }

    public Cell(
        int index,
        long revision,
        int waterMask,
        long seed,
        float salinity,
        float oxygen,
        float phyto,
        float zoo,
        float detritus,
        float abiotic,
        float condition,
        float potential,
        float composition,
        float phytoCondition,
        List<Individual> individuals,
        State phytoState,
        State zooState) {
      this(
          index,
          revision,
          waterMask,
          seed,
          salinity,
          oxygen,
          phyto,
          zoo,
          detritus,
          abiotic,
          condition,
          potential,
          composition,
          phytoCondition,
          individuals,
          phytoState,
          zooState,
          java.util.stream.IntStream.range(0, 26).mapToObj(i -> i < 4 ? .25f : 0f).toList());
    }

    public Cell(
        int index,
        long revision,
        int waterMask,
        long seed,
        float salinity,
        float oxygen,
        float phyto,
        float zoo,
        float detritus,
        float abiotic,
        float condition,
        float potential,
        float composition,
        float phytoCondition,
        List<Individual> individuals) {
      this(
          index,
          revision,
          waterMask,
          seed,
          salinity,
          oxygen,
          phyto,
          zoo,
          detritus,
          abiotic,
          condition,
          potential,
          composition,
          phytoCondition,
          individuals,
          State.DEFAULT,
          State.DEFAULT);
    }

    public Cell(
        int index,
        long revision,
        int waterMask,
        long seed,
        float salinity,
        float oxygen,
        float phyto,
        float zoo,
        float detritus,
        float abiotic,
        float condition,
        float potential,
        float composition,
        List<Individual> individuals) {
      this(
          index,
          revision,
          waterMask,
          seed,
          salinity,
          oxygen,
          phyto,
          zoo,
          detritus,
          abiotic,
          condition,
          potential,
          composition,
          1,
          individuals);
    }
  }

  public record Snapshot(
      UUID anchor,
      String dimension,
      int x,
      int y,
      int z,
      long units,
      float speed,
      boolean reset,
      boolean remove,
      List<Cell> cells,
      List<Transfer> transfers,
      AnchorGeometry geometry)
      implements CustomPacketPayload {
    public Snapshot(
        UUID anchor,
        String dimension,
        int x,
        int y,
        int z,
        long units,
        float speed,
        boolean reset,
        boolean remove,
        List<Cell> cells,
        List<Transfer> transfers) {
      this(
          anchor,
          dimension,
          x,
          y,
          z,
          units,
          speed,
          reset,
          remove,
          cells,
          transfers,
          AnchorGeometry.LEGACY);
    }

    public Snapshot {
      Objects.requireNonNull(geometry);
      cells = cells.stream().map(c -> c.inGeometry(geometry)).toList();
      transfers = transfers.stream().map(t -> t.inGeometry(geometry)).toList();
      if (cells.size() > 128 || transfers.size() > 32 || dimension.length() > 128)
        throw new IllegalArgumentException();
    }

    public Snapshot(
        UUID anchor,
        String dimension,
        int x,
        int y,
        int z,
        long units,
        float speed,
        boolean reset,
        boolean remove,
        List<Cell> cells) {
      this(anchor, dimension, x, y, z, units, speed, reset, remove, cells, List.of());
    }

    public static final Type<Snapshot> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("taremon_shores", "cell_biology"));

    public Type<Snapshot> type() {
      return TYPE;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC =
        new StreamCodec<>() {
          private float finite(RegistryFriendlyByteBuf b) {
            float v = b.readFloat();
            if (!Float.isFinite(v) || v < 0) throw new IllegalArgumentException();
            return v;
          }

          private State state(RegistryFriendlyByteBuf b) {
            return new State(finite(b), finite(b), finite(b), b.readByte());
          }

          private void state(RegistryFriendlyByteBuf b, State s) {
            b.writeFloat(s.hunger);
            b.writeFloat(s.energy);
            b.writeFloat(s.happiness);
            b.writeByte(s.activity);
          }

          public Snapshot decode(RegistryFriendlyByteBuf b) {
            UUID id = b.readUUID();
            String dim = b.readUtf(128);
            int x = b.readInt(), y = b.readInt(), z = b.readInt();
            AnchorGeometry geometry = com.taremon.anchorlib.ecology.AnchorGeometryCodec.read(b);
            long units = b.readLong();
            float speed = finite(b);
            boolean reset = b.readBoolean(), remove = b.readBoolean();
            int n = b.readVarInt();
            if (n < 0 || n > 128 || speed > 3) throw new IllegalArgumentException();
            var cells = new ArrayList<Cell>();
            for (int i = 0; i < n; i++) {
              int index = b.readVarInt();
              if (index < 0 || index >= geometry.cellCount()) throw new IllegalArgumentException();
              long rev = b.readLong();
              int mask = b.readInt();
              if ((mask & ~0x7ffffff) != 0) throw new IllegalArgumentException();
              long seed = b.readLong();
              float salt = finite(b),
                  oxygen = finite(b),
                  phyto = finite(b),
                  zoo = finite(b),
                  detritus = finite(b),
                  abiotic = finite(b),
                  condition = finite(b),
                  potential = finite(b),
                  composition = finite(b),
                  phytoCondition = finite(b);
              if (phytoCondition > 1 || oxygen > 1 || salt > 1)
                throw new IllegalArgumentException();
              State ps = state(b), zs = state(b);
              var variants = new ArrayList<Float>(java.util.Collections.nCopies(26, 0f));
              int variantCount = b.readUnsignedByte();
              if (variantCount > 26) throw new IllegalArgumentException();
              for (int v = 0; v < variantCount; v++) {
                int slot = b.readUnsignedByte();
                if (slot >= 26 || variants.get(slot) != 0) throw new IllegalArgumentException();
                variants.set(slot, finite(b));
              }
              int count = b.readVarInt();
              // At least UUID + kind remain per record. Validate bytes, not ecological density.
              if (count < 0 || count > b.readableBytes() / 17) throw new IllegalArgumentException();
              var individuals = new ArrayList<Individual>();
              for (int j = 0; j < count; j++) {
                UUID oid = b.readUUID();
                byte kind = b.readByte();
                long os = b.readLong();
                float ox = b.readFloat(), oy = b.readFloat(), oz = b.readFloat();
                byte face = b.readByte();
                if (kind < 0
                    || kind > 4
                    || face < 0
                    || face > 5
                    || !Float.isFinite(ox + oy + oz)
                    || !geometry.validPosition(ox, oy, oz)) throw new IllegalArgumentException();
                individuals.add(
                    new Individual(
                        oid,
                        kind,
                        os,
                        ox,
                        oy,
                        oz,
                        face,
                        finite(b),
                        finite(b),
                        b.readByte(),
                        finite(b),
                        b.readByte(), b.readInt()));
              }
              cells.add(
                  new Cell(
                      index,
                      rev,
                      mask,
                      seed,
                      salt,
                      oxygen,
                      phyto,
                      zoo,
                      detritus,
                      abiotic,
                      condition,
                      potential,
                      composition,
                      phytoCondition,
                      individuals,
                      ps,
                      zs,
                      variants,
                      geometry));
            }
            int tn = b.readUnsignedByte();
            if (tn > 32) throw new IllegalArgumentException();
            var transfers = new ArrayList<Transfer>();
            for (int i = 0; i < tn; i++)
              transfers.add(
                  new Transfer(
                      b.readLong(),
                      b.readLong(),
                      b.readVarInt(),
                      b.readVarInt(),
                      b.readBoolean(),
                      finite(b),
                      geometry));
            return new Snapshot(
                id, dim, x, y, z, units, speed, reset, remove, cells, transfers, geometry);
          }

          public void encode(RegistryFriendlyByteBuf b, Snapshot s) {
            int wireStart = b.writerIndex();
            b.writeUUID(s.anchor);
            b.writeUtf(s.dimension, 128);
            b.writeInt(s.x);
            b.writeInt(s.y);
            b.writeInt(s.z);
            com.taremon.anchorlib.ecology.AnchorGeometryCodec.write(s.geometry, b);
            b.writeLong(s.units);
            b.writeFloat(s.speed);
            b.writeBoolean(s.reset);
            b.writeBoolean(s.remove);
            b.writeVarInt(s.cells.size());
            for (var c : s.cells) {
              b.writeVarInt(c.index);
              b.writeLong(c.revision);
              b.writeInt(c.waterMask);
              b.writeLong(c.seed);
              for (float v :
                  new float[] {
                    c.salinity,
                    c.oxygen,
                    c.phyto,
                    c.zoo,
                    c.detritus,
                    c.abiotic,
                    c.condition,
                    c.potential,
                    c.composition,
                    c.phytoCondition
                  }) b.writeFloat(v);
              state(b, c.phytoState);
              state(b, c.zooState);
              b.writeByte((int) c.zooVariants.stream().filter(v -> v > 0).count());
              for (int i = 0; i < 26; i++)
                if (c.zooVariants.get(i) > 0) {
                  b.writeByte(i);
                  b.writeFloat(c.zooVariants.get(i));
                }
              b.writeVarInt(c.individuals.size());
              for (var o : c.individuals) {
                b.writeUUID(o.id);
                b.writeByte(o.kind);
                b.writeLong(o.seed);
                b.writeFloat(o.x);
                b.writeFloat(o.y);
                b.writeFloat(o.z);
                b.writeByte(o.face);
                b.writeFloat(o.biomass);
                b.writeFloat(o.condition);
                b.writeByte(o.phenotype);
                b.writeFloat(o.symbiontHealth);
                b.writeByte(o.algalMorph);
                b.writeInt(o.surfaceMask);
              }
            }
            b.writeByte(s.transfers.size());
            for (var t : s.transfers) {
              b.writeLong(t.sequence);
              b.writeLong(t.units);
              b.writeVarInt(t.from);
              b.writeVarInt(t.to);
              b.writeBoolean(t.zoo);
              b.writeFloat(t.mass);
            }
            wireBytes.add(b.writerIndex() - wireStart);
            wirePackets.increment();
          }
        };
  }

  public static final java.util.concurrent.atomic.LongAdder
      wireBytes = new java.util.concurrent.atomic.LongAdder(),
      wirePackets = new java.util.concurrent.atomic.LongAdder();
  public static Consumer<Snapshot> client = p -> {};

  private static final class Cursor {
    final long[] revisions;

    Cursor(AnchorGeometry g) {
      revisions = new long[g.cellCount()];
    }

    final Set<Integer> propaguleCells = new HashSet<>();
    int index;
    long transferSequence;
    boolean first = true;
  }

  private static final Map<UUID, Map<UUID, Cursor>> viewers = new HashMap<>();

  public static void register(RegisterPayloadHandlersEvent e) {
    e.registrar("pr0797-population-snapshots")
        .playToClient(Snapshot.TYPE, Snapshot.CODEC, (p, c) -> client.accept(p));
  }

  public static Cell capture(EcosystemData.Anchor a, long key, CellResources c) {
    return capture(a, key, c, null);
  }

  static Cell capture(
      EcosystemData.Anchor a, long key, CellResources c, BiologyCaptureIndex index) {
    var in = a.cachedSpatial() == null ? null : a.cachedSpatial().cached(key);
    var individuals =
        new ArrayList<Individual>(
            a.biology.at(key).stream()
                .filter(o -> o.health > 0 && o.skinHost == null)
                .map(
                    o ->
                        new Individual(
                            o.id,
                            (byte) o.kind.ordinal(),
                            o.visualSeed,
                            (float) o.x,
                            (float) o.y,
                            (float) o.z,
                            (byte) o.face,
                            (float) o.biomass,
                            (float) o.visualCondition,
                            (byte)
                                o.genetics
                                    .genome()
                                    .value(
                                        com.taremon.anchorlib.biology.genetics.Genome17.Locus
                                            .PHENOTYPIC_VARIANT),
                            (float) o.symbiontHealth,
                            (byte) o.algalMorph.ordinal(), o.surfaceMask))
                .toList());
    for (var p : index == null ? a.biology.propagulesAt(key) : index.propagules(key))
      individuals.add(p.visual());
    for (var egg : index == null ? a.biology.bivalveBroodsAt(key) : index.broods(key))
      individuals.add(
          new Individual(
              egg.brood.id,
              (byte) 4,
              egg.brood.id.getLeastSignificantBits(),
              (float) egg.x,
              (float) egg.y,
              (float) egg.z,
              (byte) 1,
              (float) egg.brood.mass,
              (float) egg.brood.development));
    return new Cell(
        a.geometry.index(key),
        c.revision,
        in == null ? 0 : in.waterMask,
        c.visualSeed,
        (float) c.salinity,
        (float) c.oxygen,
        (float) c.phyto,
        (float) c.zoo,
        (float) c.detritus,
        (float) c.abiotic,
        (float) c.zooCondition,
        (float) c.zooPotential,
        (float) c.zooComposition,
        (float) c.phytoVisualCondition,
        individuals,
        State.of(c.phytoBehavior),
        State.of(c.zooBehavior),
        c.zoo == 0 ? NO_ZOOPLANKTON : java.util.Arrays.stream(c.zooGenetics.variants()).mapToObj(v -> (float) v).toList(),
        a.geometry);
  }

  public static void tick(ServerLevel level) {
    if (level.getGameTime() % 5 != 0) return;
    var captureIndices = new HashMap<UUID, BiologyCaptureIndex>();
    for (var player : level.players()) {
      var active = viewers.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
      var anchors =
          EcosystemData.get(level).anchors.values().stream()
              .filter(
                  a ->
                      BiologyVisibility.anchor(
                          a.pos.getX(),
                          a.pos.getZ(),
                          a.geometry,
                          player.getChunkTrackingView()::contains))
              .sorted(Comparator.comparingDouble(a -> player.blockPosition().distSqr(a.pos)))
              .toList();
      var ids = new HashSet<UUID>();
      for (var a : anchors) ids.add(a.id);
      for (int slot = 0; slot < Math.min(8, anchors.size()); slot++) {
        var a =
            anchors.get(Math.floorMod((int) (level.getGameTime() / 5) * 8 + slot, anchors.size()));
        var cursor = active.computeIfAbsent(a.id, id -> new Cursor(a.geometry));
        var captureIndex = captureIndices.computeIfAbsent(a.id, id -> new BiologyCaptureIndex(a.biology));
        var cells = new ArrayList<Cell>();
        var spatial = a.cachedSpatial();
        var transfers =
            spatial == null || cursor.first
                ? List.<Transfer>of()
                : spatial.transfersAfter(cursor.transferSequence, a.clock.units()).stream()
                    .limit(32)
                    .toList();
        var forced = new LinkedHashSet<Integer>(cursor.propaguleCells);
        cursor.propaguleCells.clear();
        for (var p : a.biology.propagules()) cursor.propaguleCells.add(a.geometry.index(p.cell));
        forced.addAll(cursor.propaguleCells);
        for (var t : transfers) {
          forced.add(t.from());
          forced.add(t.to());
          cursor.transferSequence = Math.max(cursor.transferSequence, t.sequence());
        }
        if (cursor.first && spatial != null) cursor.transferSequence = spatial.transferSequence();
        for (int i : forced) {
          if (cells.size() >= 128) break;
          var c = a.biology.cached(a.geometry.keyAtIndex(i));
          if (c != null) {
            cells.add(capture(a, a.geometry.keyAtIndex(i), c, captureIndex));
            cursor.revisions[i] = c.revision;
          }
        }
        for (int n = 0;
            n < (a.geometry.equals(AnchorGeometry.LEGACY) ? 512 : 2048) && cells.size() < 128;
            n++) {
          int index = cursor.index++ % a.geometry.cellCount();
          long key = a.geometry.keyAtIndex(index);
          var c = a.biology.cached(key);
          if (c == null || !c.known || cursor.revisions[index] == c.revision) continue;
          cells.add(capture(a, key, c, captureIndex));
          cursor.revisions[index] = c.revision;
        }
        PacketDistributor.sendToPlayer(
            player,
            new Snapshot(
                a.id,
                level.dimension().location().toString(),
                a.pos.getX(),
                a.pos.getY(),
                a.pos.getZ(),
                a.clock.units(),
                (float) a.clock.speed(),
                cursor.first,
                false,
                cells,
                transfers,
                a.geometry));
        cursor.first = false;
      }
      for (var id : List.copyOf(active.keySet()))
        if (!ids.contains(id)) {
          active.remove(id);
          PacketDistributor.sendToPlayer(
              player,
              new Snapshot(
                  id,
                  level.dimension().location().toString(),
                  0,
                  0,
                  0,
                  0,
                  0,
                  false,
                  true,
                  List.of()));
        }
    }
  }

  public static void reset(UUID anchor) {
    for (var map : viewers.values()) map.remove(anchor);
  }

  public static void logout(UUID player) {
    viewers.remove(player);
  }

  public static void clear() {
    viewers.clear();
  }
}
