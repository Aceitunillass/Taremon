package com.taremon.shores.environment;

import com.taremon.anchorlib.environmentmodule.field.*;
import com.taremon.anchorlib.action.TraitRequirement;
import com.taremon.shores.ecology.ShoreMorph;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import java.util.EnumMap;
import static com.taremon.anchorlib.environmentmodule.field.SubstrateTraits.*;

/** Material permission is separate from access to an action. The profiles may serve any organism. */
public final class PhysicalAffordances {
  public static final TraitRequirement SOFT = TraitRequirement.any(GRANULAR.bit, MUDDY.bit),
      FIRM = TraitRequirement.all(CONSOLIDATED.bit),
      GENERAL = TraitRequirement.any(GRANULAR.bit, CONSOLIDATED.bit);
  private static final EnumMap<ShoreMorph, TraitRequirement> SETTLEMENT =
      new EnumMap<>(ShoreMorph.class);
  private static final java.util.Set<ShoreMorph> INNATE_BURROW =
      java.util.EnumSet.of(ShoreMorph.CLAM, ShoreMorph.MUSSEL, ShoreMorph.OYSTER, ShoreMorph.MANTIS_SHRIMP);

  static {
    SETTLEMENT.put(ShoreMorph.CLAM, SOFT);
    SETTLEMENT.put(ShoreMorph.MUSSEL, FIRM);
    SETTLEMENT.put(ShoreMorph.OYSTER, FIRM);
    SETTLEMENT.put(ShoreMorph.RAZOR_LIMPET, FIRM);
    SETTLEMENT.put(ShoreMorph.URCHIN, GENERAL);
  }

  private PhysicalAffordances() {}

  public static TraitRequirement settlement(ShoreMorph morph) {
    return SETTLEMENT.getOrDefault(morph, GENERAL);
  }

  public static boolean knowsBurrow(ShoreMorph morph) {
    return INNATE_BURROW.contains(morph);
  }

  public static long traits(ServerLevel level, BlockPos target) {
    var chunk =
        level
            .getChunkSource()
            .getChunkNow(Math.floorDiv(target.getX(), 16), Math.floorDiv(target.getZ(), 16));
    return chunk == null ? 0 : SubstrateLookup.mask(chunk.getBlockState(target));
  }

  public static boolean allowsSettlement(
      ServerLevel level, BlockPos target, TraitRequirement requirement, double coralStructure) {
    long physical = traits(level, target);
    if (physical == 0) return false;
    long enriched = physical;
    for (var trait : SubstrateTraits.values())
      if (CoralSubstrate.value(physical, trait, coralStructure) > 0) enriched |= trait.bit;
    return requirement.matches(enriched);
  }

  public static boolean allows(ServerLevel level, BlockPos target, TraitRequirement requirement) {
    return requirement.matches(traits(level, target));
  }
}
