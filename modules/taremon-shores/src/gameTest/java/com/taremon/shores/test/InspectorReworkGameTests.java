package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.entity.*;
import com.taremon.shores.ecology.*;
import com.taremon.shores.inspection.*;
import com.taremon.shores.biology.*;
import com.taremon.anchorlib.inspection.protocol.*;
import com.taremon.anchorlib.inspection.workspace.*;
import com.taremon.anchorlib.biology.inspection.*;
import com.taremon.anchorlib.biology.organism.*;
import com.taremon.anchorlib.biology.ai.NormalizedUtility;
import com.taremon.anchorlib.biology.genetics.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import com.google.gson.*;
import java.util.*;

@GameTestHolder("taremon_rework")
@PrefixGameTestTemplate(false)
public final class InspectorReworkGameTests {
  private static EcosystemData.Anchor anchor(GameTestHelper h) {
    var a =
        EcosystemData.get(h.getLevel())
            .add(
                h.absolutePos(new BlockPos(32, 20, 32)),
                com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    return a;
  }

  private static ArticulatedBody animal(
      GameTestHelper h, EcosystemData.Anchor a, ShoreMorph morph) {
    var c = ShoreContent.CREATURES.get(morph).get().create(h.getLevel());
    c.ecosystemId = a.id;
    c.setNoAi(true);
    c.setPos(a.pos.getX() + .5, a.pos.getY(), a.pos.getZ() + .5);
    h.getLevel().addFreshEntity(c);
    a.participants.register(c);
    ShoreObservations.observe(h.getLevel(), a, c);
    return c;
  }

  private static void done(GameTestHelper h, EcosystemData.Anchor a) {
    for (var e : List.copyOf(a.participants.values()))
      if (e instanceof net.minecraft.world.entity.Entity v) {
        if (v instanceof ArticulatedBody c && c.shell() != null) c.shell().discard();
        v.discard();
      }
    EcosystemData.get(h.getLevel()).remove(h.getLevel(), a.pos);
    h.succeed();
  }

  private static Set<String> actions(GameTestHelper h, EcosystemData.Anchor a, Object o, UUID id) {
    return ShoreDebug.actions(new ShoreDebug.Context(h.getLevel(), a, o, id)).stream()
        .map(DebugAction::id)
        .collect(java.util.stream.Collectors.toSet());
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 40)
  public static void overviewAndIndividualsAreScopedLivingWithCellularColonies(GameTestHelper h) {
    var a = anchor(h);
    var c = animal(h, a, ShoreMorph.CLAM);
    var cell = a.biology.cell(0);
    cell.phyto = 30;
    cell.zoo = 12;
    cell.detritus = 8;
    cell.abiotic = 15;
    var colony = a.biology.spawn(0, SessileOrganism.Kind.CORAL);
    colony.x = .5;
    colony.y = 0;
    colony.z = .5;
    ShoreObservations.tick(h.getLevel(), a);
    PlanktonColony.observe(h.getLevel(), a);
    a.observations.subjects.update(
        colony.id, "Coral", InspectableSubject.Kind.COLONY, true, true, 0, 0, 0, 0);
    var base = ShoreWorkspace.anchorOverview(h.getLevel(), a);
    h.assertTrue(
        base.getAsJsonObject("fields").get("Clam population").getAsDouble() == 1,
        "Counts immediately in Overview");
    h.assertTrue(
        base.getAsJsonObject("fields").get("Phytoplankton availability").getAsDouble() <= 1
            && ShoreObservations.metrics(h.getLevel(), a).get("Phytoplankton") == 30,
        "Whole Anchor sum");
    var page =
        ShoreWorkspace.section(
            h.getLevel(), a, a.id, true, "individuals", 0, 0, "All", "", 12000, List.of("Oxygen"));
    var cards = page.ui().getAsJsonArray("cards");
    h.assertTrue(cards.size() == 4, "Animal, sessile colony and two cellular populations");
    h.assertTrue(
        cards.toString().contains("Clam 1")
            && cards.toString().contains("Coral 1")
            && cards.toString().contains("Phytoplankton")
            && cards.toString().contains("Zooplankton"),
        "Stable names for actual aggregate populations");
    var overview = ShoreWorkspace.overview(h.getLevel(), a, c.getUUID()).getAsJsonObject("fields");
    h.assertTrue(
        !overview.toString().contains(c.getUUID().toString())
            && !overview.toString().contains("cellKey"),
        "Routing identity never a normal field");
    h.assertTrue(
        !ShoreWorkspace.revisions(h.getLevel(), a, c.getUUID(), false, 0).containsKey("relations"),
        "No empty Relations");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 40)
  public static void pearlAndCompatibleShellActionsAreSpeciesCapabilities(GameTestHelper h) {
    var a = anchor(h);
    var oyster = animal(h, a, ShoreMorph.OYSTER);
    var clam = animal(h, a, ShoreMorph.CLAM);
    var hermit = animal(h, a, ShoreMorph.HERMIT_CRAB);
    h.assertTrue(
        actions(h, a, oyster, oyster.getUUID()).contains("pearl")
            && !actions(h, a, clam, clam.getUUID()).contains("pearl"),
        "Oyster has pearl, Clam does not");
    h.assertTrue(
        actions(h, a, hermit, hermit.getUUID()).contains("compatible_shell")
            && !actions(h, a, oyster, oyster.getUUID()).contains("compatible_shell"),
        "Only Hermit has compatible shell");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 40)
  public static void genomeEditIsValidatedConfirmedAtomicAndPreservesPhysicalShell(
      GameTestHelper h) {
    var a = anchor(h);
    var c = animal(h, a, ShoreMorph.OYSTER);
    c.debugCreateShell();
    var shell = c.shell();
    shell.step(shell.total());
    shell.removeFragment(0);
    var shellId = shell.getUUID();
    String kind = shell.kind(), mask = shell.voxels.synchronizedMask(), pigment = shell.phenotype();
    var old = c.genetics.genome();
    var profile = c.genetics.profile();
    var next =
        old.with(
            Genome17.Locus.PHENOTYPIC_VARIANT,
            (old.value(Genome17.Locus.PHENOTYPIC_VARIANT) + 1) % 26);
    var args = new JsonObject();
    var alleles = new JsonArray();
    for (int value : next.values()) alleles.add(value);
    args.add("alleles", alleles);
    var context = new ShoreDebug.Context(h.getLevel(), a, c, c.getUUID());
    h.assertTrue(
        ShoreDebug.execute(context, "apply_genome", args, false).equals("CONFIRMATION_REQUIRED")
            && c.genetics.genome().equals(old),
        "Draft/Cancel has no mutation");
    var invalid = args.deepCopy();
    invalid.getAsJsonArray("alleles").set(16, new JsonPrimitive(99));
    h.assertTrue(
        ShoreDebug.execute(context, "apply_genome", invalid, true).equals("INVALID_GENOME")
            && c.genetics.genome().equals(old),
        "All 17 validated before replacement");
    h.assertTrue(
        ShoreDebug.execute(context, "apply_genome", args, true).equals("OK")
            && c.genetics.genome().equals(next)
            && profile != c.genetics.profile(),
        "Server transaction refreshes profile");
    h.assertTrue(
        c.shell().getUUID().equals(shellId)
            && shell.kind().equals(kind)
            && shell.voxels.synchronizedMask().equals(mask)
            && shell.phenotype().equals(pigment),
        "Existing physical geometry/pigment/history untouched");
    h.assertTrue(
        a.observations.history(c.getUUID()).newest().stream()
            .anyMatch(e -> e.type().equals("GENOME_EDITED")),
        "Edit recorded");
    var loaded = ShoreContent.CREATURES.get(ShoreMorph.OYSTER).get().create(h.getLevel());
    loaded.load(c.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
    h.assertTrue(loaded.genetics.genome().equals(next), "Genome survives NBT");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 40)
  public static void phenotypeOverrideIsIndependentAndPersisted(GameTestHelper h) {
    var a = anchor(h);
    var c = animal(h, a, ShoreMorph.MUREX);
    var genes = c.genetics.genome();
    var args = new JsonObject();
    args.addProperty("value", 2);
    var context = new ShoreDebug.Context(h.getLevel(), a, c, c.getUUID());
    h.assertTrue(
        ShoreDebug.execute(context, "phenotype", args, false).equals("OK")
            && c.debugPhenotypeOverride == 2
            && genes.equals(c.genetics.genome()),
        "Override never mutates Genome");
    var loaded = ShoreContent.CREATURES.get(ShoreMorph.MUREX).get().create(h.getLevel());
    loaded.load(c.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
    h.assertTrue(loaded.debugPhenotypeOverride == 2, "Override survives NBT");
    h.assertTrue(
        ShoreDebug.execute(context, "clear_phenotype", new JsonObject(), false).equals("OK")
            && c.debugPhenotypeOverride == -1
            && genes.equals(c.genetics.genome()),
        "Clear returns to derived mode");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 40)
  public static void mindUsesExistingDecisionForFiveRepresentativeSpecies(GameTestHelper h) {
    var a = anchor(h);
    var organisms = new ArrayList<BiologicalOrganism>();
    for (var morph :
        List.of(
            ShoreMorph.MUREX, ShoreMorph.HERMIT_CRAB, ShoreMorph.CHONKY_SHRIMP, ShoreMorph.OYSTER))
      organisms.add(animal(h, a, morph));
    var gull = ShoreContent.GULL.get().create(h.getLevel());
    gull.ecosystemId = a.id;
    gull.setPos(a.pos.getCenter());
    h.getLevel().addFreshEntity(gull);
    a.participants.register(gull);
    ShoreObservations.observe(h.getLevel(), a, gull);
    organisms.add(gull);
    for (var b : organisms) {
      var candidates = new ArrayList<NormalizedUtility.Candidate>();
      for (int i = 0; i < 12; i++)
        candidates.add(
            new NormalizedUtility.Candidate(
                "FEED",
                "cell:" + i,
                Genome17.Primary.RESOURCE,
                .5 + i * .02,
                .8,
                .1,
                .1,
                .1,
                .1,
                0,
                true,
                ""));
      var decision = NormalizedUtility.choose(candidates, b.geneticState().profile(), "", "");
      try {
        var f =
            b.getClass().getDeclaredField(b instanceof FlightBody ? "utility" : "intentDecision");
        f.setAccessible(true);
        f.set(b, decision);
      } catch (Exception error) {
        throw new AssertionError(error);
      }
      var before = new net.minecraft.nbt.CompoundTag();
      b.decisionState().save(before);
      var genes = b.geneticState().genome();
      var mind = MindProvider.snapshot(b, t -> "Local food");
      var after = new net.minecraft.nbt.CompoundTag();
      b.decisionState().save(after);
      h.assertTrue(
          mind.getAsJsonArray("options").size() == 6
              && mind.getAsJsonObject("influences").size() <= 6,
          "Node limits");
      h.assertTrue(
          mind.get("selected").getAsString().equals("Feed · Local food")
              && mind.get("execution")
                  .getAsString()
                  .equals(MindProvider.human(b.biologicalAction())),
          "Selected cached proposal and actual execution separated");
      h.assertTrue(
          before.equals(after) && genes.equals(b.geneticState().genome()),
          "No rescoring/sensor/path/failure mutation");
      h.assertTrue(!mind.toString().contains("cell:"), "Semantic targets");
    }
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 40)
  public static void significantHistoryAndPrimaryDeathCausePersist(GameTestHelper h) {
    var a = anchor(h);
    var c = animal(h, a, ShoreMorph.CLAM);
    var id = c.getUUID();
    c.hunger = 1000;
    ShoreObservations.observe(h.getLevel(), a, c);
    int first = a.observations.history(id).newest().size();
    ShoreObservations.observe(h.getLevel(), a, c);
    h.assertTrue(
        a.observations.history(id).newest().size() == first, "Continuing starvation no spam");
    c.hunger = 100;
    ShoreObservations.observe(h.getLevel(), a, c);
    h.assertTrue(
        a.observations.history(id).newest().stream()
            .anyMatch(e -> e.type().equals("STARVATION_RECOVERED")),
        "Feeding ends starvation once");
    int fed = a.observations.history(id).newest().size();
    c.hunger = 50;
    ShoreObservations.observe(h.getLevel(), a, c);
    h.assertTrue(a.observations.history(id).newest().size() == fed, "Normal meal no history");
    ShoreObservations.death(c, c.damageSources().starve());
    h.assertTrue(
        a.observations.history(id).newest().getFirst().detail().equals("Starvation"),
        "Actual primary DamageSource");
    var saved = a.observations.save();
    var loaded = new ObservationStore();
    loaded.load(saved);
    h.assertTrue(
        loaded.history(id).newest().equals(a.observations.history(id).newest())
            && !loaded.subjects.get(id).alive(),
        "History and tombstone persist");
    done(h, a);
  }

  @GameTest(template = "empty", templateNamespace = "taremon_ai_focus", timeoutTicks = 40)
  public static void allRealSectionsAreTypedBoundedAndLazy(GameTestHelper h) {
    var a = anchor(h);
    var c = animal(h, a, ShoreMorph.OYSTER);
    c.debugCreateShell();
    c.shell().step(c.shell().total());
    c.shell().removeFragment(0);
    var genes = c.genetics.genome();
    long decisions = c.decisionPasses, paths = c.pathfindingPasses;
    int max = 0;
    for (boolean anchor : List.of(true, false)) {
      UUID id = anchor ? a.id : c.getUUID();
      var revisions = ShoreWorkspace.revisions(h.getLevel(), a, id, anchor, 0);
      h.assertTrue(revisions.size() <= 16, "Metadata cap");
      for (var section : revisions.keySet()) {
        var document =
            ShoreWorkspace.section(
                h.getLevel(),
                a,
                id,
                anchor,
                section,
                0,
                0,
                "All",
                "",
                12000,
                List.of("Oxygen", "Macroalgae biomass"));
        max = Math.max(max, InspectorProtocol.bytes(document));
        h.assertTrue(
            document.error().isEmpty()
                && InspectorProtocol.bytes(document) < InspectorProtocol.SECTION_TARGET,
            "Every actual section below target: " + section);
        var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
          InspectorProtocol.CODEC.encode(wire, document);
          h.assertTrue(
              InspectorProtocol.CODEC.decode(wire).error().isEmpty(), "Typed packet roundtrip");
        } finally {
          wire.release();
        }
      }
    }
    var before =
        ShoreWorkspace.section(
                h.getLevel(), a, c.getUUID(), false, "shell", 0, 0, "All", "", 0, List.of())
            .ui()
            .get("shellRevision")
            .getAsLong();
    c.shell().removeFragment(1);
    var after =
        ShoreWorkspace.section(
                h.getLevel(), a, c.getUUID(), false, "shell", 0, 0, "All", "", 0, List.of())
            .ui()
            .get("shellRevision")
            .getAsLong();
    h.assertTrue(before != after, "Damage invalidates actual shell revision");
    h.assertTrue(
        genes.equals(c.genetics.genome())
            && decisions == c.decisionPasses
            && paths == c.pathfindingPasses,
        "Lazy sections cannot execute AI");
    System.out.println("INSPECTOR_REWORK_QA maxSectionBytes=" + max);
    done(h, a);
  }
}
