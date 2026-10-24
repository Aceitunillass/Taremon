package com.taremon.shores.test;

import com.taremon.shores.*;
import com.taremon.shores.audio.*;
import com.taremon.shores.entity.FlightBody;
import com.taremon.shores.ecology.EcosystemData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

@GameTestHolder("taremon_audio_qa")
@PrefixGameTestTemplate(false)
public final class AudioGameTests {
  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 30)
  public static void allFiftySoundEventsAreRegistered(GameTestHelper h) {
    h.assertTrue(ShoreSounds.ids().size() == 50, "38 legacy events plus 12 whale syllables");
    for (String id : ShoreSounds.ids())
      h.assertTrue(
          BuiltInRegistries.SOUND_EVENT
              .getKey(ShoreSounds.event(id))
              .toString()
              .equals("taremon_shores:" + id),
          "Real registry event " + id);
    h.assertTrue(
        ShoreSounds.event("fauna.gull_contact").getRange(.7f) == 24
            && ShoreSounds.event("fauna.bivalve_bubbles").getRange(.4f) == 16,
        "Native positional hearing ranges");
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 30)
  public static void faunaUsesAnEntityBoundSoundWithoutChangingBiology(GameTestHelper h) {
    var level = h.getLevel();
    var gull = ShoreContent.GULL.get().create(level);
    var pos = h.absolutePos(new BlockPos(32, 20, 32));
    gull.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
    level.addFreshEntity(gull);
    double mass = gull.bodyMass;
    int energy = gull.energy, hunger = gull.hunger;
    AtomicInteger heard = new AtomicInteger();
    Consumer<PlayLevelSoundEvent.AtEntity> listener =
        event -> {
          if (event.getEntity() == gull) {
            h.assertTrue(event.getSource() == SoundSource.NEUTRAL, "Animal channel, not UI/master");
            h.assertTrue(
                event.getSound().value() == ShoreSounds.event("fauna.gull_contact"),
                "Supplied voice");
            heard.incrementAndGet();
          }
        };
    NeoForge.EVENT_BUS.addListener(listener);
    try {
      h.assertTrue(
          FaunaAudio.emit(gull, new FaunaSoundPolicy.Cue("gull_contact", 19, 200, false, false)),
          "Emit real event");
      h.assertTrue(heard.get() == 1, "Exactly one entity sound");
      h.assertTrue(
          gull.bodyMass == mass && gull.energy == energy && gull.hunger == hunger,
          "Presentation does not modify biology");
    } finally {
      NeoForge.EVENT_BUS.unregister(listener);
      gull.discard();
    }
    h.succeed();
  }

  @GameTest(template = "empty", templateNamespace = "taremon_beta_qa", timeoutTicks = 30)
  public static void pausedEcosystemsDoNotEmitNewVoices(GameTestHelper h) {
    var level = h.getLevel();
    var data = EcosystemData.get(level);
    var pos = h.absolutePos(new BlockPos(32, 20, 32));
    var a = data.add(pos, com.taremon.anchorlib.environment.AnchorGeometry.LEGACY);
    a.simulationRate(0);
    var gull = ShoreContent.GULL.get().create(level);
    gull.ecosystemId = a.id;
    gull.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
    h.assertTrue(
        !FaunaAudio.emit(gull, new FaunaSoundPolicy.Cue("gull_alarm", 30, 120, false, true)),
        "Pause gates even alarm presentation");
    data.remove(level, a.pos);
    gull.discard();
    h.succeed();
  }
}
