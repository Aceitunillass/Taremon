package com.taremon.shores.inspection;

import com.google.gson.*;
import java.util.*;
import com.taremon.anchorlib.inspection.workspace.*;
import com.taremon.anchorlib.biology.inspection.*;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.biology.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.damagesource.DamageSource;
import com.taremon.anchorlib.environment.CellKey3D;

/** Hooks use the existing Anchor participant index and stores, never a world-wide entity scan. */
public final class ShoreObservations {
  public static String type(Object o) {
    if (o instanceof com.taremon.shores.reef.ReefSymbiontEntity) return "Reef Symbiont";
    if (o instanceof com.taremon.shores.fauna.MetabolicBody n) return n.morph().displayName();
    if (o instanceof ArticulatedBody c)
      return c.morph()
          .displayName()
          .replace("Razor limpet", "Razor Limpet")
          .replace("Hermit", "Hermit Crab")
          .replace("Chonky", "Chonky Shrimp");
    if (o instanceof ModularBody c) return c.morph().displayName();
    if (o instanceof FlightBody) return "Gull";
    if (o instanceof PlanktonColony c) return c.type();
    if (o instanceof PorousBody) return "Boring Sponge";
    if (o instanceof SessileOrganism s)
      return s.kind == SessileOrganism.Kind.CORAL ? "Coral" : "Macroalgae";
    if (o instanceof BiologicalOrganism b) return b.morph().displayName();
    if (o instanceof EggClutchEntity egg)
      return (egg.brood == null ? "Animal" : MindProvider.human(egg.brood.kind.name()))
          + (egg.getType() == com.taremon.shores.ShoreContent.FAUNA_LARVA.get()
              ? " larvae"
              : " eggs");
    if (o instanceof CarcassEntity c)
      return (!c.fauna().isBlank()
              ? MindProvider.human(c.fauna())
              : c.gull() ? "Gull" : MindProvider.human(c.morph().name()))
          + (c.skeleton() ? " skeletal remains" : " carcass");
    if (o instanceof GullNestEntity) return "Gull nest";
    if (o instanceof ShellEntity shell) return MindProvider.human(shell.kind()) + " shell";
    if (o instanceof Entity e) {
      String label = e.getName().getString();
      return label.equals(e.getType().getDescriptionId())
          ? MindProvider.human(
              net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                  .getKey(e.getType())
                  .getPath())
          : label;
    }
    return "Unavailable organism";
  }

  public static InspectableSubject.Kind kind(Entity e) {
    if (e instanceof EggClutchEntity) return InspectableSubject.Kind.BROOD;
    if (e instanceof CarcassEntity) return InspectableSubject.Kind.REMAINS;
    if (e instanceof GullNestEntity) return InspectableSubject.Kind.STRUCTURE;
    if (e instanceof ShellEntity) return InspectableSubject.Kind.SHELL;
    if (!(e instanceof com.taremon.anchorlib.biology.organism.Creature))
      return InspectableSubject.Kind.EXTERNAL;
    return e instanceof com.taremon.shores.reef.ReefSymbiontEntity
            || e instanceof com.taremon.shores.reef.ReefEchinodermEntity
            || e instanceof PorousBody
            || e instanceof ModularBody c && !c.mobile()
        ? InspectableSubject.Kind.COLONY
        : InspectableSubject.Kind.ENTITY;
  }

  public static InspectableSubject identify(EcosystemData.Anchor a, Entity e) {
    return a.observations.subjects.update(
        e.getUUID(),
        type(e),
        kind(e),
        !e.isRemoved()
            && (!(e instanceof net.minecraft.world.entity.LivingEntity l) || l.isAlive()),
        true,
        e.getX(),
        e.getY(),
        e.getZ(),
        a.clock.now());
  }

