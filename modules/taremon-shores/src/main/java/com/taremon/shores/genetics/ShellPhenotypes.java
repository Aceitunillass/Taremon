package com.taremon.shores.genetics;

import com.taremon.anchorlib.biology.genetics.PhenotypeResolver;

/** Juvenile pigment and adult geometry resolve independently from the same inherited allele. */
public final class ShellPhenotypes {
  public static final PhenotypeResolver<String> MUREX =
      (genome, juvenile) ->
          juvenile
              ? (PhenotypeCatalog.murex(genome.phenotype()).equals("mollusk_shell")
                  ? "baby_mollusk_shell"
                  : "baby_murex_shell")
              : PhenotypeCatalog.murex(genome.phenotype());
  public static final PhenotypeResolver<String> TURBAN_SNAIL =
      (genome, juvenile) -> juvenile ? "baby_turban_snail_shell" : "turban_snail_shell";
  private static final float[][] JUVENILE = {
    {1, 1, 1}, {1, .96f, .88f}, {.93f, .92f, .88f}, {1, .91f, .80f}
  };
  public static final int BIVALVE_VARIANTS = 4;

  /** Same inherited allele, same pigment across growth, detachment and rehosting. */
  public static String textureKind(String kind, String allele) {
    if (com.taremon.shores.ecology.ShellKinds.hasVariant(kind)) return kind;
    int variant =
        com.taremon.shores.ecology.ShellKinds.patterned(kind)
            ? PhenotypeCatalog.index(allele, BIVALVE_VARIANTS)
            : 0;
    return kind + (variant == 0 ? "" : "_p" + variant);
  }

  /** Visual fragments retain the canonical construction indices and cavity. */
  public static String geometryKind(String kind, String allele) {
    return textureKind(kind, allele);
  }

  private static final float[] WHITE = {1, 1, 1};

  public static float[] tint(String kind, String allele) {
    return kind.equals("baby_murex_shell")
            || kind.equals("baby_mollusk_shell")
            || kind.equals("baby_turban_snail_shell")
        ? JUVENILE[PhenotypeCatalog.index(allele, 4)]
        : WHITE;
  }

  private ShellPhenotypes() {}
}
