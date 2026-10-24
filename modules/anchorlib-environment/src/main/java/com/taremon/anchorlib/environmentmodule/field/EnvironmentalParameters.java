package com.taremon.anchorlib.environmentmodule.field;

/** Stable ASCII IDs. Reserved parameters remain explicitly unavailable in D22. */
public enum EnvironmentalParameters {
  MOISTURE("moisture"),
  TEMPERATURE("temperature"),
  DEPTH("depth"),
  MAROFYGNA("marofygna"),
  MAROPYNMA("maropynma"),
  PAROSYNFA("parosynfa");
  public final String id;

  EnvironmentalParameters(String id) {
    this.id = id;
  }
}
