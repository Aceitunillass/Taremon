package com.taremon.shores.fauna;

/** Resolve shared body phases to clips actually present in the current morph's assets. */
public final class FaunaClips {
  private FaunaClips() {}

  public static String resolve(FaunaMorph morph, String clip) {
    if ((morph == FaunaMorph.SEA_STAR || morph.cucumber()) && clip.equals("brood_idle"))
      return "rest";
    if (morph == FaunaMorph.SEA_STAR && clip.equals("scavenge")) return "feed";
    return clip;
  }
}