  public static void tick(ServerLevel level, EcosystemData.Anchor a) {
    if (level.getGameTime() % 20 != 0) return;
    for (var participant : List.copyOf(a.participants.values()))
      if (participant instanceof com.taremon.shores.reef.ReefSymbiontEntity sym) sym.coalesce(a);
    for (var participant : a.participants.values())
      if (participant instanceof Entity e
          && (e instanceof BiologicalOrganism || e instanceof PorousBody)
          && a.contains(e.getX(), e.getY(), e.getZ())) observe(level, a, e);
    for (var s : a.observations.subjects.allLiving()) {
      var entity = level.getEntity(s.id());
      if (entity != null && a.contains(entity.getX(), entity.getY(), entity.getZ()))
        identify(a, entity);
      if (s.kind() == InspectableSubject.Kind.ENTITY
          || s.type().equals("Boring Sponge")
          || s.type().equals("Anemone")
          || s.type().equals("Jellyfish")) {
        boolean loaded =
            entity != null
                && !entity.isRemoved()
                && a.contains(entity.getX(), entity.getY(), entity.getZ());
        if (s.loaded() != loaded)
          a.observations.subjects.update(
              s.id(), s.type(), s.kind(), s.alive(), loaded, s.x(), s.y(), s.z(), a.clock.now());
        if (entity != null)
          a.observations.subjects.departed(
              s.id(),
              !a.contains(entity.getX(), entity.getY(), entity.getZ())
                  || entity instanceof com.taremon.anchorlib.ecology.EcologicalParticipant p
                      && !a.id.equals(p.anchorId()));
      }
    }
    for (var s : a.biology.organisms()) observeColony(level, a, s);
    PlanktonColony.observe(level, a);
    if (a.observations.trends.needsSample(a.clock.now())
        || a.climateHistory.needsSample(a.clock.now())) {
      var values = metrics(level, a);
      if (a.observations.trends.needsSample(a.clock.now()))
        a.observations.trends.sample(a.clock.now(), values);
      if (a.climateHistory.needsSample(a.clock.now()))
        a.climateHistory.sample(a.clock.now(), ClimateObservatory.sample(level, a, values));
    }
  }

  public static void observe(ServerLevel level, EcosystemData.Anchor a, Entity e) {
    UUID id = e.getUUID();
    var before = a.observations.subjects.get(id);
    var s =
        a.observations.subjects.update(
            id,
            type(e),
            kind(e),
            !e.isRemoved()
                && (!(e instanceof net.minecraft.world.entity.LivingEntity l) || l.isAlive()),
            true,
            e.getX(),
            e.getY(),
            e.getZ(),
            a.clock.now());
    var grid = a.grid(level.dimension().location().toString());
    long key = grid.layout().keyAt(e.getX(), e.getY(), e.getZ());
    if (!grid.containsCell(key)) {
      a.observations.subjects.departed(id, true);
      return;
    }
    int x = CellKey3D.x(key), y = CellKey3D.y(key), z = CellKey3D.z(key);
    if (e instanceof com.taremon.shores.reef.ReefSymbiontEntity sym)
      BiologicalHistory.condition(
          a.observations,
          id,
          a.clock.now(),
          "BLEACHING",
          sym.state.pigment < .3 ? 2 : sym.state.pigment < .85 ? 1 : 0,
          x,
          y,
          z);
    if (e instanceof BiologicalOrganism b) {
      learnedPatterns(level, a, e, s);
      if (before == null
          && b.lifeHistoryState().stage()
              == com.taremon.anchorlib.biology.lifecycle.AnimalLifeHistory.AgeStage.BABY
          && b.ecologicalAge() < 20) event(a, s, "BORN", "", true, true);
      double hunger = b.hungerScore(), health = b.healthScore();
      BiologicalHistory.condition(
          a.observations,
          id,
          a.clock.now(),
          "STARVATION",
          hunger >= 1 ? 2 : hunger >= .9 ? 1 : 0,
          x,
          y,
          z);
      BiologicalHistory.condition(
          a.observations,
          id,
          a.clock.now(),
          "INJURY",
          health < .25 ? 2 : health < .7 ? 1 : 0,
          x,
          y,
          z);
      double hypoxia =
          e instanceof ArticulatedBody c
              ? c.hypoxiaStress()
              : e instanceof com.taremon.shores.fauna.MetabolicBody n ? n.hypoxiaStress() : 0;
      BiologicalHistory.condition(
          a.observations,
          id,
          a.clock.now(),
          "HYPOXIA",
          hypoxia >= 600 ? 2 : hypoxia >= 200 ? 1 : 0,
          x,
          y,
          z);
      transition(
          a,
          s,
          "stage",
          b.lifeHistoryState().stage().name(),
          "BABY",
          "ADULT",
          "MATURED",
          true,
          true);
      var repro = b.reproductionState();
      transition(
          a,
          s,
          "pregnant",
          Boolean.toString(repro.fertilized),
          "false",
          "true",
          "REPRODUCTION_SUCCESS",
          true,
          true);
      String state = b.biologicalAction();
      String prior = a.observations.previous(id, "behavior", state);
      if (prior != null && !prior.equals(state)) {
        if (state.toUpperCase(Locale.ROOT).contains("COURT"))
          event(a, s, "COURTSHIP_STARTED", "", false, false);
        if (state.toUpperCase(Locale.ROOT).contains("FLEE")
            || state.toUpperCase(Locale.ROOT).contains("ESCAPE"))
          event(a, s, "FLEE_STARTED", "", false, false);
      }
      String brood = Objects.toString(repro.brood, "");
      String old = a.observations.previous(id, "brood", brood);
      if (old != null && !old.equals(brood) && !brood.isEmpty())
        event(a, s, "BROOD_CREATED", "", true, true);
      if (e instanceof ArticulatedBody c) {
        String shell = Objects.toString(c.shellId, "");
        old = a.observations.previous(id, "shell", shell);
        if (old != null && !old.equals(shell))
          event(a, s, shell.isEmpty() ? "SHELL_LOST" : "SHELL_ACQUIRED", "", false, false);
        transition(
            a,
            s,
            "settled",
            Boolean.toString(!c.larvalDiet()),
            "false",
            "true",
            "SETTLED",
            true,
            false);
      }
    }
    if (e instanceof PorousBody b) {
      String mode = b.cycle.mode.name(), old = a.observations.previous(id, "mode", mode);
      if (old != null && !old.equals(mode))
        event(
            a,
            s,
            mode.equals("HOSTED")
                ? "HOST_ACQUIRED"
                : mode.equals("COLLAPSE") ? "COLLAPSE" : "HOST_LOST",
            "",
            false,
            true);
    }
  }

