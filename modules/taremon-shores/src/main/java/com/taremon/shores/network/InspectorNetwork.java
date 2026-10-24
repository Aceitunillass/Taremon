package com.taremon.shores.network;

import com.google.gson.*;
import com.taremon.anchorlib.biology.inspection.*;
import com.taremon.anchorlib.inspection.protocol.*;
import com.taremon.anchorlib.overlay.*;
import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.inspection.*;
import com.taremon.shores.overlay.ShoreOverlays;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class InspectorNetwork {
  public record Request(String json) implements CustomPacketPayload {
    public static final Type<Request> TYPE = new Type<>(id("inspector_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC =
        StreamCodec.composite(ByteBufCodecs.stringUtf8(4096), Request::json, Request::new);

    public Type<Request> type() {
      return TYPE;
    }
  }

  public record Snapshot(InspectorProtocol.Document document) implements CustomPacketPayload {
    public static final Type<Snapshot> TYPE = new Type<>(id("inspector_snapshot_v2"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC =
        new StreamCodec<>() {
          public Snapshot decode(RegistryFriendlyByteBuf b) {
            return new Snapshot(InspectorProtocol.CODEC.decode(b));
          }

          public void encode(RegistryFriendlyByteBuf b, Snapshot p) {
            InspectorProtocol.CODEC.encode(b, p.document);
          }
        };

    /**
     * Only retained for tiny close envelopes in existing command paths; no JSON is sent on wire.
     */
    public Snapshot(String tiny) {
      this(
          tiny.length() <= 4096
              ? InspectorProtocol.document(
                  InspectorProtocol.NONE,
                  "base",
                  0,
                  0,
                  false,
                  JsonParser.parseString(tiny).getAsJsonObject())
              : InspectorProtocol.error(
                  InspectorProtocol.document(
                      InspectorProtocol.NONE, "base", 0, 0, false, new JsonObject()),
                  "SECTION_TOO_LARGE"));
    }

    public Type<Snapshot> type() {
      return TYPE;
    }
  }

  public record SectionRequest(InspectorProtocol.SectionRequest request)
      implements CustomPacketPayload {
    public static final Type<SectionRequest> TYPE = new Type<>(id("inspector_section_request_v2"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SectionRequest> CODEC =
        new StreamCodec<>() {
          public SectionRequest decode(RegistryFriendlyByteBuf b) {
            return new SectionRequest(InspectorProtocol.REQUEST_CODEC.decode(b));
          }

          public void encode(RegistryFriendlyByteBuf b, SectionRequest p) {
            InspectorProtocol.REQUEST_CODEC.encode(b, p.request);
          }
        };

    public Type<SectionRequest> type() {
      return TYPE;
    }
  }

  public record Ambient(
      int food,
      List<Long> markers,
      List<com.taremon.anchorlib.environment.AnchorGeometry> geometries)
      implements CustomPacketPayload {
    public Ambient(int food, List<Long> markers) {
      this(
          food,
          markers,
          java.util.Collections.nCopies(
              markers.size(), com.taremon.anchorlib.environment.AnchorGeometry.LEGACY));
    }

    public Ambient {
      geometries = List.copyOf(geometries.stream().limit(32).toList());
      if (geometries.size() != Math.min(32, markers.size()))
        throw new IllegalArgumentException("geometry marker count");
      markers = List.copyOf(markers.stream().limit(32).toList());
    }

    public static final Type<Ambient> TYPE = new Type<>(id("ambient_v2"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Ambient> CODEC =
        new StreamCodec<>() {
          public Ambient decode(RegistryFriendlyByteBuf b) {
            int food = b.readVarInt(), n = b.readVarInt();
            if (n < 0 || n > 32) throw new IllegalArgumentException("markers");
            var marks = new ArrayList<Long>();
            var geometries = new ArrayList<com.taremon.anchorlib.environment.AnchorGeometry>();
            for (int i = 0; i < n; i++) {
              marks.add(b.readLong());
              geometries.add(com.taremon.anchorlib.ecology.AnchorGeometryCodec.read(b));
            }
            return new Ambient(food, marks, geometries);
          }

          public void encode(RegistryFriendlyByteBuf b, Ambient p) {
            b.writeVarInt(p.food);
            b.writeVarInt(p.markers.size());
            for (int i = 0; i < p.markers.size(); i++) {
              b.writeLong(p.markers.get(i));
              com.taremon.anchorlib.ecology.AnchorGeometryCodec.write(p.geometries.get(i), b);
            }
          }
        };

    public Type<Ambient> type() {
      return TYPE;
    }
  }

  private static ResourceLocation id(String n) {
    return ResourceLocation.fromNamespaceAndPath("taremon_shores", n);
  }

  public static Consumer<String> clientSnapshot = s -> {}, clientMarkers = s -> {};
  public static Consumer<InspectorProtocol.Document> clientDocument = s -> {};
  public static Consumer<Integer> clientAmbient = n -> {};

  private static final class Subscription {
    UUID anchor, selected;
    boolean individual, guiOpen = true, fromAnchor, remote, weather;
    int populationPage, populationKind = -1;
    long populationCell, nextSectionAt;
    String filter = "All", search = "";
    long window = 12000;
    List<String> series = List.of("Oxygen", "Macroalgae biomass");
    OverlaySubscription<ShoreOverlays.Context> spatial =
        new OverlaySubscription<>(ShoreOverlays.REGISTRY);
    ResourceLocation dimension;
    long lease;

    Subscription(UUID a, ServerPlayer p) {
      anchor = a;
      dimension = p.serverLevel().dimension().location();
      lease = p.serverLevel().getGameTime() + 100;
      var previous = viewers.get(p.getUUID());
      remote =
          previous != null
              && previous.remote
              && com.taremon.shores.inspection.FieldClockItem.linked(p, a);
      if (previous != null
          && Objects.equals(previous.anchor, a)
          && previous.dimension.equals(dimension)
          && previous.spatial.selection().active()) {
        spatial = previous.spatial;
        environmentalViewers.add(p.getUUID());
      }
    }
  }

  private static final Map<UUID, Subscription> viewers = new HashMap<>();
  private static final Set<UUID> environmentalViewers = new HashSet<>();

  public static void register(RegisterPayloadHandlersEvent e) {
    var r = e.registrar("d23-inspector-v3-cnidarian-shell");
    r.playToServer(
        Request.TYPE,
        Request.CODEC,
        (p, c) -> {
          if (c.player() instanceof ServerPlayer sp) handle(sp, p.json());
        });
    r.playToServer(
        SectionRequest.TYPE,
        SectionRequest.CODEC,
        (p, c) -> {
          if (c.player() instanceof ServerPlayer sp) handleSection(sp, p.request());
        });
    r.playToClient(Snapshot.TYPE, Snapshot.CODEC, (p, c) -> clientDocument.accept(p.document()));
    r.playToClient(
        Ambient.TYPE,
        Ambient.CODEC,
        (p, c) -> {
          clientAmbient.accept(p.food());
          var marks = new JsonArray();
          for (int i = 0; i < p.markers().size(); i++) {
            var at = BlockPos.of(p.markers().get(i));
            var row = pos(at.getX() + .5, at.getY() + .5, at.getZ() + .5);
            row.add(p.geometries().get(i).shape().ordinal());
            row.add(p.geometries().get(i).halfExtentCells());
            marks.add(row);
          }
          clientMarkers.accept(marks.toString());
        });
  }

  public static void selectOverlay(ServerPlayer p, OverlaySelection selection) {
    var sub = viewers.get(p.getUUID());
    if (sub == null
        || sub.individual
        || !p.isCreative()
        || !sub.dimension.equals(p.serverLevel().dimension().location())
        || !EcosystemData.get(p.serverLevel()).anchors.containsKey(sub.anchor)) return;
    if (sub.spatial.select(selection)) {
      sub.lease = p.serverLevel().getGameTime() + 100;
      if (sub.spatial.selection().active()) environmentalViewers.add(p.getUUID());
      else environmentalViewers.remove(p.getUUID());
    }
  }

  private static void send(ServerPlayer p, Subscription sub, EcosystemData.Anchor a, boolean open) {
    var out = ShoreWorkspace.anchorOverview(p.serverLevel(), a);
    if (sub.remote) out.addProperty("initialSection", sub.weather ? "weather" : "overview");
    out.addProperty("shape", a.geometry.shape().name());
    out.addProperty("sideBlocks", a.geometry.sideBlocks());
    out.addProperty("cellCount", a.geometry.cellCount());
    out.add("Biological work", a.spatial(p.serverLevel()).workDiagnostics());
    out.addProperty(
        "Biology bytes encoded", com.taremon.shores.biology.BiologyNetwork.wireBytes.sum());
    out.addProperty(
        "Biology packets encoded", com.taremon.shores.biology.BiologyNetwork.wirePackets.sum());
    out.addProperty("open", open);
    out.addProperty("creative", p.isCreative());
    out.addProperty("anchorUuid", a.id.toString());
    out.addProperty("Terrain", a.structure().status());
    out.addProperty("paused", a.paused());
    out.addProperty("simulationRate", a.clock.speed());
    out.addProperty("simulationTime", a.clock.now());
    out.add("center", pos(a.pos.getX() + .5, a.pos.getY() + .5, a.pos.getZ() + .5));
    long now = p.serverLevel().getGameTime();
    sendDocument(
        p,
        new InspectorProtocol.Document(
            a.id,
            "base",
            0,
            now,
            false,
            false,
            "",
            InspectorProtocol.fields(out),
            ShoreWorkspace.revisions(p.serverLevel(), a, a.id, true, now)));
  }

  private static void sendSponge(ServerPlayer p, PorousBody sponge, boolean open) {
    var sub = viewers.get(p.getUUID());
    if (sub != null) sendIndividualBase(p, sub, ShoreInspectorSections.summary(sponge), open);
  }

  public static void openShell(ServerPlayer p, ShellEntity shell) {
    if (!holdingInspector(p) || shell.level() != p.serverLevel() || p.distanceToSqr(shell) > 36)
      return;
    var organism = shellBiology(shell);
    if (organism instanceof PorousBody sponge) openSponge(p, sponge);
    else if (organism instanceof ArticulatedBody owner) openIndividual(p, owner);
  }

  private static boolean sendBiologySheet(ServerPlayer p, Subscription sub, boolean open) {
    if (sub.anchor == null || !sub.dimension.equals(p.serverLevel().dimension().location()))
      return false;
    var a = EcosystemData.get(p.serverLevel()).anchors.get(sub.anchor);
    if (a == null
        || !sub.fromAnchor && !holdingInspector(p)
        || sub.fromAnchor && (!p.isCreative() || p.blockPosition().distSqr(a.pos) > 4096))
      return false;
    var organism = a.biology.get(sub.selected);
    var brood = a.biology.bivalveBrood(sub.selected);
    JsonObject d;
    if (brood != null) {
      if (!sub.fromAnchor
          && p.distanceToSqr(a.pos.getX() + brood.x, a.pos.getY() + brood.y, a.pos.getZ() + brood.z)
              > 100) return false;
      d = com.taremon.shores.biology.BroodInspection.summary(brood.brood);
    } else if (organism != null) {
      if (!sub.fromAnchor
          && p.distanceToSqr(
                  a.pos.getX() + organism.x, a.pos.getY() + organism.y, a.pos.getZ() + organism.z)
              > 100) return false;
      d = ShoreWorkspace.overview(p.serverLevel(), a, organism.id);
    } else {
      var c = a.biology.cached(sub.populationCell);
      if (c == null || sub.populationKind < 0 || (sub.populationKind == 1 ? c.zoo : c.phyto) <= 0)
        return false;
      if (!sub.fromAnchor
          && p.distanceToSqr(
                  a.pos.getX()
                      + com.taremon.anchorlib.environment.CellKey3D.x(sub.populationCell) * 3
                      + .5,
                  a.pos.getY()
                      + com.taremon.anchorlib.environment.CellKey3D.y(sub.populationCell) * 3
                      + .5,
                  a.pos.getZ()
                      + com.taremon.anchorlib.environment.CellKey3D.z(sub.populationCell) * 3
                      + .5)
              > 100) return false;
      d =
          com.taremon.shores.biology.BiomassInspection.aggregateSummary(
              a.id, sub.populationCell, c, sub.populationKind == 1);
      for (String stat : List.of("hunger", "energy", "happiness"))
        d.addProperty(stat, d.get(stat).getAsDouble() * 1000);
    }
    sendIndividualBase(p, sub, d, open);
    return true;
  }

  private static PorousBody sponge(ServerPlayer p, Subscription sub) {
    if (!sub.dimension.equals(p.serverLevel().dimension().location())
        || !(holdingInspector(p) || sub.fromAnchor && p.isCreative())) return null;
    return p.serverLevel().getEntity(sub.selected) instanceof PorousBody sponge
            && !sponge.isRemoved()
            && p.distanceToSqr(sponge) <= 1024
        ? sponge
        : null;
  }

  private static ArticulatedBody individual(ServerPlayer p, Subscription sub) {
    if (!sub.dimension.equals(p.serverLevel().dimension().location())
        || !(holdingInspector(p) || sub.fromAnchor && p.isCreative())) return null;
    return p.serverLevel().getEntity(sub.selected) instanceof ArticulatedBody c
            && c.isAlive()
            && p.distanceToSqr(c) <= 1024
        ? c
        : null;
  }

  private static void sendIndividual(
      ServerPlayer p, Subscription sub, ArticulatedBody c, boolean open) {
    sendIndividualBase(
        p,
        sub,
        ShoreWorkspace.overview(
            p.serverLevel(),
            EcosystemData.get(p.serverLevel()).anchors.get(sub.anchor),
            c.getUUID()),
        open);
  }

  private static JsonObject creatureDetails(ArticulatedBody c) {
    JsonObject d = BiologicalInspectorProvider.overview(c);
    d.addProperty("uuid", c.getUUID().toString());
    d.addProperty("name", c.label());
    d.addProperty("morph", c.morph().name());
    d.addProperty("state", c.state());
    d.addProperty("reason", c.reason);
    d.addProperty("animation", c.animation());
    d.addProperty("visualAnimation", c.visualAnimation());
    d.addProperty("paused", c.paused());
    d.addProperty("debugPaused", c.debugPaused);
    d.addProperty("health", c.getHealth());
    d.addProperty("maxHealth", c.getMaxHealth());
    d.addProperty("hunger", c.hunger);
    d.addProperty("energy", c.energy);
    d.addProperty("happiness", c.happiness);
    d.addProperty("personality", c.personality);
    d.addProperty("personalityOrigin", "inert legacy save metadata; behavior uses Genome/Utility");
    d.addProperty("mother", Objects.toString(c.motherId, "none"));
    d.addProperty("father", Objects.toString(c.fatherId, "none"));
    d.addProperty("birthBrood", Objects.toString(c.birthBroodId, "none"));
    d.addProperty("utilityStartThreshold", c.genetics.profile().startThreshold());
    d.addProperty("utilityAbortThreshold", c.genetics.profile().abortThreshold());
    d.addProperty("perceivedCostSensitivity", c.genetics.profile().costSensitivity());
    d.add("habitatSuitability", c.habitatSuitability().inspect());
    d.addProperty("ageStage", c.lifeHistory.stage().name());
    d.addProperty("sex", c.lifeHistory.sex().name());
    d.addProperty("development", c.lifeHistory.development());
    d.addProperty(
        "reproduction", c.reproduction.fertilized ? "FERTILIZED" : "AVAILABLE / COOLDOWN");
    d.addProperty("gestation", c.reproduction.gestation);
    d.addProperty("brood", Objects.toString(c.reproduction.brood, "none"));
    d.addProperty("broodReservedMass", c.reproduction.reservedMass);
    d.addProperty("organicReserve", c.metabolism.reserve);
    d.addProperty(
        "reproductionReady", com.taremon.shores.biology.AnimalReproductionController.ready(c));
    d.addProperty("reproductiveCooldown", Math.max(0, c.reproduction.cooldownUntil - c.age));
    d.addProperty("age", c.age);
    d.addProperty("simulationTime", c.simulationNow());
    d.addProperty("simulationRate", c.simulationSpeed());
    d.addProperty("simulationDelta", c.simulationDelta());
    d.addProperty("decisionPasses", c.decisionPasses);
    d.addProperty("decisionPassWorld", c.decisionPassWorld);
    d.addProperty("pathfindingPasses", c.pathfindingPasses);
    d.addProperty("pathfindingWorld", c.pathfindingWorld);
    d.addProperty("stateAge", c.stateAge());
    d.addProperty("commitRemaining", c.behaviorCommitRemaining());
    d.addProperty("trust", c.trust);
    d.addProperty("bond", Objects.toString(c.bondId, "none"));
    d.addProperty("ecosystem", Objects.toString(c.ecosystemId, "none"));
    d.addProperty("speed", Math.sqrt(c.getDeltaMovement().lengthSqr()));
    d.addProperty("navigationDone", c.getNavigation().isDone());
    d.addProperty("movementMode", c.currentLocomotionMode().name());
    d.addProperty(
        "routeMode",
        c.directPursuitActive() ? "PRECISE_PURSUIT" : c.getNavigation().isDone() ? "IDLE" : "PATH");
    var path = c.getNavigation().getPath();
    d.addProperty("pathNode", path == null ? 0 : path.getNextNodeIndex());
    d.addProperty("pathNodes", path == null ? 0 : path.getNodeCount());
    d.addProperty("moveGoal", Objects.toString(c.moveGoal, "none"));
    d.addProperty("position", c.position().toString());
    d.addProperty("burial", c.burial());
    d.addProperty("upright", c.upright());
    d.addProperty("drillingTicks", c.drillingTicks());
    d.addProperty("failedEscapePaths", c.failedEscapePaths);
    d.addProperty("bivalveDangerTicks", c.bivalveDangerTicks);
    d.addProperty("substrateCandidates", c.substrateCandidates);
    d.addProperty("pursuitRouteFailures", c.pursuitRouteFailures);
    d.addProperty("threat", c.threatLevel());
    d.addProperty("emersionStress", c.emersionStress());
    d.addProperty("hypoxiaStress", c.hypoxiaStress());
    d.addProperty("moisture", c.moistureState());
    d.addProperty("foodInterest", c.foodInterest());
    d.addProperty("shellInterest", c.shellInterest());
    d.addProperty("socialDrive", c.socialDrive());
    d.addProperty("playDrive", c.playDrive());
    d.addProperty("territorialDrive", c.territorialDrive());
    d.addProperty("filterTicks", c.filterTicks);
    d.addProperty("shellGrowthTicks", c.shellGrowthTicks);
    d.addProperty("growthStatus", c.growthStatus());
    d.addProperty("maturationCommitted", c.maturationCommitted());
    d.addProperty("abandonedBabyShell", Objects.toString(c.abandonedBabyShell(), "none"));
    d.addProperty(
        "adultShellState",
        c.maturationCommitted() && c.shellId == null
            ? "NEW_ADULT_SHELL_PENDING"
            : c.shellId == null ? "NO_SHELL" : "CONSTRUCTING / ATTACHED");
    d.addProperty("exploration", c.explorationStatus());
    d.addProperty("actionBudget", c.actionBudgetStatus());
    d.addProperty("pearl", c.pearlProgress);
    d.addProperty("target", Objects.toString(c.targetId, "none"));
    d.addProperty("resource", Objects.toString(c.resourceId, "none"));
    ShellEntity shell = c.shell();
    d.addProperty("shell", shell == null ? "none" : shell.kind());
    d.addProperty("shellUUID", Objects.toString(c.shellId, "none"));
    d.addProperty("shellFit", c.shell() == null ? "none" : c.shell().fitStatus());
    d.addProperty("growth", shell == null ? 0 : shell.step());
    d.addProperty("total", shell == null ? 0 : shell.total());
    d.addProperty("quality", shell == null ? 0 : shell.quality());
    return d;
  }

  private static JsonObject readableSummary(JsonObject data, ServerLevel level) {
    var ids = com.taremon.anchorlib.identity.ReadableIds.get(level);
    for (String key :
        List.of(
            "target",
            "resource",
            "bond",
            "ecosystem",
            "excludedAnchor",
            "shellUUID",
            "owner",
            "attacker",
            "threatReference"))
      if (data.has(key) && data.get(key).isJsonPrimitive()) {
        String raw = data.get(key).getAsString();
        try {
          var uuid = UUID.fromString(raw);
          var player = level.getServer().getPlayerList().getPlayer(uuid);
          data.addProperty(
              key, player == null ? ids.label(uuid) : player.getGameProfile().getName());
        } catch (IllegalArgumentException e) {
          data.addProperty(key, ids.humanize(raw));
        }
      }
    if (data.has("reason"))
      data.addProperty(
          "reason", InspectorProtocol.clean(ids.humanize(data.get("reason").getAsString()), 1024));
    return data;
  }

  private static String str(JsonObject o, String k) {
    return o.has(k) ? o.get(k).getAsString() : "";
  }

  private static int value(JsonObject o, int max) {
    return Math.max(0, Math.min(max, o.has("value") ? o.get("value").getAsInt() : 0));
  }

  private static void handle(ServerPlayer p, String json) {
    try {
      JsonObject o = JsonParser.parseString(json).getAsJsonObject();
      String action = str(o, "action");
      if (action.equals("guide_open")) {
        com.taremon.shores.guide.GuideNetwork.open(p, str(o, "key"));
        return;
      }
      if (action.equals("field_clock_weather")) {
        com.taremon.shores.inspection.FieldClockItem.requestWeather(p);
        return;
      }
      if (action.equals("biomass_page")) {
        com.taremon.shores.biology.BiomassInspection.page(p, value(o, 0));
        return;
      }
      if (action.equals("open_biology_sheet")) {
        com.taremon.shores.biology.BiomassInspection.openDetailed(
            p, UUID.fromString(str(o, "selected")));
        return;
      }
      if (action.equals("biomass_close")) {
        com.taremon.shores.biology.BiomassInspection.close(p.getUUID());
        return;
      }
      if (action.equals("close")) {
        viewers.remove(p.getUUID());
        environmentalViewers.remove(p.getUUID());
        return;
      }
      Subscription sub = viewers.get(p.getUUID());
      if (sub != null
          && Set.of("view", "locate", "debug_execute", "back_anchor", "open_related")
              .contains(action)) {
        if (!sub.dimension.equals(p.serverLevel().dimension().location())
            || sub.lease < p.serverLevel().getGameTime()) return;
        var anchor = EcosystemData.get(p.serverLevel()).anchors.get(sub.anchor);
        if (anchor == null || !remoteAccess(p, sub) && p.blockPosition().distSqr(anchor.pos) > 4096)
          return;
        sub.lease = p.serverLevel().getGameTime() + 100;
        if (action.equals("view")) {
          sub.filter = o.has("filter") ? InspectorProtocol.clean(str(o, "filter"), 64) : sub.filter;
          sub.search = o.has("search") ? InspectorProtocol.clean(str(o, "search"), 64) : sub.search;
          if (o.has("window"))
            sub.window = Math.max(0, Math.min(360000, o.get("window").getAsLong()));
          if (o.has("series")) {
            var list = new ArrayList<String>();
            for (var v : o.getAsJsonArray("series"))
              if (list.size() < 6 && v.isJsonPrimitive())
                list.add(InspectorProtocol.clean(v.getAsString(), 64));
            sub.series = List.copyOf(list);
          }
          return;
        }
        if (action.equals("back_anchor")) {
          sub.individual = false;
          sub.selected = null;
          sub.guiOpen = true;
          send(p, sub, anchor, true);
          return;
        }
        UUID selected = sub.individual ? sub.selected : anchor.id;
        if (o.has("selected")) selected = UUID.fromString(str(o, "selected"));
        if (selected == null) return;
        if (action.equals("open_related")) {
          var registered = anchor.observations.subjects.get(selected);
          if (registered == null || !registered.alive() || !registered.loaded()) return;
          Object target = ShoreWorkspace.subject(p.serverLevel(), anchor, selected);
          if (target == null) return;
          boolean fromAnchor = !sub.individual || sub.fromAnchor;
          if (!fromAnchor
              && (!holdingInspector(p)
                  || target instanceof net.minecraft.world.entity.Entity entity
                      && p.distanceToSqr(entity) > 100)) return;
          if (target instanceof com.taremon.shores.inspection.PlanktonColony colony) {
            sub.populationCell = colony.cell();
            sub.populationKind = colony.zoo() ? 1 : 0;
          }
          sub.selected = selected;
          sub.individual = true;
          sub.fromAnchor = fromAnchor;
          sub.guiOpen = true;
          sendIndividualBase(
              p, sub, ShoreWorkspace.overview(p.serverLevel(), anchor, selected), true);
          return;
        }
        if (action.equals("locate")) {
          var subject = anchor.observations.subjects.get(selected);
          if (subject == null || !subject.alive()) return;
          var packet = new JsonObject();
          packet.add("locate", pos(subject.x(), subject.y(), subject.z()));
          packet.addProperty("label", subject.displayId());
          sendSmall(p, packet);
          sub.guiOpen = false;
          return;
        }
        if (!p.isCreative() || !selected.equals(sub.individual ? sub.selected : anchor.id)) return;
        Object subject =
            sub.individual ? ShoreWorkspace.subject(p.serverLevel(), anchor, selected) : anchor;
        if (subject == null) return;
        String result =
            ShoreDebug.execute(
                new ShoreDebug.Context(p.serverLevel(), anchor, subject, selected),
                str(o, "debugAction"),
                o.has("parameters") ? o.getAsJsonObject("parameters") : new JsonObject(),
                o.has("confirmed") && o.get("confirmed").getAsBoolean());
        EcosystemData.get(p.serverLevel()).setDirty();
        if (result.equals("OK")) {
          if (subject instanceof net.minecraft.world.entity.Entity entity && entity.isRemoved()) {
            viewers.remove(p.getUUID());
            return;
          }
          if (sub.individual) {
            JsonObject summary = ShoreWorkspace.overview(p.serverLevel(), anchor, selected);
            sendIndividualBase(p, sub, summary, false);
          } else send(p, sub, anchor, false);
        } else {
          var packet = new JsonObject();
          packet.addProperty("debugResult", result);
          sendSmall(p, packet);
        }
        return;
      }
      if (!Set.of(
              "ping",
              "select",
              "open_sheet",
              "population_page",
              "simulation_rate",
              "inspector_closed",
              "environment_overlay")
          .contains(action)) return;
      if (sub != null && sub.individual && action.equals("inspector_closed")) {
        sub.guiOpen = false;
        return;
      }
      if (sub != null && sub.individual) {
        sub.lease = p.serverLevel().getGameTime() + 100;
        if (action.equals("ping") && !sub.guiOpen) return;
        if (sendAdditional(p, sub, false) || sendBiologySheet(p, sub, false)) return;
        ArticulatedBody c = individual(p, sub);
        PorousBody sponge = sponge(p, sub);
        if (sponge != null) {
          sub.lease = p.serverLevel().getGameTime() + 100;
          if (p.isCreative()) {
            if (action.equals("pause_individual")) sponge.debugPause();
            else if (action.equals("clear_history")) sponge.clearInspectionHistory();
          }
          sendSponge(p, sponge, false);
          return;
        }
        if (c == null) {
          viewers.remove(p.getUUID());
          PacketDistributor.sendToPlayer(
              p, new Snapshot("{\"individualInspector\":true,\"removed\":true}"));
          return;
        }
        sub.lease = p.serverLevel().getGameTime() + 100;
        if (p.isCreative())
          switch (action) {
            case "pause_individual" -> c.debugPause();
            case "reevaluate" -> c.debugReevaluate();
            case "heal" -> c.setHealth(c.getMaxHealth());
            case "clear_history" -> c.clearInspectionHistory();
            case "hunger" -> c.hunger = value(o, 1000);
            case "energy" -> c.energy = value(o, 1000);
            case "happiness" -> c.happiness = value(o, 1000);
            case "remove_shell" -> c.dropShell();
            case "complete_shell" -> {
              c.debugCreateShell();
              if (c.shell() != null) c.shell().step(c.shell().total());
            }
            default -> {}
          }
        if (p.isCreative() && !action.equals("ping") && !action.equals("clear_history"))
          c.log("DEBUG " + action);
        sendIndividual(p, sub, c, false);
        return;
      }
      if (sub == null
          || !p.isCreative()
              && !(remoteAccess(p, sub) && Set.of("ping", "inspector_closed").contains(action))
          || !sub.dimension.equals(p.serverLevel().dimension().location())) return;
      var data = EcosystemData.get(p.serverLevel());
      var a = data.anchors.get(sub.anchor);
      if (a == null) {
        viewers.remove(p.getUUID());
        return;
      }
      if (!remoteAccess(p, sub) && p.blockPosition().distSqr(a.pos) > 4096) {
        if (!sub.spatial.selection().active()) {
          viewers.remove(p.getUUID());
          return;
        }
        if (!Set.of("ping", "inspector_closed", "environment_overlay").contains(action)) return;
      }
      sub.lease = p.serverLevel().getGameTime() + 100;
      if (action.equals("inspector_closed")) {
        sub.guiOpen = false;
        return;
      }
      if (action.equals("ping") && !sub.guiOpen) return;
      if (action.equals("select")) sub.selected = UUID.fromString(str(o, "selected"));
      if (action.equals("population_page")) sub.populationPage = value(o, 10000);
      if (action.equals("open_sheet") && sub.selected != null) {
        if (a.participants.get(sub.selected) instanceof net.minecraft.world.entity.Entity entity
            && com.taremon.shores.biology.BroodInspection.supported(entity)) {
          sub.individual = true;
          sub.fromAnchor = true;
          sendAdditional(p, sub, true);
          return;
        }
        var brood = a.biology.bivalveBrood(sub.selected);
        if (brood != null) {
          openBiologySheet(p, a.id, brood.brood.id, brood.cell, -1, true);
          return;
        }
        if (a.participants.get(sub.selected) instanceof ArticulatedBody creature
            && creature.isAlive()) {
          sub.individual = true;
          sub.fromAnchor = true;
          sendIndividual(p, sub, creature, true);
          return;
        }
        if (a.participants.get(sub.selected) instanceof PorousBody colony && !colony.isRemoved()) {
          sub.individual = true;
          sub.fromAnchor = true;
          sendSponge(p, colony, true);
          return;
        }
        var organism = a.biology.get(sub.selected);
        if (organism != null) {
          openBiologySheet(p, a.id, organism.id, organism.cellKey, -1, true);
          return;
        }
        for (var entry : a.biology.cells().entrySet())
          for (boolean zoo : new boolean[] {false, true})
            if (com.taremon.shores.biology.BiomassInspection.aggregateSummary(
                    a.id, entry.getKey(), entry.getValue(), zoo)
                .get("uuid")
                .getAsString()
                .equals(sub.selected.toString())) {
              openBiologySheet(p, a.id, sub.selected, entry.getKey(), zoo ? 1 : 0, true);
              return;
            }
        return;
      }
      if (sub.selected != null && a.participants.get(sub.selected) instanceof PorousBody colony) {
        if (action.equals("pause_individual")) colony.debugPause();
        else if (action.equals("clear_history")) colony.clearInspectionHistory();
      }
      ArticulatedBody c = sub.selected != null ? data.loaded.get(sub.selected) : null;
      if (c != null && (!a.id.equals(c.ecosystemId) || !c.isAlive())) c = null;
      switch (action) {
        case "simulation_rate" -> {
          a.simulationRate(value(o, 6));
          com.taremon.anchorlib.environmentmodule.sky.LocalSunNetwork.synchronize(p.serverLevel());
        }
        case "reevaluate" -> a.members.forEach(ArticulatedBody::forceDecision);
        case "clear_log" -> a.events.clear();
        default -> {
          if (c != null)
            switch (action) {
              case "hunger" -> c.hunger = value(o, 1000);
              case "energy" -> c.energy = value(o, 1000);
              case "happiness" -> c.happiness = value(o, 1000);
              case "remove_shell" -> c.dropShell();
              case "complete_shell" -> {
                c.debugCreateShell();
                if (c.shell() != null) c.shell().step(c.shell().total());
              }
              case "growth" -> {
                if (c.shell() != null) c.shell().step(value(o, c.shell().total()));
              }
              case "quality" -> {
                if (c.shell() != null) c.shell().quality(value(o, 1000));
              }
              case "pearl" -> {
                if (c.morph() == ShoreMorph.OYSTER) c.setPearl(value(o, 8400));
              }
              case "decline" -> c.beginDecline();
              case "bond_to_player" -> c.bondId = p.getUUID();
              case "personality" -> {
                String q = str(o, "personality");
                if (Set.of("NORMAL", "CURIOUS", "SOCIAL", "RESTLESS", "SKITTISH", "TERRITORIAL")
                    .contains(q)) c.personality = q;
              }
              default -> {}
            }
        }
      }
      if (!Set.of("ping", "select", "clear_log", "environment_overlay").contains(action))
        a.log(a.clock.now(), "DEBUG " + action + (c == null ? "" : " " + c.label()));
      data.setDirty();
      if (sub.guiOpen && (remoteAccess(p, sub) || p.blockPosition().distSqr(a.pos) <= 4096))
        send(p, sub, a, false);
    } catch (RuntimeException ignored) {
      /* Malformed untrusted debug payloads do not grant authority. */
    }
  }

  private static JsonArray pos(double x, double y, double z) {
    JsonArray a = new JsonArray();
    a.add(x);
    a.add(y);
    a.add(z);
    return a;
  }

  private static void sendAmbient(ServerLevel level, ServerPlayer p) {
    var markers = new ArrayList<Long>();
    var geometries = new ArrayList<com.taremon.anchorlib.environment.AnchorGeometry>();
    if (p.isCreative())
      for (var a : EcosystemData.get(level).anchors.values()) {
        if (markers.size() >= 32) break;
        markers.add(a.pos.asLong());
        geometries.add(a.geometry);
      }
    PacketDistributor.sendToPlayer(p, new Ambient(0, markers, geometries));
  }

  public static void anchorRemoved(ServerLevel level, UUID anchorId) {
    ShoreOverlays.removed(level, anchorId);
    Iterator<Map.Entry<UUID, Subscription>> it = viewers.entrySet().iterator();
    while (it.hasNext()) {
      var e = it.next();
      if (e.getValue().individual || !anchorId.equals(e.getValue().anchor)) continue;
      ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getKey());
      if (p != null && p.serverLevel() == level)
        PacketDistributor.sendToPlayer(p, new Snapshot("{\"removed\":true}"));
      it.remove();
    }
    for (ServerPlayer p : level.players()) sendAmbient(level, p);
  }

  private static boolean holdingInspector(ServerPlayer p) {
    return p.getMainHandItem().is(ShoreContent.FAUNA_INSPECTOR.get())
        || p.getOffhandItem().is(ShoreContent.FAUNA_INSPECTOR.get());
  }

  private static void warmOverlays(ServerLevel level) {
    if (environmentalViewers.isEmpty()) return;
    var it = environmentalViewers.iterator();
    while (it.hasNext()) {
      var id = it.next();
      var sub = viewers.get(id);
      var player = level.getServer().getPlayerList().getPlayer(id);
      if (sub == null || !sub.spatial.selection().active() || player == null) {
        it.remove();
        continue;
      }
      if (player.serverLevel() != level) continue;
      var a = EcosystemData.get(level).anchors.get(sub.anchor);
      if (a == null
          || !player.isCreative()
          || !sub.dimension.equals(level.dimension().location())
          || sub.lease < level.getGameTime()) {
        it.remove();
        sub.spatial.select(OverlaySelection.off(ShoreOverlays.REGISTRY.id()));
        continue;
      }
      if (!holdingInspector(player)) continue;
      var context = new ShoreOverlays.Context(level, a);
      var geometry = ShoreOverlays.geometry(context, sub.spatial.selection().metric());
      sub.spatial.warm(
          context,
          geometry,
          ShoreOverlays.ready(context),
          level.getGameTime(),
          i -> ShoreOverlays.contains(context, i));
    }
  }

  public static void tick(ServerLevel level) {
    com.taremon.shores.biology.BiomassInspection.tick(level);
    warmOverlays(level);
    long now = level.getGameTime();
    if (now % 20 != 0) return;
    var data = EcosystemData.get(level);
    for (ServerPlayer p : level.players()) {
      Subscription sub = viewers.get(p.getUUID());
      if (sub != null
          && sub.spatial.selection().active()
          && sub.lease >= now
          && sub.dimension.equals(level.dimension().location())
          && p.isCreative()
          && holdingInspector(p)) {
        var spatialAnchor = data.anchors.get(sub.anchor);
        if (spatialAnchor != null) sendVolume(p, sub, spatialAnchor);
      }
      if (sub != null && sub.individual) {
        if (!sub.guiOpen) {
          if (sub.lease < now) viewers.remove(p.getUUID());
          continue;
        }
        if (sub.lease >= now && (sendAdditional(p, sub, false) || sendBiologySheet(p, sub, false)))
          continue;
        ArticulatedBody c = individual(p, sub);
        PorousBody sponge = sponge(p, sub);
        if (sponge != null && sub.lease >= now) sendSponge(p, sponge, false);
        else if (c == null || sub.lease < now) {
          viewers.remove(p.getUUID());
          PacketDistributor.sendToPlayer(
              p, new Snapshot("{\"individualInspector\":true,\"removed\":true}"));
        } else sendIndividual(p, sub, c, false);
      } else if (sub != null) {
        var a = data.anchors.get(sub.anchor);
        if (a == null) {
          PacketDistributor.sendToPlayer(p, new Snapshot("{\"removed\":true}"));
          viewers.remove(p.getUUID());
        } else if (sub.remote && !remoteAccess(p, sub)
            || !p.isCreative() && !remoteAccess(p, sub)
            || sub.lease < now
            || !sub.dimension.equals(level.dimension().location())
            || (!sub.spatial.selection().active()
                && !remoteAccess(p, sub)
                && p.blockPosition().distSqr(a.pos) > 4096)) viewers.remove(p.getUUID());
        else {
          if (sub.guiOpen && (remoteAccess(p, sub) || p.blockPosition().distSqr(a.pos) <= 4096))
            send(p, sub, a, false);
        }
      }
      sendAmbient(level, p);
    }
  }

  private static void sendVolume(ServerPlayer p, Subscription sub, EcosystemData.Anchor a) {
    if (!com.taremon.anchorlib.overlay.OverlayNetwork.ready(p)) return;
    var context = new ShoreOverlays.Context(p.serverLevel(), a);
    var geometry = ShoreOverlays.geometry(context, sub.spatial.selection().metric());
    var packet =
        sub.spatial.snapshot(
            context,
            geometry,
            ShoreOverlays.ready(context),
            i -> ShoreOverlays.contains(context, i),
            k -> a.environment(p.serverLevel()).cached(k).moisture().available(),
            a.id,
            sub.dimension.toString(),
            a.pos.getX(),
            a.pos.getY(),
            a.pos.getZ());
    if (packet != null) com.taremon.anchorlib.overlay.OverlayNetwork.send(p, packet);
  }

  private static boolean remoteAccess(ServerPlayer p, Subscription sub) {
    return sub != null
        && sub.remote
        && sub.dimension.equals(p.serverLevel().dimension().location())
        && com.taremon.shores.inspection.FieldClockItem.linked(p, sub.anchor);
  }

  public static void openRemote(ServerPlayer p, boolean weather) {
    var a = com.taremon.shores.inspection.FieldClockItem.anchor(p);
    if (a == null) return;
    var sub = new Subscription(a.id, p);
    sub.remote = true;
    sub.weather = weather;
    if (weather) sub.series = List.of("Temperature (°C)", "Rain", "Cloudiness");
    viewers.put(p.getUUID(), sub);
    send(p, sub, a, true);
  }

  public static void open(ServerPlayer p, BlockPos pos) {
    if (!p.isCreative() || p.blockPosition().distSqr(pos) > 64) return;
    var a = EcosystemData.get(p.serverLevel()).at(pos);
    if (a != null) {
      Subscription previous = viewers.get(p.getUUID());
      Subscription sub = new Subscription(a.id, p);
      if (previous != null
          && !previous.individual
          && previous.dimension.equals(sub.dimension)
          && previous.spatial.selection().active()) {
        sub.spatial.select(previous.spatial.selection());
        environmentalViewers.add(p.getUUID());
      }
      viewers.put(p.getUUID(), sub);
      send(p, sub, a, true);
    }
  }

  public static void openIndividual(ServerPlayer p, ArticulatedBody c) {
    if (!holdingInspector(p) || !c.isAlive() || p.distanceToSqr(c) > 36) return;
    Subscription sub = new Subscription(c.ecosystemId, p);
    sub.individual = true;
    sub.selected = c.getUUID();
    viewers.put(p.getUUID(), sub);
    sendIndividual(p, sub, c, true);
  }

  public static void openAdditional(ServerPlayer p, net.minecraft.world.entity.Entity entity) {
    if (!holdingInspector(p)
        || entity.isRemoved()
        || p.distanceToSqr(entity) > 36
        || !(entity instanceof com.taremon.anchorlib.ecology.EcologicalParticipant participant)
        || !com.taremon.shores.biology.BroodInspection.supported(entity)) return;
    var sub = new Subscription(participant.anchorId(), p);
    sub.individual = true;
    sub.selected = entity.getUUID();
    viewers.put(p.getUUID(), sub);
    sendAdditional(p, sub, true);
  }

  private static boolean sendAdditional(ServerPlayer p, Subscription sub, boolean open) {
    if (!sub.dimension.equals(p.serverLevel().dimension().location())
        || !sub.fromAnchor && !holdingInspector(p)
        || sub.fromAnchor && !p.isCreative()) return false;
    var e = p.serverLevel().getEntity(sub.selected);
    if (e == null || e.isRemoved() || p.distanceToSqr(e) > (sub.fromAnchor ? 4096 : 100))
      return false;
    var a = EcosystemData.get(p.serverLevel()).anchors.get(sub.anchor);
    var d =
        e instanceof FlightBody
            ? ShoreWorkspace.overview(p.serverLevel(), a, e.getUUID())
            : com.taremon.shores.biology.BroodInspection.entitySummary(e);
    if (d == null) return false;
    sendIndividualBase(p, sub, d, open);
    return true;
  }

  public static void openSponge(ServerPlayer p, PorousBody sponge) {
    if (!holdingInspector(p) || sponge.isRemoved() || p.distanceToSqr(sponge) > 36) return;
    Subscription sub = new Subscription(sponge.anchorId(), p);
    sub.individual = true;
    sub.selected = sponge.getUUID();
    viewers.put(p.getUUID(), sub);
    sendSponge(p, sponge, true);
  }

  public static net.minecraft.world.entity.Entity shellBiology(ShellEntity shell) {
    if (shell.isRemoved() || !(shell.level() instanceof ServerLevel level)) return null;
    if (shell.spongeId != null
        && level.getEntity(shell.spongeId) instanceof PorousBody sponge
        && !sponge.isRemoved()
        && shell.getUUID().equals(sponge.cycle.host)
        && sponge.cycle.mode == PorousFilterFeeding.Mode.HOSTED) return sponge;
    if (shell.owner != null
        && level.getEntity(shell.owner) instanceof ArticulatedBody owner
        && owner.isAlive()
        && shell.getUUID().equals(owner.shellId)) return owner;
    return null;
  }

  public static void openBiologySheet(
      ServerPlayer p,
      UUID anchor,
      UUID selected,
      long cell,
      int populationKind,
      boolean fromAnchor) {
    var sub = new Subscription(anchor, p);
    sub.individual = true;
    sub.selected = selected;
    sub.populationCell = cell;
    sub.populationKind = populationKind;
    sub.fromAnchor = fromAnchor;
    var a = EcosystemData.get(p.serverLevel()).anchors.get(anchor);
    if (a != null && populationKind >= 0)
      com.taremon.shores.inspection.PlanktonColony.observe(p.serverLevel(), a);
    viewers.put(p.getUUID(), sub);
    sendBiologySheet(p, sub, true);
  }

  private static final BiologicalInspectorProvider BIOLOGY_PROVIDER =
      new BiologicalInspectorProvider();

  private static void sendIndividualBase(
      ServerPlayer p, Subscription sub, JsonObject selected, boolean open) {
    var packet = new JsonObject();
    packet.addProperty("individualInspector", true);
    packet.addProperty("open", open);
    packet.addProperty("creative", p.isCreative());
    var a = EcosystemData.get(p.serverLevel()).anchors.get(sub.anchor);
    if (ShoreWorkspace.subject(p.serverLevel(), a, sub.selected) != null) {
      var entity = p.serverLevel().getEntity(sub.selected);
      if (a != null && entity != null) ShoreObservations.observe(p.serverLevel(), a, entity);
      selected = ShoreWorkspace.overview(p.serverLevel(), a, sub.selected);
    }
    packet.add("selected", selected);
    long now = p.serverLevel().getGameTime();
    sendDocument(
        p,
        new InspectorProtocol.Document(
            sub.selected,
            "base",
            0,
            now,
            false,
            false,
            "",
            InspectorProtocol.fields(packet),
            sectionRevisions(p, sub, now)));
  }

  private static Map<String, Long> sectionRevisions(ServerPlayer p, Subscription sub, long now) {
    return ShoreWorkspace.revisions(
        p.serverLevel(),
        EcosystemData.get(p.serverLevel()).anchors.get(sub.anchor),
        sub.selected,
        false,
        now);
  }

  public static void sendSmall(ServerPlayer p, JsonObject packet) {
    UUID target = InspectorProtocol.NONE;
    try {
      if (packet.has("selected"))
        target = UUID.fromString(packet.getAsJsonObject("selected").get("uuid").getAsString());
      else if (packet.has("anchorUuid"))
        target = UUID.fromString(packet.get("anchorUuid").getAsString());
    } catch (RuntimeException ignored) {
    }
    sendDocument(
        p,
        InspectorProtocol.document(
            target, "base", 0, p.serverLevel().getGameTime(), false, packet));
  }

  private static void sendDocument(ServerPlayer p, InspectorProtocol.Document d) {
    InspectorPayloadGuard.send(
        d,
        p.serverLevel().getGameTime(),
        safe -> PacketDistributor.sendToPlayer(p, new Snapshot(safe)));
  }

  private static void handleSection(ServerPlayer p, InspectorProtocol.SectionRequest request) {
    try {
      handleSectionChecked(p, request);
    } catch (RuntimeException ignored) {
      sendDocument(
          p,
          InspectorProtocol.error(
              InspectorProtocol.document(
                  request.target(), request.section(), request.page(), 0, false, new JsonObject()),
              "INVALID_TARGET"));
    }
  }

  private static void handleSectionChecked(
      ServerPlayer p, InspectorProtocol.SectionRequest request) {
    var sub = viewers.get(p.getUUID());
    long now = p.serverLevel().getGameTime();
    if (sub == null
        || sub.remote && !remoteAccess(p, sub)
        || sub.lease < now
        || !sub.dimension.equals(p.serverLevel().dimension().location())
        || !request.target().equals(sub.individual ? sub.selected : sub.anchor)) {
      sendDocument(
          p,
          InspectorProtocol.error(
              InspectorProtocol.document(
                  request.target(), request.section(), request.page(), 0, false, new JsonObject()),
              "INVALID_TARGET"));
      return;
    }
    if (now < sub.nextSectionAt) return;
    sub.nextSectionAt = now + 5;
    if (sub.individual) {
      boolean valid = individual(p, sub) != null || sponge(p, sub) != null;
      var entity = p.serverLevel().getEntity(sub.selected);
      if (!valid && entity != null && com.taremon.shores.biology.BroodInspection.supported(entity))
        valid =
            (sub.fromAnchor ? p.isCreative() : holdingInspector(p))
                && p.distanceToSqr(entity) <= (sub.fromAnchor ? 4096 : 100);
      if (!valid && sub.anchor != null) {
        var a = EcosystemData.get(p.serverLevel()).anchors.get(sub.anchor);
        valid =
            a != null
                && (sub.fromAnchor
                    ? p.isCreative() && p.blockPosition().distSqr(a.pos) <= 4096
                    : holdingInspector(p)
                        && p.distanceToSqr(
                                a.pos.getX()
                                    + com.taremon.anchorlib.environment.CellKey3D.x(
                                            sub.populationCell)
                                        * 3
                                    + .5,
                                a.pos.getY()
                                    + com.taremon.anchorlib.environment.CellKey3D.y(
                                            sub.populationCell)
                                        * 3
                                    + .5,
                                a.pos.getZ()
                                    + com.taremon.anchorlib.environment.CellKey3D.z(
                                            sub.populationCell)
                                        * 3
                                    + .5)
                            <= 100)
                && (a.biology.get(sub.selected) != null
                    || a.biology.bivalveBrood(sub.selected) != null
                    || sub.populationKind >= 0 && a.biology.cached(sub.populationCell) != null);
      }
      if (!valid) {
        sendDocument(
            p,
            InspectorProtocol.error(
                InspectorProtocol.document(
                    request.target(),
                    request.section(),
                    request.page(),
                    0,
                    false,
                    new JsonObject()),
                "INVALID_TARGET"));
        return;
      }
    } else if (!p.isCreative() && !remoteAccess(p, sub)
        || EcosystemData.get(p.serverLevel()).anchors.get(sub.anchor) == null
        || !remoteAccess(p, sub)
            && p.blockPosition()
                    .distSqr(EcosystemData.get(p.serverLevel()).anchors.get(sub.anchor).pos)
                > 4096) {
      sendDocument(
          p,
          InspectorProtocol.error(
              InspectorProtocol.document(
                  request.target(), request.section(), request.page(), 0, false, new JsonObject()),
              "INVALID_TARGET"));
      return;
    }
    var a = EcosystemData.get(p.serverLevel()).anchors.get(sub.anchor);
    var revisions =
        ShoreWorkspace.revisions(
            p.serverLevel(), a, sub.individual ? sub.selected : sub.anchor, !sub.individual, now);
    Long revision = revisions.get(request.section());
    if (revision == null) {
      sendDocument(
          p,
          InspectorProtocol.error(
              InspectorProtocol.document(
                  request.target(), request.section(), request.page(), 0, false, new JsonObject()),
              "UNKNOWN_SECTION"));
      return;
    }
    if (request.knownRevision() == revision) {
      sendDocument(
          p,
          new InspectorProtocol.Document(
              request.target(),
              request.section(),
              request.page(),
              revision,
              false,
              true,
              "",
              new InspectorProtocol.Fields(Map.of()),
              Map.of()));
      return;
    }
    var response =
        ShoreWorkspace.section(
            p.serverLevel(),
            a,
            request.target(),
            !sub.individual,
            request.section(),
            request.page(),
            now,
            sub.filter,
            sub.search,
            sub.window,
            sub.series);
    response =
        new InspectorProtocol.Document(
            response.target(),
            response.section(),
            response.page(),
            revision,
            response.hasNext(),
            false,
            response.error(),
            response.data(),
            Map.of());
    sendDocument(p, response);
  }

  public static Object guideSubject(ServerPlayer p) {
    var sub = viewers.get(p.getUUID());
    if (sub == null
        || !sub.individual
        || sub.selected == null
        || sub.lease < p.serverLevel().getGameTime()
        || !sub.dimension.equals(p.serverLevel().dimension().location())) return null;
    var a = EcosystemData.get(p.serverLevel()).anchors.get(sub.anchor);
    Object subject = ShoreWorkspace.subject(p.serverLevel(), a, sub.selected);
    if (subject instanceof net.minecraft.world.entity.Entity e)
      return com.taremon.shores.guide.GuideNetwork.visible(p, e) ? subject : null;
    if (subject instanceof com.taremon.shores.biology.SessileOrganism colony
        && p.serverLevel()
            .hasChunkAt(net.minecraft.core.BlockPos.containing(colony.x, colony.y, colony.z))
        && com.taremon.shores.guide.GuideNetwork.visiblePosition(
            p, colony.x, colony.y + .3, colony.z)) return subject;
    if (a != null && subject instanceof com.taremon.shores.inspection.PlanktonColony colony) {
      var grid = a.grid(p.serverLevel().dimension().location().toString());
      var layout = grid.layout();
      if (com.taremon.shores.guide.GuideNetwork.visiblePosition(
          p,
          layout.minX(colony.cell()) + layout.size() / 2.0,
          layout.centerY(colony.cell()),
          layout.minZ(colony.cell()) + layout.size() / 2.0)) return subject;
    }
    return null;
  }

  public static void logout(UUID id) {
    com.taremon.shores.guide.GuideNetwork.logout(id);
    com.taremon.shores.biology.BiomassInspection.close(id);
    viewers.remove(id);
    environmentalViewers.remove(id);
  }

  public static void clear() {
    com.taremon.shores.guide.GuideNetwork.clear();
    com.taremon.shores.biology.BiomassInspection.clear();
    viewers.clear();
    environmentalViewers.clear();
  }
}
