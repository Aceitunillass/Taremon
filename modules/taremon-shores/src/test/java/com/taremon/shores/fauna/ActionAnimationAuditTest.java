package com.taremon.shores.fauna;

import com.google.gson.*;
import com.taremon.shores.biology.*;
import com.taremon.shores.ecology.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ActionAnimationAuditTest {
  private JsonObject clips(String key) throws Exception {
    try (var in =
        getClass()
            .getResourceAsStream("/assets/taremon_shores/animations/" + key + ".animation.json")) {
      assertNotNull(in, key);
      return JsonParser.parseString(
              new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))
          .getAsJsonObject()
          .getAsJsonObject("animations");
    }
  }

  @Test
  void everyNewMorphAndBabyHasItsResolvedRuntimeClips() throws Exception {
    for (var m : FaunaMorph.values())
      for (boolean baby : new boolean[] {false, true}) {
        var asset = clips(m.key() + (baby ? "_baby" : ""));
        var requested =
            new ArrayList<>(
                List.of(
                    "idle",
                    "rest",
                    "recover",
                    "social",
                    "court",
                    "flee",
                    "hurt",
                    "death",
                    m == FaunaMorph.SHORE_CRAB
                        ? "sideways_walk"
                        : m == FaunaMorph.SEAHORSE || m.zooid()
                            ? "swim"
                            : m == FaunaMorph.FORAGER_FISH
                                ? "cruise"
                                : m == FaunaMorph.BLUE_WHALE
                                    ? "idle_swim"
                                    : m == FaunaMorph.STINGRAY ? "glide" : "crawl",
                    m == FaunaMorph.SEAHORSE ? "male_gestate_idle" : "brood_idle"));
        switch (m) {
          case SEA_STAR ->
              requested.addAll(List.of("hunt_grip", "feed", "scavenge", "release_larvae"));
          case SEA_CUCUMBER ->
              requested.addAll(List.of("forage", "deposit_feed", "release_larvae"));
          case SHORE_CRAB ->
              requested.addAll(
                  List.of(
                      "forage",
                      "feed",
                      "hunt_grip",
                      "scavenge",
                      "refuge_hold",
                      "release_larvae",
                      "claw_strike"));
          case SEAHORSE ->
              requested.addAll(
                  List.of(
                      "hover",
                      "tail_anchor",
                      "tail_release",
                      "suction_feed",
                      "egg_transfer",
                      "give_birth"));
        }
        for (String name : requested)
          assertTrue(
              asset.has(FaunaClips.resolve(m, name)), m + " baby=" + baby + " phase=" + name);
      }
  }

  @Test
  void coastalRestAssessmentAndLocomotionClipsExistForEveryAdult() throws Exception {
    for (var m : ShoreMorph.values()) {
      var asset = clips(m.model);
      for (String name :
          List.of(
              "idle",
              "sensory_orient",
              m.bivalve() ? "foot_walk" : m.guild == ShoreGuilds.GASTROPOD ? "crawl" : "walk"))
        assertTrue(asset.has(name), m + " " + name);
      if (!m.shell.isEmpty()) assertTrue(asset.has("retract"));
      if (m == ShoreMorph.HERMIT_CRAB) assertTrue(asset.has("retract_into_shell"));
      if (m == ShoreMorph.CHONKY_SHRIMP) assertTrue(asset.has("sleep"));
    }
  }

  @Test
  void restfulStatesAlwaysBlockVoluntaryPropulsionButTravelStatesDoNot() {
    for (String s :
        List.of(
            "REST",
            "RECOVER",
            "SLEEP",
            "BABY_REST",
            "LARVAL_REST",
            "REST_FILTERING",
            "BURIED_REST",
            "ACTION_RECOVERY",
            "EXPLORATION_REST",
            "RETRACTED",
            "HOLDFAST_RETRACTED")) assertTrue(RetractionPhysics.blocksPropulsion(s), s);
    for (String s :
        List.of("EXPLORE_HABITAT", "ASSESS_HABITAT", "WALK", "SEEK_MATE", "FLEE", "SHELL_FLEE"))
      assertFalse(RetractionPhysics.blocksPropulsion(s), s);
  }

  @Test
  void cnidarianLocalActionsAreNeverVoluntaryRoutes() {
    for (String s :
        List.of(
            "REST",
            "RECOVER",
            "FEED",
            "RETRACT",
            "EMERGE",
            "BUD",
            "BROADCAST_SPAWN",
            "INSPECT",
            "STROBILATE")) assertFalse(ModularFeeding.travels(s), s);
    for (String s : List.of("DRIFT", "SEEK_HABITAT", "FORAGE", "HABITAT", "FLEE", "SEEK_SUPPORT"))
      assertTrue(ModularFeeding.travels(s), s);
  }

  @Test
  void producerInspectorReportsPaidPhotosynthesisDuringRecovery() {
    var c = new CellResources(310);
    c.known = c.aquatic = c.oxygenKnown = true;
    c.abiotic = 100;
    var o = new SessileOrganism(UUID.randomUUID(), 1, 0, 310, SessileOrganism.Kind.MACROALGAE);
    o.energy = .1;
    o.advance(c, 20, 0, 1);
    assertEquals("PHOTOSYNTHESIZE", o.activity());
    assertEquals("PHOTOSYNTHESIZE", BiologyInspection.summary(o).get("state").getAsString());
    assertTrue(o.producerFlux.growth > 0);
    o.advance(c, 20, 0, 0);
    assertEquals("REST", o.activity());
  }

  @Test
  void restingPlanktonCannotHaveAnActiveVoluntaryMigrationTarget() {
    var c = new CellResources(310);
    c.phyto = 20;
    c.phytoBehavior.energy = .1;
    c.phytoBehavior.resting = true;
    c.phytoBehavior.activity = PlanktonBehavior.Activity.REST;
    c.phytoBehavior.migrationTarget = com.taremon.anchorlib.environment.CellKey3D.pack(1, 0, 0);
    var row = BiomassInspection.aggregate(UUID.randomUUID(), 0, c, false);
    assertEquals("", row.get("target").getAsString());
  }
}
