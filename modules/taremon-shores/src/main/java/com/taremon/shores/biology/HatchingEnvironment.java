package com.taremon.shores.biology;

import com.taremon.shores.ecology.*;
import com.taremon.shores.genetics.*;
import com.taremon.anchorlib.biology.genetics.*;
import com.taremon.anchorlib.environmentmodule.field.SubstrateLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

public final class HatchingEnvironment {
  private HatchingEnvironment() {}

  public static boolean eligible(
      BroodRecord.Kind kind, com.taremon.anchorlib.identity.Morph candidate) {
    if (candidate instanceof ShoreMorph morph) {
      return switch (kind) {
        case BIVALVE -> morph.bivalve();
        case GASTROPOD -> morph.guild == ShoreGuilds.GASTROPOD;
        case HERMIT -> morph == ShoreMorph.HERMIT_CRAB;
        case CHONKY -> morph.shrimp();
        case GULL, ECHINODERM, SYNGNATHID, FISH, HAGFISH, ZOOID, WHALE, RAY -> false;
      };
    }
    if (candidate instanceof com.taremon.shores.fauna.FaunaMorph morph)
      return kind == BroodRecord.Kind.HERMIT && morph.guild() == ShoreGuilds.CRAB
          || kind == BroodRecord.Kind.ECHINODERM && morph.guild() == ShoreGuilds.ECHINODERM
          || kind == BroodRecord.Kind.SYNGNATHID
              && morph == com.taremon.shores.fauna.FaunaMorph.SEAHORSE
          || kind == BroodRecord.Kind.FISH
              && morph == com.taremon.shores.fauna.FaunaMorph.FORAGER_FISH
          || kind == BroodRecord.Kind.HAGFISH && morph.hagfish()
          || kind == BroodRecord.Kind.ZOOID && morph.zooid()
          || kind == BroodRecord.Kind.WHALE
              && morph == com.taremon.shores.fauna.FaunaMorph.BLUE_WHALE
          || kind == BroodRecord.Kind.RAY && morph == com.taremon.shores.fauna.FaunaMorph.STINGRAY;
    return false;
  }

  public static Map<com.taremon.anchorlib.identity.Morph, Double> weights(
      ServerLevel level, EcosystemData.Anchor a, BroodRecord brood, double x, double y, double z) {
    var out = new LinkedHashMap<com.taremon.anchorlib.identity.Morph, Double>();
    var egg = BlockPos.containing(x, y, z);
    if ((brood.kind == BroodRecord.Kind.HAGFISH || brood.kind == BroodRecord.Kind.CHONKY)
        && BuriedHatching.granular(level,egg)) {
      var outlet=BuriedHatching.waterOutlet(level,a,egg);
      return outlet==null?out:weights(level,a,brood,outlet.getX()+.5,outlet.getY()+.5,outlet.getZ()+.5);
    }
    if (a == null || !a.contains(x, y, z)) return out;
    long key = a.grid(level.dimension().location().toString()).cellAt(x, y, z);
    var in = a.spatial(level).request(key);
    var cell = a.biology.cached(key);
    var field = a.environment(level).cell(key);
    var depth = a.environment(level).habitatDepth(key, false);
    if (in == null
        || !in.loaded
        || in.dirty
        || cell == null
        || !cell.known
        || !cell.oxygenKnown
        || !field.temperature().available()
        || !field.moisture().available()
        || !depth.available()) return out;
    var pos = BlockPos.containing(x, y - .05, z);
    if (!level.hasChunkAt(pos)) return out;
    var inputs =
        new HabitatProfiles.Inputs(
                true,
                field.temperature().value(),
                EcosystemWater.water(level, a, new net.minecraft.world.phys.Vec3(x, y, z))
                    ? 1
                    : field.moisture().value(),
                depth.value(),
                cell.salinity,
                cell.oxygen,
                SubstrateLookup.mask(level.getBlockState(pos)),
                cell.phyto,
                a.biology.macroalgaeMass(key),
                cell.detritus,
                cell.abiotic,
                cell.zoo,
                a.solar() != null ? a.environment(level).light(key, false).value() : Double.NaN,
                a.biology.coralStructure(key),
                a.livingHabitat.at(level, a, key))
            .inEnvironment(a.environment(level), key);
    var profile = brood.maternalProfile;
    for (var morph : ShoreMorph.values()) {
      boolean eligible = eligible(brood.kind, morph) && brood.permits(morph);
      if (eligible)
        out.put(
            morph,
            HabitatProfiles.evaluate(morph, HabitatProfiles.Context.HATCHING, inputs, profile)
                .score());
    }
    for (var morph : com.taremon.shores.fauna.FaunaMorph.values())
      if (eligible(brood.kind, morph) && brood.permits(morph))
        out.put(
            morph,
            com.taremon.shores.fauna.FaunaHabitat.evaluate(
                    morph, HabitatProfiles.Context.HATCHING, inputs, profile)
                .score());
    return out;
  }
}
