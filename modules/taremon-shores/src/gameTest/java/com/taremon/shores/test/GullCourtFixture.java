package com.taremon.shores.test;

import com.taremon.shores.ShoreContent;
import com.taremon.shores.ecology.*;
import net.minecraft.gametest.framework.GameTestHelper;

/** A dry breeding arena also needs visible finite food to be suitable for courtship. */
final class GullCourtFixture {
  static void food(GameTestHelper h, EcosystemData.Anchor a) {
    for (int i = 0; i < 4; i++) {
      var food = ShoreContent.CARCASS.get().create(h.getLevel());
      food.initialize(a.id, java.util.UUID.randomUUID(), ShoreMorph.CLAM, 1);
      food.setPos(a.pos.getX() - .4 + i * .6, a.pos.getY(), a.pos.getZ() + 2.5);
      food.setNoGravity(true);
      h.getLevel().addFreshEntity(food);
      a.participants.register(food);
    }
  }

  static void observe(GameTestHelper h, EcosystemData.Anchor a,
      com.taremon.shores.entity.FlightBody... birds) {
    for (var bird : birds) {
      Reef327GameTests.call(bird, "senseGull",
          new Class<?>[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
          h.getLevel(), a);
      Reef327GameTests.call(bird, "sampleHabitat",
          new Class<?>[] {net.minecraft.server.level.ServerLevel.class, EcosystemData.Anchor.class},
          h.getLevel(), a);
    }
  }

  private GullCourtFixture() {}
}
