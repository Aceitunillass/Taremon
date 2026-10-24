package com.taremon.shores.client;

import java.util.*;
import software.bernie.geckolib.model.GeoModel;

/** Presentation only: native additive parent bones; no decision, timer or biological mutation. */
public final class ExpressivePose {
  // 3.26.4: withdraw unvalidated additive rotations; approved action animations remain
  // authoritative.
  public static boolean enabled() {
    return false;
  }

  public record Expression(
      String name, String actions, String bones, int axis, float degrees, int pattern) {}

  public record Rotation(float x, float y, float z) {}

  private static final Map<Expression, String[]> ACTIONS = new IdentityHashMap<>(),
      PARTS = new IdentityHashMap<>();
  private static final Map<String, List<Expression>> CATALOG = new LinkedHashMap<>();

  static {
    add(
        "CLAM",
        new Expression(
            "cirri_basket_gather", "FEED,FILTER,BUILD_SHELL", "cirrus_*,veil,mantle", 0, 24, 0),
        new Expression(
            "foot_sand_taste", "EXPLORE,HABITAT,SEARCH,INSPECT", "foot,left_feeler", 2, 15, 2));
    add(
        "MUSSEL",
        new Expression(
            "byssal_feeler_fan", "FEED,FILTER,BUILD_SHELL", "cirrus_*,veil,mantle", 2, 22, 1),
        new Expression(
            "mantle_double_twitch",
            "SOCIAL,EXPLORE,HABITAT,INSPECT",
            "fringe,left_feeler,right_feeler,byssus,foot",
            0,
            18,
            3));
    add(
        "OYSTER",
        new Expression(
            "mantle_fringe_wave",
            "FEED,FILTER,BUILD_SHELL",
            "fringe,cirrus_*,veil,frill",
            2,
            25,
            2),
        new Expression(
            "feeler_touch_test",
            "EXPLORE,HABITAT,SEARCH,INSPECT",
            "left_feeler,right_feeler,foot",
            1,
            20,
            4));
    add(
        "URCHIN",
        new Expression("tube_foot_collect", "FEED,GRAZE,FILTER", "foot", 2, 18, 3),
        new Expression("tube_foot_reach", "EXPLORE,HABITAT,INSPECT", "foot", 0, 26, 5));
    add(
        "RAZOR_LIMPET",
        new Expression(
            "vertical_cirri_comb", "FEED,FILTER,BUILD_SHELL", "cirrus_*,veil,mantle", 0, 26, 4),
        new Expression(
            "foot_anchor_tap", "EXPLORE,HABITAT,INSPECT", "foot,segment_1,segment_2", 0, 17, 6));
    add(
        "TURBAN_SNAIL",
        new Expression(
            "radula_double_dip", "FEED,GRAZE,FORAGE", "head,left_feeler,right_feeler", 0, 18, 0),
        new Expression(
            "rhinophore_curious_fan",
            "EXPLORE,HABITAT,INSPECT,SOCIAL",
            "left_eye_unit,right_eye_unit,left_feeler,right_feeler",
            1,
            26,
            2));
    add(
        "MUREX",
        new Expression(
            "proboscis_rasp", "FEED,DRILL,HUNT", "head,left_feeler,right_feeler", 0, 23, 1),
        new Expression(
            "prey_scent_vane",
            "EXPLORE,HABITAT,INSPECT,SEARCH",
            "left_eye_unit,right_eye_unit,left_feeler,right_feeler",
            1,
            28,
            3));
    add(
        "HERMIT_CRAB",
        new Expression(
            "mouth_arm_combing",
            "FEED,FORAGE,EAT",
            "left_mouth_arm,right_mouth_arm,left_claw",
            0,
            27,
            2),
        new Expression(
            "claw_greeting_drums",
            "SOCIAL,INSPECT,EXPLORE",
            "left_claw,right_claw,left_antenna_*",
            2,
            25,
            4));
    add(
        "CHONKY_SHRIMP",
        new Expression(
            "maxilliped_basket",
            "FEED,FORAGE,EAT",
            "left_mouth_arm,right_mouth_arm,left_feeler,right_feeler,head",
            0,
            30,
            3),
        new Expression(
            "tail_fan_salute",
            "SOCIAL,INSPECT,EXPLORE",
            "tail,left_antenna_tip,right_antenna_tip",
            2,
            24,
            5));
    add(
        "SEA_SLUG",
        new Expression("cerata_food_fan", "FEED,GRAZE,FORAGE", "cerata_*,head", 0, 23, 4),
        new Expression(
            "anemone_mimic_crown",
            "DISGUISE,CAMOUFLAGE,MIMIC,INSPECT",
            "cerata_*,left_feeler,right_feeler",
            2,
            25,
            6));
    add(
        "SEA_STAR",
        new Expression("arm_tip_food_curl", "FEED,FORAGE,HUNT", "arm_tip_*,tube_feet_*", 0, 26, 0),
        new Expression(
            "five_arm_tiptoe_probe", "EXPLORE,HABITAT,INSPECT", "arm_tip_*,arm_*", 2, 17, 2));
    add(
        "SEA_CUCUMBER",
        new Expression("oral_tentacle_reel", "FEED,FORAGE", "oral_tentacle_*,oral", 0, 33, 1),
        new Expression(
            "oral_compass_sweep", "EXPLORE,HABITAT,INSPECT", "oral,oral_tentacle_*", 1, 25, 3));
    add(
        "SHORE_CRAB",
        new Expression(
            "maxilliped_brush",
            "FEED,FORAGE,HUNT",
            "left_mouth_feeler,right_mouth_feeler,left_feeler,right_feeler",
            0,
            32,
            2),
        new Expression(
            "claw_tip_castanet",
            "SOCIAL,INSPECT,EXPLORE",
            "left_claw_finger,right_claw_finger,left_claw,right_claw",
            2,
            28,
            4));
    add(
        "SEAHORSE",
        new Expression(
            "feeding_fin_brake", "FEED,FORAGE,HUNT", "left_pectoral,right_pectoral,head", 1, 24, 3),
        new Expression("tail_greeting_curl", "SOCIAL,INSPECT,EXPLORE", "tail_3,tail_4", 0, 29, 5));
    add(
        "FORAGER_FISH",
        new Expression("bottom_tasting_double_peck", "FEED,FORAGE,HUNT", "head,jaw", 0, 18, 4),
        new Expression(
            "social_pelvic_fan",
            "SOCIAL,INSPECT,EXPLORE",
            "left_pectoral,right_pectoral,pectoral_*,pelvic_*",
            2,
            25,
            6));
    add(
        "HAGFISH",
        new Expression(
            "keratin_plate_ratchet", "FEED,HUNT,NIBBLE,KNOT,MOUTH_EXPAND", "tooth_*", 2, 24, 0),
        new Expression("six_barbel_probe", "EXPLORE,HABITAT,INSPECT,FORAGE", "feeler_*", 1, 18, 2));
    add(
        "BLUE_WHALE",
        new Expression("filter_flipper_cup", "FEED,FILTER,LUNGE", "pectoral_*", 2, 22, 1),
        new Expression(
            "social_flipper_greeting",
            "SOCIAL,MOTHER_CALF,NURSE,INSPECT",
            "pectoral_*,flukes",
            0,
            19,
            3));
    add(
        "REEF_ECHINODERM",
        new Expression("reef_food_cirral_cup", "FEED", "tentacle_*", 0, 24, 2),
        new Expression(
            "reef_current_pinnule_fan", "REEF_MAINTAIN", "tentacle_*,pinna_*", 2, 22, 4));
    add(
        "STINGRAY",
        new Expression("cephalic_unroll", "FEED,HUNT,FORAGE", "cephalic_*", 0, 30, 2),
        new Expression("wing_tip_greeting", "SOCIAL,INSPECT,HABITAT", "wing_*", 2, 16, 4));
    add(
        "ZOOID_COPEPOD",
        new Expression("feeding_comb", "FEED,FORAGE", "swimmer_*,cilia_*", 0, 20, 3),
        new Expression("escape_power_stroke", "FLEE,HURT", "swimmer_*,tail,cilia_*", 0, 34, 5));
    add(
        "ZOOID_OSTRACOD",
        new Expression("food_appendage_sweep", "FEED,FORAGE", "rower_*,cilia_*", 2, 24, 4),
        new Expression(
            "oar_relocation_stroke",
            "EXPLORE,HABITAT,INSPECT",
            "rower_*,antenna_*,cilia_*",
            0,
            27,
            6));
    add(
        "ZOOID_KRILL",
        new Expression("metachronal_food_basket", "FEED,FORAGE", "pleopod_*,cilia_*", 0, 25, 0),
        new Expression("tail_escape_flick", "FLEE,HURT", "tail,pleopod_*,cilia_*", 0, 38, 2));
    add(
        "ZOOID_SEA_BUTTERFLY",
        new Expression(
            "feeding_parapodia_cup", "FEED,FORAGE", "wing_*,sensory_*,cilia_*", 2, 27, 1),
        new Expression("escape_parapodia_snap", "FLEE,HURT", "wing_*,cilia_*", 2, 37, 3));
    add(
        "GULL",
        new Expression(
            "grounded_wing_stretch",
            "SOCIAL,INSPECT",
            "left_wing,right_wing,left_leg,right_leg",
            2,
            27,
            2),
        new Expression("bill_side_clean", "EAT,FEED_CHICK,PREEN", "head,bill_lower", 1, 24, 4));
    add(
        "ANEMONE",
        new Expression("prey_gather_crown", "FEED", "tentacle_*,cirrus_*", 0, 34, 3),
        new Expression("alert_crown_fan", "EMERGE,INSPECT", "tentacle_*,cirrus_*", 2, 27, 5));
    add(
        "JELLYFISH",
        new Expression("oral_arm_food_fold", "FEED", "tentacle_*,oral_*", 0, 23, 4),
        new Expression("alarm_tentacle_stream", "FLEE", "tentacle_*,oral_*,cirrus_*", 2, 28, 6));
    derive("MANTIS_SHRIMP", "CHONKY_SHRIMP");
    derive("PRAWN", "CHONKY_SHRIMP");
    derive("CRAYFISH", "CHONKY_SHRIMP");
    derive("DEEP_HAGFISH", "HAGFISH");
    derive("DEEP_SEA_CUCUMBER", "SEA_CUCUMBER");
    add(
        "BARNACLE_COLONY",
        new Expression("cirral_basket_reel", "FEED,FILTER", "cirrus_*", 0, 37, 0),
        new Expression("plate_guard_fan", "EMERGE,INSPECT", "plate_*", 2, 18, 2));
  }

