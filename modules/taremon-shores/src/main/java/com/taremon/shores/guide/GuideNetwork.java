package com.taremon.shores.guide;

import com.google.gson.*;
import com.taremon.anchorlib.biology.organism.Creature;
import com.taremon.shores.biology.OrganismObstacles;
import com.taremon.shores.network.InspectorNetwork;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Bounded on-demand articles; observation only examines visible nearby creatures. */
public final class GuideNetwork {
  public record Query(String json) implements CustomPacketPayload {
    public static final Type<Query> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("taremon_shores", "guide_query"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Query> CODEC =
        StreamCodec.composite(ByteBufCodecs.stringUtf8(2048), Query::json, Query::new);

    public Type<Query> type() {
      return TYPE;
    }
  }

  public record Reply(String json) implements CustomPacketPayload {
    public static final Type<Reply> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("taremon_shores", "guide_reply"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC =
        StreamCodec.composite(ByteBufCodecs.stringUtf8(60000), Reply::json, Reply::new);

    public Type<Reply> type() {
      return TYPE;
    }
  }

  public static Consumer<JsonObject> client = o -> {};

  private record Budget(long second, int count) {}

  private static final Map<UUID, Budget> budgets = new HashMap<>();

  public static void register(RegisterPayloadHandlersEvent event) {
    var r = event.registrar("field-guide-1");
    r.playToServer(
        Query.TYPE,
        Query.CODEC,
        (q, c) -> {
          if (c.player() instanceof ServerPlayer p) handle(p, q.json);
        });
    r.playToClient(
        Reply.TYPE,
        Reply.CODEC,
        (q, c) -> {
          try {
            var root = JsonParser.parseString(q.json);
            if (root.isJsonObject()) client.accept(root.getAsJsonObject());
          } catch (JsonParseException ignored) {
          }
        });
  }

  private static boolean allow(ServerPlayer p) {
    long now = p.serverLevel().getGameTime() / 20;
    var b = budgets.get(p.getUUID());
    int count = b == null || b.second != now ? 0 : b.count;
    if (count >= 8) return false;
    budgets.put(p.getUUID(), new Budget(now, count + 1));
    return true;
  }

  public static void open(ServerPlayer p, String key) {
    if (!allow(p)) return;
    Object subject = InspectorNetwork.guideSubject(p);
    if (subject != null) {
      var d = GuideDiscoveries.get(p);
      record(d, p, subject);
    }
    reply(p, key, true);
  }

  private static void handle(ServerPlayer p, String json) {
    if (!allow(p)) return;
    var request = GuideQuery.decode(json).orElse(null);
    if (request == null) return;
    if (request.habitat()) {
      var packet = new JsonObject();
      packet.add("habitat", GuideHabitat.sample(p, request.coordinates()));
      PacketDistributor.sendToPlayer(p, new Reply(packet.toString()));
    } else reply(p, request.key(), request.open());
  }

  private static void reply(ServerPlayer p, String key, boolean open) {
    var data = new JsonObject();
    data.addProperty("open", open);
    if (open) data.add("index", GuideCatalog.index());
    data.add("entry", GuideCatalog.article(key, GuideDiscoveries.get(p).known(p.getUUID())));
    PacketDistributor.sendToPlayer(p, new Reply(data.toString()));
  }

  public static boolean visible(ServerPlayer p, Entity e) {
    if (!e.isAlive()
        || e.isInvisible()
        || e.distanceToSqr(p) > 64
        || OrganismObstacles.buried(e)
        || !p.hasLineOfSight(e)) return false;
    var delta = e.getBoundingBox().getCenter().subtract(p.getEyePosition());
    return delta.lengthSqr() < .01 || delta.normalize().dot(p.getLookAngle()) >= .4;
  }

  private static void record(GuideDiscoveries d, ServerPlayer p, Object subject) {
    if (subject instanceof com.taremon.shores.inspection.PlanktonColony colony) {
      var population =
          colony.zoo() ? colony.resources().zooGenetics : colony.resources().phytoGenetics;
      for (var cohort : population.inspectionCohorts())
        if (cohort.fraction() > 0)
          d.observe(
              p.getUUID(),
              GuideCatalog.key(subject),
              cohort
                  .genome()
                  .value(com.taremon.anchorlib.biology.genetics.Genome17.Locus.PHENOTYPIC_VARIANT));
    } else d.observe(p.getUUID(), GuideCatalog.key(subject), GuideCatalog.phenotype(subject));
  }

  public static boolean visiblePosition(ServerPlayer p, double x, double y, double z) {
    var at = new net.minecraft.world.phys.Vec3(x, y, z);
    var from = p.getEyePosition();
    var delta = at.subtract(from);
    if (delta.lengthSqr() > 64
        || delta.lengthSqr() > .01 && delta.normalize().dot(p.getLookAngle()) < .4) return false;
    var hit =
        p.serverLevel()
            .clip(
                new net.minecraft.world.level.ClipContext(
                    from,
                    at,
                    net.minecraft.world.level.ClipContext.Block.VISUAL,
                    net.minecraft.world.level.ClipContext.Fluid.NONE,
                    p));
    return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS
        || hit.getLocation().distanceToSqr(from) + .05 >= delta.lengthSqr();
  }

  private static void observeColonies(ServerPlayer p) {
    var point = p.getEyePosition().add(p.getLookAngle().scale(3));
    var level = p.serverLevel();
    if (!level.hasChunkAt(net.minecraft.core.BlockPos.containing(point))) return;
    for (var a : com.taremon.shores.ecology.EcosystemData.get(level).anchors.values())
      if (a.contains(point.x, point.y, point.z)) {
        long key =
            a.grid(level.dimension().location().toString()).cellAt(point.x, point.y, point.z);
        int n = 0;
        for (var colony : a.biology.at(key)) {
          if (++n > 8) break;
          if (colony.health > 0 && visiblePosition(p, colony.x, colony.y + .3, colony.z))
            record(GuideDiscoveries.get(p), p, colony);
        }
        return;
      }
  }

  /** Preserve the former first-32 local observation order without collecting a dense whole list. */
  public static List<Entity> observationCandidates(ServerLevel level, Entity observer) {
    var found = new ArrayList<Entity>(32);
    level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Entity.class),
        observer.getBoundingBox().inflate(8), e -> e != observer && e instanceof Creature, found, 32);
    return found;
  }

  public static void observe(ServerLevel level) {
    if (level.getGameTime() % 20 != 0) return;
    for (var p : level.players()) {
      observeColonies(p);
      GuideDiscoveries d = null;
      for (var e : observationCandidates(level,p)) {
        if (!visible(p, e)) continue;
        if (d == null) d = GuideDiscoveries.get(p);
        d.observe(p.getUUID(), GuideCatalog.key(e), GuideCatalog.phenotype(e));
      }
    }
  }

  public static void logout(UUID id) {
    budgets.remove(id);
  }

  public static void clear() {
    budgets.clear();
  }
}