  public static void observeColony(ServerLevel level, EcosystemData.Anchor a, SessileOrganism c) {
    boolean born = a.observations.subjects.get(c.id) == null && c.parentId != null;
    var s =
        a.observations.subjects.update(
            c.id,
            type(c),
            InspectableSubject.Kind.COLONY,
            c.health > 0,
            level.hasChunkAt(
                net.minecraft.core.BlockPos.containing(
                    a.pos.getX() + c.x, a.pos.getY() + c.y, a.pos.getZ() + c.z)),
            a.pos.getX() + c.x,
            a.pos.getY() + c.y,
            a.pos.getZ() + c.z,
            a.clock.now());
    int x = CellKey3D.x(c.cellKey), y = CellKey3D.y(c.cellKey), z = CellKey3D.z(c.cellKey);
    if (c.kind == SessileOrganism.Kind.CORAL)
      BiologicalHistory.condition(
          a.observations,
          c.id,
          a.clock.now(),
          "BLEACHING",
          c.symbiontHealth < .30 ? 2 : c.symbiontHealth < .85 ? 1 : 0,
          x,
          y,
          z);
    String old = a.observations.previous(c.id, "mass", Double.toString(c.biomass));
    if (old != null) {
      double previous = Double.parseDouble(old);
      if (previous > 0 && (c.biomass > previous * 1.5 || c.biomass < previous * .6))
        event(a, s, c.biomass > previous ? "MAJOR_GROWTH" : "COLLAPSE", "", false, true);
      else a.observations.previous(c.id, "mass", old);
    }
    if (born) {
      event(a, s, "BORN", "", true, true);
      event(a, s, "SETTLED", "", true, false);
    }
  }

  private static void learnedPatterns(
      ServerLevel level, EcosystemData.Anchor a, Entity e, InspectableSubject s) {
    for (var n :
        com.taremon.anchorlib.biology.extension.BiologyExtensions.drainPatternNotices(
            e.getUUID())) {
      for (UUID related : List.of(n.sender(), n.receiver())) {
        var other = level.getEntity(related);
        if (a.observations.subjects.get(related) == null
            && other != null
            && a.contains(other.getX(), other.getY(), other.getZ()))
          a.observations.subjects.update(
              related,
              type(other),
              kind(other),
              other.isAlive(),
              true,
              other.getX(),
              other.getY(),
              other.getZ(),
              a.clock.now());
      }
      String detail =
          PatternHistory.detail(
              n,
              a.observations.subjects.label(n.sender()),
              a.observations.subjects.label(n.receiver()));
      event(a, s, n.type(), detail, n.type().equals("LEARNED_PATTERN"), false);
    }
  }

  private static void transition(
      EcosystemData.Anchor a,
      InspectableSubject s,
      String key,
      String value,
      String from,
      String to,
      String type,
      boolean milestone,
      boolean aggregate) {
    String old = a.observations.previous(s.id(), key, value);
    if (from.equals(old) && to.equals(value)) event(a, s, type, "", milestone, aggregate);
  }

  public static void event(
      EcosystemData.Anchor a,
      InspectableSubject s,
      String type,
      String detail,
      boolean milestone,
      boolean aggregate) {
    int cx = (int) Math.floor((s.x() - a.pos.getX() + 1) / 3),
        cy = (int) Math.floor((s.y() - a.pos.getY() + 1) / 3),
        cz = (int) Math.floor((s.z() - a.pos.getZ() + 1) / 3);
    a.observations.event(
        new HistoryLog.Event(
            a.clock.now(), type, s.id(), s.displayId(), detail, 1, milestone, cx, cy, cz),
        aggregate);
  }