  private static void derive(String key, String source) {
    var pair = CATALOG.get(source);
    var expressions =
        pair.stream()
            .map(
                e ->
                    new Expression(
                        key.toLowerCase(java.util.Locale.ROOT) + "_" + e.name(),
                        e.actions(),
                        e.bones(),
                        e.axis(),
                        e.degrees(),
                        e.pattern()))
            .toList();
    add(key, expressions.get(0), expressions.get(1));
  }

  private static void add(String key, Expression first, Expression second) {
    CATALOG.put(key, List.of(first, second));
    for (var e : List.of(first, second)) {
      ACTIONS.put(e, e.actions.split(","));
      PARTS.put(
          e, Arrays.stream(e.bones.split(",")).map(n -> "expression_" + n).toArray(String[]::new));
    }
  }

  public static Map<String, List<Expression>> catalog() {
    return Collections.unmodifiableMap(CATALOG);
  }

  public static boolean matches(Expression expression, String action) {
    for (String word : ACTIONS.get(expression))
      if (action.toUpperCase(Locale.ROOT).contains(word)) return true;
    return false;
  }

  public static boolean blocked(String action) {
    String a = action.toUpperCase(Locale.ROOT);
    return a.contains("REST")
        || a.contains("SLEEP")
        || a.contains("RETRACT")
        || a.contains("BURIED")
        || a.contains("DEATH")
        || a.contains("STRAND")
        || a.contains("COURT")
        || a.contains("BROADCAST")
        || a.contains("STROBILAT");
  }

