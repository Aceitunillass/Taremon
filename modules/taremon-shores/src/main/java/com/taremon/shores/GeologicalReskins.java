package com.taremon.shores;

import java.util.List;

/** Local 16x16 retextures based on vanilla pixel clusters; registration properties are unchanged. */
public final class GeologicalReskins {
  public record Skin(String id, String side, String top, int traits, String base) {}

  public static final List<Skin> SKINS =
      List.of(
          new Skin("flysch_sandstone", "flysch_sandstone", "flysch_sandstone_top", 12, "sandstone"),
          new Skin("laminated_shale", "laminated_shale", "laminated_shale_top", 4, "stone"),
          new Skin("bedded_limestone", "bedded_limestone", "bedded_limestone_top", 36, "stone"),
          new Skin("tectonic_breccia", "tectonic_breccia", "tectonic_breccia", 12, "stone"),
          new Skin("volcanic_tuff", "volcanic_tuff", "volcanic_tuff", 28, "tuff"),
          new Skin("hyaloclastite", "hyaloclastite", "hyaloclastite", 28, "basalt"),
          new Skin(
              "bioclastic_sediment", "bioclastic_sediment", "bioclastic_sediment", 105, "sand"),
          new Skin("marine_clay", "marine_clay", "marine_clay", 2, "clay"),
          new Skin("marine_silt", "marine_silt", "marine_silt", 3, "mud"),
          new Skin(
              "hydrothermal_sulfide_deposit",
              "hydrothermal_sulfide_deposit",
              "hydrothermal_sulfide_deposit",
              12,
              "basalt"));

  private GeologicalReskins() {}
}