  public static void attacked(Entity e, DamageSource source) {
    PsychologyAwareness.attacked(e, source.getEntity());
    if (e instanceof net.minecraft.world.entity.LivingEntity living && !living.isAlive()) return;
    if (!(e.level() instanceof ServerLevel level)
        || source.getEntity() == null
        || !(e instanceof com.taremon.anchorlib.ecology.EcologicalParticipant participant)) return;
    var a = EcosystemData.get(level).anchors.get(participant.anchorId());
    if (a == null) return;
    observe(level, a, e);
    var subject = a.observations.subjects.get(e.getUUID());
    String last = a.observations.previous(subject.id(), "lastAttack", Long.toString(a.clock.now()));
    if (last == null || a.clock.now() - Long.parseLong(last) > 200)
      event(
          a,
          subject,
          "ATTACKED",
          source.getEntity() instanceof net.minecraft.world.entity.player.Player
              ? "Player attack"
              : "Attack by " + a.observations.subjects.label(source.getEntity().getUUID()),
          false,
          true);
  }

  public static void death(Entity e, DamageSource source) {
    if (!(e.level() instanceof ServerLevel level)
        || !(e instanceof com.taremon.anchorlib.ecology.EcologicalParticipant p)) return;
    var a = EcosystemData.get(level).anchors.get(p.anchorId());
    if (a == null) return;
    observe(level, a, e);
    var s = a.observations.subjects.get(e.getUUID());
    if (s == null) return;
    String cause =
        source.getEntity() instanceof PhysicalPredator
            ? "Predation by " + a.observations.subjects.label(source.getEntity().getUUID())
            : source.getMsgId().equals("drown")
                ? "Hypoxia"
                : source.getMsgId().equals("starve")
                    ? "Starvation"
                    : source.getMsgId().equals("generic") ? "Unknown" : "Trauma";
    event(a, s, "DIED", cause, true, true);
    a.observations.subjects.update(
        s.id(), s.type(), s.kind(), false, true, s.x(), s.y(), s.z(), a.clock.now());
  }

  public static Map<String, Double> metrics(ServerLevel level, EcosystemData.Anchor a) {
    var values = new LinkedHashMap<String, Double>();
    var living =
        a.observations.subjects.living().stream()
            .filter(s -> s.kind() != InspectableSubject.Kind.BIOMASS_ORGANISM)
            .toList();
    values.put("Births", (double) a.observations.total("BORN"));
    values.put("Deaths", (double) a.observations.total("DIED"));
    values.put("Living organisms", (double) living.size());
    for (String type :
        List.of(
            "Clam",
            "Mussel",
            "Oyster",
            "Urchin",
            "Razor Limpet",
            "Sea Snail",
            "Sea Slug",
            "Murex",
            "Hermit Crab",
            "Chonky Shrimp",
            "Gull",
            "Macroalgae",
            "Coral",
            "Boring Sponge",
            "Sea Star",
            "Sea Cucumber",
            "Shore Crab",
            "Seahorse",
            "Reef Echinoderm",
            "Reef Symbiont"))
      values.put(
          type + " population",
          (double) living.stream().filter(s -> s.type().equals(type)).count());
    double phy = 0,
        zoo = 0,
        det = 0,
        abiotic = 0,
        ox = 0,
        oxVolume = 0,
        min = 1,
        max = 0,
        hyp = 0,
        wet = 0;
    for (var c : a.biology.cells().values()) {
      phy += c.phyto;
      zoo += c.zoo;
      det += c.detritus;
      abiotic += c.abiotic;
      if (c.oxygenKnown && c.waterVolume > 0) {
        ox += c.oxygen * c.waterVolume;
        oxVolume += c.waterVolume;
        min = Math.min(min, c.oxygen);
        max = Math.max(max, c.oxygen);
        wet++;
        if (c.oxygen < .2) hyp++;
      }
    }
    values.put("Phytoplankton", phy);
    values.put("Zooplankton", zoo);
    values.put("Detritus Mass", det);
    values.put("Abiotic Mass", abiotic);
    if (oxVolume > 0) {
      values.put("Oxygen", ox / oxVolume);
      values.put("Oxygen minimum", min);
      values.put("Oxygen maximum", max);
      values.put("Hypoxic-cell fraction", hyp / wet);
    }
    for (var kind : SessileOrganism.Kind.values())
      values.put(
          kind == SessileOrganism.Kind.CORAL ? "Coral biomass" : "Macroalgae biomass",
          a.biology.organisms().stream()
              .filter(c -> c.kind == kind)
              .mapToDouble(c -> c.biomass)
              .sum());
    values.put(
        "Coral Symbiont Health",
        a.biology.organisms().stream()
            .filter(c -> c.kind == SessileOrganism.Kind.CORAL && c.health > 0)
            .mapToDouble(c -> c.symbiontHealth)
            .average()
            .orElse(1));
    for (String metric : List.of("Temperature", "Moisture", "Depth", "Light", "Salinity")) {
      var stats = ShoreWorkspace.intensive(level, a, metric);
      if (stats != null) values.put(metric, stats[0]);
    }
    return values;
  }

  private ShoreObservations() {}
}
