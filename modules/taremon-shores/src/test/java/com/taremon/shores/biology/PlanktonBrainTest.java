package com.taremon.shores.biology;

import com.taremon.anchorlib.biology.ai.*;
import com.taremon.anchorlib.biology.genetics.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlanktonBrainTest {
  private NormalizedUtility.Candidate candidate(String action, long cell, boolean allowed) {
    return new NormalizedUtility.Candidate(action, "cell:" + cell, Genome17.Primary.ENVIRONMENT,
        1, 1, .01, 0, 0, 0, 0, allowed, allowed ? "" : "disconnected water");
  }

  @Test void aggregateUsesOneArbiterWithoutPayingMassOrEnergyDuringPlanning() {
    var pool = new CellResources(7); pool.known = pool.aquatic = true;
    pool.phyto = 12; pool.abiotic = 8; var b = pool.phytoBehavior;
    var genes = pool.phytoGenetics; genes.reset(Genome17.baseline());
    var anchor = UUID.randomUUID(); double mass = pool.mass(), energy = b.energy;
    var d = b.decideMigration(anchor, "fixture:sea", 3, 2, 100, genes, .5,
        List.of(candidate("STAY", 3, true), candidate("MIGRATE", 4, false)));
    assertEquals("STAY", d.chosen().candidate().action());
    assertEquals("cell:3", d.chosen().candidate().target());
    assertEquals(mass, pool.mass()); assertEquals(energy, b.energy);
    assertEquals("BrainPipeline/ActionArbiter", d.chosen().trace().get("selectionAuthority").getAsString());
    assertFalse(d.evaluations().get(1).eligible());
    var tag = b.save(); var copy = new PlanktonBehavior(); copy.load(tag);
    assertEquals(tag.getCompound("DecisionPipeline"), copy.save().getCompound("DecisionPipeline"));
    copy.decideMigration(anchor, "fixture:sea", 3, 2, 110, genes, .5,
        List.of(candidate("STAY", 3, true)));
    assertEquals(tag.getCompound("DecisionPipeline").getLong("Id"),
        copy.save().getCompound("DecisionPipeline").getLong("Id"));
  }

  @Test void differentPoolScopeCannotReuseTheLoadedCommitment() {
    var b = new PlanktonBehavior(true); var genes = new PopulationGenetics(1);
    genes.reset(Genome17.baseline()); var anchor = UUID.randomUUID();
    b.decideMigration(anchor, "fixture:sea", 3, 2, 100, genes, .5,
        List.of(candidate("MIGRATE", 4, true)));
    var saved = b.save(); var copy = new PlanktonBehavior(true); copy.load(saved);
    copy.decideMigration(anchor, "fixture:other", 9, 2, 110, genes, .5,
        List.of(candidate("STAY", 9, true)));
    var after = copy.save();
    assertNotEquals(saved.getUUID("AggregateDecisionId"), after.getUUID("AggregateDecisionId"));
    assertEquals("cell:9", after.getCompound("DecisionPipeline").getString("Target"));
    copy.reset(); assertFalse(copy.save().contains("DecisionPipeline"));
  }
}