  public static float wave(Expression e, double ticks, int organ, int seed) {
    double t = ticks / (35 + e.pattern * 5.) + (seed & 31) * .03125, p = t - Math.floor(t);
    double envelope = Math.pow(Math.sin(Math.PI * p), 2), phase = 2 * Math.PI * p - organ * .38;
    double shape =
        switch (e.pattern % 3) {
          case 0 -> Math.sin(phase);
          case 1 -> Math.sin(phase) * .7 + Math.sin(phase * 2) * .3;
          default -> Math.sin(phase + Math.sin(phase) * .45);
        };
    return (float) (Math.toRadians(e.degrees) * envelope * shape);
  }

  public static void applyBaby(
      GeoModel<?> model, String morph, String action, double ticks, int seed) {
    if (!enabled() || blocked(action)) return;
    var entries = CATALOG.get(morph);
    if (entries == null) return;
    for (var e : entries)
      if (matches(e, action)) {
        int organ = 0;
        for (var b : model.getAnimationProcessor().getRegisteredBones()) {
          String name = b.getName();
          boolean selected = false;
          for (String pattern : e.bones.split(","))
            if (pattern.endsWith("*")
                ? name.startsWith(pattern.substring(0, pattern.length() - 1))
                : name.equals(pattern)) {
              selected = true;
              break;
            }
          if (!selected) continue;
          float value = wave(e, ticks, organ++, seed);
          if (name.contains("right")) value = -value;
          if (e.axis == 0) b.setRotX(b.getRotX() + value);
          else if (e.axis == 1) b.setRotY(b.getRotY() + value);
          else b.setRotZ(b.getRotZ() + value);
        }
        break;
      }
  }

  public static void apply(GeoModel<?> model, String morph, String action, double ticks, int seed) {
    // Dedicated bones avoid accumulation and never overwrite the controller's locomotion pose.
    for (var b : model.getAnimationProcessor().getRegisteredBones())
      if (b.getName().startsWith("expression_")) {
        b.setRotX(0);
        b.setRotY(0);
        b.setRotZ(0);
      }
    if (!enabled() || blocked(action)) return;
    var entries = CATALOG.get(morph);
    if (entries == null) return;
    for (var e : entries)
      if (matches(e, action)) {
        int organ = 0;
        for (var b : model.getAnimationProcessor().getRegisteredBones()) {
          String name = b.getName();
          if (!name.startsWith("expression_")) continue;
          String original = name;
          boolean found = false;
          for (String pattern : PARTS.get(e))
            if (pattern.endsWith("*")
                ? original.startsWith(pattern.substring(0, pattern.length() - 1))
                : original.equals(pattern)) {
              found = true;
              break;
            }
          if (!found) continue;
          float angle = wave(e, ticks, organ++, seed);
          if (original.contains("right") || original.contains("_-1")) angle = -angle;
          if (e.axis == 0) b.setRotX(angle);
          else if (e.axis == 1) b.setRotY(angle);
          else b.setRotZ(angle);
        }
        break;
      }
  }
}
