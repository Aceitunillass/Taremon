package com.taremon.anchorlib.inspection.workspace;

import java.util.UUID;

public record InspectableSubject(
    UUID id,
    String displayId,
    String type,
    Kind kind,
    boolean alive,
    boolean loaded,
    double x,
    double y,
    double z,
    long revision) {
  public enum Kind {
    ENTITY,
    COLONY,
    BIOMASS_ORGANISM,
    CELL,
    ECOSYSTEM,
    RESOURCE_PATCH,
    BROOD,
    REMAINS,
    SHELL,
    STRUCTURE,
    EXTERNAL
  }
}
