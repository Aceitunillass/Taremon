package com.taremon.shores.biology;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.taremon.anchorlib.environment.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.buffer.Unpooled;

class UncappedEcologyTest {
  @Test
  void birthAndSaveLoadPreserveMoreThanTheOldCellAndAnchorLimits() {
    var store = new BiologyStore(new UUID(0, 4));
    long key = MarineCellGrid.keyAtIndex(0);
    for (int i = 0; i < 1100; i++) assertNotNull(store.spawn(key, SessileOrganism.Kind.MACROALGAE));
    assertEquals(1100, store.at(key).size());
    var save = store.save();
    var copy = new BiologyStore(new UUID(0, 4));
    copy.load(save, 0);
    assertEquals(1100, copy.at(key).size());
    assertEquals(save, copy.save());
  }

  @Test
  void biomassAboveHistoricalCeilingSurvivesPersistenceAndTransport() {
    var c = new CellResources(1);
    c.known = c.aquatic = true;
    c.phyto = 3e9;
    c.zoo = 4e9;
    c.detritus = 5e9;
    c.abiotic = 6e9;
    var restored = CellResources.load(c.save());
    assertEquals(c.mass(), restored.mass());
    assertEquals(3e9, restored.phyto);
    assertEquals(4e9, restored.zoo);
  }

  @Test
  void migrationCanEnterAnAlreadyDenseCellWithoutDeletingMass() {
    var a = new CellResources(1);
    var b = new CellResources(2);
    a.known = a.aquatic = b.known = b.aquatic = true;
    a.zoo = 100;
    b.zoo = 3e9;
    double total = a.mass() + b.mass();
    assertEquals(50, PlanktonMigration.transfer(a, b, true, .5));
    assertEquals(total, a.mass() + b.mass());
    assertEquals(3e9 + 50, b.zoo);
  }

  @Test
  void wireRoundTripPreservesMoreThan255Individuals() {
    var all = new ArrayList<BiologyNetwork.Individual>();
    for (int i = 0; i < 300; i++)
      all.add(new BiologyNetwork.Individual(new UUID(0, i), (byte) 0, i, 0, 0, 0, (byte) 1, 1, 1));
    var cell = new BiologyNetwork.Cell(0, 1, 0, 1, .5f, .65f, 1, 1, 1, 1, 1, 1, 1, all);
    var packet =
        new BiologyNetwork.Snapshot(
            new UUID(0, 1), "test:world", 0, 0, 0, 1, 1, false, false, List.of(cell));
    var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
    try {
      BiologyNetwork.Snapshot.CODEC.encode(buf, packet);
      assertEquals(packet, BiologyNetwork.Snapshot.CODEC.decode(buf));
    } finally {
      buf.release();
    }
  }
}
