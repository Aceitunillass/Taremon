package com.taremon.shores.audio;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import java.util.*;

/** All supplied events, registered once on the mod bus. No client classes on the server. */
public final class ShoreSounds {
  public static final List<String> FAUNA =
      List.of(
          "gull_alarm",
          "gull_contact",
          "gull_social",
          "chonky_curious",
          "chonky_startle",
          "chonky_territorial",
          "hermit_calm",
          "hermit_fear",
          "hermit_social_long",
          "bivalve_bubbles",
          "bivalve_burrow",
          "bivalve_shell_move",
          "gull_chick_call",
          "gull_family_call",
          "gull_flight_call",
          "shore_crab_flee_threat",
          "boring_sponge_bubbles",
          "seahorse_generic_click");
  public static final List<String> AMBIENCE =
      List.of(
          "coastal_wind",
          "rain_soft",
          "storm_rain",
          "thunder",
          "beach_surf",
          "open_waves",
          "rough_sea",
          "abyssal_ocean",
          "diving_entry",
          "ocean_currents",
          "coral_reef",
          "hydrothermal_vent",
          "open_ocean_anemones",
          "distant_whale_song");
  public static final List<String> MUSIC =
      List.of(
          "01_orillas_de_taremon",
          "02_la_lira_del_puerto",
          "03_luz_sobre_las_salinas",
          "04_donde_se_apaga_la_luz",
          "05_el_primer_aliento",
          "06_el_pulso_de_las_mareas");
  public static final DeferredRegister<SoundEvent> REGISTER =
      DeferredRegister.create(Registries.SOUND_EVENT, "taremon_shores");
  private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> EVENTS =
      new LinkedHashMap<>();

  static {
    for (String family : List.of("fauna", "ambience", "music"))
      for (String name :
          family.equals("fauna") ? FAUNA : family.equals("ambience") ? AMBIENCE : MUSIC) {
        String id = family + "." + name;
        var loc = ResourceLocation.fromNamespaceAndPath("taremon_shores", id);
        EVENTS.put(
            id,
            REGISTER.register(
                id,
                () ->
                    family.equals("fauna")
                        ? SoundEvent.createFixedRangeEvent(loc, name.startsWith("gull_") ? 24 : 16)
                        : SoundEvent.createVariableRangeEvent(loc)));
      }
  }

  static {
    for (String unit : com.taremon.shores.audio.whale.WhaleLanguage.UNITS) {
      String id = "whale.syllable." + unit.toLowerCase(java.util.Locale.ROOT);
      var loc = ResourceLocation.fromNamespaceAndPath("taremon_shores", id);
      EVENTS.put(id, REGISTER.register(id, () -> SoundEvent.createFixedRangeEvent(loc, 105)));
    }
  }

  public static void register(IEventBus bus) {
    REGISTER.register(bus);
  }

  public static SoundEvent event(String id) {
    var event = EVENTS.get(id);
    if (event == null) throw new IllegalArgumentException("Unknown Shores audio " + id);
    return event.get();
  }

  public static Set<String> ids() {
    return Collections.unmodifiableSet(EVENTS.keySet());
  }
}
